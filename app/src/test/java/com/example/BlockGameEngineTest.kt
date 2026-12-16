package com.example

import com.example.data.model.GameCatalog
import com.example.game.BlockGameEngine
import com.example.game.BlockGameState
import com.example.game.BlockShape
import com.example.game.BlockTone
import com.example.game.TrayPiece
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BlockGameEngineTest {

    @Test
    fun placingCompletingPieceClearsRowAndAwardsComboCoins() {
        val mutableGrid = MutableList(BlockGameState.GRID_SIZE) {
            MutableList<BlockTone?>(BlockGameState.GRID_SIZE) { null }
        }
        // Fill row 0 columns 0..6, leaving (0,7) empty
        for (c in 0..6) {
            mutableGrid[0][c] = BlockTone.CYAN
        }
        val dotPiece = TrayPiece(
            instanceId = 99L,
            shape = BlockShape("dot", listOf(0 to 0), BlockTone.MAGENTA)
        )
        val initial = BlockGameState(
            grid = mutableGrid.map { it.toList() },
            tray = listOf(dotPiece, null, null)
        )

        val after = BlockGameEngine.placePiece(initial, trayIndex = 0, anchorRow = 0, anchorCol = 7)

        for (c in 0 until BlockGameState.GRID_SIZE) {
            assertNull("Row 0 col $c should be cleared", after.grid[0][c])
        }
        assertEquals(1, after.linesClearedInRun)
        assertEquals(1, after.comboCount)
        assertTrue(after.score > 100L)
        assertTrue(after.coinsEarnedInRun >= 3L)
        assertNotNull(after.lastClearEvent)
    }

    @Test
    fun bombPowerUpClearsThreeByThreeRegion() {
        val fullGrid = List(BlockGameState.GRID_SIZE) { List(BlockGameState.GRID_SIZE) { BlockTone.GOLD } }
        val state = BlockGameState(
            grid = fullGrid,
            tray = listOf(TrayPiece(1L, BlockShape("dot", listOf(0 to 0), BlockTone.CYAN)))
        )

        val after = BlockGameEngine.applyBombPowerUp(state, centerRow = 3, centerCol = 3)
        for (r in 2..4) {
            for (c in 2..4) {
                assertNull("Cell ($r,$c) should be blasted", after.grid[r][c])
            }
        }
        assertFalse(after.gameOver)
    }

    @Test
    fun catalogHasAllTenRequestedUsdTiers() {
        val expectedTiers = listOf(
            "$1.00", "$1.01", "$2.00", "$2.01", "$3.00",
            "$3.01", "$4.00", "$4.01", "$4.21", "$10.00"
        )
        assertEquals(expectedTiers, GameCatalog.coinPacks.map { it.priceTierUsd })
    }
}
