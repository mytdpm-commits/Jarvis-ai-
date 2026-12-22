package com.example.ui.orb

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import com.example.ui.theme.IceBlue
import com.example.ui.theme.PureWhite
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

private data class SpherePoint(
    val x: Float,
    val y: Float,
    val z: Float,
    val seed: Float
)

private data class AmbientParticle(
    val angle: Float,
    val radiusFactor: Float,
    val speed: Float,
    val size: Float,
    val phase: Float
)

/**
 * High-performance animated 3D Fibonacci particle sphere orb with concentric holographic rings,
 * energy pulses, circular audio frequency visualizer, and adaptive battery-saver mode.
 */
@Composable
fun FibonacciOrb(
    state: OrbState,
    amplitude: Float,
    frequencyBands: List<Float>,
    particleCount: Int = 950,
    reducedAnimation: Boolean = false,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null
) {
    val safeCount = if (reducedAnimation) particleCount.coerceAtMost(380) else particleCount.coerceIn(300, 1800)

    val spherePoints = remember(safeCount) {
        val goldenAngle = PI * (3.0 - sqrt(5.0))
        Array(safeCount) { i ->
            val y = 1.0 - (i.toDouble() / (safeCount - 1).coerceAtLeast(1)) * 2.0
            val r = sqrt((1.0 - y * y).coerceAtLeast(0.0))
            val theta = goldenAngle * i
            val x = cos(theta) * r
            val z = sin(theta) * r
            val seed = ((i * 73) % 97) / 97f
            SpherePoint(x.toFloat(), y.toFloat(), z.toFloat(), seed)
        }
    }

    val dustParticles = remember(reducedAnimation) {
        val n = if (reducedAnimation) 18 else 42
        Array(n) { i ->
            AmbientParticle(
                angle = (i.toFloat() / n) * (2f * PI.toFloat()),
                radiusFactor = 0.72f + ((i * 19) % 29) / 100f,
                speed = 0.12f + ((i * 13) % 17) / 100f,
                size = 1.4f + ((i * 7) % 10) / 5f,
                phase = i * 0.71f
            )
        }
    }

    var time by remember { mutableFloatStateOf(0f) }
    var smoothedAmp by remember { mutableFloatStateOf(0f) }

    LaunchedEffect(reducedAnimation, state) {
        var lastNanos = 0L
        while (true) {
            withFrameNanos { nanos ->
                if (lastNanos == 0L) {
                    lastNanos = nanos
                    return@withFrameNanos
                }
                val dt = ((nanos - lastNanos) / 1_000_000_000f).coerceIn(0f, 0.05f)
                lastNanos = nanos
                val speedMult = when (state) {
                    OrbState.THINKING -> 2.35f
                    OrbState.EXECUTING -> 1.85f
                    OrbState.SPEAKING -> 1.45f
                    OrbState.LISTENING -> 1.25f
                    OrbState.ERROR -> 1.6f
                    OrbState.OFFLINE -> 0.25f
                    OrbState.IDLE -> 0.55f
                }
                time += dt * speedMult * (if (reducedAnimation) 0.55f else 1f)
                val targetAmp = amplitude.coerceIn(0f, 1f)
                smoothedAmp += (targetAmp - smoothedAmp) * 0.22f
            }
        }
    }

    val interactionSource = remember { MutableInteractionSource() }
    Box(
        modifier = modifier
            .semantics { contentDescription = "JARVIS AI Orb, status ${state.label}" }
            .then(
                if (onClick != null) {
                    Modifier.clickable(
                        interactionSource = interactionSource,
                        indication = null,
                        onClick = onClick
                    )
                } else Modifier
            ),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val minDim = size.minDimension
            val center = Offset(size.width / 2f, size.height / 2f)
            val baseRadius = minDim * 0.285f

            val breath = sin(time * 2.1f) * 0.028f
            val ampExpand = when (state) {
                OrbState.SPEAKING -> smoothedAmp * 0.14f
                OrbState.LISTENING -> smoothedAmp * 0.10f
                OrbState.THINKING -> 0.03f * sin(time * 4.5f)
                OrbState.ERROR -> 0.06f * sin(time * 10f)
                else -> 0f
            }
            val sphereRadius = baseRadius * (1f + breath + ampExpand)

            val primary = state.primaryColor
            val secondary = state.secondaryColor
            val alphaScale = if (state == OrbState.OFFLINE) 0.48f else 1f

            // 1. Soft neon bloom aura behind orb
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        secondary.copy(alpha = (0.30f + smoothedAmp * 0.22f) * alphaScale),
                        primary.copy(alpha = (0.14f + smoothedAmp * 0.10f) * alphaScale),
                        Color.Transparent
                    ),
                    center = center,
                    radius = minDim * (0.48f + smoothedAmp * 0.06f)
                ),
                center = center,
                radius = minDim * 0.50f
            )

            // 2. Energy pulse wave (Listening / Speaking / Error)
            if (!reducedAnimation && (state == OrbState.LISTENING || state == OrbState.SPEAKING || state == OrbState.ERROR)) {
                val pulseProgress = (time * 0.9f) % 1f
                val pulseRadius = sphereRadius + pulseProgress * (minDim * 0.19f)
                val pulseAlpha = (1f - pulseProgress) * (0.45f + smoothedAmp * 0.35f)
                drawCircle(
                    color = (if (state == OrbState.ERROR) state.primaryColor else secondary).copy(alpha = pulseAlpha),
                    radius = pulseRadius,
                    center = center,
                    style = Stroke(width = (1.5f + smoothedAmp * 2f) * density)
                )
            }

            // 3. Concentric counter-rotating holographic rings
            val ringRadii = listOf(minDim * 0.36f, minDim * 0.41f, minDim * 0.455f)
            ringRadii.forEachIndexed { idx, r ->
                val rotDeg = when (idx) {
                    0 -> time * 24f
                    1 -> -time * 18f
                    else -> time * 11f
                }
                val ringColor = if (idx == 1) secondary else primary
                val ringAlpha = (if (idx == 0) 0.45f else if (idx == 1) 0.30f else 0.18f) * alphaScale
                rotate(degrees = rotDeg, pivot = center) {
                    val topLeft = Offset(center.x - r, center.y - r)
                    val arcSize = Size(r * 2f, r * 2f)
                    val strokeW = (if (idx == 0) 2.2f else 1.4f) * density
                    val segments = if (idx == 2) 6 else 3
                    val sweep = if (idx == 2) 32f else 72f
                    val gap = 360f / segments
                    for (s in 0 until segments) {
                        drawArc(
                            color = ringColor.copy(alpha = ringAlpha),
                            startAngle = s * gap,
                            sweepAngle = sweep,
                            useCenter = false,
                            topLeft = topLeft,
                            size = arcSize,
                            style = Stroke(width = strokeW, cap = StrokeCap.Round)
                        )
                    }
                }
            }

            // 4. Executing progress indicator ring
            if (state == OrbState.EXECUTING) {
                val execR = minDim * 0.385f
                rotate(degrees = time * 160f, pivot = center) {
                    drawArc(
                        color = IceBlue.copy(alpha = 0.92f),
                        startAngle = 0f,
                        sweepAngle = 110f,
                        useCenter = false,
                        topLeft = Offset(center.x - execR, center.y - execR),
                        size = Size(execR * 2f, execR * 2f),
                        style = Stroke(width = 3.2f * density, cap = StrokeCap.Round)
                    )
                }
            }

            // 5. Circular audio frequency equalizer bars
            val barCount = if (reducedAnimation) 24 else 48
            val eqInnerR = minDim * 0.34f
            for (i in 0 until barCount) {
                val angle = (i.toFloat() / barCount) * (2f * PI.toFloat()) - (PI.toFloat() / 2f)
                val bandIdx = (i * frequencyBands.size / barCount).coerceIn(0, (frequencyBands.size - 1).coerceAtLeast(0))
                val realBand = frequencyBands.getOrElse(bandIdx) { 0f }
                val idleWave = 0.08f + 0.06f * sin(time * 2.5f + i * 0.45f)
                val magnitude = when (state) {
                    OrbState.SPEAKING -> (0.14f + realBand * 0.86f).coerceIn(0.08f, 1f)
                    OrbState.LISTENING -> (0.10f + smoothedAmp * 0.72f * (0.5f + 0.5f * sin(time * 6f + i * 0.6f))).coerceIn(0.08f, 1f)
                    OrbState.THINKING -> (0.18f + 0.25f * (0.5f + 0.5f * sin(time * 5f + i * 0.35f)))
                    else -> idleWave
                }
                val barLen = (minDim * 0.015f) + magnitude * (minDim * 0.065f)
                val start = Offset(
                    center.x + cos(angle) * eqInnerR,
                    center.y + sin(angle) * eqInnerR
                )
                val end = Offset(
                    center.x + cos(angle) * (eqInnerR + barLen),
                    center.y + sin(angle) * (eqInnerR + barLen)
                )
                drawLine(
                    color = lerp(primary, secondary, magnitude).copy(alpha = (0.35f + magnitude * 0.55f) * alphaScale),
                    start = start,
                    end = end,
                    strokeWidth = 2.0f * density,
                    cap = StrokeCap.Round
                )
            }

            // 6. Floating ambient light particles
            dustParticles.forEach { p ->
                val a = p.angle + time * p.speed
                val r = minDim * 0.5f * p.radiusFactor + sin(time * 1.3f + p.phase) * 8f
                val px = center.x + cos(a) * r
                val py = center.y + sin(a) * r
                val twinkle = (0.25f + 0.55f * (0.5f + 0.5f * sin(time * 2.7f + p.phase))) * alphaScale
                drawCircle(
                    color = secondary.copy(alpha = twinkle * 0.65f),
                    radius = p.size * density * 0.55f,
                    center = Offset(px, py)
                )
            }

            // 7. Inner core subtle glass sphere highlight
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        PureWhite.copy(alpha = (0.16f + smoothedAmp * 0.14f) * alphaScale),
                        primary.copy(alpha = 0.08f * alphaScale),
                        Color.Transparent
                    ),
                    center = center,
                    radius = sphereRadius * 0.92f
                ),
                center = center,
                radius = sphereRadius
            )

            // 8. 3D Fibonacci Spiral Particle Cloud
            val rotY = time * 0.52f
            val rotX = 0.34f + sin(time * 0.28f) * 0.18f
            val cosY = cos(rotY)
            val sinY = sin(rotY)
            val cosX = cos(rotX)
            val sinX = sin(rotX)
            val focal = 2.65f

            for (i in spherePoints.indices) {
                val p = spherePoints[i]
                // Optional audio displacement wave along sphere surface
                val wave = if (state == OrbState.SPEAKING || state == OrbState.LISTENING || state == OrbState.THINKING) {
                    1f + (smoothedAmp * 0.18f + 0.025f) * sin(p.y * 6.5f + time * 5.2f + p.seed * 6f)
                } else {
                    1f + 0.015f * sin(p.y * 4f + time * 2f)
                }

                // Rotate around Y axis
                val x1 = p.x * cosY - p.z * sinY
                val z1 = p.x * sinY + p.z * cosY
                // Rotate around X axis
                val y2 = p.y * cosX - z1 * sinX
                val z2 = p.y * sinX + z1 * cosX

                val depth = ((z2 + 1f) * 0.5f).coerceIn(0f, 1f)
                val perspective = focal / (focal - z2 * 0.85f)
                val sx = center.x + x1 * sphereRadius * wave * perspective
                val sy = center.y + y2 * sphereRadius * wave * perspective

                val dotColor = when {
                    state == OrbState.ERROR -> lerp(state.primaryColor, PureWhite, depth * 0.35f)
                    depth > 0.78f -> lerp(secondary, PureWhite, (depth - 0.78f) * 3.5f)
                    else -> lerp(primary, secondary, depth)
                }
                val dotAlpha = (0.16f + depth * 0.78f) * alphaScale
                val dotRadius = ((0.9f + depth * 1.9f) * (1f + smoothedAmp * 0.25f)) * (density * 0.58f)

                drawCircle(
                    color = dotColor.copy(alpha = dotAlpha),
                    radius = dotRadius,
                    center = Offset(sx, sy)
                )
            }
        }
    }
}
