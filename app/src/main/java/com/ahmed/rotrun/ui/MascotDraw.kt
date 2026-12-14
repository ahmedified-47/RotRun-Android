package com.ahmed.rotrun.ui

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate

/**
 * iOS `CartoonBrainView` in the 128-point mascot space.
 * Same silhouette, limbs, face, and props. No new composition.
 */
fun DrawScope.drawIosMascot(style: BrainStyle, showShadow: Boolean, blink: Boolean) {
    clipRect {
    val scale = size.minDimension / 128f
    translate(size.width / 2f, size.height / 2f - 2f * scale) {
        scale(scale, scale, pivot = Offset.Zero) {
            if (showShadow && style != BrainStyle.Sleeping && style != BrainStyle.SleepCap) {
                drawOval(Color.Black.copy(alpha = 0.12f), Offset(-30f, 54f), Size(60f, 11f))
            }
            when (style) {
                BrainStyle.Meditating -> lotus()
                BrainStyle.Watch -> watchPose()
                BrainStyle.Pleading -> pleadingPose()
                BrainStyle.Sleeping, BrainStyle.SleepCap -> Unit
                BrainStyle.Sad -> standing(includeLegs = false)
                else -> standing(includeLegs = true)
            }
            val body = brainPath()
            drawPath(body, Pink)
            clipPath(body) {
                drawPath(crease(), Shadow.copy(alpha = 0.55f), style = Stroke(2f, cap = StrokeCap.Round))
            }
            drawPath(body, Outline, style = Stroke(3.4f, cap = StrokeCap.Round))
            when (style) {
                BrainStyle.Spa, BrainStyle.Robe -> {
                    cucumber(-17f, -6f)
                    cucumber(17f, -6f)
                }
                BrainStyle.Sleeping -> {
                    closedEye(-16f, -4f)
                    closedEye(16f, -4f)
                    nightcap()
                    blanket()
                }
                BrainStyle.SleepCap -> {
                    openFace(blink)
                    nightcap()
                }
                BrainStyle.Meditating -> {
                    closedEye(-16f, -4f)
                    closedEye(16f, -4f)
                    smile()
                    zenStones()
                }
                BrainStyle.Watch -> openFace(blink, impatient = true, frown = true)
                BrainStyle.Pleading -> {
                    openFace(blink, frown = true)
                    drawOval(Color(0xFF73B8F2).copy(alpha = 0.85f), Offset(-20f, 6f), Size(5f, 7f))
                    drawOval(Color(0xFF73B8F2).copy(alpha = 0.85f), Offset(16f, 6f), Size(5f, 7f))
                }
                BrainStyle.Sad -> {
                    openFace(blink, frown = true)
                    phone()
                }
                else -> openFace(blink)
            }
            when (style) {
                BrainStyle.Robe -> robe()
                BrainStyle.Flower -> flower()
                BrainStyle.Reading -> book()
                BrainStyle.Mug -> mug()
                BrainStyle.Newspaper -> newspaper()
                else -> Unit
            }
        }
    }
    }
}

private val Pink = Color(0.98f, 0.73f, 0.60f)
private val Shadow = Color(0.90f, 0.48f, 0.60f)
private val Outline = Color(0.28f, 0.16f, 0.20f)

private fun DrawScope.standing(includeLegs: Boolean) {
    limb(-40f, 4f, -54f, 26f, -56f, 8f)
    limb(40f, 4f, 54f, 26f, 56f, 8f)
    if (includeLegs) {
        limb(-12f, 30f, -16f, 52f, -14f, 42f)
        limb(12f, 30f, 16f, 52f, 14f, 42f)
    }
}

private fun DrawScope.lotus() {
    limb(-40f, 6f, -26f, 38f, -56f, 26f)
    limb(40f, 6f, 26f, 38f, 56f, 26f)
    limb(-12f, 30f, 8f, 52f, -26f, 56f)
    limb(12f, 30f, -8f, 52f, 26f, 56f)
}

private fun DrawScope.watchPose() {
    limb(-12f, 30f, -16f, 52f, -14f, 42f)
    limb(12f, 30f, 16f, 52f, 14f, 42f)
    limb(40f, 4f, 8f, 24f, 30f, 22f)
    limb(-40f, 6f, -52f, 26f, -54f, 10f)
    drawRoundRect(Outline.copy(alpha = 0.92f), Offset(-4f, 18f), Size(18f, 14f), androidx.compose.ui.geometry.CornerRadius(3f))
    drawOval(Color(0.92f, 0.92f, 0.92f), Offset(0f, 21f), Size(10f, 8f))
}

