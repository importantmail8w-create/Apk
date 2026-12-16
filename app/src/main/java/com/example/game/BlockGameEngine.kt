package com.example.game

import androidx.compose.ui.graphics.Color
import com.example.ui.theme.PrismAmber
import com.example.ui.theme.PrismAzure
import com.example.ui.theme.PrismCoral
import com.example.ui.theme.PrismCyan
import com.example.ui.theme.PrismEmerald
import com.example.ui.theme.PrismGold
import com.example.ui.theme.PrismMagenta
import com.example.ui.theme.PrismViolet
import kotlin.random.Random

enum class BlockTone(
    val baseColor: Color,
    val highlightColor: Color,
    val shadowColor: Color,
    val glowColor: Color
) {
    CYAN(
        baseColor = PrismCyan,
        highlightColor = Color(0xFFA6F7FF),
        shadowColor = Color(0xFF007B94),
        glowColor = Color(0x6600E5FF)
    ),
    MAGENTA(
        baseColor = PrismMagenta,
        highlightColor = Color(0xFFFF9BD0),
        shadowColor = Color(0xFF96004D),
        glowColor = Color(0x66FF2E93)
    ),
    GOLD(
        baseColor = PrismGold,
        highlightColor = Color(0xFFFFE58F),
        shadowColor = Color(0xFF996B00),
        glowColor = Color(0x66FFB800)
    ),
    EMERALD(
        baseColor = PrismEmerald,
        highlightColor = Color(0xFF9EFFCC),
        shadowColor = Color(0xFF008040),
        glowColor = Color(0x6600E676)
    ),
    VIOLET(
        baseColor = PrismViolet,
        highlightColor = Color(0xFFD5BEFF),
        shadowColor = Color(0xFF5227A8),
        glowColor = Color(0x669D6BFF)
    ),
    CORAL(
        baseColor = PrismCoral,
        highlightColor = Color(0xFFFFA8A8),
        shadowColor = Color(0xFF991B1B),
        glowColor = Color(0x66FF5252)
    ),
    AMBER(
        baseColor = PrismAmber,
        highlightColor = Color(0xFFFFCC80),
        shadowColor = Color(0xFF9E5300),
        glowColor = Color(0x66FF9100)
    ),
    AZURE(
        baseColor = PrismAzure,
        highlightColor = Color(0xFF9BC2FF),
        shadowColor = Color(0xFF0B3F9E),
        glowColor = Color(0x662979FF)
    )
}

data class BlockShape(
    val id: String,
    val cells: List<Pair<Int, Int>>,
    val tone: BlockTone
) {
    val rows: Int = (cells.maxOfOrNull { it.first } ?: 0) + 1
    val cols: Int = (cells.maxOfOrNull { it.second } ?: 0) + 1
}

data class TrayPiece(
    val instanceId: Long,
    val shape: BlockShape
)

enum class PowerUpMode {
    NONE,
    BOMB,
    LASER
}

data class ClearAnimationEvent(
    val eventId: Long,
    val clearedCells: List<Pair<Int, Int>>,
    val clearedTones: List<BlockTone>,
    val popupLabel: String,
    val popupColor: Color
)

data class BlockGameState(
    val grid: List<List<BlockTone?>> = List(GRID_SIZE) { List(GRID_SIZE) { null } },
    val tray: List<TrayPiece?> = emptyList(),
    val score: Long = 0L,
    val comboCount: Int = 0,
    val maxComboInRun: Int = 0,
    val linesClearedInRun: Int = 0,
    val coinsEarnedInRun: Long = 0L,
    val activePowerUp: PowerUpMode = PowerUpMode.NONE,
    val gameOver: Boolean = false,
    val syncedGameOver: Boolean = false,
    val lastClearEvent: ClearAnimationEvent? = null
) {
    companion object {
        const val GRID_SIZE = 8
    }
}

object BlockGameEngine {
    private var pieceCounter = 1L
    private var eventCounter = 1L

