package com.lotterysimulator.ui.singledraw

import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.core.content.res.ResourcesCompat
import com.lotterysimulator.R
import com.lotterysimulator.engine.DrumBall
import com.lotterysimulator.engine.DrumSim
import com.lotterysimulator.ui.theme.Border
import com.lotterysimulator.ui.theme.InkMuted
import kotlin.math.hypot
import kotlin.math.min
import kotlin.math.sqrt

private val ChromeHighlight = Color(0xFFEEF3FB)
private val ChromeLight = Color(0xFFBAC3D6)
private val ChromeMid = Color(0xFF6E7991)
private val ChromeDark = Color(0xFF2B3347)
private val ChromeShadow = Color(0xFF1E2434)
private val ChromeBounce = Color(0xFF6B7A96)
private val CapLight = Color(0xFFDCE3F0)
private val CapDark = Color(0xFF56607A)
private val GlassBackLit = Color(0xFF233454)
private val GlassMid = Color(0xFF10182B)
private val GlassDeep = Color(0xFF070C17)
private val GlassEdgeRim = Color(0xFF7CA2DF)
private val BallAmbientShadow = Color(0xFF080C18)
private val BallBounceLight = Color(0xFFA8C4F0)

/**
 * Returns the contact-shadow opacity [0f..0.44f] for [ball] against the bowl floor.
 * Only a ball sitting near the lower glass curve with no other ball stacked underneath it
 * casts a shadow on the bowl surface — preventing floating mid-air shadows on upper balls.
 */
internal fun bowlShadowAlpha(
    ball: DrumBall,
    allBalls: List<DrumBall>,
    drumRadius: Float,
    ballRadius: Float,
): Float {
    // Only balls in the lower hemisphere can rest against the bowl floor.
    if (ball.y <= drumRadius * 1.05f) {
        return 0f
    }
    // Check if another ball sits underneath this ball in the same 3D vertical column.
    for (other in allBalls) {
        if (other === ball) continue
        val horizDist = hypot(other.x - ball.x, other.z - ball.z)
        if (other.y > ball.y + ballRadius * 0.35f && horizDist < ballRadius * 1.55f) {
            return 0f
        }
    }
    val limit = drumRadius - ballRadius - 1f
    val dx = ball.x - drumRadius
    val dy = ball.y - drumRadius
    val dz = ball.z
    val radialDist = sqrt(dx * dx + dy * dy + dz * dz)
    val gapFromWall = (limit - radialDist).coerceAtLeast(0f)
    val maxGap = ballRadius * 0.85f
    if (gapFromWall >= maxGap) {
        return 0f
    }
    val proximity = 1f - gapFromWall / maxGap
    return (proximity * proximity * 0.44f).coerceIn(0f, 0.44f)
}

/**
 * One glass lottery machine: cap, chrome ring, shaded blown-glass bowl, numbered balls,
 * collar, stem, and trapezoid stand. Ball positions come from [DrumSim].
 */
