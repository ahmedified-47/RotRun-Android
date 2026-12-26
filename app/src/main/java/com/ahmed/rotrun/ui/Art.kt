package com.ahmed.rotrun.ui

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.lerp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

enum class SceneKind { Plain, Meadow, Sunrise, Zen, Twilight, Cosmic }

/** One Home look: sky, hill and the page colour the hill melts into. */
data class HomeScene(
    val kind: SceneKind,
    val skyTop: Color,
    val skyBottom: Color,
    val hill: Color,
    val page: Color,
    val tab: Color,
    val card: Color,
    val ink: Color,
    val soft: Color,
    val fill: Color,
    val bush: Color,
    val light: Boolean,
)

fun homeSceneFor(theme: String, dark: Boolean = false): HomeScene = when (theme) {
    "Grassy" -> HomeScene(
        SceneKind.Meadow, Color(0xFF3C69E0), Color(0xFF7097F1), Color(0xFF86C981), Color(0xFF5DA35C),
        Color(0xFF6BB069), Color.Black.copy(alpha = 0.1f), Color.White, Color.White.copy(alpha = 0.82f),
        Color(0xFF5DB65A), Color(0xFF5DBA62), false,
    )
    "Sunrise" -> HomeScene(
        SceneKind.Sunrise, Color(0xFFFF8E5E), Color(0xFFFFD27A), Color(0xFF93C873), Color(0xFF5E9C50),
        Color(0xFF6CA75D), Color.Black.copy(alpha = 0.1f), Color.White, Color.White.copy(alpha = 0.82f),
        Color(0xFF5DB65A), Color(0xFF6DBB62), false,
    )
    "Zen" -> HomeScene(
        SceneKind.Zen, Color(0xFF9FE2EC), Color(0xFFD4F3F1), Color(0xFF7CC47F), Color(0xFF4E9D59),
        Color(0xFF5EA867), Color.Black.copy(alpha = 0.1f), Color.White, Color.White.copy(alpha = 0.82f),
        Color(0xFF5DB65A), Color(0xFF13A85A), false,
    )
    "Twilight" -> HomeScene(
        SceneKind.Twilight, Color(0xFF4A3592), Color(0xFFB27BC8), Color(0xFF6A5399), Color(0xFF3E3070),
        Color(0xFF4A3B7E), Color.Black.copy(alpha = 0.16f), Color.White, Color.White.copy(alpha = 0.8f),
        Color(0xFFFFCF5C), Color(0xFF7E63B0), false,
    )
    "Cosmic" -> HomeScene(
        SceneKind.Cosmic, Color(0xFF0B0D30), Color(0xFF2E2072), Color(0xFF2B2763), Color(0xFF17163D),
        Color(0xFF211F4C), Color.White.copy(alpha = 0.07f), Color.White, Color.White.copy(alpha = 0.78f),
        Color(0xFF7CC8FF), Color(0xFF3A3480), false,
    )
    else -> if (dark) {
        HomeScene(
            SceneKind.Plain, Color(0xFF0E1222), Color(0xFF1A2036), Color(0xFF26282E), Color(0xFF111114),
            Color(0xFF1C1C1E), Color.White.copy(alpha = 0.08f), Color.White, Color.White.copy(alpha = 0.7f),
            Color(0xFF34C759), Color(0xFF30343C), false,
        )
    } else {
        HomeScene(
            SceneKind.Plain, Color(0xFFD9E5F8), Color(0xFFF3F6FC), Color(0xFFE2E6EE), Color(0xFFF2F2F7),
            Color.White, Color.White, Color(0xFF1C1C1E), Color(0xFF8E8E93),
            Color(0xFF34C759), Color(0xFFD3D9E3), true,
        )
    }
}

private fun star(c: Offset, r: Float, inner: Float = 0.4f): Path = Path().apply {
    for (i in 0 until 8) {
        val a = i * PI.toFloat() / 4f - PI.toFloat() / 2f
        val rr = if (i % 2 == 0) r else r * inner
        val x = c.x + rr * cos(a)
        val y = c.y + rr * sin(a)
        if (i == 0) moveTo(x, y) else lineTo(x, y)
    }
    close()
}

