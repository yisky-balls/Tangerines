package com.yifeng.tangerines.widget

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.Typeface
import android.util.TypedValue
import androidx.core.content.res.ResourcesCompat
import com.yifeng.tangerines.R
import java.io.File
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.min

data class RenderedDotText(
    val bitmap: Bitmap,
    val widthDp: Float,
    val heightDp: Float
)

/**
 * Renderizza testo in stile dot-matrix Doto (ROND=0, matrice quadrata) come Bitmap
 * ritagliato esattamente sui bounds reali dei glifi (senza margini vuoti di ascender/descender
 * né letterboxing orizzontale nei widget Glance).
 */
object WidgetDotMatrixRenderer {
    @Volatile
    private var squareDotTypeface: Typeface? = null
    private val cachedSansNormal: Typeface by lazy {
        Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
    }

    fun getTypeface(context: Context): Typeface {
        squareDotTypeface?.let { return it }
        synchronized(this) {
            squareDotTypeface?.let { return it }
            val tf = createTypeface(context)
            squareDotTypeface = tf
            return tf
        }
    }

    @SuppressLint("ResourceType")
    private fun createTypeface(context: Context): Typeface {
        try {
            val cacheFile = File(context.cacheDir, "doto_square.ttf")
            if (!cacheFile.exists() || cacheFile.length() == 0L) {
                context.resources.openRawResource(R.font.doto_variable).use { input ->
                    cacheFile.outputStream().use { output ->
                        input.copyTo(output)
                    }
                }
            }
            val customTf = Typeface.Builder(cacheFile)
                .setFontVariationSettings("'ROND' 0, 'wght' 700")
                .build()
            if (customTf != null) return customTf
        } catch (_: Throwable) {}

        try {
            val resTf = ResourcesCompat.getFont(context, R.font.doto_variable)
            if (resTf != null) return resTf
        } catch (_: Throwable) {}

        try {
            val sysTf = Typeface.create("NDot57All", Typeface.BOLD)
            if (sysTf != null && sysTf != Typeface.DEFAULT) return sysTf
        } catch (_: Throwable) {}

        return Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
    }

