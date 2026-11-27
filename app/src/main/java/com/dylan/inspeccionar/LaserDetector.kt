package com.dylan.inspeccionar

import androidx.camera.core.ImageProxy
import kotlin.math.max
import kotlin.math.min

/**
 * Punto detectado, normalizado 0f..1f dentro del frame analizado.
 */
data class PuntoLaser(val x: Float, val y: Float)

/**
 * Busca el punto más "rojo y brillante" en un frame YUV_420_888.
 *
 * Idea: en YUV, un píxel rojo saturado tiene luma (Y) alto,
 * crominancia V alta y crominancia U baja. Recorremos un grid
 * reducido (cada `paso` píxeles) para que sea rápido en tiempo real.
 *
 * Esto es una heurística simple (umbral de color), no un modelo entrenado.
 * Funciona mejor en ambientes con poca luz ambiente, como se charló:
 * a pleno sol el láser se puede lavar y dar falsos negativos.
 */
object LaserDetector {

    fun detectar(image: ImageProxy, paso: Int = 4): PuntoLaser? {
        val width = image.width
        val height = image.height

        val yPlane = image.planes[0]
        val uPlane = image.planes[1]
        val vPlane = image.planes[2]

        val yBuffer = yPlane.buffer
        val uBuffer = uPlane.buffer
        val vBuffer = vPlane.buffer

        val yRowStride = yPlane.rowStride
        val yPixelStride = yPlane.pixelStride
        val uvRowStride = uPlane.rowStride
        val uvPixelStride = uPlane.pixelStride

        var bestScore = -1
        var bestX = -1
        var bestY = -1

        var row = 0
        while (row < height) {
            var col = 0
            while (col < width) {
                val yIndex = row * yRowStride + col * yPixelStride
                if (yIndex >= yBuffer.limit()) { col += paso; continue }
                val yVal = yBuffer.get(yIndex).toInt() and 0xFF

                // U y V están sub-muestreados a la mitad de resolución
                val uvRow = row / 2
                val uvCol = col / 2
                val uvIndex = uvRow * uvRowStride + uvCol * uvPixelStride
                if (uvIndex >= uBuffer.limit() || uvIndex >= vBuffer.limit()) { col += paso; continue }

                val uVal = (uBuffer.get(uvIndex).toInt() and 0xFF) - 128
                val vVal = (vBuffer.get(uvIndex).toInt() and 0xFF) - 128

                // rojo saturado: V alto (positivo), U bajo (negativo), luma alto
                val redness = vVal - uVal
                if (yVal > 180 && redness > 60) {
                    val score = redness * 2 + yVal
                    if (score > bestScore) {
                        bestScore = score
                        bestX = col
                        bestY = row
                    }
                }
                col += paso
            }
            row += paso
        }

        if (bestX < 0) return null
        return PuntoLaser(
            x = (bestX.toFloat() / width).coerceIn(0f, 1f),
            y = (bestY.toFloat() / height).coerceIn(0f, 1f)
        )
    }
}
