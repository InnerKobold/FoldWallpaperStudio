package com.foldstudio.wallpaper.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.Shader
import com.foldstudio.wallpaper.model.PictureAlignment
import com.foldstudio.wallpaper.model.ScaleMode
import com.foldstudio.wallpaper.model.WallpaperItem
import java.io.File
import java.io.FileOutputStream
import kotlin.math.cos
import kotlin.math.sin

object SampleArtGenerator {

    private const val WIDTH = 1440
    private const val HEIGHT = 1800

    fun ensureSampleWallpapers(context: Context, startOrderIndex: Int = 0): List<WallpaperItem> {
        val dir = File(context.filesDir, "samples").apply { mkdirs() }
        val now = System.currentTimeMillis()

        val specs = listOf(
            SampleSpec(
                id = "sample_neon_horizon",
                fileName = "sample_neon_horizon.jpg",
                title = "Neon Horizon Overdrive",
                coverAlignment = PictureAlignment(
                    horizontalBias = 0.55f,
                    verticalBias = -0.1f,
                    scaleMode = ScaleMode.FILL
                ),
                mainAlignment = PictureAlignment(
                    horizontalBias = 0f,
                    verticalBias = 0f,
                    scaleMode = ScaleMode.FILL
                ),
                drawer = ::drawNeonHorizon
            ),
            SampleSpec(
                id = "sample_alpine_starlight",
                fileName = "sample_alpine_starlight.jpg",
                title = "Alpine Starlight Ridge",
                coverAlignment = PictureAlignment(
                    horizontalBias = -0.35f,
                    verticalBias = -0.65f,
                    scaleMode = ScaleMode.FILL
                ),
                mainAlignment = PictureAlignment(
                    horizontalBias = 0f,
                    verticalBias = 0f,
                    scaleMode = ScaleMode.FILL
                ),
                drawer = ::drawAlpineStarlight
            ),
            SampleSpec(
                id = "sample_arch_rings",
                fileName = "sample_arch_rings.jpg",
                title = "Z Fold Architectural Rings",
                coverAlignment = PictureAlignment(
                    horizontalBias = 0f,
                    verticalBias = 0f,
                    zoom = 1.15f,
                    scaleMode = ScaleMode.FILL
                ),
                mainAlignment = PictureAlignment(
                    horizontalBias = 0f,
                    verticalBias = 0f,
                    scaleMode = ScaleMode.CENTER
                ),
                drawer = ::drawArchitecturalRings
            ),
            SampleSpec(
                id = "sample_emerald_nebula",
                fileName = "sample_emerald_nebula.jpg",
                title = "AMOLED Emerald Nebula",
                coverAlignment = PictureAlignment(
                    horizontalBias = 0.25f,
                    verticalBias = 0.1f,
                    scaleMode = ScaleMode.FILL
                ),
                mainAlignment = PictureAlignment(
                    horizontalBias = 0f,
                    verticalBias = 0f,
                    scaleMode = ScaleMode.FILL
                ),
                drawer = ::drawEmeraldNebula
            )
        )

        return specs.mapIndexed { idx, spec ->
            val outFile = File(dir, spec.fileName)
            if (!outFile.exists() || outFile.length() == 0L) {
                val bmp = Bitmap.createBitmap(WIDTH, HEIGHT, Bitmap.Config.ARGB_8888)
                val canvas = Canvas(bmp)
                spec.drawer(canvas, WIDTH.toFloat(), HEIGHT.toFloat())
                FileOutputStream(outFile).use { fos ->
                    bmp.compress(Bitmap.CompressFormat.JPEG, 92, fos)
                }
                bmp.recycle()
            }
            WallpaperItem(
                id = spec.id,
                uriString = outFile.toURI().toString(),
                title = spec.title,
                addedAtEpochMillis = now + idx,
                orderIndex = startOrderIndex + idx,
                enabled = true,
                separateFoldAlignments = true,
                coverAlignment = spec.coverAlignment,
                mainAlignment = spec.mainAlignment
            )
        }
    }

    private data class SampleSpec(
        val id: String,
        val fileName: String,
        val title: String,
        val coverAlignment: PictureAlignment,
        val mainAlignment: PictureAlignment,
        val drawer: (Canvas, Float, Float) -> Unit
    )

