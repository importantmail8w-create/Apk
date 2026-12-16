package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Replay
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.example.R
import com.example.data.model.GameCatalog
import com.example.data.model.PlayerProfile
import com.example.game.BlockGameEngine
import com.example.game.BlockGameState
import com.example.game.BlockShape
import com.example.game.PowerUpMode
import com.example.game.TrayPiece
import com.example.ui.components.CoinPill
import com.example.ui.components.CrystalParticleOverlay
import com.example.ui.components.GlassCard
import com.example.ui.components.drawCrystalCell
import com.example.ui.theme.CosmicCardBorder
import com.example.ui.theme.CosmicSurface
import com.example.ui.theme.CosmicSurfaceElevated
import com.example.ui.theme.CosmicVoid
import com.example.ui.theme.PrismCoral
import com.example.ui.theme.PrismCyan
import com.example.ui.theme.PrismEmerald
import com.example.ui.theme.PrismGold
import com.example.ui.theme.PrismMagenta
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

private data class ActiveDrag(
    val trayIndex: Int,
    val piece: TrayPiece,
    val pointerRootOffset: Offset
)

@Composable
fun GameScreen(
    gameState: BlockGameState,
    profile: PlayerProfile?,
    onPlacePiece: (trayIndex: Int, row: Int, col: Int) -> Boolean,
    onBoardCellTapped: (row: Int, col: Int) -> Unit,
    onTogglePowerUp: (PowerUpMode) -> Unit,
    onRefreshTray: () -> Unit,
    onRevive: () -> Unit,
    onNewGame: () -> Unit,
    onOpenShop: () -> Unit
) {
    val haptic = LocalHapticFeedback.current
    val density = LocalDensity.current

    var boardBoundsInRoot by remember { mutableStateOf<Rect?>(null) }
    var activeDrag by remember { mutableStateOf<ActiveDrag?>(null) }
    var hoverAnchor by remember { mutableStateOf<Pair<Int, Int>?>(null) }
    var hoverValid by remember { mutableStateOf(false) }

    // Screen shake & popup animations
    val shakeOffset = remember { Animatable(0f) }
    var visiblePopup by remember { mutableStateOf<String?>(null) }
    var visiblePopupColor by remember { mutableStateOf(PrismGold) }

    LaunchedEffect(gameState.lastClearEvent?.eventId) {
        val evt = gameState.lastClearEvent ?: return@LaunchedEffect
        visiblePopup = evt.popupLabel
        visiblePopupColor = evt.popupColor
        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
        for (i in 0..4) {
            shakeOffset.animateTo(if (i % 2 == 0) 9f else -9f, tween(35))
        }
        shakeOffset.animateTo(0f, spring(stiffness = Spring.StiffnessHigh))
        delay(1100L)
        visiblePopup = null
    }

    val fingerLiftPx = with(density) { 64.dp.toPx() }

    fun computeAnchorFromRoot(pointerRoot: Offset, shape: BlockShape): Pair<Int, Int>? {
        val rect = boardBoundsInRoot ?: return null
        val cellPx = rect.width / BlockGameState.GRID_SIZE
        val liftedCenter = Offset(pointerRoot.x, pointerRoot.y - fingerLiftPx)
        val shapeHalfW = (shape.cols * cellPx) / 2f
        val shapeHalfH = (shape.rows * cellPx) / 2f
        val topLeftX = liftedCenter.x - shapeHalfW
        val topLeftY = liftedCenter.y - shapeHalfH
        val col = ((topLeftX - rect.left) / cellPx).roundToInt()
        val row = ((topLeftY - rect.top) / cellPx).roundToInt()
        if (row in -1..BlockGameState.GRID_SIZE && col in -1..BlockGameState.GRID_SIZE) {
            return row to col
        }
        return null
    }

    val previewClears = remember(gameState.grid, activeDrag, hoverAnchor, hoverValid) {
        val drag = activeDrag
        val anchor = hoverAnchor
        if (drag != null && anchor != null && hoverValid) {
            BlockGameEngine.previewPotentialClears(gameState.grid, drag.piece.shape, anchor.first, anchor.second)
        } else {
            emptySet<Int>() to emptySet()
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(CosmicVoid)
    ) {
        Image(
            painter = painterResource(id = R.drawable.img_prism_backdrop),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize(),
            alpha = 0.25f
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // Top HUD
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 540.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "SCORE",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextSecondary
                    )
                    Text(
                        text = "%,d".format(gameState.score),
                        style = MaterialTheme.typography.headlineLarge,
                        color = TextPrimary
                    )
                }

                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = "BEST",
                        style = MaterialTheme.typography.labelSmall,
                        color = PrismCyan
                    )
                    Text(
                        text = "%,d".format(maxOf(profile?.highScore ?: 0L, gameState.score)),
                        style = MaterialTheme.typography.titleLarge,
                        color = PrismCyan
                    )
                }

                CoinPill(
                    coins = profile?.coins ?: 0L,
                    onClick = onOpenShop
                )
            }

            // Active Power-Up / Combo Status Strip
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 540.dp)
                    .height(34.dp),
                contentAlignment = Alignment.Center
            ) {
                when {
                    gameState.activePowerUp == PowerUpMode.BOMB -> {
                        StatusChip(
                            text = "BOMB ARMED — Tap any board cell to blast 3x3",
                            color = PrismCoral
                        )
                    }
                    gameState.activePowerUp == PowerUpMode.LASER -> {
                        StatusChip(
                            text = "LASER ARMED — Tap any cell to clear Row + Col",
                            color = PrismCyan
                        )
                    }
                    gameState.comboCount >= 2 -> {
                        StatusChip(
                            text = "COMBO STREAK x${gameState.comboCount}",
                            color = PrismGold
                        )
                    }
                    else -> {
                        Text(
                            text = "Drag crystal pieces onto the 8×8 matrix",
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextSecondary
                        )
                    }
                }
            }

            // 8x8 Crystal Matrix Board
            BoxWithConstraints(
                modifier = Modifier
                    .weight(1f, fill = false)
                    .widthIn(max = 420.dp)
                    .fillMaxWidth()
                    .aspectRatio(1f)
                    .graphicsLayer {
                        translationX = shakeOffset.value
                    }
                    .clip(RoundedCornerShape(22.dp))
                    .background(
                        Brush.verticalGradient(
                            listOf(CosmicSurface, Color(0xFF0A1024))
                        )
                    )
                    .border(
                        width = 1.5.dp,
                        color = when (gameState.activePowerUp) {
                            PowerUpMode.BOMB -> PrismCoral
                            PowerUpMode.LASER -> PrismCyan
                            PowerUpMode.NONE -> CosmicCardBorder
                        },
                        shape = RoundedCornerShape(22.dp)
                    )
                    .padding(10.dp)
            ) {
                val boardPx = with(density) { maxWidth.toPx() }
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .onGloballyPositioned { coords ->
                            boardBoundsInRoot = coords.boundsInRoot()
                        }
                        .pointerInput(gameState.activePowerUp, boardPx) {
                            if (gameState.activePowerUp != PowerUpMode.NONE) {
                                detectTapGestures { tapOffset ->
                                    val cellPx = size.width.toFloat() / BlockGameState.GRID_SIZE
                                    val col = (tapOffset.x / cellPx).toInt().coerceIn(0, 7)
                                    val row = (tapOffset.y / cellPx).toInt().coerceIn(0, 7)
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    onBoardCellTapped(row, col)
                                }
                            }
                        }
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val cellPx = size.width / BlockGameState.GRID_SIZE
                        val previewCells = buildSet {
                            val drag = activeDrag
                            val anchor = hoverAnchor
                            if (drag != null && anchor != null) {
                                drag.piece.shape.cells.forEach { (dr, dc) ->
                                    val r = anchor.first + dr
                                    val c = anchor.second + dc
                                    if (r in 0 until BlockGameState.GRID_SIZE && c in 0 until BlockGameState.GRID_SIZE) {
                                        add(r to c)
                                    }
                                }
                            }
                        }
                        val (previewRows, previewCols) = previewClears

                        for (r in 0 until BlockGameState.GRID_SIZE) {
                            for (c in 0 until BlockGameState.GRID_SIZE) {
                                val topLeft = Offset(c * cellPx, r * cellPx)
                                val inset = cellPx * 0.06f
                                val slotSize = cellPx - inset * 2f

                                // Subtle dark matrix slot
                                drawRoundRect(
                                    color = Color(0xFF151E3D),
                                    topLeft = Offset(topLeft.x + inset, topLeft.y + inset),
                                    size = Size(slotSize, slotSize),
                                    cornerRadius = CornerRadius(slotSize * 0.2f, slotSize * 0.2f)
                                )

                                val existingTone = gameState.grid[r][c]
                                val willClear = r in previewRows || c in previewCols

                                if (existingTone != null) {
                                    drawCrystalCell(
                                        topLeft = topLeft,
                                        cellSize = cellPx,
                                        tone = existingTone,
                                        isLinePreview = willClear
                                    )
                                } else if ((r to c) in previewCells) {
                                    val drag = activeDrag
                                    if (drag != null) {
                                        if (hoverValid) {
                                            drawCrystalCell(
                                                topLeft = topLeft,
                                                cellSize = cellPx,
                                                tone = drag.piece.shape.tone,
                                                alpha = 0.55f,
                                                isLinePreview = willClear
                                            )
                                        } else {
                                            drawRoundRect(
                                                color = PrismCoral.copy(alpha = 0.45f),
                                                topLeft = Offset(topLeft.x + inset, topLeft.y + inset),
                                                size = Size(slotSize, slotSize),
                                                cornerRadius = CornerRadius(slotSize * 0.2f, slotSize * 0.2f)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    CrystalParticleOverlay(
                        clearEvent = gameState.lastClearEvent,
                        boardSizePx = boardPx
                    )

                    androidx.compose.animation.AnimatedVisibility(
                        visible = visiblePopup != null,
                        enter = fadeIn() + scaleIn(initialScale = 0.7f),
                        exit = fadeOut(),
                        modifier = Modifier.align(Alignment.Center)
                    ) {
                        Text(
                            text = visiblePopup.orEmpty(),
                            style = MaterialTheme.typography.headlineMedium,
                            color = visiblePopupColor,
                            fontWeight = FontWeight.ExtraBold,
                            modifier = Modifier
                                .clip(RoundedCornerShape(14.dp))
                                .background(CosmicVoid.copy(alpha = 0.78f))
                                .border(1.dp, visiblePopupColor.copy(alpha = 0.7f), RoundedCornerShape(14.dp))
                                .padding(horizontal = 16.dp, vertical = 8.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Tactical Power-Up Bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 540.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                PowerUpButton(
                    icon = Icons.Rounded.Refresh,
                    label = "Refresh",
                    cost = GameCatalog.COST_REFRESH,
                    active = false,
                    accent = PrismEmerald,
                    onClick = onRefreshTray,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("powerup_refresh_button")
                )
                PowerUpButton(
                    icon = Icons.Rounded.LocalFireDepartment,
                    label = "Bomb 3×3",
                    cost = GameCatalog.COST_BOMB,
                    active = gameState.activePowerUp == PowerUpMode.BOMB,
                    accent = PrismCoral,
                    onClick = { onTogglePowerUp(PowerUpMode.BOMB) },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("powerup_bomb_button")
                )
                PowerUpButton(
                    icon = Icons.Rounded.Bolt,
                    label = "Laser +",
                    cost = GameCatalog.COST_LASER,
                    active = gameState.activePowerUp == PowerUpMode.LASER,
                    accent = PrismCyan,
                    onClick = { onTogglePowerUp(PowerUpMode.LASER) },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("powerup_laser_button")
                )
            }

            Spacer(modifier = Modifier.height(8.dp))

            // 3-Piece Tray
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 540.dp)
                    .height(104.dp)
                    .clip(RoundedCornerShape(20.dp))
                    .background(CosmicSurface.copy(alpha = 0.85f))
                    .border(1.dp, CosmicCardBorder.copy(alpha = 0.6f), RoundedCornerShape(20.dp))
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                for (slotIndex in 0..2) {
                    val piece = gameState.tray.getOrNull(slotIndex)
                    var slotOriginInRoot by remember { mutableStateOf(Offset.Zero) }
                    val isBeingDragged = activeDrag?.trayIndex == slotIndex

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxSize()
                            .onGloballyPositioned { coords ->
                                slotOriginInRoot = coords.boundsInRoot().topLeft
                            }
                            .pointerInput(piece?.instanceId, gameState.gameOver) {
                                if (piece == null || gameState.gameOver) return@pointerInput
                                detectDragGestures(
                                    onDragStart = { localOffset ->
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        val rootPos = slotOriginInRoot + localOffset
                                        activeDrag = ActiveDrag(slotIndex, piece, rootPos)
                                        val anchor = computeAnchorFromRoot(rootPos, piece.shape)
                                        hoverAnchor = anchor
                                        hoverValid = anchor != null && BlockGameEngine.canPlace(
                                            gameState.grid,
                                            piece.shape,
                                            anchor.first,
                                            anchor.second
                                        )
                                    },
                                    onDrag = { change, _ ->
                                        change.consume()
                                        val rootPos = slotOriginInRoot + change.position
                                        activeDrag = ActiveDrag(slotIndex, piece, rootPos)
                                        val anchor = computeAnchorFromRoot(rootPos, piece.shape)
                                        hoverAnchor = anchor
                                        hoverValid = anchor != null && BlockGameEngine.canPlace(
                                            gameState.grid,
                                            piece.shape,
                                            anchor.first,
                                            anchor.second
                                        )
                                    },
                                    onDragEnd = {
                                        val anchor = hoverAnchor
                                        if (anchor != null && hoverValid) {
                                            val placed = onPlacePiece(slotIndex, anchor.first, anchor.second)
                                            if (placed) {
                                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            }
                                        }
                                        activeDrag = null
                                        hoverAnchor = null
                                        hoverValid = false
                                    },
                                    onDragCancel = {
                                        activeDrag = null
                                        hoverAnchor = null
                                        hoverValid = false
                                    }
                                )
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        if (piece != null && !isBeingDragged) {
                            PiecePreviewCanvas(
                                shape = piece.shape,
                                cellSizeDp = 16.dp
                            )
                        }
                    }
                }
            }
        }

        // Floating dragged piece rendered directly above finger
        val currentDrag = activeDrag
        val boardRect = boardBoundsInRoot
        if (currentDrag != null && boardRect != null) {
            val cellPx = boardRect.width / BlockGameState.GRID_SIZE
            val shapeW = currentDrag.piece.shape.cols * cellPx
            val shapeH = currentDrag.piece.shape.rows * cellPx
            val drawX = currentDrag.pointerRootOffset.x - shapeW / 2f
            val drawY = currentDrag.pointerRootOffset.y - fingerLiftPx - shapeH / 2f
            // Convert root coordinates to parent local assuming GameScreen starts near root; use a Box onGloballyPositioned if offset differs
            var containerTopLeft by remember { mutableStateOf(Offset.Zero) }
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .onGloballyPositioned { containerTopLeft = it.boundsInRoot().topLeft }
                    .zIndex(20f)
            ) {
                Canvas(
                    modifier = Modifier
                        .offset {
                            IntOffset(
                                (drawX - containerTopLeft.x).roundToInt(),
                                (drawY - containerTopLeft.y).roundToInt()
                            )
                        }
                        .size(
                            width = with(density) { shapeW.toDp() },
                            height = with(density) { shapeH.toDp() }
                        )
                ) {
                    currentDrag.piece.shape.cells.forEach { (r, c) ->
                        drawCrystalCell(
                            topLeft = Offset(c * cellPx, r * cellPx),
                            cellSize = cellPx,
                            tone = currentDrag.piece.shape.tone,
                            alpha = 0.92f
                        )
                    }
                }
            }
        }

        // Game Over Overlay
        AnimatedVisibility(
            visible = gameState.gameOver,
            enter = fadeIn() + scaleIn(initialScale = 0.92f),
            exit = fadeOut()
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(CosmicVoid.copy(alpha = 0.84f))
                    .padding(24.dp),
                contentAlignment = Alignment.Center
            ) {
                GlassCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 400.dp),
                    borderColor = PrismMagenta
                ) {
                    Column(
                        modifier = Modifier.padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AutoAwesome,
                            contentDescription = null,
                            tint = PrismGold,
                            modifier = Modifier.size(36.dp)
                        )
                        Text(
                            text = "MATRIX FULL",
                            style = MaterialTheme.typography.headlineLarge,
                            color = TextPrimary
                        )
                        Text(
                            text = "Score: %,d  •  Lines: %d".format(gameState.score, gameState.linesClearedInRun),
                            style = MaterialTheme.typography.titleMedium,
                            color = PrismCyan,
                            textAlign = TextAlign.Center
                        )
                        if (gameState.coinsEarnedInRun > 0L) {
                            Text(
                                text = "+${gameState.coinsEarnedInRun} Coins earned this run",
                                style = MaterialTheme.typography.labelLarge,
                                color = PrismGold
                            )
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        Button(
                            onClick = onRevive,
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = PrismGold,
                                contentColor = CosmicVoid
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp)
                                .testTag("revive_game_button")
                        ) {
                            Text(
                                text = "Revive Board (${GameCatalog.COST_REVIVE} Coins)",
                                fontWeight = FontWeight.Bold
                            )
                        }
                        OutlinedButton(
                            onClick = onNewGame,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("new_game_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Replay,
                                contentDescription = null,
                                tint = PrismCyan,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Play Again", color = TextPrimary)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PiecePreviewCanvas(
    shape: BlockShape,
    cellSizeDp: androidx.compose.ui.unit.Dp
) {
    val widthDp = cellSizeDp * shape.cols
    val heightDp = cellSizeDp * shape.rows
    Canvas(modifier = Modifier.size(width = widthDp, height = heightDp)) {
        val cellPx = size.width / shape.cols
        shape.cells.forEach { (r, c) ->
            drawCrystalCell(
                topLeft = Offset(c * cellPx, r * cellPx),
                cellSize = cellPx,
                tone = shape.tone
            )
        }
    }
}

@Composable
private fun PowerUpButton(
    icon: ImageVector,
    label: String,
    cost: Long,
    active: Boolean,
    accent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .height(50.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(
                if (active) accent.copy(alpha = 0.24f) else CosmicSurfaceElevated
            )
            .border(
                width = if (active) 1.5.dp else 1.dp,
                color = if (active) accent else CosmicCardBorder,
                shape = RoundedCornerShape(14.dp)
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = accent,
            modifier = Modifier.size(18.dp)
        )
        Spacer(modifier = Modifier.width(5.dp))
        Column {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = TextPrimary,
                maxLines = 1
            )
            Text(
                text = "$cost c",
                style = MaterialTheme.typography.labelMedium,
                color = PrismGold,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun StatusChip(text: String, color: Color) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(color.copy(alpha = 0.16f))
            .border(1.dp, color.copy(alpha = 0.6f), RoundedCornerShape(50))
            .padding(horizontal = 14.dp, vertical = 5.dp)
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = color,
            fontWeight = FontWeight.Bold
        )
    }
}