    fun renderTextExact(
        context: Context,
        text: String,
        textSizeSp: Float = 24f,
        textColor: Int = 0xFFFFFFFF.toInt(),
        letterSpacing: Float = 0.02f,
        maxWidthDp: Float? = null
    ): RenderedDotText {
        val metrics = context.resources.displayMetrics
        val density = metrics.density.coerceAtLeast(1f)
        val pad = ceil(0.5f * density).toInt().coerceAtLeast(1)

        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = getTypeface(context)
            textSize = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, textSizeSp, metrics)
            color = textColor
            this.letterSpacing = letterSpacing
        }

        val bounds = Rect()
        paint.getTextBounds(text, 0, text.length, bounds)

        if (maxWidthDp != null && maxWidthDp > 8f) {
            val maxPx = (maxWidthDp * density - pad * 2f).coerceAtLeast(8f)
            val measuredW = max(bounds.width().toFloat(), paint.measureText(text))
            if (measuredW > maxPx && measuredW > 0f) {
                val scale = (maxPx / measuredW).coerceIn(0.6f, 1f)
                paint.textSize *= scale
                paint.getTextBounds(text, 0, text.length, bounds)
            }
        }

        val inkWidth = max(bounds.right - bounds.left, 1)
        val inkHeight = max(bounds.bottom - bounds.top, 1)

        val bitmapWidth = (inkWidth + pad * 2).coerceAtLeast(1)
        val bitmapHeight = (inkHeight + pad * 2).coerceAtLeast(1)

        val bitmap = Bitmap.createBitmap(bitmapWidth, bitmapHeight, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)

        val drawX = pad - bounds.left.toFloat()
        val drawY = pad - bounds.top.toFloat()
        canvas.drawText(text, drawX, drawY, paint)

        return RenderedDotText(
            bitmap = bitmap,
            widthDp = bitmapWidth / density,
            heightDp = bitmapHeight / density
        )
    }

    /**
     * Renderizza valore dot-matrix + unità ("1.420" + "kcal") sulla STESSA baseline tipografica
     * in un unico Bitmap ritagliato a filo sinistro, eliminando ogni disallineamento verticale
     * o troncamento tra numero e unità nel widget 2×1 e 4×1.
     */
    fun renderValueWithUnit(
        context: Context,
        valueText: String,
        unitText: String,
        valueSizeSp: Float = 20f,
        unitSizeSp: Float = 10f,
        valueColor: Int = 0xFFFFFFFF.toInt(),
        unitColor: Int = 0xFF8E8E93.toInt(),
        letterSpacing: Float = 0.02f,
        gapDp: Float = 4f,
        maxWidthDp: Float? = null
    ): RenderedDotText {
        val metrics = context.resources.displayMetrics
        val density = metrics.density.coerceAtLeast(1f)
        val pad = ceil(0.5f * density).toInt().coerceAtLeast(1)

        val valuePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = getTypeface(context)
            textSize = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, valueSizeSp, metrics)
            color = valueColor
            this.letterSpacing = letterSpacing
        }
        val unitPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = cachedSansNormal
            textSize = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, unitSizeSp, metrics)
            color = unitColor
        }

        var gapPx = gapDp * density
        val valBounds = Rect()
        val unitBounds = Rect()
        valuePaint.getTextBounds(valueText, 0, valueText.length, valBounds)
        unitPaint.getTextBounds(unitText, 0, unitText.length, unitBounds)

        fun computeTotalInkWidth(): Float {
            val valW = max(valBounds.right - valBounds.left, 1).toFloat()
            val unitW = max(unitBounds.right - unitBounds.left, 1).toFloat()
            return valW + gapPx + unitW
        }

        if (maxWidthDp != null && maxWidthDp > 16f) {
            val maxInkPx = (maxWidthDp * density - pad * 2f).coerceAtLeast(16f)
            val currentW = computeTotalInkWidth()
            if (currentW > maxInkPx && currentW > 0f) {
                val scale = (maxInkPx / currentW).coerceIn(0.62f, 1f)
                valuePaint.textSize *= scale
                unitPaint.textSize *= scale.coerceAtLeast(0.82f)
                gapPx *= scale
                valuePaint.getTextBounds(valueText, 0, valueText.length, valBounds)
                unitPaint.getTextBounds(unitText, 0, unitText.length, unitBounds)
            }
        }

        val valInkW = max(valBounds.right - valBounds.left, 1)
        val unitInkW = max(unitBounds.right - unitBounds.left, 1)
        val topExtent = min(valBounds.top, unitBounds.top)
        val bottomExtent = max(valBounds.bottom, unitBounds.bottom)

        val bitmapWidth = ceil(valInkW + gapPx + unitInkW + pad * 2f).toInt().coerceAtLeast(1)
        val bitmapHeight = max(bottomExtent - topExtent, 1) + pad * 2

        val bitmap = Bitmap.createBitmap(bitmapWidth, bitmapHeight, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)

        val baselineY = pad - topExtent.toFloat()
        val valDrawX = pad - valBounds.left.toFloat()
        val unitDrawX = pad + valInkW + gapPx - unitBounds.left.toFloat()

        canvas.drawText(valueText, valDrawX, baselineY, valuePaint)
        canvas.drawText(unitText, unitDrawX, baselineY, unitPaint)

        return RenderedDotText(
            bitmap = bitmap,
            widthDp = bitmapWidth / density,
            heightDp = bitmapHeight / density
        )
    }

    /**
     * Renderizza valore dot-matrix + target dot-matrix ("1.420" + "/ 2.500") + unità opzionale ("kcal")
     * sulla stessa baseline in un unico Bitmap, mantenendo Doto coerente tra assorbito e target.
     */
    fun renderRatioWithUnit(
        context: Context,
        valueText: String,
        targetText: String,
        unitText: String = "",
        valueSizeSp: Float = 24f,
        targetSizeSp: Float = 15f,
        unitSizeSp: Float = 10.5f,
        valueColor: Int = 0xFFFFFFFF.toInt(),
        targetColor: Int = 0xFF8E8E93.toInt(),
        unitColor: Int = 0xFF8E8E93.toInt(),
        letterSpacing: Float = 0.02f,
        gapDp: Float = 4f,
        maxWidthDp: Float? = null
    ): RenderedDotText {
        val metrics = context.resources.displayMetrics
        val density = metrics.density.coerceAtLeast(1f)
        val pad = ceil(0.5f * density).toInt().coerceAtLeast(1)
        val dotTf = getTypeface(context)

        val valuePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = dotTf
            textSize = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, valueSizeSp, metrics)
            color = valueColor
            this.letterSpacing = letterSpacing
        }
        val targetPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = dotTf
            textSize = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, targetSizeSp, metrics)
            color = targetColor
            this.letterSpacing = letterSpacing
        }
        val unitPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = cachedSansNormal
            textSize = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, unitSizeSp, metrics)
            color = unitColor
        }

        var gapPx = gapDp * density
        val valBounds = Rect()
        val tgtBounds = Rect()
        val unitBounds = Rect()
        val hasUnit = unitText.isNotBlank()

        fun measureBounds() {
            valuePaint.getTextBounds(valueText, 0, valueText.length, valBounds)
            targetPaint.getTextBounds(targetText, 0, targetText.length, tgtBounds)
            if (hasUnit) unitPaint.getTextBounds(unitText, 0, unitText.length, unitBounds)
        }
        measureBounds()

        fun totalWidth(): Float {
            val w1 = max(valBounds.right - valBounds.left, 1).toFloat()
            val w2 = max(tgtBounds.right - tgtBounds.left, 1).toFloat()
            val w3 = if (hasUnit) max(unitBounds.right - unitBounds.left, 1).toFloat() else 0f
            return w1 + gapPx + w2 + if (hasUnit) gapPx + w3 else 0f
        }

        if (maxWidthDp != null && maxWidthDp > 16f) {
            val maxInkPx = (maxWidthDp * density - pad * 2f).coerceAtLeast(16f)
            val curr = totalWidth()
            if (curr > maxInkPx && curr > 0f) {
                val scale = (maxInkPx / curr).coerceIn(0.60f, 1f)
                valuePaint.textSize *= scale
                targetPaint.textSize *= scale
                unitPaint.textSize *= scale.coerceAtLeast(0.82f)
                gapPx *= scale
                measureBounds()
            }
        }

        val w1 = max(valBounds.right - valBounds.left, 1)
        val w2 = max(tgtBounds.right - tgtBounds.left, 1)
        val w3 = if (hasUnit) max(unitBounds.right - unitBounds.left, 1) else 0
        val topExtent = min(
            min(valBounds.top, tgtBounds.top),
            if (hasUnit) unitBounds.top else valBounds.top
        )
        val bottomExtent = max(
            max(valBounds.bottom, tgtBounds.bottom),
            if (hasUnit) unitBounds.bottom else valBounds.bottom
        )

        val bitmapWidth = ceil(w1 + gapPx + w2 + (if (hasUnit) gapPx + w3 else 0f) + pad * 2f).toInt().coerceAtLeast(1)
        val bitmapHeight = max(bottomExtent - topExtent, 1) + pad * 2

        val bitmap = Bitmap.createBitmap(bitmapWidth, bitmapHeight, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)

        val baselineY = pad - topExtent.toFloat()
        val x1 = pad - valBounds.left.toFloat()
        val x2 = pad + w1 + gapPx - tgtBounds.left.toFloat()
        canvas.drawText(valueText, x1, baselineY, valuePaint)
        canvas.drawText(targetText, x2, baselineY, targetPaint)
        if (hasUnit) {
            val x3 = pad + w1 + gapPx + w2 + gapPx - unitBounds.left.toFloat()
            canvas.drawText(unitText, x3, baselineY, unitPaint)
        }

        return RenderedDotText(
            bitmap = bitmap,
            widthDp = bitmapWidth / density,
            heightDp = bitmapHeight / density
        )
    }
}