    private fun drawNeonHorizon(canvas: Canvas, w: Float, h: Float) {
        val horizonY = h * 0.56f
        val skyPaint = Paint().apply {
            shader = LinearGradient(
                0f, 0f, 0f, horizonY,
                intArrayOf(
                    Color.rgb(9, 6, 30),
                    Color.rgb(34, 10, 74),
                    Color.rgb(122, 22, 108),
                    Color.rgb(255, 106, 61)
                ),
                floatArrayOf(0f, 0.45f, 0.78f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRect(0f, 0f, w, horizonY, skyPaint)

        // Subtle starfield
        val starPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(180, 255, 245, 255) }
        for (i in 0 until 90) {
            val sx = ((i * 317 + 73) % WIDTH).toFloat()
            val sy = ((i * 193 + 41) % (horizonY * 0.65f).toInt()).toFloat()
            val r = 1.5f + (i % 3)
            canvas.drawCircle(sx, sy, r, starPaint)
        }

        // Off-center synthwave sun (great for testing Cover Screen horizontal alignment!)
        val sunX = w * 0.68f
        val sunY = horizonY - h * 0.08f
        val sunRadius = w * 0.21f
        val haloPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(
                sunX, sunY, sunRadius * 2.1f,
                intArrayOf(Color.argb(160, 255, 160, 64), Color.argb(0, 255, 64, 129)),
                null,
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawCircle(sunX, sunY, sunRadius * 2.1f, haloPaint)

        val sunPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                0f, sunY - sunRadius, 0f, sunY + sunRadius,
                Color.rgb(255, 232, 92),
                Color.rgb(255, 44, 128),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawCircle(sunX, sunY, sunRadius, sunPaint)

        // Retro stripes across lower sun
        val stripePaint = Paint().apply { color = Color.rgb(42, 11, 70) }
        for (s in 0 until 6) {
            val top = sunY + sunRadius * (0.12f + s * 0.14f)
            val thickness = 6f + s * 3.5f
            canvas.drawRect(sunX - sunRadius, top, sunX + sunRadius, top + thickness, stripePaint)
        }

        // Ground & perspective neon grid
        val groundPaint = Paint().apply {
            shader = LinearGradient(
                0f, horizonY, 0f, h,
                Color.rgb(18, 6, 38),
                Color.rgb(5, 2, 14),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRect(0f, horizonY, w, h, groundPaint)

        val gridPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(180, 0, 238, 255)
            strokeWidth = 3f
        }
        val vanishX = sunX
        for (i in -14..14) {
            val bottomX = vanishX + i * (w * 0.14f)
            canvas.drawLine(vanishX, horizonY, bottomX, h, gridPaint)
        }
        for (row in 0..14) {
            val t = row / 14f
            val y = horizonY + (t * t) * (h - horizonY)
            gridPaint.alpha = (80 + t * 175).toInt()
            canvas.drawLine(0f, y, w, y, gridPaint)
        }

        // Glow horizon line
        gridPaint.color = Color.rgb(255, 76, 175)
        gridPaint.strokeWidth = 6f
        canvas.drawLine(0f, horizonY, w, horizonY, gridPaint)
    }

    private fun drawAlpineStarlight(canvas: Canvas, w: Float, h: Float) {
        val bgPaint = Paint().apply {
            shader = LinearGradient(
                0f, 0f, 0f, h,
                intArrayOf(Color.rgb(4, 10, 24), Color.rgb(10, 32, 58), Color.rgb(14, 58, 76)),
                floatArrayOf(0f, 0.55f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRect(0f, 0f, w, h, bgPaint)

        // Aurora ribbon
        val auroraPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                0f, h * 0.12f, w, h * 0.42f,
                intArrayOf(
                    Color.argb(0, 0, 255, 170),
                    Color.argb(110, 40, 255, 190),
                    Color.argb(90, 90, 175, 255),
                    Color.argb(0, 160, 80, 255)
                ),
                null,
                Shader.TileMode.CLAMP
            )
        }
        val auroraPath = Path().apply {
            moveTo(0f, h * 0.28f)
            cubicTo(w * 0.3f, h * 0.14f, w * 0.65f, h * 0.36f, w, h * 0.18f)
            lineTo(w, h * 0.40f)
            cubicTo(w * 0.6f, h * 0.50f, w * 0.3f, h * 0.28f, 0f, h * 0.42f)
            close()
        }
        canvas.drawPath(auroraPath, auroraPaint)

        // Crescent moon in upper-left third
        val moonX = w * 0.32f
        val moonY = h * 0.22f
        val moonR = w * 0.08f
        val moonGlow = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(
                moonX, moonY, moonR * 3.2f,
                intArrayOf(Color.argb(120, 220, 245, 255), Color.argb(0, 220, 245, 255)),
                null,
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawCircle(moonX, moonY, moonR * 3.2f, moonGlow)
        val moonPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(240, 248, 255) }
        canvas.drawCircle(moonX, moonY, moonR, moonPaint)

        // Stars
        val starPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE }
        for (i in 0 until 130) {
            val sx = ((i * 421 + 19) % WIDTH).toFloat()
            val sy = ((i * 257 + 31) % (HEIGHT * 0.58f).toInt()).toFloat()
            starPaint.alpha = 110 + (i % 145)
            canvas.drawCircle(sx, sy, 1.5f + (i % 3), starPaint)
        }

        // Layered mountain ridges
        val ridgeColors = listOf(
            Color.rgb(22, 49, 72) to 0.58f,
            Color.rgb(14, 33, 52) to 0.68f,
            Color.rgb(8, 19, 34) to 0.78f,
            Color.rgb(3, 8, 16) to 0.88f
        )
        ridgeColors.forEachIndexed { layer, (col, baseRatio) ->
            val path = Path().apply {
                moveTo(0f, h)
                lineTo(0f, h * baseRatio)
                val peaks = 5 + layer
                for (p in 1..peaks) {
                    val px = (p.toFloat() / peaks) * w
                    val offset = sin(p * 1.7f + layer * 2.1f) * (h * 0.08f)
                    val py = h * baseRatio - offset
                    lineTo(px, py)
                }
                lineTo(w, h)
                close()
            }
            canvas.drawPath(path, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = col })
        }
    }

    private fun drawArchitecturalRings(canvas: Canvas, w: Float, h: Float) {
        canvas.drawColor(Color.rgb(5, 7, 11))

        val cx = w * 0.5f
        val cy = h * 0.5f
        val glow = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(
                cx, cy, w * 0.55f,
                intArrayOf(Color.argb(95, 0, 210, 255), Color.argb(40, 240, 185, 75), Color.TRANSPARENT),
                null,
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawCircle(cx, cy, w * 0.55f, glow)

        val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
        }
        for (i in 1..11) {
            val radius = w * (0.07f + i * 0.044f)
            strokePaint.strokeWidth = if (i % 3 == 0) 10f else 4f
            strokePaint.color = when (i % 3) {
                0 -> Color.rgb(245, 196, 81)
                1 -> Color.rgb(56, 208, 255)
                else -> Color.argb(140, 185, 220, 255)
            }
            val offsetX = cos(i * 0.65f) * 28f
            val offsetY = sin(i * 0.65f) * 34f
            canvas.drawCircle(cx + offsetX, cy + offsetY, radius, strokePaint)
        }

        // Precision fold-axis hairline
        val axisPaint = Paint().apply {
            color = Color.argb(90, 255, 255, 255)
            strokeWidth = 3f
        }
        canvas.drawLine(cx, h * 0.08f, cx, h * 0.92f, axisPaint)
    }

    private fun drawEmeraldNebula(canvas: Canvas, w: Float, h: Float) {
        canvas.drawColor(Color.BLACK)

        val blobs = listOf(
            Triple(w * 0.35f, h * 0.34f, Color.argb(170, 0, 225, 155)),
            Triple(w * 0.68f, h * 0.52f, Color.argb(165, 14, 165, 233)),
            Triple(w * 0.48f, h * 0.66f, Color.argb(135, 110, 68, 255)),
            Triple(w * 0.56f, h * 0.28f, Color.argb(115, 52, 211, 153))
        )
        blobs.forEachIndexed { idx, (bx, by, col) ->
            val r = w * (0.42f + (idx % 2) * 0.14f)
            val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = RadialGradient(
                    bx, by, r,
                    intArrayOf(col, Color.TRANSPARENT),
                    null,
                    Shader.TileMode.CLAMP
                )
            }
            canvas.drawCircle(bx, by, r, p)
        }

        val ribbonPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 6f
            color = Color.argb(95, 167, 243, 208)
        }
        for (k in 0 until 8) {
            val path = Path().apply {
                val shift = k * 38f
                moveTo(-100f, h * 0.72f - shift)
                cubicTo(w * 0.35f, h * 0.45f + shift, w * 0.65f, h * 0.62f - shift, w + 100f, h * 0.24f + shift)
            }
            canvas.drawPath(path, ribbonPaint)
        }

        val starPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE }
        for (i in 0 until 150) {
            val sx = ((i * 541 + 97) % WIDTH).toFloat()
            val sy = ((i * 389 + 53) % HEIGHT).toFloat()
            starPaint.alpha = 90 + (i % 165)
            canvas.drawCircle(sx, sy, 1.2f + (i % 3), starPaint)
        }
    }
}