/** Hill top sits at [horizon] (fraction of height). Everything below the hill blends into the page colour. */
fun DrawScope.drawHomeScene(scene: HomeScene, horizon: Float, twinkle: Float = 0f) {
    val w = size.width
    val h = size.height
    val top = h * horizon
    drawRect(Brush.verticalGradient(listOf(scene.skyTop, scene.skyBottom), endY = top + h * 0.08f))
    when (scene.kind) {
        SceneKind.Meadow -> {
            listOf(0.8f to 0.18f, 0.16f to 0.37f, 0.86f to 0.33f, 0.03f to 0.16f).forEachIndexed { k, (x, y) ->
                val r = w * (if (k == 0) 0.016f else 0.012f) * (0.85f + 0.15f * sin(twinkle * 6.28f + k))
                drawPath(star(Offset(w * x, h * y), r), Color(0xFFFFD54A))
            }
        }
        SceneKind.Sunrise -> {
            drawCircle(Color(0xFFFFF1B0).copy(alpha = 0.55f), w * 0.2f, Offset(w * 0.78f, top - h * 0.02f))
            drawCircle(Color(0xFFFFE27A), w * 0.12f, Offset(w * 0.78f, top - h * 0.02f))
            cloud(Offset(w * 0.18f, h * 0.22f), w * 0.11f, Color.White.copy(alpha = 0.75f))
        }
        SceneKind.Zen -> {
            cloud(Offset(w * 0.06f, h * 0.2f), w * 0.1f, Color.White)
            cloud(Offset(w * 0.95f, h * 0.27f), w * 0.09f, Color.White)
        }
        SceneKind.Twilight -> {
            drawCircle(Color(0xFFFFF0B8), w * 0.07f, Offset(w * 0.8f, h * 0.2f))
            drawCircle(scene.skyTop, w * 0.06f, Offset(w * 0.83f, h * 0.18f))
            listOf(0.12f to 0.18f, 0.3f to 0.32f, 0.62f to 0.12f, 0.92f to 0.38f, 0.05f to 0.4f).forEachIndexed { k, (x, y) ->
                drawPath(star(Offset(w * x, h * y), w * 0.01f * (0.8f + 0.2f * sin(twinkle * 6.28f + k * 2))), Color(0xFFFFE89A))
            }
        }
        SceneKind.Cosmic -> {
            for (k in 0 until 26) {
                val x = ((k * 73) % 100) / 100f
                val y = ((k * 37) % 55) / 100f
                val a = 0.4f + 0.6f * ((sin(twinkle * 6.28f + k) + 1f) / 2f)
                drawCircle(Color.White.copy(alpha = a), w * (0.003f + (k % 3) * 0.0015f), Offset(w * x, h * y))
            }
            val planet = Offset(w * 0.84f, h * 0.2f)
            drawCircle(Color(0xFFFF9E6B), w * 0.055f, planet)
            rotate(-18f, planet) {
                drawOval(Color(0xFFFFD39B), Offset(planet.x - w * 0.09f, planet.y - w * 0.012f), Size(w * 0.18f, w * 0.024f), style = Stroke(w * 0.008f))
            }
        }
        SceneKind.Plain -> Unit
    }
    if (scene.kind == SceneKind.Zen) {
        rock(Offset(w * 0.86f, top - h * 0.02f), w * 0.07f)
    }
    val far = Path().apply {
        moveTo(0f, top + h * 0.02f)
        quadraticTo(w * 0.3f, top - h * 0.03f, w * 0.62f, top - h * 0.005f)
        quadraticTo(w * 0.85f, top + h * 0.01f, w, top - h * 0.03f)
        lineTo(w, h)
        lineTo(0f, h)
        close()
    }
    if (scene.kind != SceneKind.Plain) {
        bushes(scene, w, top, h)
    }
    drawPath(far, Brush.verticalGradient(listOf(scene.hill, lerp(scene.hill, scene.page, 0.45f), scene.page), startY = top - h * 0.03f, endY = h))
    if (scene.kind == SceneKind.Zen) {
        clipPath(far) {
            for (k in 1..7) {
                val y = top + h * 0.05f * k
                val ring = Path().apply {
                    moveTo(-w * 0.1f, y + h * 0.04f)
                    quadraticTo(w * 0.5f, y - h * 0.05f, w * 1.1f, y + h * 0.02f)
                }
                drawPath(ring, Color.Black.copy(alpha = 0.05f), style = Stroke(w * 0.004f))
            }
        }
    }
    if (scene.kind != SceneKind.Plain) {
        frontBush(Offset(w * 0.11f, top + h * 0.13f), w * 0.09f, scene.bush)
        frontBush(Offset(w * 0.88f, top + h * 0.1f), w * 0.08f, scene.bush)
        when (scene.kind) {
            SceneKind.Meadow, SceneKind.Sunrise -> {
                tulip(Offset(w * 0.21f, top + h * 0.06f), w * 0.04f, Color(0xFFFFF0B5))
                tulip(Offset(w * 0.79f, top - h * 0.035f), w * 0.045f, Color(0xFFFFC93C))
            }
            SceneKind.Twilight -> {
                tulip(Offset(w * 0.21f, top + h * 0.06f), w * 0.04f, Color(0xFFFFB3D9))
                tulip(Offset(w * 0.79f, top - h * 0.035f), w * 0.045f, Color(0xFFB8A6FF))
            }
            else -> Unit
        }
    }
}