@Composable
fun LotteryMachine(
    drum: DrumSim,
    glassSize: Dp,
    ballFill: Color,
    ballShade: Color,
    numberColor: Color,
    pulse: Int,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val typeface = remember {
        ResourcesCompat.getFont(context, R.font.space_grotesk_bold) ?: Typeface.DEFAULT_BOLD
    }
    val paint = remember(numberColor, typeface) {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textAlign = Paint.Align.CENTER
            this.typeface = typeface
            color = numberColor.toArgb()
        }
    }
    val width = glassSize + 18.dp
    val height = glassSize + 56.dp
    Canvas(modifier = modifier.width(width).height(height)) {
        val redraw = pulse
        if (redraw < 0) return@Canvas
        val glassPx = with(density) { glassSize.toPx() }
        val chrome = with(density) { 6.5.dp.toPx() }
        val capH = with(density) { 6.dp.toPx() }
        val capW = glassPx * 0.11f
        val cx = size.width / 2f
        val glassTop = capH + chrome * 0.65f
        val glassCenter = Offset(cx, glassTop + glassPx / 2f)
        val outerRadius = glassPx / 2f + chrome

        // Cohesive upper-left key light (~11 o'clock) across chrome bezel, bowl, and stand.
        val chromeBrush = Brush.linearGradient(
            colorStops = arrayOf(
                0.00f to ChromeHighlight,
                0.24f to ChromeLight,
                0.52f to ChromeMid,
                0.78f to ChromeDark,
                0.91f to ChromeShadow,
                1.00f to ChromeBounce,
            ),
            start = Offset(glassCenter.x - outerRadius * 0.85f, glassCenter.y - outerRadius * 0.90f),
            end = Offset(glassCenter.x + outerRadius * 0.85f, glassCenter.y + outerRadius * 0.90f),
        )

        val footH = with(density) { 12.dp.toPx() }
        val floorGap = with(density) { 4.dp.toPx() }
        val footBottom = size.height - floorGap
        val footTop = footBottom - footH
        val bowlSeat = glassCenter.y + glassPx / 2f + chrome * 0.35f
        val stemW = glassPx * 0.085f
        val collarW = stemW * 2.6f
        val collarH = with(density) { 8.dp.toPx() }
        val footBotW = glassPx * 0.48f
        val footTopW = footBotW * 0.72f

        // Soft diffused ground shadow beneath the stand.
        drawOval(
            brush = Brush.radialGradient(
                colorStops = arrayOf(
                    0f to Color.Black.copy(alpha = 0.42f),
                    0.65f to Color.Black.copy(alpha = 0.16f),
                    1f to Color.Transparent,
                ),
                center = Offset(cx, footBottom + footH * 0.12f),
                radius = footBotW * 0.62f,
            ),
            topLeft = Offset(cx - footBotW * 0.62f, footBottom - footH * 0.22f),
            size = Size(footBotW * 1.24f, footH * 0.74f),
        )
        // Metallic cylindrical stem lit slightly from upper-left.
        drawRoundRect(
            brush = Brush.horizontalGradient(
                colorStops = arrayOf(
                    0.00f to Color(0xFF283042),
                    0.26f to Color(0xFF98A4BA),
                    0.42f to Color(0xFFF3F6FC),
                    0.68f to Color(0xFF7B879E),
                    1.00f to Color(0xFF1F2536),
                ),
                startX = cx - stemW / 2f,
                endX = cx + stemW / 2f,
            ),
            topLeft = Offset(cx - stemW / 2f, bowlSeat - collarH * 0.35f),
            size = Size(stemW, footTop + footH * 0.45f - (bowlSeat - collarH * 0.35f)),
            cornerRadius = CornerRadius(stemW * 0.2f, stemW * 0.2f),
        )
        // Bowl seating collar.
        drawOval(
            brush = Brush.verticalGradient(
                listOf(Color(0xFFDFE6F2), Color(0xFF6B758A), Color(0xFF2B3345)),
                startY = bowlSeat - collarH / 2f,
                endY = bowlSeat + collarH / 2f,
            ),
            topLeft = Offset(cx - collarW / 2f, bowlSeat - collarH / 2f),
            size = Size(collarW, collarH),
        )
        // Trapezoid metallic foot.
        val foot = Path().apply {
            moveTo(cx - footTopW / 2f, footTop)
            lineTo(cx + footTopW / 2f, footTop)
            lineTo(cx + footBotW / 2f, footBottom)
            lineTo(cx - footBotW / 2f, footBottom)
            close()
        }
        drawPath(
            foot,
            Brush.verticalGradient(
                colorStops = arrayOf(
                    0.00f to Color(0xFFECF1F9),
                    0.24f to Color(0xFFB3BDCE),
                    0.58f to Color(0xFF566075),
                    1.00f to Color(0xFF22293A),
                ),
                startY = footTop,
                endY = footBottom,
            ),
        )
        drawLine(
            color = Color(0xFFF7F9FC).copy(alpha = 0.85f),
            start = Offset(cx - footTopW * 0.46f, footTop + footH * 0.16f),
            end = Offset(cx + footTopW * 0.46f, footTop + footH * 0.16f),
            strokeWidth = with(density) { 1.4.dp.toPx() },
        )

        // Soft diffused shadow behind the globe instead of a hard circle.
        drawCircle(
            brush = Brush.radialGradient(
                colorStops = arrayOf(
                    0.72f to Color.Black.copy(alpha = 0.42f),
                    0.92f to Color.Black.copy(alpha = 0.16f),
                    1.00f to Color.Transparent,
                ),
                center = glassCenter + Offset(0f, with(density) { 6.dp.toPx() }),
                radius = outerRadius * 1.08f,
            ),
            radius = outerRadius * 1.08f,
            center = glassCenter + Offset(0f, with(density) { 6.dp.toPx() }),
        )

        // Top metallic cap seated cleanly above the chrome bezel.
        drawRoundRect(
            brush = Brush.horizontalGradient(
                colorStops = arrayOf(
                    0.0f to CapDark,
                    0.35f to CapLight,
                    0.75f to ChromeMid,
                    1.0f to ChromeDark,
                ),
                startX = cx - capW / 2f,
                endX = cx + capW / 2f,
            ),
            topLeft = Offset(cx - capW / 2f, 0f),
            size = Size(capW, capH + chrome * 0.45f),
            cornerRadius = CornerRadius(capW * 0.38f, capH * 0.5f),
        )
        drawRoundRect(
            color = Color.White.copy(alpha = 0.55f),
            topLeft = Offset(cx - capW * 0.30f, capH * 0.18f),
            size = Size(capW * 0.42f, capH * 0.25f),
            cornerRadius = CornerRadius(capW, capH),
        )

        // Chrome bezel ring with crisp recessed inner bevel.
        drawCircle(brush = chromeBrush, radius = outerRadius, center = glassCenter)
        drawCircle(
            color = Color(0xFF141A29),
            radius = glassPx / 2f + with(density) { 1.2.dp.toPx() },
            center = glassCenter,
        )

        val glass = Path().apply {
            addOval(Rect(glassCenter, glassPx / 2f))
        }
        clipPath(glass) {
            val glassRadius = glassPx / 2f

            // 1. Concave glass interior gradient lit from upper-left.
            drawCircle(
                brush = Brush.radialGradient(
                    colorStops = arrayOf(
                        0.00f to GlassBackLit,
                        0.48f to GlassMid,
                        1.00f to GlassDeep,
                    ),
                    center = glassCenter + Offset(-glassRadius * 0.24f, -glassRadius * 0.26f),
                    radius = glassPx * 0.88f,
                ),
                radius = glassRadius,
                center = glassCenter,
            )

            // 2. Subtle inner glass wall depth vignette + cool Fresnel rim sheen.
            drawCircle(
                brush = Brush.radialGradient(
                    colorStops = arrayOf(
                        0.00f to Color.Transparent,
                        0.72f to Color.Transparent,
                        0.90f to Color(0xFF040710).copy(alpha = 0.52f),
                        0.97f to GlassEdgeRim.copy(alpha = 0.18f),
                        1.00f to GlassEdgeRim.copy(alpha = 0.28f),
                    ),
                    center = glassCenter,
                    radius = glassRadius,
                ),
                radius = glassRadius,
                center = glassCenter,
            )

            // 3. Soft lower-right caustic bounce on the inner back wall.
            drawCircle(
                brush = Brush.radialGradient(
                    colorStops = arrayOf(
                        0f to GlassEdgeRim.copy(alpha = 0.16f),
                        1f to Color.Transparent,
                    ),
                    center = glassCenter + Offset(glassRadius * 0.42f, glassRadius * 0.48f),
                    radius = glassRadius * 0.62f,
                ),
                radius = glassRadius,
                center = glassCenter,
            )

            val scale = glassPx / (drum.radius * 2f)
            val baseBallPx = drum.ballRadius * scale
            // Painter's order back-to-front by 3D depth z so front balls cleanly orbit over rear ones.
            val orderedBalls = drum.balls.sortedBy { it.z }

            fun projectBall(ball: DrumBall): Pair<Offset, Float> {
                val zNorm = (ball.z / drum.radius).coerceIn(-1f, 1f)
                val perspective = 1f + zNorm * 0.13f
                val posScale = 0.94f + zNorm * 0.06f
                val px = glassCenter.x + (ball.x - drum.radius) * scale * posScale
                val py = glassCenter.y + (ball.y - drum.radius) * scale * posScale
                return Offset(px, py) to (baseBallPx * perspective)
            }

            // 4. First pass: bowl-floor contact shadows ONLY for unobstructed bottommost balls.
            for (ball in orderedBalls) {
                val shadowAlpha = bowlShadowAlpha(ball, drum.balls, drum.radius, drum.ballRadius)
                if (shadowAlpha > 0.01f) {
                    val (bCenter, ballPx) = projectBall(ball)
                    val sCenter = Offset(bCenter.x + ballPx * 0.06f, bCenter.y + ballPx * 0.74f)
                    drawOval(
                        brush = Brush.radialGradient(
                            colorStops = arrayOf(
                                0f to Color.Black.copy(alpha = shadowAlpha),
                                0.68f to Color.Black.copy(alpha = shadowAlpha * 0.45f),
                                1f to Color.Transparent,
                            ),
                            center = sCenter,
                            radius = ballPx * 0.85f,
                        ),
                        topLeft = Offset(sCenter.x - ballPx * 0.82f, sCenter.y - ballPx * 0.26f),
                        size = Size(ballPx * 1.64f, ballPx * 0.52f),
                    )
                }
            }

            // 5. Second pass: cohesively lit spheres with 3D perspective sizing & subtle depth tint.
            for (ball in orderedBalls) {
                val (bCenter, ballPx) = projectBall(ball)
                val zNorm = (ball.z / drum.radius).coerceIn(-1f, 1f)
                val depthFog = ((1f - zNorm) * 0.11f).coerceIn(0f, 0.22f)
                val litFill = lerp(ballFill, GlassMid, depthFog)
                val litShade = lerp(ballShade, GlassDeep, depthFog)
                drawShadedSphere(
                    center = bCenter,
                    radius = ballPx,
                    fill = litFill,
                    shade = litShade,
                    number = ball.n.toString(),
                    rotation = ball.rot,
                    paint = paint,
                    castShadow = false,
                )
            }

            // 6. Active air-jet mist plume at the base while mixing.
            if (drum.mixing) {
                drawOval(
                    brush = Brush.radialGradient(
                        colorStops = arrayOf(
                            0.0f to Color(0x709BC2FF),
                            0.55f to Color(0x286FA8FF),
                            1.0f to Color.Transparent,
                        ),
                        center = Offset(cx, glassTop + glassPx * 0.94f),
                        radius = glassPx * 0.44f,
                    ),
                    topLeft = Offset(cx - glassPx * 0.40f, glassTop + glassPx * 0.70f),
                    size = Size(glassPx * 0.80f, glassPx * 0.32f),
                )
            }

            // 7. Layered front glass dome highlights conveying rounded glass curvature.
            drawGlassDomeReflections(glassCenter, glassPx)
        }
    }
}