    private val shapeTemplates: List<Pair<String, List<Pair<Int, Int>>>> = listOf(
        "dot" to listOf(0 to 0),
        "line2_h" to listOf(0 to 0, 0 to 1),
        "line2_v" to listOf(0 to 0, 1 to 0),
        "line3_h" to listOf(0 to 0, 0 to 1, 0 to 2),
        "line3_v" to listOf(0 to 0, 1 to 0, 2 to 0),
        "line4_h" to listOf(0 to 0, 0 to 1, 0 to 2, 0 to 3),
        "line4_v" to listOf(0 to 0, 1 to 0, 2 to 0, 3 to 0),
        "line5_h" to listOf(0 to 0, 0 to 1, 0 to 2, 0 to 3, 0 to 4),
        "line5_v" to listOf(0 to 0, 1 to 0, 2 to 0, 3 to 0, 4 to 0),
        "sq2" to listOf(0 to 0, 0 to 1, 1 to 0, 1 to 1),
        "sq3" to listOf(
            0 to 0, 0 to 1, 0 to 2,
            1 to 0, 1 to 1, 1 to 2,
            2 to 0, 2 to 1, 2 to 2
        ),
        "l_small_1" to listOf(0 to 0, 1 to 0, 1 to 1),
        "l_small_2" to listOf(0 to 1, 1 to 0, 1 to 1),
        "l_small_3" to listOf(0 to 0, 0 to 1, 1 to 0),
        "l_small_4" to listOf(0 to 0, 0 to 1, 1 to 1),
        "l_big_1" to listOf(0 to 0, 1 to 0, 2 to 0, 2 to 1),
        "l_big_2" to listOf(0 to 1, 1 to 1, 2 to 0, 2 to 1),
        "l_big_3" to listOf(0 to 0, 0 to 1, 0 to 2, 1 to 0),
        "t_up" to listOf(0 to 1, 1 to 0, 1 to 1, 1 to 2),
        "t_down" to listOf(0 to 0, 0 to 1, 0 to 2, 1 to 1),
        "z_h" to listOf(0 to 0, 0 to 1, 1 to 1, 1 to 2),
        "s_h" to listOf(0 to 1, 0 to 2, 1 to 0, 1 to 1)
    )

    fun createNewGame(): BlockGameState {
        return BlockGameState(
            grid = List(BlockGameState.GRID_SIZE) { List(BlockGameState.GRID_SIZE) { null } },
            tray = generateSmartTray(List(BlockGameState.GRID_SIZE) { List(BlockGameState.GRID_SIZE) { null } })
        )
    }

    fun generateSmartTray(grid: List<List<BlockTone?>>): List<TrayPiece?> {
        val tones = BlockTone.entries
        val generated = List(3) {
            val (id, cells) = shapeTemplates[Random.nextInt(shapeTemplates.size)]
            val tone = tones[Random.nextInt(tones.size)]
            TrayPiece(pieceCounter++, BlockShape(id, cells, tone))
        }
        // Guarantee at least one piece fits if the board has space so games feel fair and strategic
        val anyFits = generated.any { piece -> canPlaceAnywhere(grid, piece.shape) }
        if (anyFits) return generated

        val fittingTemplates = shapeTemplates.filter { (_, cells) ->
            canPlaceAnywhere(grid, BlockShape("tmp", cells, BlockTone.CYAN))
        }
        if (fittingTemplates.isEmpty()) return generated
        val (fitId, fitCells) = fittingTemplates[Random.nextInt(fittingTemplates.size)]
        val replacement = TrayPiece(
            pieceCounter++,
            BlockShape(fitId, fitCells, tones[Random.nextInt(tones.size)])
        )
        return listOf(replacement, generated[1], generated[2])
    }

    fun canPlace(
        grid: List<List<BlockTone?>>,
        shape: BlockShape,
        anchorRow: Int,
        anchorCol: Int
    ): Boolean {
        for ((dr, dc) in shape.cells) {
            val r = anchorRow + dr
            val c = anchorCol + dc
            if (r !in 0 until BlockGameState.GRID_SIZE || c !in 0 until BlockGameState.GRID_SIZE) {
                return false
            }
            if (grid[r][c] != null) return false
        }
        return true
    }

    fun canPlaceAnywhere(grid: List<List<BlockTone?>>, shape: BlockShape): Boolean {
        for (r in 0 until BlockGameState.GRID_SIZE) {
            for (c in 0 until BlockGameState.GRID_SIZE) {
                if (canPlace(grid, shape, r, c)) return true
            }
        }
        return false
    }

    /**
     * Returns rows and cols that would clear if [shape] is placed at ([anchorRow], [anchorCol]).
     */
    fun previewPotentialClears(
        grid: List<List<BlockTone?>>,
        shape: BlockShape,
        anchorRow: Int,
        anchorCol: Int
    ): Pair<Set<Int>, Set<Int>> {
        if (!canPlace(grid, shape, anchorRow, anchorCol)) return emptySet<Int>() to emptySet()
        val temp = grid.map { it.toMutableList() }
        for ((dr, dc) in shape.cells) {
            temp[anchorRow + dr][anchorCol + dc] = shape.tone
        }
        val fullRows = (0 until BlockGameState.GRID_SIZE).filter { r ->
            (0 until BlockGameState.GRID_SIZE).all { c -> temp[r][c] != null }
        }.toSet()
        val fullCols = (0 until BlockGameState.GRID_SIZE).filter { c ->
            (0 until BlockGameState.GRID_SIZE).all { r -> temp[r][c] != null }
        }.toSet()
        return fullRows to fullCols
    }