private fun DrawScope.bushes(scene: HomeScene, w: Float, top: Float, h: Float) {
    val c = lerp(scene.bush, scene.skyBottom, 0.12f)
    listOf(0.03f to 0.07f, 0.09f to 0.05f, 0.28f to 0.045f, 0.93f to 0.06f, 1.0f to 0.05f).forEach { (x, r) ->
        drawCircle(c, w * r, Offset(w * x, top + h * 0.01f))
    }
    if (scene.kind == SceneKind.Meadow || scene.kind == SceneKind.Sunrise) {
        leaf(Offset(w * 0.25f, top + h * 0.01f), w * 0.05f, c)
        leaf(Offset(w * 0.31f, top + h * 0.005f), w * 0.04f, c)
    }
}

private fun DrawScope.leaf(base: Offset, len: Float, color: Color) {
    val p = Path().apply {
        moveTo(base.x, base.y)
        quadraticTo(base.x - len * 0.5f, base.y - len * 0.8f, base.x - len * 0.1f, base.y - len * 1.5f)
        quadraticTo(base.x + len * 0.4f, base.y - len * 0.7f, base.x, base.y)
        close()
    }
    drawPath(p, color)
}

private fun DrawScope.frontBush(c: Offset, r: Float, color: Color) {
    val dark = lerp(color, Color.Black, 0.12f)
    drawCircle(dark, r * 0.78f, c + Offset(-r * 0.6f, r * 0.15f))
    drawCircle(color, r, c)
    drawCircle(color, r * 0.75f, c + Offset(r * 0.8f, r * 0.25f))
    drawCircle(color, r * 0.7f, c + Offset(-r * 0.85f, r * 0.3f))
}

private fun DrawScope.tulip(base: Offset, r: Float, petal: Color) {
    val stem = Color(0xFF3FA650)
    drawLine(stem, base, base + Offset(0f, r * 2.6f), r * 0.22f, StrokeCap.Round)
    leaf(base + Offset(r * 0.1f, r * 2.2f), r * 0.9f, stem)
    val p = Path().apply {
        moveTo(base.x - r, base.y - r * 0.6f)
        lineTo(base.x - r * 0.5f, base.y - r * 0.05f)
        lineTo(base.x, base.y - r * 0.7f)
        lineTo(base.x + r * 0.5f, base.y - r * 0.05f)
        lineTo(base.x + r, base.y - r * 0.6f)
        quadraticTo(base.x + r, base.y + r * 0.6f, base.x, base.y + r * 0.5f)
        quadraticTo(base.x - r, base.y + r * 0.6f, base.x - r, base.y - r * 0.6f)
        close()
    }
    drawPath(p, petal)
}

private fun DrawScope.cloud(c: Offset, r: Float, color: Color) {
    drawCircle(color, r, c)
    drawCircle(color, r * 0.75f, c + Offset(r * 0.95f, r * 0.2f))
    drawCircle(color, r * 0.7f, c + Offset(-r * 0.95f, r * 0.25f))
    drawRoundRect(color, Offset(c.x - r * 1.6f, c.y), Size(r * 3.3f, r * 0.95f), CornerRadius(r * 0.5f))
}

private fun DrawScope.rock(c: Offset, r: Float) {
    val light = Color(0xFFBDBDBD)
    val mid = Color(0xFF9E9E9E)
    val p = Path().apply {
        moveTo(c.x - r, c.y + r * 0.5f)
        lineTo(c.x - r * 0.75f, c.y - r * 0.9f)
        lineTo(c.x - r * 0.1f, c.y - r * 1.6f)
        lineTo(c.x + r * 0.7f, c.y - r * 1.2f)
        lineTo(c.x + r, c.y + r * 0.5f)
        close()
    }
    drawPath(p, light)
    val face = Path().apply {
        moveTo(c.x - r * 0.1f, c.y - r * 1.6f)
        lineTo(c.x + r * 0.7f, c.y - r * 1.2f)
        lineTo(c.x + r, c.y + r * 0.5f)
        lineTo(c.x + r * 0.2f, c.y + r * 0.5f)
        close()
    }
    drawPath(face, mid)
}

/** The intervention garden: bonsai, boulders, raked gravel hill and a stepping stone the Rot stands on. */
data class GardenPalette(
    val skyTop: Color,
    val skyBottom: Color,
    val ground: Color,
    val groundDeep: Color,
    val foliage: Color,
    val foliageDeep: Color,
    val trunk: Color,
    val stone: Color,
    val stoneDark: Color,
    val cloud: Color,
    val night: Boolean,
)

