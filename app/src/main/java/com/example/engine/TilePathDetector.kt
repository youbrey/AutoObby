package com.example.engine

import android.graphics.Bitmap
import android.graphics.Color
import java.util.PriorityQueue
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Mesin deteksi warna HSV dengan proyeksi perspektif trapesium & pencari jalur aman (A*).
 * Didesain khusus untuk pola papan catur merah-kuning di game obby:
 * - Kuning = Lantai aman yang boleh diinjak
 * - Merah = Rintangan berbahaya (reset ke base) — tidak pernah dipilih sebagai tujuan pijakan!
 */
class TilePathDetector {

    private val hsvBuffer = FloatArray(3)

    /**
     * Memetakan koordinat grid (u: 0..1 kiri->kanan, v: 0..1 atas/jauh->bawah/dekat)
     * ke koordinat layar ternormalisasi menggunakan interpolasi perspektif trapesium.
     */
    fun projectPoint(u: Float, v: Float, config: DetectionConfig): NormalizedPoint {
        val leftX = lerp(config.topLeftX, config.bottomLeftX, v)
        val rightX = lerp(config.topRightX, config.bottomRightX, v)
        val x = lerp(leftX, rightX, u)
        val y = lerp(config.topY, config.bottomY, v)
        return NormalizedPoint(x.coerceIn(0f, 1f), y.coerceIn(0f, 1f))
    }

    fun analyzeBitmap(bitmap: Bitmap, config: DetectionConfig): DetectionResult {
        val width = bitmap.width
        val height = bitmap.height
        val pixels = IntArray(width * height)
        bitmap.getPixels(pixels, 0, width, 0, 0, width, height)
        return analyzePixels(pixels, width, height, config)
    }

    fun analyzePixels(
        pixels: IntArray,
        width: Int,
        height: Int,
        config: DetectionConfig
    ): DetectionResult {
        val startNs = System.nanoTime()
        val rows = config.gridRows.coerceIn(3, 14)
        val cols = config.gridCols.coerceIn(3, 11)

        var safeCount = 0
        var redCount = 0
        var unknownCount = 0

        val grid = MutableList(rows) { r ->
            val v0 = r.toFloat() / rows
            val v1 = (r + 1).toFloat() / rows
            val vMid = (v0 + v1) * 0.5f

            MutableList(cols) { c ->
                val u0 = c.toFloat() / cols
                val u1 = (c + 1).toFloat() / cols
                val uMid = (u0 + u1) * 0.5f

                val tl = projectPoint(u0, v0, config)
                val tr = projectPoint(u1, v0, config)
                val br = projectPoint(u1, v1, config)
                val bl = projectPoint(u0, v1, config)
                val center = projectPoint(uMid, vMid, config)

                val ratios = sampleCellColorRatios(pixels, width, height, u0, u1, v0, v1, config)
                val yRatio = ratios.first
                val rRatio = ratios.second

                // Safety-first classification: bias against red bloom so borderline red never looks safe
                val type = when {
                    rRatio >= config.redDangerSensitivity && rRatio >= yRatio * 0.48f -> {
                        redCount++
                        TileType.DANGER_RED
                    }
                    yRatio >= 0.34f -> {
                        safeCount++
                        TileType.SAFE_YELLOW
                    }
                    rRatio >= 0.18f -> {
                        redCount++
                        TileType.DANGER_RED
                    }
                    else -> {
                        unknownCount++
                        TileType.UNKNOWN
                    }
                }

                TileCell(
                    row = r,
                    col = c,
                    type = type,
                    yellowRatio = yRatio,
                    redRatio = rRatio,
                    center = center,
                    topLeft = tl,
                    topRight = tr,
                    bottomRight = br,
                    bottomLeft = bl
                )
            }
        }

        val total = max(1, rows * cols).toFloat()
        val safeRatio = safeCount / total
        val redRatio = redCount / total
        val unknownRatio = unknownCount / total

        // Starting anchor sits on the closest row (bottom) aligned to playerAnchorX
        val anchorCol = (config.playerAnchorX * (cols - 1)).roundToInt().coerceIn(0, cols - 1)
        val startRow = rows - 1
        val startCol = resolveSafeStartCol(grid, startRow, anchorCol)

        val safePath = findSafePath(grid, rows, cols, startRow, startCol, config.mode)
        val nextAction = when {
            safeRatio < config.minSafeRatioGuard && config.autoStopOnDanger -> MoveAction.EMERGENCY_STOP
            safePath.size >= 2 -> safePath[1].actionFromPrev
            safeCount == 0 -> MoveAction.EMERGENCY_STOP
            else -> MoveAction.HOLD_SAFE
        }

        val isHazardAlert = nextAction == MoveAction.EMERGENCY_STOP ||
            (grid[startRow][startCol].type == TileType.DANGER_RED)

        val statusMessage = when {
            nextAction == MoveAction.EMERGENCY_STOP -> "Jalur kuning minim — berhenti otomatis!"
            isHazardAlert -> "Peringatan: kotak merah tepat di depan!"
            safePath.size >= 2 -> "${nextAction.shortLabel} (${safePath.size - 1} langkah aman)"
            else -> "Siaga di ubin aman"
        }

        val elapsedMs = ((System.nanoTime() - startNs) / 1_000_000L).coerceAtLeast(1L)

        return DetectionResult(
            grid = grid,
            rows = rows,
            cols = cols,
            safePath = safePath,
            nextAction = nextAction,
            startCell = startRow to startCol,
            safeRatio = safeRatio,
            redRatio = redRatio,
            unknownRatio = unknownRatio,
            processingTimeMs = elapsedMs,
            statusMessage = statusMessage,
            isHazardAlert = isHazardAlert
        )
    }