private fun DrawScope.pleadingPose() {
    limb(-12f, 30f, -16f, 52f, -14f, 42f)
    limb(12f, 30f, 16f, 52f, 14f, 42f)
    limb(-42f, 6f, -10f, 14f, -28f, 20f)
    limb(42f, 6f, 10f, 14f, 28f, 20f)
    hand(-16f, 8f)
    hand(4f, 8f)
}

private fun DrawScope.hand(x: Float, y: Float) {
    drawOval(Pink, Offset(x, y), Size(12f, 10f))
    drawOval(Outline.copy(alpha = 0.8f), Offset(x, y), Size(12f, 10f), style = Stroke(1.5f))
}

private fun DrawScope.limb(x0: Float, y0: Float, x1: Float, y1: Float, cx: Float, cy: Float) {
    val path = Path().apply {
        moveTo(x0, y0)
        quadraticBezierTo(cx, cy, x1, y1)
    }
    drawPath(path, Outline, style = Stroke(8.4f, cap = StrokeCap.Round))
    drawPath(path, Pink, style = Stroke(6f, cap = StrokeCap.Round))
}

private fun brainPath(): Path = Path().apply {
    moveTo(0f, -34f)
    quadraticBezierTo(4f, -46f, 16f, -48f)
    quadraticBezierTo(26f, -58f, 36f, -44f)
    quadraticBezierTo(50f, -40f, 48f, -24f)
    quadraticBezierTo(56f, -14f, 50f, -2f)
    quadraticBezierTo(52f, 10f, 44f, 18f)
    quadraticBezierTo(40f, 26f, 24f, 28f)
    quadraticBezierTo(12f, 34f, 0f, 32f)
    quadraticBezierTo(-12f, 34f, -24f, 28f)
    quadraticBezierTo(-40f, 26f, -44f, 18f)
    quadraticBezierTo(-52f, 10f, -50f, -2f)
    quadraticBezierTo(-56f, -14f, -48f, -24f)
    quadraticBezierTo(-50f, -40f, -36f, -44f)
    quadraticBezierTo(-26f, -58f, -16f, -48f)
    quadraticBezierTo(-4f, -46f, 0f, -34f)
    close()
}

private fun crease(): Path = Path().apply {
    moveTo(0f, -30f)
    cubicTo(-6f, -10f, 6f, 4f, 0f, 18f)
}

private fun DrawScope.openFace(blink: Boolean, impatient: Boolean = false, frown: Boolean = false) {
    if (blink) {
        closedEye(-16f, -4f)
        closedEye(16f, -4f)
    } else {
        drawOval(Color.Black, Offset(-22f, -14f), Size(12f, 17f))
        drawOval(Color.Black, Offset(10f, -14f), Size(12f, 17f))
        drawOval(Color.White.copy(alpha = 0.95f), Offset(-16f, -11f), Size(4f, 4f))
        drawOval(Color.White.copy(alpha = 0.95f), Offset(16f, -11f), Size(4f, 4f))
    }
    val blush = Color(0.96f, 0.50f, 0.60f).copy(alpha = 0.42f)
    drawOval(blush, Offset(-30f, 6f), Size(12f, 7f))
    drawOval(blush, Offset(18f, 6f), Size(12f, 7f))
    if (impatient) {
        strokeLine(-24f, -18f, -8f, -12f, 2.2f)
        strokeLine(8f, -12f, 24f, -18f, 2.2f)
    }
    if (frown) arc(0f, 20f, 7f, 200f, 140f, 2.1f) else smile()
}

private fun DrawScope.smile() = arc(0f, 10f, 7.5f, 22f, 136f, 2.1f)

private fun DrawScope.closedEye(x: Float, y: Float) = arc(x, y, 6f, 200f, 140f, 2.2f)

private fun DrawScope.arc(cx: Float, cy: Float, radius: Float, start: Float, sweep: Float, width: Float) {
    val path = Path().apply {
        arcTo(Rect(cx - radius, cy - radius, cx + radius, cy + radius), start, sweep, true)
    }
    drawPath(path, Outline, style = Stroke(width, cap = StrokeCap.Round))
}

private fun DrawScope.strokeLine(x0: Float, y0: Float, x1: Float, y1: Float, width: Float) {
    val path = Path().apply {
        moveTo(x0, y0)
        lineTo(x1, y1)
    }
    drawPath(path, Outline, style = Stroke(width, cap = StrokeCap.Round))
}