fun gardenFor(theme: String): GardenPalette = when (theme) {
    "Sunrise" -> GardenPalette(Color(0xFFFFA36C), Color(0xFFFFDF9A), Color(0xFF7DBF62), Color(0xFF4F9447), Color(0xFF2FAE5E), Color(0xFF1E8C4A), Color(0xFF7C6A5E), Color(0xFFB9B4B0), Color(0xFF8F8A86), Color(0xFFFFF4E0), false)
    "Twilight" -> GardenPalette(Color(0xFF4B3A8F), Color(0xFFB98BCB), Color(0xFF62508F), Color(0xFF3E3070), Color(0xFF3FA37A), Color(0xFF2B7A5E), Color(0xFF5E5266), Color(0xFFA79FB8), Color(0xFF7D7490), Color(0xFFE6D8F2), true)
    "Cosmic" -> GardenPalette(Color(0xFF0D0F33), Color(0xFF332478), Color(0xFF2E2A66), Color(0xFF18173F), Color(0xFF2E8F78), Color(0xFF1E6B5B), Color(0xFF4F4766), Color(0xFF8C88A8), Color(0xFF66627F), Color(0xFF8C86C9), true)
    "Default" -> GardenPalette(Color(0xFFCFE6F5), Color(0xFFEFF7FB), Color(0xFF9ED39A), Color(0xFF6DB26C), Color(0xFF13B05E), Color(0xFF0C8F49), Color(0xFF6E6A66), Color(0xFFBFBFBF), Color(0xFF969696), Color.White, false)
    else -> GardenPalette(Color(0xFFA2E6EF), Color(0xFFBFEFF2), Color(0xFF6FBE60), Color(0xFF4C9C4A), Color(0xFF11B35F), Color(0xFF0B9149), Color(0xFF6E6A66), Color(0xFFBDBDBD), Color(0xFF959595), Color.White, false)
}

/** [stoneY] is where the Rot's stepping stone sits, as a fraction of height. */
fun DrawScope.drawGarden(p: GardenPalette, stoneY: Float = 0.555f, twinkle: Float = 0f) {
    val w = size.width
    val h = size.height
    drawRect(Brush.verticalGradient(listOf(p.skyTop, p.skyBottom), endY = h * 0.45f))
    if (p.night) {
        for (k in 0 until 20) {
            val x = ((k * 61) % 100) / 100f
            val y = ((k * 29) % 30) / 100f
            drawCircle(Color.White.copy(alpha = 0.5f + 0.5f * ((sin(twinkle * 6.28f + k) + 1f) / 2f)), w * 0.004f, Offset(w * x, h * y))
        }
    }
    cloud(Offset(w * 0.06f, h * 0.11f), w * 0.09f, p.cloud)
    cloud(Offset(w * 0.98f, h * 0.17f), w * 0.08f, p.cloud)
    val horizon = h * 0.43f
    bonsai(p, Offset(w * 0.28f, horizon + h * 0.03f), w)
    boulder(p, Offset(w * 0.86f, horizon + h * 0.02f), w * 0.12f, h * 0.17f)
    boulder(p, Offset(w * 0.98f, horizon + h * 0.075f), w * 0.11f, h * 0.06f)
    frontBush(Offset(w * 0.25f, horizon + h * 0.03f), w * 0.05f, p.foliage)
    frontBush(Offset(w * 0.72f, horizon + h * 0.03f), w * 0.04f, p.foliage)
    val ground = Path().apply {
        moveTo(0f, horizon + h * 0.01f)
        quadraticTo(w * 0.5f, horizon - h * 0.035f, w, horizon + h * 0.015f)
        lineTo(w, h)
        lineTo(0f, h)
        close()
    }
    drawPath(ground, Brush.verticalGradient(listOf(p.ground, lerp(p.ground, p.groundDeep, 0.55f)), startY = horizon - h * 0.04f, endY = h))
    clipPath(ground) {
        val raked = lerp(p.ground, p.groundDeep, 0.35f)
        val center = Offset(w * 0.45f, h * stoneY + h * 0.02f)
        for (k in 1..9) {
            val rx = w * 0.17f * k
            val ry = h * 0.042f * k
            drawOval(raked, Offset(center.x - rx, center.y - ry), Size(rx * 2, ry * 2), style = Stroke(w * 0.004f))
        }
        for (k in 0 until 6) {
            val y = h * (0.7f + k * 0.05f)
            val line = Path().apply {
                moveTo(-w * 0.1f, y)
                quadraticTo(w * 0.6f, y + h * 0.06f, w * 1.1f, y - h * 0.02f)
            }
            drawPath(line, raked.copy(alpha = 0.6f), style = Stroke(w * 0.003f))
        }
    }
    frontBush(Offset(w * 0.02f, h * 0.65f), w * 0.11f, p.foliage)
    flatStone(p, Offset(w * 0.78f, h * 0.775f), w * 0.2f, h * 0.035f)
    flatStone(p, Offset(w * 0.45f, h * stoneY + h * 0.008f), w * 0.24f, h * 0.035f)
}