    fun placePiece(
        state: BlockGameState,
        trayIndex: Int,
        anchorRow: Int,
        anchorCol: Int
    ): BlockGameState {
        val piece = state.tray.getOrNull(trayIndex) ?: return state
        if (!canPlace(state.grid, piece.shape, anchorRow, anchorCol)) return state

        val mutableGrid = state.grid.map { it.toMutableList() }
        for ((dr, dc) in piece.shape.cells) {
            mutableGrid[anchorRow + dr][anchorCol + dc] = piece.shape.tone
        }

        val fullRows = (0 until BlockGameState.GRID_SIZE).filter { r ->
            (0 until BlockGameState.GRID_SIZE).all { c -> mutableGrid[r][c] != null }
        }
        val fullCols = (0 until BlockGameState.GRID_SIZE).filter { c ->
            (0 until BlockGameState.GRID_SIZE).all { r -> mutableGrid[r][c] != null }
        }
        val totalLines = fullRows.size + fullCols.size

        val clearedCoords = mutableListOf<Pair<Int, Int>>()
        val clearedTones = mutableListOf<BlockTone>()
        val clearedSet = mutableSetOf<Pair<Int, Int>>()

        for (r in fullRows) {
            for (c in 0 until BlockGameState.GRID_SIZE) {
                if (clearedSet.add(r to c)) {
                    clearedCoords.add(r to c)
                    clearedTones.add(mutableGrid[r][c] ?: piece.shape.tone)
                }
            }
        }
        for (c in fullCols) {
            for (r in 0 until BlockGameState.GRID_SIZE) {
                if (clearedSet.add(r to c)) {
                    clearedCoords.add(r to c)
                    clearedTones.add(mutableGrid[r][c] ?: piece.shape.tone)
                }
            }
        }
        for ((r, c) in clearedSet) {
            mutableGrid[r][c] = null
        }

        val placementPoints = piece.shape.cells.size * 10L
        val nextCombo = if (totalLines > 0) state.comboCount + 1 else 0
        val lineBonus = if (totalLines > 0) {
            val multiLineMultiplier = totalLines * totalLines
            (totalLines * 100L) + (multiLineMultiplier * 25L) + (nextCombo * 40L)
        } else 0L

        val earnedCoins = if (totalLines > 0) (totalLines * 3L) + (if (nextCombo >= 2) nextCombo * 2L else 0L) else 0L

        val newGrid = mutableGrid.map { it.toList() }
        val updatedTray = state.tray.toMutableList().apply { this[trayIndex] = null }
        val finalTray = if (updatedTray.all { it == null }) generateSmartTray(newGrid) else updatedTray.toList()

        val hasAnyMove = finalTray.filterNotNull().any { canPlaceAnywhere(newGrid, it.shape) }

        val clearEvent = if (totalLines > 0) {
            val label = buildString {
                if (totalLines >= 2) append("PRISM x$totalLines! ")
                if (nextCombo >= 2) append("COMBO x$nextCombo ")
                append("+${placementPoints + lineBonus}")
            }.trim()
            ClearAnimationEvent(
                eventId = eventCounter++,
                clearedCells = clearedCoords,
                clearedTones = clearedTones,
                popupLabel = label,
                popupColor = if (nextCombo >= 2) PrismGold else piece.shape.tone.baseColor
            )
        } else null

        return state.copy(
            grid = newGrid,
            tray = finalTray,
            score = state.score + placementPoints + lineBonus,
            comboCount = nextCombo,
            maxComboInRun = maxOf(state.maxComboInRun, nextCombo),
            linesClearedInRun = state.linesClearedInRun + totalLines,
            coinsEarnedInRun = (state.coinsEarnedInRun + earnedCoins).coerceAtMost(500L),
            activePowerUp = PowerUpMode.NONE,
            gameOver = !hasAnyMove,
            lastClearEvent = clearEvent ?: state.lastClearEvent
        )
    }