    /**
     * Sampling area dalam sel (inset 20% dari tepi ubin) menggunakan grid 5x5
     * agar tidak terpengaruh bayangan sambungan / glow tepi merah.
     */
    private fun sampleCellColorRatios(
        pixels: IntArray,
        width: Int,
        height: Int,
        u0: Float,
        u1: Float,
        v0: Float,
        v1: Float,
        config: DetectionConfig
    ): Pair<Float, Float> {
        val sampleSteps = 5
        val marginU = (u1 - u0) * 0.22f
        val marginV = (v1 - v0) * 0.22f
        var yellowHits = 0
        var redHits = 0
        var validSamples = 0

        for (sy in 0 until sampleSteps) {
            val tv = if (sampleSteps == 1) 0.5f else sy.toFloat() / (sampleSteps - 1)
            val v = lerp(v0 + marginV, v1 - marginV, tv)
            for (sx in 0 until sampleSteps) {
                val tu = if (sampleSteps == 1) 0.5f else sx.toFloat() / (sampleSteps - 1)
                val u = lerp(u0 + marginU, u1 - marginU, tu)
                val p = projectPoint(u, v, config)
                val px = (p.x * (width - 1)).roundToInt().coerceIn(0, width - 1)
                val py = (p.y * (height - 1)).roundToInt().coerceIn(0, height - 1)
                val argb = pixels[py * width + px]
                rgbToHsvFast(argb, hsvBuffer)

                val h = hsvBuffer[0]
                val s = hsvBuffer[1]
                val valB = hsvBuffer[2]

                validSamples++
                val isRed = (h <= config.redHueLowMax || h >= config.redHueHighMin) &&
                    s >= config.redSatMin && valB >= config.redValMin
                val isYellow = h in config.yellowHueMin..config.yellowHueMax &&
                    s >= config.yellowSatMin && valB >= config.yellowValMin

                if (isRed) {
                    redHits++
                } else if (isYellow) {
                    yellowHits++
                }
            }
        }

        if (validSamples == 0) return 0f to 0f
        return (yellowHits.toFloat() / validSamples) to (redHits.toFloat() / validSamples)
    }