private fun DrawScope.zenStones() {
    listOf(Triple(-16f, -72f, 32f to 14f), Triple(-12f, -84f, 24f to 12f), Triple(-8f, -94f, 16f to 10f)).forEach { (x, y, size) ->
        drawOval(Color(0.45f, 0.47f, 0.50f), Offset(x, y), Size(size.first, size.second))
        drawOval(Color.White.copy(alpha = 0.25f), Offset(x + 4f, y + 2f), Size(size.first * 0.35f, 4f))
    }
}

private fun DrawScope.cucumber(x: Float, y: Float) {
    val green = Color(0.45f, 0.78f, 0.38f)
    drawOval(green, Offset(x - 14f, y - 8f), Size(28f, 16f))
    drawOval(Color.White.copy(alpha = 0.55f), Offset(x - 14f, y - 8f), Size(28f, 16f), style = Stroke(1f))
}

private fun DrawScope.nightcap() {
    val purple = Color(0.55f, 0.42f, 0.85f)
    val cap = Path().apply {
        moveTo(-28f, -28f)
        quadraticBezierTo(-8f, -52f, 8f, -58f)
        quadraticBezierTo(32f, -48f, 36f, -22f)
        quadraticBezierTo(4f, -18f, -28f, -28f)
        close()
    }
    drawPath(cap, purple)
    drawOval(purple, Offset(2f, -64f), Size(14f, 14f))
}

private fun DrawScope.blanket() {
    val blanket = Path().apply {
        moveTo(-46f, 18f)
        quadraticBezierTo(0f, 8f, 46f, 18f)
        lineTo(50f, 52f)
        quadraticBezierTo(0f, 62f, -50f, 52f)
        close()
    }
    drawPath(blanket, Color(0.55f, 0.42f, 0.85f))
}

private fun DrawScope.phone() {
    drawRoundRect(Color.Black, Offset(-16f, 28f), Size(32f, 42f), androidx.compose.ui.geometry.CornerRadius(6f))
    drawRoundRect(Color(0.18f, 0.22f, 0.28f), Offset(-12f, 32f), Size(24f, 30f), androidx.compose.ui.geometry.CornerRadius(3f))
}

private fun DrawScope.robe() {
    val robe = Path().apply {
        moveTo(-38f, 8f)
        quadraticBezierTo(-18f, -2f, 0f, 4f)
        quadraticBezierTo(18f, -2f, 38f, 8f)
        lineTo(46f, 52f)
        quadraticBezierTo(0f, 62f, -46f, 52f)
        close()
    }
    drawPath(robe, Color.White)
    strokeLine(-22f, 28f, 22f, 28f, 3.4f)
}

private fun DrawScope.flower() {
    val stem = Path().apply {
        moveTo(46f, 28f)
        quadraticBezierTo(62f, 16f, 58f, -8f)
    }
    drawPath(stem, Color(0.22f, 0.62f, 0.32f), style = Stroke(2.6f, cap = StrokeCap.Round))
    val petal = Color(0.98f, 0.82f, 0.18f)
    listOf(52f to -18f, 64f to -18f, 52f to -6f, 64f to -6f).forEach { (x, y) ->
        drawOval(petal, Offset(x, y), Size(12f, 12f))
    }
    drawOval(Color(0.98f, 0.55f, 0.18f), Offset(56f, -12f), Size(10f, 10f))
}

private fun DrawScope.book() {
    drawRoundRect(Color(0.42f, 0.32f, 0.78f), Offset(-28f, 26f), Size(56f, 28f), androidx.compose.ui.geometry.CornerRadius(4f))
    val page = Path().apply {
        moveTo(0f, 28f)
        lineTo(-24f, 30f)
        lineTo(-24f, 50f)
        lineTo(0f, 46f)
        lineTo(24f, 50f)
        lineTo(24f, 30f)
        close()
    }
    drawPath(page, Color.White)
}

private fun DrawScope.mug() {
    drawRoundRect(Color.White, Offset(-16f, 28f), Size(28f, 22f), androidx.compose.ui.geometry.CornerRadius(5f))
    val handle = Path().apply {
        arcTo(Rect(6f, 30f, 22f, 46f), -70f, 140f, true)
    }
    drawPath(handle, Color.Black.copy(alpha = 0.55f), style = Stroke(3f, cap = StrokeCap.Round))
    drawOval(Color(0.55f, 0.36f, 0.22f), Offset(-12f, 30f), Size(20f, 6f))
}

private fun DrawScope.newspaper() {
    drawRoundRect(Color.White, Offset(-26f, 24f), Size(52f, 32f), androidx.compose.ui.geometry.CornerRadius(3f))
    drawRoundRect(Color(0.78f, 0.82f, 0.88f), Offset(-20f, 28f), Size(18f, 12f), androidx.compose.ui.geometry.CornerRadius(1.5f))
}
