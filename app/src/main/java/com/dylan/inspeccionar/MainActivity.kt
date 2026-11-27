package com.dylan.inspeccionar

import android.Manifest
import android.content.pm.PackageManager
import android.os.Bundle
import android.view.LayoutInflater
import android.widget.EditText
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.camera.core.*
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.*
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors

class MainActivity : AppCompatActivity() {

    private lateinit var previewView: PreviewView
    private lateinit var overlayView: OverlayView
    private lateinit var tvStatus: TextView
    private lateinit var tvHint: TextView
    private lateinit var rvMarcas: RecyclerView

    private lateinit var cameraExecutor: ExecutorService
    private var imageCapture: ImageCapture? = null

    // color de gravedad seleccionado actualmente
    private var colorActual = "#FF3B3B"

    // último punto de láser detectado en vivo (se usa al tocar "Capturar")
    @Volatile private var ultimoPunto: PuntoLaser? = null

    private val marcas = mutableListOf<Mark>()
    private lateinit var adapter: MarksAdapter

    private val permisoCamaraLauncher =
        registerForActivityResult(androidx.activity.result.contract.ActivityResultContracts.RequestPermission()) { concedido ->
            if (concedido) iniciarCamara()
            else {
                tvStatus.text = "Permiso de cámara denegado"
                tvHint.text = "Esta app necesita el permiso de cámara para funcionar. Activalo en Ajustes > Apps > Inspección AR > Permisos."
            }
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        previewView = findViewById(R.id.previewView)
        overlayView = findViewById(R.id.overlayView)
        tvStatus = findViewById(R.id.tvStatus)
        tvHint = findViewById(R.id.tvHint)
        rvMarcas = findViewById(R.id.rvMarcas)

        adapter = MarksAdapter(marcas)
        rvMarcas.layoutManager = LinearLayoutManager(this)
        rvMarcas.adapter = adapter

        findViewById<android.widget.Button>(R.id.btnRojo).setOnClickListener { colorActual = "#FF3B3B" }
        findViewById<android.widget.Button>(R.id.btnAmarillo).setOnClickListener { colorActual = "#FFD23B" }
        findViewById<android.widget.Button>(R.id.btnVerde).setOnClickListener { colorActual = "#3BFF6E" }
        findViewById<android.widget.Button>(R.id.btnCapturar).setOnClickListener { capturarMarca() }

        cameraExecutor = Executors.newSingleThreadExecutor()

        if (ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA)
            == PackageManager.PERMISSION_GRANTED
        ) {
            iniciarCamara()
        } else {
            permisoCamaraLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    /** Etapa 1: dejar la cámara trasera mostrando en vivo. */
    private fun iniciarCamara() {
        val cameraProviderFuture = ProcessCameraProvider.getInstance(this)
        cameraProviderFuture.addListener({
            val cameraProvider = cameraProviderFuture.get()

            val preview = Preview.Builder().build().also {
                it.setSurfaceProvider(previewView.surfaceProvider)
            }

            // Etapa 2: análisis de cada frame para detectar el punto del láser
            val analysis = ImageAnalysis.Builder()
                .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                .build()
            analysis.setAnalyzer(cameraExecutor) { imageProxy ->
                try {
                    val punto = LaserDetector.detectar(imageProxy)
                    ultimoPunto = punto
                    runOnUiThread { overlayView.setPuntoVivo(punto) }
                } finally {
                    imageProxy.close()
                }
            }

            imageCapture = ImageCapture.Builder().build()

            val cameraSelector = CameraSelector.DEFAULT_BACK_CAMERA
            try {
                cameraProvider.unbindAll()
                cameraProvider.bindToLifecycle(
                    this, cameraSelector, preview, analysis, imageCapture
                )
                tvStatus.text = "Cámara activa"
            } catch (e: Exception) {
                tvStatus.text = "Error al iniciar cámara: ${e.message}"
            }
        }, ContextCompat.getMainExecutor(this))
    }

    /** Etapa 2/3: al tocar "Capturar", toma el último punto detectado y pide los datos de la marca. */
    private fun capturarMarca() {
        val punto = ultimoPunto
        if (punto == null) {
            tvStatus.text = "No se detectó el láser — probá en un ambiente más oscuro o acercá el puntero"
            return
        }

        val dialogView = LayoutInflater.from(this).inflate(R.layout.dialog_mark, null)
        val etTitulo = dialogView.findViewById<EditText>(R.id.etTitulo)
        val etDesc = dialogView.findViewById<EditText>(R.id.etDesc)

        AlertDialog.Builder(this)
            .setTitle("Nueva observación")
            .setView(dialogView)
            .setPositiveButton("Guardar") { _, _ ->
                guardarMarca(
                    punto = punto,
                    titulo = etTitulo.text.toString().ifBlank { "Sin título" },
                    descripcion = etDesc.text.toString()
                )
            }
            .setNegativeButton("Cancelar", null)
            .show()
    }

    /** Etapa 3: guarda la foto asociada a la marca y la agrega al registro. */
    private fun guardarMarca(punto: PuntoLaser, titulo: String, descripcion: String) {
        val captura = imageCapture ?: return

        val nombreArchivo = "marca_${System.currentTimeMillis()}.jpg"
        val archivo = File(filesDir, nombreArchivo)
        val outputOptions = ImageCapture.OutputFileOptions.Builder(archivo).build()

        captura.takePicture(
            outputOptions,
            cameraExecutor,
            object : ImageCapture.OnImageSavedCallback {
                override fun onImageSaved(output: ImageCapture.OutputFileResults) {
                    val mark = Mark(
                        x = punto.x, y = punto.y,
                        colorHex = colorActual,
                        titulo = titulo,
                        descripcion = descripcion,
                        fotoPath = archivo.absolutePath
                    )
                    runOnUiThread {
                        marcas.add(mark)
                        overlayView.setMarks(marcas)
                        adapter.refrescar()
                        tvStatus.text = "Marca guardada (${marcas.size} en total) — foto en ${archivo.name}"
                    }
                }

                override fun onError(exception: ImageCaptureException) {
                    runOnUiThread {
                        Toast.makeText(
                            this@MainActivity,
                            "No se pudo guardar la foto: ${exception.message}",
                            Toast.LENGTH_LONG
                        ).show()
                    }
                }
            }
        )
    }

    override fun onDestroy() {
        super.onDestroy()
        cameraExecutor.shutdown()
    }
}