    private fun resolveSafeStartCol(
        grid: List<List<TileCell>>,
        startRow: Int,
        preferredCol: Int
    ): Int {
        if (grid[startRow][preferredCol].type == TileType.SAFE_YELLOW) return preferredCol
        var bestCol = preferredCol
        var bestDist = Int.MAX_VALUE
        for (c in grid[startRow].indices) {
            if (grid[startRow][c].type == TileType.SAFE_YELLOW) {
                val d = abs(c - preferredCol)
                if (d < bestDist) {
                    bestDist = d
                    bestCol = c
                }
            }
        }
        return bestCol
    }

    private data class CandidateMove(
        val dr: Int,
        val dc: Int,
        val cost: Float,
        val action: MoveAction,
        val mustClearRed: Boolean = false
    )

    private fun allowedMoves(mode: NavigationMode): List<CandidateMove> = when (mode) {
        NavigationMode.HYBRID_A_STAR -> listOf(
            CandidateMove(-1, 0, 1.0f, MoveAction.STEP_FORWARD),
            CandidateMove(-1, -1, 1.32f, MoveAction.STEP_DIAG_LEFT),
            CandidateMove(-1, 1, 1.32f, MoveAction.STEP_DIAG_RIGHT),
            CandidateMove(-2, 0, 1.75f, MoveAction.JUMP_FORWARD, mustClearRed = true),
            CandidateMove(-2, -1, 2.05f, MoveAction.JUMP_DIAG_LEFT, mustClearRed = true),
            CandidateMove(-2, 1, 2.05f, MoveAction.JUMP_DIAG_RIGHT, mustClearRed = true),
            CandidateMove(0, -1, 1.65f, MoveAction.STEP_LEFT),
            CandidateMove(0, 1, 1.65f, MoveAction.STEP_RIGHT)
        )
        NavigationMode.ZIG_ZAG_DIAGONAL -> listOf(
            CandidateMove(-1, -1, 1.05f, MoveAction.STEP_DIAG_LEFT),
            CandidateMove(-1, 1, 1.05f, MoveAction.STEP_DIAG_RIGHT),
            CandidateMove(-1, 0, 1.15f, MoveAction.STEP_FORWARD),
            CandidateMove(0, -1, 1.55f, MoveAction.STEP_LEFT),
            CandidateMove(0, 1, 1.55f, MoveAction.STEP_RIGHT)
        )
        NavigationMode.JUMP_OVER_RED -> listOf(
            CandidateMove(-1, 0, 1.0f, MoveAction.STEP_FORWARD),
            CandidateMove(-2, 0, 1.15f, MoveAction.JUMP_FORWARD, mustClearRed = true),
            CandidateMove(-1, -1, 1.65f, MoveAction.STEP_DIAG_LEFT),
            CandidateMove(-1, 1, 1.65f, MoveAction.STEP_DIAG_RIGHT),
            CandidateMove(-2, -1, 1.95f, MoveAction.JUMP_DIAG_LEFT, mustClearRed = true),
            CandidateMove(-2, 1, 1.95f, MoveAction.JUMP_DIAG_RIGHT, mustClearRed = true)
        )
    }

    private data class Node(
        val r: Int,
        val c: Int,
        val g: Float,
        val f: Float
    ) : Comparable<Node> {
        override fun compareTo(other: Node): Int = this.f.compareTo(other.f)
    }