private fun DrawScope.bonsai(p: GardenPalette, base: Offset, w: Float) {
    val trunk = Path().apply {
        moveTo(base.x - w * 0.05f, base.y)
        cubicTo(base.x - w * 0.02f, base.y - w * 0.25f, base.x - w * 0.12f, base.y - w * 0.4f, base.x - w * 0.02f, base.y - w * 0.55f)
        lineTo(base.x + w * 0.04f, base.y - w * 0.55f)
        cubicTo(base.x - w * 0.04f, base.y - w * 0.4f, base.x + w * 0.06f, base.y - w * 0.22f, base.x + w * 0.05f, base.y)
        close()
    }
    drawPath(trunk, p.trunk)
    listOf(
        Offset(-0.12f, -0.6f) to Offset(0.34f, -0.5f),
        Offset(0.01f, -0.52f) to Offset(0.44f, -0.4f),
        Offset(-0.04f, -0.45f) to Offset(-0.2f, -0.42f),
    ).forEach { (from, to) ->
        drawLine(p.trunk, base + Offset(w * from.x, w * from.y), base + Offset(w * to.x, w * to.y), w * 0.022f, StrokeCap.Round)
    }
    fun pad(c: Offset, rx: Float, ry: Float) {
        val at = base + Offset(w * c.x, w * c.y)
        val n = 5
        fun lumps(color: Color, drop: Float, shrink: Float) {
            for (i in 0..n) {
                val t = i / n.toFloat()
                val x = at.x - w * rx * 0.78f + w * rx * 1.56f * t
                val y = at.y + drop - w * ry * 0.55f * sin(PI.toFloat() * t)
                drawCircle(color, w * ry * (0.62f + 0.22f * sin(PI.toFloat() * t)) * shrink, Offset(x, y))
            }
            drawOval(color, Offset(at.x - w * rx, at.y + drop - w * ry * 0.35f), Size(w * rx * 2, w * ry * 0.9f * shrink))
        }
        lumps(p.foliageDeep, w * ry * 0.35f, 1f)
        lumps(p.foliage, 0f, 0.92f)
    }
    pad(Offset(-0.05f, -0.66f), 0.17f, 0.075f)
    pad(Offset(0.38f, -0.52f), 0.15f, 0.07f)
    pad(Offset(0.09f, -0.5f), 0.1f, 0.05f)
    pad(Offset(-0.18f, -0.44f), 0.07f, 0.04f)
}

private fun DrawScope.boulder(p: GardenPalette, base: Offset, rw: Float, rh: Float) {
    val body = Path().apply {
        moveTo(base.x - rw * 0.55f, base.y)
        lineTo(base.x - rw * 0.6f, base.y - rh * 0.5f)
        lineTo(base.x - rw * 0.25f, base.y - rh)
        lineTo(base.x + rw * 0.25f, base.y - rh * 0.88f)
        lineTo(base.x + rw * 0.55f, base.y - rh * 0.3f)
        lineTo(base.x + rw * 0.5f, base.y)
        close()
    }
    drawPath(body, p.stone)
    val shade = Path().apply {
        moveTo(base.x - rw * 0.05f, base.y - rh * 0.6f)
        lineTo(base.x + rw * 0.25f, base.y - rh * 0.88f)
        lineTo(base.x + rw * 0.55f, base.y - rh * 0.3f)
        lineTo(base.x + rw * 0.5f, base.y)
        lineTo(base.x + rw * 0.05f, base.y)
        close()
    }
    drawPath(shade, p.stoneDark)
    val light = Path().apply {
        moveTo(base.x - rw * 0.6f, base.y - rh * 0.5f)
        lineTo(base.x - rw * 0.25f, base.y - rh)
        lineTo(base.x - rw * 0.05f, base.y - rh * 0.6f)
        lineTo(base.x - rw * 0.3f, base.y - rh * 0.42f)
        close()
    }
    drawPath(light, lerp(p.stone, Color.White, 0.22f))
    drawLine(p.stoneDark, Offset(base.x - rw * 0.35f, base.y - rh * 0.3f), Offset(base.x - rw * 0.05f, base.y - rh * 0.18f), rw * 0.03f)
}