private fun DrawScope.drawGlassDomeReflections(
    center: Offset,
    glassPx: Float,
) {
    val radius = glassPx / 2f

    // Layer A: Broad soft upper-left dome wash over the curved surface.
    val washCenter = center + Offset(-radius * 0.34f, -radius * 0.36f)
    drawCircle(
        brush = Brush.radialGradient(
            colorStops = arrayOf(
                0.00f to Color.White.copy(alpha = 0.15f),
                0.45f to Color.White.copy(alpha = 0.05f),
                1.00f to Color.Transparent,
            ),
            center = washCenter,
            radius = radius * 1.12f,
        ),
        radius = radius,
        center = center,
    )

    // Layer B: Soft curved outer glass bloom following the bowl's upper-left curvature.
    val arcInset = glassPx * 0.068f
    val arcSize = Size(glassPx - arcInset * 2f, glassPx - arcInset * 2f)
    val arcTopLeft = Offset(center.x - arcSize.width / 2f, center.y - arcSize.height / 2f)
    val bloomBrush = Brush.linearGradient(
        colorStops = arrayOf(
            0.00f to Color.White.copy(alpha = 0.02f),
            0.35f to Color.White.copy(alpha = 0.16f),
            0.70f to Color.White.copy(alpha = 0.11f),
            1.00f to Color.Transparent,
        ),
        start = Offset(center.x - radius * 0.85f, center.y - radius * 0.35f),
        end = Offset(center.x + radius * 0.10f, center.y - radius * 0.92f),
    )
    drawArc(
        brush = bloomBrush,
        startAngle = 196f,
        sweepAngle = 66f,
        useCenter = false,
        topLeft = arcTopLeft,
        size = arcSize,
        style = Stroke(width = glassPx * 0.056f, cap = StrokeCap.Round),
    )

    // Layer C: Primary curved specular ribbon nestled inside the bloom along the upper-left rim.
    val ribbonInset = glassPx * 0.060f
    val ribbonSize = Size(glassPx - ribbonInset * 2f, glassPx - ribbonInset * 2f)
    val ribbonTopLeft = Offset(center.x - ribbonSize.width / 2f, center.y - ribbonSize.height / 2f)
    val ribbonBrush = Brush.linearGradient(
        colorStops = arrayOf(
            0.00f to Color.White.copy(alpha = 0.06f),
            0.38f to Color.White.copy(alpha = 0.40f),
            0.66f to Color.White.copy(alpha = 0.24f),
            1.00f to Color.Transparent,
        ),
        start = Offset(center.x - radius * 0.82f, center.y - radius * 0.36f),
        end = Offset(center.x + radius * 0.05f, center.y - radius * 0.92f),
    )
    drawArc(
        brush = ribbonBrush,
        startAngle = 202f,
        sweepAngle = 52f,
        useCenter = false,
        topLeft = ribbonTopLeft,
        size = ribbonSize,
        style = Stroke(width = glassPx * 0.021f, cap = StrokeCap.Round),
    )

    // Layer D: Small secondary curved catchlight below the primary ribbon (double glass reflection).
    drawArc(
        color = Color.White.copy(alpha = 0.24f),
        startAngle = 180f,
        sweepAngle = 12f,
        useCenter = false,
        topLeft = ribbonTopLeft,
        size = ribbonSize,
        style = Stroke(width = glassPx * 0.018f, cap = StrokeCap.Round),
    )

    // Layer E: Lower-right curved internal refraction rim bounce.
    val bounceInset = glassPx * 0.052f
    val bounceSize = Size(glassPx - bounceInset * 2f, glassPx - bounceInset * 2f)
    val bounceTopLeft = Offset(center.x - bounceSize.width / 2f, center.y - bounceSize.height / 2f)
    val bounceBrush = Brush.linearGradient(
        colorStops = arrayOf(
            0.00f to Color.Transparent,
            0.50f to Color(0xFFB8D4FF).copy(alpha = 0.22f),
            1.00f to Color.Transparent,
        ),
        start = Offset(center.x + radius * 0.92f, center.y + radius * 0.15f),
        end = Offset(center.x + radius * 0.05f, center.y + radius * 0.95f),
    )
    drawArc(
        brush = bounceBrush,
        startAngle = 20f,
        sweepAngle = 64f,
        useCenter = false,
        topLeft = bounceTopLeft,
        size = bounceSize,
        style = Stroke(width = min(3.2f, glassPx * 0.017f), cap = StrokeCap.Round),
    )

    // Layer F: Delicate inner glass perimeter glint.
    drawCircle(
        color = Color.White.copy(alpha = 0.09f),
        radius = radius - 1f,
        center = center,
        style = Stroke(width = 1.2f),
    )
}

