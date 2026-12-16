package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.MonetizationOn
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.game.BlockGameState
import com.example.game.BlockTone
import com.example.game.ClearAnimationEvent
import com.example.ui.theme.CosmicCardBorder
import com.example.ui.theme.CosmicSurfaceElevated
import com.example.ui.theme.PrismGold
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

fun DrawScope.drawCrystalCell(
    topLeft: Offset,
    cellSize: Float,
    tone: BlockTone,
    alpha: Float = 1f,
    isLinePreview: Boolean = false
) {
    val inset = cellSize * 0.06f
    val innerSize = cellSize - inset * 2f
    val x = topLeft.x + inset
    val y = topLeft.y + inset
    val corner = CornerRadius(innerSize * 0.22f, innerSize * 0.22f)

    // Outer neon bloom
    drawRoundRect(
        color = tone.glowColor.copy(alpha = (if (isLinePreview) 0.65f else 0.35f) * alpha),
        topLeft = Offset(x - inset * 0.8f, y - inset * 0.8f),
        size = Size(innerSize + inset * 1.6f, innerSize + inset * 1.6f),
        cornerRadius = CornerRadius(innerSize * 0.28f, innerSize * 0.28f)
    )

    // Main jewel gradient body
    drawRoundRect(
        brush = Brush.linearGradient(
            colors = listOf(
                tone.highlightColor.copy(alpha = alpha),
                tone.baseColor.copy(alpha = alpha),
                tone.shadowColor.copy(alpha = alpha)
            ),
            start = Offset(x, y),
            end = Offset(x + innerSize, y + innerSize)
        ),
        topLeft = Offset(x, y),
        size = Size(innerSize, innerSize),
        cornerRadius = corner
    )

    // Inner beveled crystal facet
    val pad = innerSize * 0.17f
    val facetSize = innerSize - pad * 2f
    drawRoundRect(
        brush = Brush.verticalGradient(
            colors = listOf(
                Color.White.copy(alpha = 0.38f * alpha),
                tone.baseColor.copy(alpha = 0.15f * alpha),
                tone.shadowColor.copy(alpha = 0.45f * alpha)
            ),
            startY = y + pad,
            endY = y + pad + facetSize
        ),
        topLeft = Offset(x + pad, y + pad),
        size = Size(facetSize, facetSize),
        cornerRadius = CornerRadius(facetSize * 0.2f, facetSize * 0.2f)
    )

    // Specular diagonal glass glint
    val glintPath = Path().apply {
        moveTo(x + innerSize * 0.15f, y + innerSize * 0.12f)
        lineTo(x + innerSize * 0.72f, y + innerSize * 0.12f)
        lineTo(x + innerSize * 0.22f, y + innerSize * 0.58f)
        close()
    }
    drawPath(
        path = glintPath,
        color = Color.White.copy(alpha = 0.28f * alpha)
    )

    // Crisp rim stroke
    drawRoundRect(
        color = if (isLinePreview) Color.White.copy(alpha = 0.9f) else tone.highlightColor.copy(alpha = 0.7f * alpha),
        topLeft = Offset(x, y),
        size = Size(innerSize, innerSize),
        cornerRadius = corner,
        style = Stroke(width = (cellSize * 0.045f).coerceAtLeast(1.2f))
    )
}

private data class CrystalParticle(
    var x: Float,
    var y: Float,
    var vx: Float,
    var vy: Float,
    var size: Float,
    var rotation: Float,
    var vRot: Float,
    var life: Float,
    val color: Color
)