private fun DrawScope.flatStone(p: GardenPalette, c: Offset, rw: Float, rh: Float) {
    val top = Path().apply {
        moveTo(c.x - rw, c.y)
        lineTo(c.x - rw * 0.7f, c.y - rh)
        lineTo(c.x + rw * 0.6f, c.y - rh * 1.1f)
        lineTo(c.x + rw, c.y - rh * 0.1f)
        lineTo(c.x + rw * 0.8f, c.y + rh * 0.9f)
        lineTo(c.x - rw * 0.8f, c.y + rh * 0.9f)
        close()
    }
    drawPath(top, p.stone)
    val side = Path().apply {
        moveTo(c.x - rw, c.y)
        lineTo(c.x - rw * 0.8f, c.y + rh * 0.9f)
        lineTo(c.x + rw * 0.8f, c.y + rh * 0.9f)
        lineTo(c.x + rw, c.y - rh * 0.1f)
        lineTo(c.x + rw * 0.9f, c.y + rh * 0.35f)
        lineTo(c.x - rw * 0.9f, c.y + rh * 0.4f)
        close()
    }
    drawPath(side, p.stoneDark)
    drawOval(Color.Black.copy(alpha = 0.08f), Offset(c.x - rw * 0.55f, c.y - rh * 0.7f), Size(rw * 1.1f, rh * 0.9f))
}

// ─── Cartoon icons. Each draws in a 24-unit box with a dark outline. ────────────────────────

enum class Glyph { Flame, Skull, Phone, Padlock, House, Lock, Calendar, Gear, Moon, Sun, Briefcase, Leaf }

private val Ink = Color(0xFF2A2321)

@Composable
fun CartoonIcon(glyph: Glyph, modifier: Modifier = Modifier, tint: Color? = null, label: String = "") {
    Canvas(modifier) {
        val unit = min(size.width, size.height) / 24f
        withTransform({
            translate((size.width - 24f * unit) / 2f, (size.height - 24f * unit) / 2f)
            scale(unit, unit, Offset.Zero)
        }) { drawGlyph(glyph, tint, label) }
    }
}

private fun DrawScope.outlined(path: Path, fill: Color, width: Float = 1.3f) {
    drawPath(path, fill)
    drawPath(path, Ink, style = Stroke(width, join = StrokeJoin.Round, cap = StrokeCap.Round))
}

private fun rounded(l: Float, t: Float, r: Float, b: Float, radius: Float) = Path().apply {
    addRoundRect(androidx.compose.ui.geometry.RoundRect(l, t, r, b, CornerRadius(radius)))
}