/** Sphere used in the tray and on saved picks. Same upper-left lighting as the balls in the drums. */
@Composable
fun ShadedBall(
    label: String,
    fill: Color,
    shade: Color,
    numberColor: Color,
    size: Dp,
    filled: Boolean = true,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val typeface = remember {
        ResourcesCompat.getFont(context, R.font.space_grotesk_bold) ?: Typeface.DEFAULT_BOLD
    }
    val paint = remember(typeface) {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textAlign = Paint.Align.CENTER
            this.typeface = typeface
        }
    }
    Canvas(modifier.size(size)) {
        val center = Offset(this.size.width / 2f, this.size.height / 2f)
        val radius = this.size.minDimension / 2f
        if (filled) {
            paint.color = numberColor.toArgb()
            drawShadedSphere(
                center = center,
                radius = radius,
                fill = fill,
                shade = shade,
                number = label,
                rotation = 0f,
                paint = paint,
                castShadow = true,
            )
        } else {
            paint.color = InkMuted.toArgb()
            val stroke = 1.5.dp.toPx()
            drawCircle(
                color = Border,
                radius = radius - stroke / 2f,
                center = center,
                style = Stroke(width = stroke),
            )
            paint.textSize = radius * 0.65f
            val shift = (paint.ascent() + paint.descent()) / 2f
            drawContext.canvas.nativeCanvas.drawText(label, center.x, center.y - shift, paint)
        }
    }
}

