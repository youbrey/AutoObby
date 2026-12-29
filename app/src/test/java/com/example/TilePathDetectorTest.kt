package com.example

import com.example.engine.DetectionConfig
import com.example.engine.NavigationMode
import com.example.engine.TilePathDetector
import com.example.engine.TileType
import org.junit.Assert.assertTrue
import org.junit.Test

class TilePathDetectorTest {

    private fun buildCheckerboardPixels(width: Int, height: Int, rows: Int, cols: Int): IntArray {
        val pixels = IntArray(width * height)
        val yellow = 0xFFFFD600.toInt()
        val red = 0xFFFF1824.toInt()
        for (y in 0 until height) {
            val r = ((y.toFloat() / height) * rows).toInt().coerceIn(0, rows - 1)
            for (x in 0 until width) {
                val c = ((x.toFloat() / width) * cols).toInt().coerceIn(0, cols - 1)
                pixels[y * width + x] = if ((r + c) % 2 == 0) yellow else red
            }
        }
        return pixels
    }

    @Test
    fun pathfinderNeverStepsOnDangerRedTiles() {
        val detector = TilePathDetector()
        val width = 280
        val height = 240
        val pixels = buildCheckerboardPixels(width, height, rows = 6, cols = 7)

        val config = DetectionConfig(
            gridRows = 6,
            gridCols = 7,
            topY = 0f,
            bottomY = 1f,
            topLeftX = 0f,
            topRightX = 1f,
            bottomLeftX = 0f,
            bottomRightX = 1f,
            playerAnchorX = 0.5f,
            mode = NavigationMode.HYBRID_A_STAR
        )

        val result = detector.analyzePixels(pixels, width, height, config)
        assertTrue("Safe path should contain at least 2 steps", result.safePath.size >= 2)
        for (step in result.safePath) {
            val cell = result.grid[step.row][step.col]
            assertTrue(
                "Step (${step.row},${step.col}) must be SAFE_YELLOW, was ${cell.type}",
                cell.type == TileType.SAFE_YELLOW
            )
        }
    }

    @Test
    fun zigZagModeProducesDiagonalProgressAcrossCheckerboard() {
        val detector = TilePathDetector()
        val width = 280
        val height = 240
        val pixels = buildCheckerboardPixels(width, height, rows = 6, cols = 7)

        val config = DetectionConfig(
            gridRows = 6,
            gridCols = 7,
            topY = 0f,
            bottomY = 1f,
            topLeftX = 0f,
            topRightX = 1f,
            bottomLeftX = 0f,
            bottomRightX = 1f,
            playerAnchorX = 0.5f,
            mode = NavigationMode.ZIG_ZAG_DIAGONAL
        )

        val result = detector.analyzePixels(pixels, width, height, config)
        assertTrue("Zig-zag must reach top row safely", result.safePath.first().row == 5 && result.safePath.last().row == 0)
    }
}