    fun applyBombPowerUp(state: BlockGameState, centerRow: Int, centerCol: Int): BlockGameState {
        val mutableGrid = state.grid.map { it.toMutableList() }
        val clearedCoords = mutableListOf<Pair<Int, Int>>()
        val clearedTones = mutableListOf<BlockTone>()

        for (r in (centerRow - 1)..(centerRow + 1)) {
            for (c in (centerCol - 1)..(centerCol + 1)) {
                if (r in 0 until BlockGameState.GRID_SIZE && c in 0 until BlockGameState.GRID_SIZE) {
                    val existing = mutableGrid[r][c]
                    if (existing != null) {
                        clearedCoords.add(r to c)
                        clearedTones.add(existing)
                        mutableGrid[r][c] = null
                    }
                }
            }
        }
        val newGrid = mutableGrid.map { it.toList() }
        val hasAnyMove = state.tray.filterNotNull().any { canPlaceAnywhere(newGrid, it.shape) }
        val bonus = clearedCoords.size * 20L
        return state.copy(
            grid = newGrid,
            score = state.score + bonus,
            activePowerUp = PowerUpMode.NONE,
            gameOver = !hasAnyMove,
            lastClearEvent = ClearAnimationEvent(
                eventId = eventCounter++,
                clearedCells = clearedCoords,
                clearedTones = clearedTones,
                popupLabel = "PRISM BLAST! +$bonus",
                popupColor = PrismCoral
            )
        )
    }

    fun applyLaserPowerUp(state: BlockGameState, targetRow: Int, targetCol: Int): BlockGameState {
        val mutableGrid = state.grid.map { it.toMutableList() }
        val clearedCoords = mutableListOf<Pair<Int, Int>>()
        val clearedTones = mutableListOf<BlockTone>()
        val seen = mutableSetOf<Pair<Int, Int>>()

        for (c in 0 until BlockGameState.GRID_SIZE) {
            val tone = mutableGrid[targetRow][c]
            if (tone != null && seen.add(targetRow to c)) {
                clearedCoords.add(targetRow to c)
                clearedTones.add(tone)
                mutableGrid[targetRow][c] = null
            }
        }
        for (r in 0 until BlockGameState.GRID_SIZE) {
            val tone = mutableGrid[r][targetCol]
            if (tone != null && seen.add(r to targetCol)) {
                clearedCoords.add(r to targetCol)
                clearedTones.add(tone)
                mutableGrid[r][targetCol] = null
            }
        }
        val newGrid = mutableGrid.map { it.toList() }
        val hasAnyMove = state.tray.filterNotNull().any { canPlaceAnywhere(newGrid, it.shape) }
        val bonus = clearedCoords.size * 25L
        return state.copy(
            grid = newGrid,
            score = state.score + bonus,
            linesClearedInRun = state.linesClearedInRun + 2,
            activePowerUp = PowerUpMode.NONE,
            gameOver = !hasAnyMove,
            lastClearEvent = ClearAnimationEvent(
                eventId = eventCounter++,
                clearedCells = clearedCoords,
                clearedTones = clearedTones,
                popupLabel = "LASER CROSS! +$bonus",
                popupColor = PrismCyan
            )
        )
    }

    fun refreshTray(state: BlockGameState): BlockGameState {
        val newTray = generateSmartTray(state.grid)
        val hasAnyMove = newTray.filterNotNull().any { canPlaceAnywhere(state.grid, it.shape) }
        return state.copy(
            tray = newTray,
            activePowerUp = PowerUpMode.NONE,
            gameOver = !hasAnyMove
        )
    }

    fun reviveGame(state: BlockGameState): BlockGameState {
        val mutableGrid = state.grid.map { it.toMutableList() }
        val clearedCoords = mutableListOf<Pair<Int, Int>>()
        val clearedTones = mutableListOf<BlockTone>()
        for (r in 2..5) {
            for (c in 2..5) {
                val tone = mutableGrid[r][c]
                if (tone != null) {
                    clearedCoords.add(r to c)
                    clearedTones.add(tone)
                    mutableGrid[r][c] = null
                }
            }
        }
        val newGrid = mutableGrid.map { it.toList() }
        val newTray = generateSmartTray(newGrid)
        return state.copy(
            grid = newGrid,
            tray = newTray,
            gameOver = false,
            syncedGameOver = false,
            activePowerUp = PowerUpMode.NONE,
            lastClearEvent = ClearAnimationEvent(
                eventId = eventCounter++,
                clearedCells = clearedCoords,
                clearedTones = clearedTones,
                popupLabel = "REVIVED!",
                popupColor = PrismGold
            )
        )
    }
}