private fun DrawScope.drawShadedSphere(
    center: Offset,
    radius: Float,
    fill: Color,
    shade: Color,
    number: String,
    rotation: Float,
    paint: Paint,
    castShadow: Boolean = false,
) {
    if (castShadow) {
        val sCenter = Offset(center.x, center.y + radius * 0.80f)
        drawOval(
            brush = Brush.radialGradient(
                colorStops = arrayOf(
                    0f to Color.Black.copy(alpha = 0.34f),
                    1f to Color.Transparent,
                ),
                center = sCenter,
                radius = radius * 0.72f,
            ),
            topLeft = Offset(center.x - radius * 0.68f, center.y + radius * 0.66f),
            size = Size(radius * 1.36f, radius * 0.28f),
        )
    }
    val clip = Path().apply { addOval(Rect(center, radius)) }
    clipPath(clip) {
        // Unified upper-left key light matching the glass bowl reflections.
        val light = center + Offset(-radius * 0.34f, -radius * 0.38f)
        val peakHighlight = lerp(fill, Color.White, 0.68f)
        val deepEdge = lerp(shade, BallAmbientShadow, 0.34f)
        drawCircle(
            brush = Brush.radialGradient(
                colorStops = arrayOf(
                    0.00f to peakHighlight,
                    0.36f to fill,
                    0.82f to shade,
                    1.00f to deepEdge,
                ),
                center = light,
                radius = radius * 1.78f,
            ),
            radius = radius,
            center = center,
        )
        // Soft glossy specular sheen on upper-left quadrant.
        val specCenter = center + Offset(-radius * 0.32f, -radius * 0.36f)
        drawCircle(
            brush = Brush.radialGradient(
                colorStops = arrayOf(
                    0.0f to Color.White.copy(alpha = 0.72f),
                    0.5f to Color.White.copy(alpha = 0.22f),
                    1.0f to Color.Transparent,
                ),
                center = specCenter,
                radius = radius * 0.42f,
            ),
            radius = radius * 0.42f,
            center = specCenter,
        )
        // Cool bounce rim light along the lower-right crescent.
        val rimInset = radius * 0.08f
        drawArc(
            color = BallBounceLight.copy(alpha = 0.26f),
            startAngle = 18f,
            sweepAngle = 72f,
            useCenter = false,
            topLeft = Offset(center.x - radius + rimInset, center.y - radius + rimInset),
            size = Size((radius - rimInset) * 2f, (radius - rimInset) * 2f),
            style = Stroke(width = radius * 0.10f, cap = StrokeCap.Round),
        )
        rotate(rotation, center) {
            paint.textSize = radius * 0.65f
            val shift = (paint.ascent() + paint.descent()) / 2f
            drawContext.canvas.nativeCanvas.drawText(number, center.x, center.y - shift, paint)
        }
        // Subtle perimeter contour so adjacent balls separate crisply in stacks.
        drawCircle(
            color = Color.Black.copy(alpha = 0.22f),
            radius = radius - 0.5f,
            center = center,
            style = Stroke(width = 1.1f),
        )
    }
}
