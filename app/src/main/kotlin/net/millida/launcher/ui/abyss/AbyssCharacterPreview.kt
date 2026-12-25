package net.millida.launcher.ui.abyss

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import net.millida.launcher.core.abyss.AbyssCosmeticItem
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

/**
 * Touch-friendly, memory-safe Jetpack Compose Minecraft character preview.
 * Supports drag-to-rotate + pinch-to-zoom without heavy OpenGL ES context overhead,
 * making it reliable on Android 8+ ARM64 devices with any GPU.
 */
@Composable
fun AbyssCharacterPreview(
    username: String,
    equipped: Map<String, String>,
    catalog: List<AbyssCosmeticItem>,
    lowMemoryMode: Boolean = false,
    modifier: Modifier = Modifier,
) {
    var yaw by remember { mutableFloatStateOf(0.35f) }
    var zoom by remember { mutableFloatStateOf(1f) }

    val animT by if (!lowMemoryMode) {
        val inf = rememberInfiniteTransition(label = "abyssChar")
        inf.animateFloat(
            initialValue = 0f,
            targetValue = (2f * PI.toFloat()),
            animationSpec = infiniteRepeatable(tween(4200, easing = LinearEasing), RepeatMode.Restart),
            label = "phase",
        )
    } else {
        remember { mutableFloatStateOf(0f) }
    }

    val bySlot = remember(equipped, catalog) {
        equipped.mapValues { (_, id) -> catalog.firstOrNull { it.id == id } }
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(230.dp)
            .clip(RoundedCornerShape(18.dp))
            .background(
                Brush.radialGradient(
                    listOf(Color(0x44A855F7), Color(0x1800E5FF), AbyssPalette.Bg)
                )
            )
            .border(1.dp, AbyssPalette.Border, RoundedCornerShape(18.dp))
            .pointerInput(Unit) {
                detectTransformGestures { _, pan, gestureZoom, _ ->
                    yaw += pan.x * 0.015f
                    zoom = (zoom * gestureZoom).coerceIn(0.75f, 1.4f)
                }
            },
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val cx = size.width / 2f
            val cy = size.height * 0.56f
            val s = zoom * (size.height / 240f) * 0.92f
            val cosY = cos(yaw)
            val bob = sin(animT) * 3.5f * s

            val cape = bySlot["cape"]
            val wings = bySlot["wings"]
            val aura = bySlot["aura"]
            val particles = bySlot["particles"]
            val trail = bySlot["trail"]
            val hat = bySlot["head"]
            val mask = bySlot["face"]
            val shoulderPet = bySlot["shoulder_pet"]
            val floatingPet = bySlot["floating_pet"]

            // Pedestal / Footstep trail ring
            val ringColor = trail?.colors?.firstOrNull()?.let { AbyssPalette.parseHex(it) } ?: AbyssPalette.ElectricBlue
            drawOval(
                color = ringColor.copy(alpha = 0.72f),
                topLeft = Offset(cx - 56f * s, cy + 72f * s),
                size = Size(112f * s, 26f * s),
                style = Stroke(width = 3.5f * s),
            )

            // Aura rings
            if (aura != null) {
                val ac = AbyssPalette.parseHex(aura.colors.firstOrNull() ?: "#00E5FF")
                drawOval(
                    color = ac.copy(alpha = 0.55f),
                    topLeft = Offset(cx - 64f * s, cy - 12f * s + bob),
                    size = Size(128f * s, 28f * s),
                    style = Stroke(width = 2.5f * s),
                )
            }

            // Particles (skipped in low-memory mode)
            if (particles != null && !lowMemoryMode) {
                for (i in 0 until 10) {
                    val ang = (i / 10f) * (2f * PI.toFloat()) + animT
                    val px = cx + cos(ang) * 58f * s
                    val py = cy + sin(ang * 2f) * 44f * s
                    val c = AbyssPalette.parseHex(particles.colors[i % particles.colors.size])
                    drawRect(c.copy(alpha = 0.8f), Offset(px, py), Size(4.5f * s, 4.5f * s))
                }
            }

            // Wings
            if (wings != null) {
                val wc1 = AbyssPalette.parseHex(wings.colors.getOrElse(1) { "#A855F7" })
                val wc2 = AbyssPalette.parseHex(wings.colors.getOrElse(2) { "#00E5FF" })
                val flap = sin(animT * 2f) * 10f
                for (side in listOf(-1f, 1f)) {
                    rotate(degrees = side * (16f + flap), pivot = Offset(cx + side * 14f * s, cy - 20f * s + bob)) {
                        val path = Path().apply {
                            moveTo(cx + side * 14f * s, cy - 22f * s + bob)
                            lineTo(cx + side * 72f * s, cy - 58f * s + bob)
                            lineTo(cx + side * 80f * s, cy - 16f * s + bob)
                            lineTo(cx + side * 52f * s, cy + 12f * s + bob)
                            lineTo(cx + side * 14f * s, cy + 6f * s + bob)
                            close()
                        }
                        drawPath(path, Brush.linearGradient(listOf(wc1, wc2)))
                        drawPath(path, wc2, style = Stroke(width = 1.6f * s))
                    }
                }
            }

            // Animated Cape
            if (cape != null) {
                val c0 = AbyssPalette.parseHex(cape.colors.getOrElse(0) { "#05050A" })
                val c1 = AbyssPalette.parseHex(cape.colors.getOrElse(1) { "#7E22CE" })
                val c2 = AbyssPalette.parseHex(cape.colors.getOrElse(2) { "#00E5FF" })
                val sway = sin(animT) * 6f * s
                val capePath = Path().apply {
                    moveTo(cx - 20f * s, cy - 26f * s + bob)
                    lineTo(cx + 20f * s, cy - 26f * s + bob)
                    lineTo(cx + 26f * s + sway, cy + 52f * s + bob)
                    lineTo(cx - 26f * s + sway, cy + 52f * s + bob)
                    close()
                }
                drawPath(capePath, Brush.verticalGradient(listOf(c0, c1, c2)))
                drawPath(capePath, c2, style = Stroke(width = 1.5f * s))
            }

            val bodyW = (abs(cosY) * 38f).coerceAtLeast(22f) * s
            // Legs
            drawRect(Color(0xFF1F2937), Offset(cx - bodyW / 2f, cy + 24f * s + bob), Size(bodyW / 2f - 1f, 48f * s))
            drawRect(Color(0xFF1F2937), Offset(cx + 1f, cy + 24f * s + bob), Size(bodyW / 2f - 1f, 48f * s))
            // Torso
            drawRect(
                Brush.verticalGradient(listOf(Color(0xFF312E81), Color(0xFF0F172A))),
                Offset(cx - bodyW / 2f, cy - 24f * s + bob),
                Size(bodyW, 48f * s),
            )
            drawRect(AbyssPalette.ElectricBlue, Offset(cx - bodyW / 2f, cy - 24f * s + bob), Size(bodyW, 48f * s), style = Stroke(1.4f * s))
            // Arms
            drawRect(Color(0xFFD6A485), Offset(cx - bodyW / 2f - 12f * s, cy - 22f * s + bob), Size(11f * s, 44f * s))
            drawRect(Color(0xFFD6A485), Offset(cx + bodyW / 2f + 1f, cy - 22f * s + bob), Size(11f * s, 44f * s))
            // Head
            val hs = 38f * s
            drawRect(Color(0xFFE0B090), Offset(cx - hs / 2f, cy - 64f * s + bob), Size(hs, hs))
            drawRect(Color(0xFF1E1B4B), Offset(cx - hs / 2f, cy - 64f * s + bob), Size(hs, 12f * s))
            // Eyes
            drawRect(AbyssPalette.ElectricBlue, Offset(cx - 10f * s, cy - 46f * s + bob), Size(6f * s, 5f * s))
            drawRect(AbyssPalette.ElectricBlue, Offset(cx + 4f * s, cy - 46f * s + bob), Size(6f * s, 5f * s))

            if (mask != null) {
                drawRect(AbyssPalette.parseHex(mask.colors.firstOrNull() ?: "#FFFFFF").copy(alpha = 0.88f), Offset(cx - hs / 2f - 2f, cy - 52f * s + bob), Size(hs + 4f, 18f * s))
            }
            if (hat != null) {
                val hc = AbyssPalette.parseHex(hat.colors.getOrElse(2) { "#FACC15" })
                val crown = Path().apply {
                    moveTo(cx - 18f * s, cy - 66f * s + bob)
                    lineTo(cx - 12f * s, cy - 82f * s + bob)
                    lineTo(cx, cy - 72f * s + bob)
                    lineTo(cx + 12f * s, cy - 82f * s + bob)
                    lineTo(cx + 18f * s, cy - 66f * s + bob)
                    close()
                }
                drawPath(crown, hc)
            }
            if (shoulderPet != null) {
                drawRect(AbyssPalette.parseHex(shoulderPet.colors.getOrElse(1) { "#A855F7" }), Offset(cx - bodyW / 2f - 16f * s, cy - 40f * s + bob), Size(15f * s, 14f * s))
            }
            if (floatingPet != null) {
                val fx = cx + 62f * s + cos(animT) * 6f * s
                val fy = cy - 48f * s + sin(animT) * 8f * s
                drawCircle(AbyssPalette.parseHex(floatingPet.colors.firstOrNull() ?: "#00E5FF"), 9f * s, Offset(fx, fy))
            }
        }

        Text(
            text = username.ifBlank { "AbyssPlayer" },
            color = AbyssPalette.ElectricBlue,
            fontSize = 12.sp,
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 8.dp),
        )
        Text(
            text = if (lowMemoryMode) "Low-Mem Safe Preview • Drag / Pinch" else "Touch Drag Rotate • Pinch Zoom",
            color = AbyssPalette.Muted,
            fontSize = 10.sp,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 6.dp),
        )
    }
}