private fun DrawScope.drawGlyph(glyph: Glyph, tint: Color?, label: String) {
    when (glyph) {
        Glyph.Flame -> {
            val outer = Path().apply {
                moveTo(12f, 2f)
                cubicTo(14f, 6f, 19.5f, 8.5f, 19.5f, 14.5f)
                cubicTo(19.5f, 19f, 16f, 22f, 12f, 22f)
                cubicTo(8f, 22f, 4.5f, 19f, 4.5f, 14.8f)
                cubicTo(4.5f, 11.5f, 6.5f, 9.5f, 7.5f, 8f)
                cubicTo(8f, 10f, 9f, 11f, 10f, 11.2f)
                cubicTo(9.5f, 8f, 10.5f, 4.5f, 12f, 2f)
                close()
            }
            drawPath(outer, Brush.verticalGradient(listOf(Color(0xFFFF5A2C), Color(0xFFFF8A1E)), 2f, 22f))
            val inner = Path().apply {
                moveTo(12f, 10f)
                cubicTo(13.5f, 12.5f, 16f, 14f, 16f, 17f)
                cubicTo(16f, 19.5f, 14f, 21f, 12f, 21f)
                cubicTo(10f, 21f, 8f, 19.5f, 8f, 17.2f)
                cubicTo(8f, 15f, 10.5f, 13f, 12f, 10f)
                close()
            }
            drawPath(inner, Brush.verticalGradient(listOf(Color(0xFFFFC93C), Color(0xFFFFF1A8)), 10f, 21f))
        }
        Glyph.Skull -> {
            val bone = Color(0xFFE8E4DF)
            listOf(-1f, 1f).forEach { s ->
                val a = Offset(12f - 8f * s, 20.5f)
                val b = Offset(12f + 8f * s, 15.5f)
                drawLine(Ink, a, b, 3.6f, StrokeCap.Round)
                drawLine(bone, a, b, 2f, StrokeCap.Round)
                listOf(a, b).forEach { e ->
                    drawCircle(Ink, 1.9f, e)
                    drawCircle(bone, 1.2f, e)
                }
            }
            val head = Path().apply {
                moveTo(12f, 2.5f)
                cubicTo(17.5f, 2.5f, 19f, 6f, 19f, 9f)
                cubicTo(19f, 11.5f, 17f, 12.5f, 16f, 13f)
                lineTo(16f, 16f)
                lineTo(8f, 16f)
                lineTo(8f, 13f)
                cubicTo(7f, 12.5f, 5f, 11.5f, 5f, 9f)
                cubicTo(5f, 6f, 6.5f, 2.5f, 12f, 2.5f)
                close()
            }
            outlined(head, bone)
            drawOval(Color(0xFF6E6763), Offset(7.6f, 7.6f), Size(3.2f, 3.4f))
            drawOval(Color(0xFF6E6763), Offset(13.2f, 7.6f), Size(3.2f, 3.4f))
            drawLine(Ink, Offset(10.5f, 14f), Offset(10.5f, 16f), 0.8f)
            drawLine(Ink, Offset(13.5f, 14f), Offset(13.5f, 16f), 0.8f)
        }
        Glyph.Phone -> {
            outlined(rounded(6.5f, 2f, 17.5f, 22f, 2.6f), Color(0xFF9A8DF0))
            drawRoundRect(Brush.verticalGradient(listOf(Color(0xFFBFD4FF), Color(0xFF8FA8FF)), 3.5f, 19.5f), Offset(8.2f, 3.8f), Size(7.6f, 15.6f), CornerRadius(1.4f))
            drawLine(Ink, Offset(10.8f, 20.6f), Offset(13.2f, 20.6f), 0.9f, StrokeCap.Round)
        }
        Glyph.Padlock -> {
            val shackle = Path().apply {
                moveTo(7.5f, 11f)
                lineTo(7.5f, 7.5f)
                cubicTo(7.5f, 4.5f, 9.5f, 2.5f, 12f, 2.5f)
                cubicTo(14.5f, 2.5f, 16.5f, 4.5f, 16.5f, 7.5f)
                lineTo(16.5f, 11f)
            }
            drawPath(shackle, Ink, style = Stroke(3.6f, cap = StrokeCap.Round))
            drawPath(shackle, Color(0xFFC8C8CC), style = Stroke(2f, cap = StrokeCap.Round))
            outlined(rounded(4.5f, 10f, 19.5f, 21.5f, 2.6f), tint ?: Color(0xFFF4A04A))
            drawCircle(Ink, 1.5f, Offset(12f, 15f))
            drawLine(Ink, Offset(12f, 15f), Offset(12f, 18f), 1.3f, StrokeCap.Round)
        }
        Glyph.House -> {
            outlined(rounded(5.5f, 11f, 18.5f, 21.5f, 1f), Color(0xFFFFE2B0))
            val roof = Path().apply {
                moveTo(2.5f, 12.5f)
                lineTo(12f, 3.5f)
                lineTo(21.5f, 12.5f)
                lineTo(19.5f, 14f)
                lineTo(12f, 7f)
                lineTo(4.5f, 14f)
                close()
            }
            outlined(roof, tint ?: Color(0xFFF0554A))
            outlined(rounded(10f, 15f, 14f, 21.5f, 0.8f), Color(0xFFB86B3A))
        }
        Glyph.Lock -> {
            val shackle = Path().apply {
                moveTo(7.5f, 11f)
                lineTo(7.5f, 7.5f)
                cubicTo(7.5f, 4.5f, 9.5f, 2.5f, 12f, 2.5f)
                cubicTo(14.5f, 2.5f, 16.5f, 4.5f, 16.5f, 7.5f)
                lineTo(16.5f, 11f)
            }
            drawPath(shackle, Ink, style = Stroke(3.6f, cap = StrokeCap.Round))
            drawPath(shackle, Color(0xFFD6D6DA), style = Stroke(2f, cap = StrokeCap.Round))
            outlined(rounded(4.5f, 10f, 19.5f, 21.5f, 2.6f), tint ?: Color(0xFFDADADF))
            drawCircle(Ink, 1.4f, Offset(12f, 15f))
            drawLine(Ink, Offset(12f, 15f), Offset(12f, 18f), 1.2f, StrokeCap.Round)
        }
        Glyph.Calendar -> {
            outlined(rounded(3.5f, 4.5f, 20.5f, 21.5f, 2.4f), Color.White)
            drawRoundRect(tint ?: Color(0xFFC9C3E6), Offset(4.1f, 5.1f), Size(15.8f, 4.4f), CornerRadius(1.8f))
            drawLine(Ink, Offset(3.5f, 9.5f), Offset(20.5f, 9.5f), 1.1f)
            listOf(8f, 16f).forEach { x -> drawLine(Ink, Offset(x, 2.8f), Offset(x, 6.4f), 1.6f, StrokeCap.Round) }
            val text = label.ifBlank { "12" }
            drawTinyNumber(text, Offset(12f, 15.6f))
        }
        Glyph.Gear -> {
            val body = Path()
            val teeth = 8
            for (i in 0 until teeth * 2) {
                val a = i * PI.toFloat() / teeth
                val r = if (i % 2 == 0) 10f else 8f
                val a0 = a - 0.18f
                val a1 = a + 0.18f
                if (i == 0) body.moveTo(12f + r * cos(a0), 12f + r * sin(a0)) else body.lineTo(12f + r * cos(a0), 12f + r * sin(a0))
                body.lineTo(12f + r * cos(a1), 12f + r * sin(a1))
            }
            body.close()
            outlined(body, tint ?: Color(0xFFD4D4D8))
            drawCircle(Color.White, 3.6f, Offset(12f, 12f))
            drawCircle(Ink, 3.6f, Offset(12f, 12f), style = Stroke(1.2f))
        }
        Glyph.Moon -> {
            val moon = Path().apply {
                moveTo(15f, 3f)
                cubicTo(8f, 3f, 4f, 8f, 4f, 13f)
                cubicTo(4f, 18f, 8f, 21f, 13f, 21f)
                cubicTo(16.5f, 21f, 19.5f, 19f, 20.5f, 16f)
                cubicTo(14f, 18f, 9f, 13f, 11f, 7.5f)
                cubicTo(11.8f, 5.3f, 13.2f, 3.8f, 15f, 3f)
                close()
            }
            outlined(moon, tint ?: Color(0xFFFFD45C))
        }
        Glyph.Sun -> {
            for (k in 0 until 8) {
                val a = k * PI.toFloat() / 4f
                drawLine(Color(0xFFFFB020), Offset(12f + 7.5f * cos(a), 12f + 7.5f * sin(a)), Offset(12f + 10.5f * cos(a), 12f + 10.5f * sin(a)), 1.8f, StrokeCap.Round)
            }
            drawCircle(tint ?: Color(0xFFFFD45C), 6f, Offset(12f, 12f))
            drawCircle(Ink, 6f, Offset(12f, 12f), style = Stroke(1.2f))
        }
        Glyph.Briefcase -> {
            drawRoundRect(Ink, Offset(8.5f, 4f), Size(7f, 5f), CornerRadius(1.6f), style = Stroke(1.6f))
            outlined(rounded(3f, 7.5f, 21f, 20.5f, 2.4f), tint ?: Color(0xFFB9824F))
            drawLine(Ink, Offset(3f, 13f), Offset(21f, 13f), 1f)
            drawRoundRect(Color(0xFFFFD45C), Offset(10.5f, 11.8f), Size(3f, 2.6f), CornerRadius(0.6f))
        }
        Glyph.Leaf -> {
            val leaf = Path().apply {
                moveTo(4f, 20f)
                cubicTo(4f, 9f, 10f, 4f, 20f, 4f)
                cubicTo(20f, 14f, 15f, 20f, 4f, 20f)
                close()
            }
            outlined(leaf, tint ?: Color(0xFF6CC56A))
            drawLine(Ink, Offset(5f, 19f), Offset(15f, 9f), 1f, StrokeCap.Round)
        }
    }
}

