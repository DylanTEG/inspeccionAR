package com.dylan.inspeccionar

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.util.AttributeSet
import android.view.View

/**
 * Dibuja un círculo por cada marca guardada, en coordenadas normalizadas,
 * y opcionalmente un círculo "en vivo" mientras se detecta el láser
 * antes de confirmar la captura.
 */
class OverlayView @JvmOverloads constructor(
    context: Context, attrs: AttributeSet? = null
) : View(context, attrs) {

    private val marks = mutableListOf<Mark>()
    private var puntoVivo: PuntoLaser? = null

    private val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 6f
    }
    private val centerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
    }
    private val livePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 4f
        color = Color.WHITE
        alpha = 180
    }

    fun setMarks(nuevas: List<Mark>) {
        marks.clear()
        marks.addAll(nuevas)
        invalidate()
    }

    fun setPuntoVivo(p: PuntoLaser?) {
        puntoVivo = p
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)

        marks.forEach { m ->
            val cx = m.x * width
            val cy = m.y * height
            val color = try { Color.parseColor(m.colorHex) } catch (e: Exception) { Color.RED }
            strokePaint.color = color
            centerPaint.color = color
            canvas.drawCircle(cx, cy, 28f, strokePaint)
            canvas.drawCircle(cx, cy, 4f, centerPaint)
        }

        puntoVivo?.let { p ->
            canvas.drawCircle(p.x * width, p.y * height, 20f, livePaint)
        }
    }
}