@Composable
fun CrystalParticleOverlay(
    clearEvent: ClearAnimationEvent?,
    boardSizePx: Float,
    modifier: Modifier = Modifier
) {
    val particles = remember { mutableStateListOf<CrystalParticle>() }
    var lastEventId by remember { mutableStateOf(0L) }

    LaunchedEffect(clearEvent?.eventId, boardSizePx) {
        if (clearEvent == null || clearEvent.eventId == lastEventId || boardSizePx <= 0f) return@LaunchedEffect
        lastEventId = clearEvent.eventId
        val cellPx = boardSizePx / BlockGameState.GRID_SIZE
        clearEvent.clearedCells.forEachIndexed { idx, (r, c) ->
            val tone = clearEvent.clearedTones.getOrNull(idx) ?: BlockTone.CYAN
            val cx = (c + 0.5f) * cellPx
            val cy = (r + 0.5f) * cellPx
            repeat(5) {
                val angle = Random.nextFloat() * 6.283f
                val speed = cellPx * (2.2f + Random.nextFloat() * 4.0f)
                particles.add(
                    CrystalParticle(
                        x = cx,
                        y = cy,
                        vx = cos(angle) * speed,
                        vy = sin(angle) * speed - cellPx * 0.8f,
                        size = cellPx * (0.14f + Random.nextFloat() * 0.16f),
                        rotation = Random.nextFloat() * 360f,
                        vRot = (Random.nextFloat() - 0.5f) * 360f,
                        life = 1f,
                        color = if (Random.nextFloat() > 0.35f) tone.baseColor else tone.highlightColor
                    )
                )
            }
        }
    }

    LaunchedEffect(particles.isNotEmpty()) {
        if (particles.isEmpty()) return@LaunchedEffect
        var prevNanos = 0L
        while (particles.isNotEmpty()) {
            withFrameNanos { frameNanos ->
                if (prevNanos == 0L) prevNanos = frameNanos
                val dt = ((frameNanos - prevNanos) / 1_000_000_000f).coerceIn(0f, 0.05f)
                prevNanos = frameNanos
                val iter = particles.listIterator()
                while (iter.hasNext()) {
                    val p = iter.next()
                    p.x += p.vx * dt
                    p.y += p.vy * dt
                    p.vy += 420f * dt
                    p.rotation += p.vRot * dt
                    p.life -= dt * 1.85f
                    if (p.life <= 0f) {
                        iter.remove()
                    }
                }
            }
        }
    }

    Canvas(modifier = modifier.fillMaxSize()) {
        particles.forEach { p ->
            val a = p.life.coerceIn(0f, 1f)
            rotate(degrees = p.rotation, pivot = Offset(p.x, p.y)) {
                drawRoundRect(
                    color = p.color.copy(alpha = a),
                    topLeft = Offset(p.x - p.size / 2f, p.y - p.size / 2f),
                    size = Size(p.size, p.size),
                    cornerRadius = CornerRadius(p.size * 0.25f, p.size * 0.25f)
                )
            }
        }
    }
}

@Composable
fun CoinPill(
    coins: Long,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .heightIn(min = 48.dp)
            .clip(CircleShape)
            .background(
                Brush.horizontalGradient(
                    listOf(CosmicSurfaceElevated, Color(0xFF282040))
                )
            )
            .border(1.dp, PrismGold.copy(alpha = 0.55f), CircleShape)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 10.dp)
            .testTag("coin_pill_button"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Box(
            modifier = Modifier
                .size(22.dp)
                .clip(CircleShape)
                .background(PrismGold.copy(alpha = 0.2f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Rounded.MonetizationOn,
                contentDescription = "Coins",
                tint = PrismGold,
                modifier = Modifier.size(16.dp)
            )
        }
        Text(
            text = "%,d".format(coins),
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Bold,
            color = PrismGold
        )
    }
}

@Composable
fun GlassCard(
    modifier: Modifier = Modifier,
    borderColor: Color = CosmicCardBorder,
    content: @Composable () -> Unit
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(20.dp))
            .background(
                Brush.verticalGradient(
                    listOf(
                        CosmicSurfaceElevated.copy(alpha = 0.92f),
                        Color(0xFF0C1226).copy(alpha = 0.95f)
                    )
                )
            )
            .border(1.dp, borderColor.copy(alpha = 0.7f), RoundedCornerShape(20.dp))
    ) {
        content()
    }
}
