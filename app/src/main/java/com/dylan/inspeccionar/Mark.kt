package com.dylan.inspeccionar

/**
 * Una marca/observación cargada por el usuario.
 * x,y están normalizados (0f..1f) relativos al tamaño del preview de cámara,
 * así el círculo se puede redibujar en cualquier tamaño de pantalla.
 */
data class Mark(
    val x: Float,
    val y: Float,
    val colorHex: String,     // "#FF3B3B" rojo, "#FFD23B" amarillo, "#3BFF6E" verde
    var titulo: String,
    var descripcion: String,
    val fotoPath: String?,    // ruta al archivo guardado en almacenamiento interno de la app
    val fechaHoraMillis: Long = System.currentTimeMillis()
)