private fun DrawScope.drawTinyNumber(text: String, center: Offset) {
    val digits = text.take(2)
    val width = 3.6f
    val gap = 1f
    val total = digits.length * width + (digits.length - 1) * gap
    var x = center.x - total / 2f
    digits.forEach { ch ->
        sevenSeg(ch, Offset(x, center.y - 3f), width, 6f)
        x += width + gap
    }
}

private fun DrawScope.sevenSeg(ch: Char, at: Offset, w: Float, h: Float) {
    val seg = when (ch) {
        '0' -> "abcdef"; '1' -> "bc"; '2' -> "abged"; '3' -> "abgcd"; '4' -> "fgbc"
        '5' -> "afgcd"; '6' -> "afgedc"; '7' -> "abc"; '8' -> "abcdefg"; '9' -> "abfgcd"; else -> ""
    }
    val c = Color(0xFF6E6763)
    val s = 1.1f
    fun line(a: Offset, b: Offset) = drawLine(c, at + a, at + b, s, StrokeCap.Round)
    if ('a' in seg) line(Offset(0f, 0f), Offset(w, 0f))
    if ('b' in seg) line(Offset(w, 0f), Offset(w, h / 2))
    if ('c' in seg) line(Offset(w, h / 2), Offset(w, h))
    if ('d' in seg) line(Offset(0f, h), Offset(w, h))
    if ('e' in seg) line(Offset(0f, h / 2), Offset(0f, h))
    if ('f' in seg) line(Offset(0f, 0f), Offset(0f, h / 2))
    if ('g' in seg) line(Offset(0f, h / 2), Offset(w, h / 2))
}