    /**
     * Weighted A* search from player's bottom row upward toward row 0.
     * Even if row 0 isn't reachable, returns the farthest forward safe path found!
     */
    private fun findSafePath(
        grid: List<List<TileCell>>,
        rows: Int,
        cols: Int,
        startRow: Int,
        startCol: Int,
        mode: NavigationMode
    ): List<PathStep> {
        val moves = allowedMoves(mode)
        val gScore = Array(rows) { FloatArray(cols) { Float.POSITIVE_INFINITY } }
        val parent = Array(rows) { arrayOfNulls<Pair<Int, Int>>(cols) }
        val actionTaken = Array(rows) { arrayOfNulls<MoveAction>(cols) }

        val pq = PriorityQueue<Node>()
        val centerCol = (cols - 1) * 0.5f

        gScore[startRow][startCol] = 0f
        pq.add(Node(startRow, startCol, 0f, startRow.toFloat()))

        var bestNode: Pair<Int, Int> = startRow to startCol
        var bestProgressScore = Float.NEGATIVE_INFINITY

        while (pq.isNotEmpty()) {
            val cur = pq.poll() ?: break
            if (cur.g > gScore[cur.r][cur.c] + 1e-4f) continue

            // Favor reaching furthest row (smallest r), breaking ties toward center
            val centerPenalty = abs(cur.c - centerCol) * 0.15f
            val progressScore = (startRow - cur.r) * 10f - centerPenalty - cur.g * 0.05f
            if (progressScore > bestProgressScore) {
                bestProgressScore = progressScore
                bestNode = cur.r to cur.c
            }

            if (cur.r == 0) break

            for (m in moves) {
                val nr = cur.r + m.dr
                val nc = cur.c + m.dc
                if (nr !in 0 until rows || nc !in 0 until cols) continue

                val dest = grid[nr][nc]
                // Never step onto a red tile!
                if (dest.type != TileType.SAFE_YELLOW) continue

                // Mild safety bias away from cells directly flanked by red
                val edgePenalty = neighborRedCount(grid, rows, cols, nr, nc) * 0.08f
                val jumpBonusCost = if (m.mustClearRed) 0.12f else 0f
                val tentativeG = cur.g + m.cost + edgePenalty + jumpBonusCost

                if (tentativeG < gScore[nr][nc]) {
                    gScore[nr][nc] = tentativeG
                    parent[nr][nc] = cur.r to cur.c
                    actionTaken[nr][nc] = m.action
                    val heuristic = nr.toFloat() * 0.95f + abs(nc - centerCol) * 0.08f
                    pq.add(Node(nr, nc, tentativeG, tentativeG + heuristic))
                }
            }
        }

        // Reconstruct path from bestNode back to start
        val reversed = mutableListOf<PathStep>()
        var trace: Pair<Int, Int>? = bestNode
        while (trace != null) {
            val (r, c) = trace
            val act = actionTaken[r][c] ?: MoveAction.HOLD_SAFE
            reversed.add(PathStep(r, c, grid[r][c].center, act))
            if (r == startRow && c == startCol) break
            trace = parent[r][c]
        }
        reversed.reverse()
        return reversed
    }

    private fun neighborRedCount(
        grid: List<List<TileCell>>,
        rows: Int,
        cols: Int,
        r: Int,
        c: Int
    ): Int {
        var count = 0
        if (c > 0 && grid[r][c - 1].type == TileType.DANGER_RED) count++
        if (c < cols - 1 && grid[r][c + 1].type == TileType.DANGER_RED) count++
        if (r > 0 && grid[r - 1][c].type == TileType.DANGER_RED) count++
        return count
    }

    private fun lerp(a: Float, b: Float, t: Float): Float = a + (b - a) * t

    /**
     * Fast pure-Kotlin RGB -> HSV converter (works identically on Android & JVM unit tests).
     */
    private fun rgbToHsvFast(argb: Int, out: FloatArray) {
        val r = ((argb shr 16) and 0xFF) / 255f
        val g = ((argb shr 8) and 0xFF) / 255f
        val b = (argb and 0xFF) / 255f

        val maxC = max(r, max(g, b))
        val minC = min(r, min(g, b))
        val delta = maxC - minC

        val h = when {
            delta < 1e-5f -> 0f
            maxC == r -> 60f * (((g - b) / delta) % 6f)
            maxC == g -> 60f * (((b - r) / delta) + 2f)
            else -> 60f * (((r - g) / delta) + 4f)
        }
        out[0] = if (h < 0f) h + 360f else h
        out[1] = if (maxC < 1e-5f) 0f else delta / maxC
        out[2] = maxC
    }

    companion object {
        fun sampleDominantHsv(argb: Int): Triple<Float, Float, Float> {
            val out = FloatArray(3)
            Color.colorToHSV(argb, out)
            return Triple(out[0], out[1], out[2])
        }
    }
}
