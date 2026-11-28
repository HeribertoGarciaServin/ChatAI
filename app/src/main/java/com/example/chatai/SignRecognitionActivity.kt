package com.example.chatai

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Matrix
import android.os.Bundle
import android.os.SystemClock
import android.widget.Button
import android.widget.RadioGroup
import android.widget.TextView
import android.widget.Toast

import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity

import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView

import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat

import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import android.content.Intent

class SignRecognitionActivity : AppCompatActivity() {

    private lateinit var previewView: PreviewView
    private lateinit var handOverlay: HandOverlayView

    private lateinit var tvDetectionStatus: TextView
    private lateinit var tvSignResult: TextView
    private lateinit var tvSignLanguage: TextView

    private lateinit var rgSignLanguage: RadioGroup

    private lateinit var btnSwitchCamera: Button
    private lateinit var btnBackMain: Button

    private lateinit var cameraExecutor: ExecutorService

    private var handHelper: HandLandmarkerHelper? = null

    private var cameraProvider: ProcessCameraProvider? = null

    private var cameraLens =
        CameraSelector.LENS_FACING_FRONT

    @Volatile
    private var destruida = false

    @Volatile
    private var generacionCamara = 0

    private val solicitarPermisoCamara =
        registerForActivityResult(
            ActivityResultContracts.RequestPermission()
        ) { concedido ->

            if (concedido) {

                iniciarCamara()

            } else {

                tvDetectionStatus.text =
                    "Permiso de cámara denegado"

                Toast.makeText(
                    this,
                    "ChatAI necesita acceso a la cámara",
                    Toast.LENGTH_LONG
                ).show()
            }
        }

    override fun onCreate(savedInstanceState: Bundle?) {

        super.onCreate(savedInstanceState)

        setContentView(
            R.layout.activity_sign_recognition
        )

        val root = findViewById<android.view.View>(
            R.id.signRoot
        )

        ViewCompat.setOnApplyWindowInsetsListener(root) {
                view, insets ->

            val barras = insets.getInsets(
                WindowInsetsCompat.Type.systemBars()
            )

            view.setPadding(
                barras.left,
                barras.top,
                barras.right,
                barras.bottom
            )

            insets
        }

        // Vincular elementos de la interfaz

        previewView = findViewById(R.id.previewView)

        handOverlay = findViewById(R.id.handOverlay)

        tvDetectionStatus =
            findViewById(R.id.tvDetectionStatus)

        tvSignResult =
            findViewById(R.id.tvSignResult)

        tvSignLanguage =
            findViewById(R.id.tvSignLanguage)

        rgSignLanguage =
            findViewById(R.id.rgSignLanguage)

        btnSwitchCamera =
            findViewById(R.id.btnSwitchCamera)

        btnBackMain =
            findViewById(R.id.btnBackMain)

        cameraExecutor =
            Executors.newSingleThreadExecutor()

        btnSwitchCamera.isEnabled = false

        // Seleccionar LSM o ASL

        rgSignLanguage.setOnCheckedChangeListener {
                _, checkedId ->

            when (checkedId) {

                R.id.rbLSM -> {

                    tvSignLanguage.text =
                        "Lengua de Señas Mexicana"

                    tvSignResult.text =
                        "Modelo LSM pendiente de integrar"
                }

                R.id.rbASL -> {

                    tvSignLanguage.text =
                        "American Sign Language"

                    tvSignResult.text =
                        "Modelo ASL pendiente de integrar"
                }
            }
        }

        // Cambiar cámara frontal o trasera

        btnSwitchCamera.setOnClickListener {

            val nuevaCamara =

                if (cameraLens ==
                    CameraSelector.LENS_FACING_FRONT
                ) {

                    CameraSelector.LENS_FACING_BACK

                } else {

                    CameraSelector.LENS_FACING_FRONT
                }

            val selector = CameraSelector.Builder()
                .requireLensFacing(nuevaCamara)
                .build()

            try {

                if (cameraProvider?.hasCamera(selector) == true) {

                    cameraLens = nuevaCamara

                    handOverlay.limpiar()

                    iniciarCamara()

                } else {

                    Toast.makeText(
                        this,
                        "Cámara no disponible",
                        Toast.LENGTH_SHORT
                    ).show()
                }

            } catch (e: Exception) {

                tvDetectionStatus.text =
                    "Error al cambiar cámara"
            }
        }

        // Regresar al menú principal

        btnBackMain.setOnClickListener {
            finish()
        }

        // Inicializar MediaPipe

        inicializarIA()
        val btnOpenTraining = findViewById<Button>(
            R.id.btnOpenTraining
        )

        btnOpenTraining.setOnClickListener {

            val intent = Intent(
                this,
                TrainingActivity::class.java
            )

            startActivity(intent)
        }
    }s

    private fun inicializarIA() {

        tvDetectionStatus.text =
            "Cargando modelo de inteligencia artificial..."

        cameraExecutor.execute {

            try {

                handHelper = HandLandmarkerHelper(
                    applicationContext
                )

                runOnUiThread {

                    if (!destruida) {

                        tvDetectionStatus.text =
                            "Modelo cargado correctamente"

                        verificarPermisoCamara()
                    }
                }

            } catch (e: Exception) {

                runOnUiThread {

                    if (!destruida) {

                        tvDetectionStatus.text =
                            "Error al cargar IA: ${e.message}"
                    }
                }
            }
        }
    }

    private fun verificarPermisoCamara() {

        if (
            ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.CAMERA
            ) == PackageManager.PERMISSION_GRANTED
        ) {

            iniciarCamara()

        } else {

            solicitarPermisoCamara.launch(
                Manifest.permission.CAMERA
            )
        }
    }

    private fun iniciarCamara() {

        if (destruida) return

        val generacion = ++generacionCamara

        val cameraProviderFuture =
            ProcessCameraProvider.getInstance(this)

        cameraProviderFuture.addListener({

            if (
                destruida ||
                generacion != generacionCamara
            ) return@addListener

            try {

                val provider =
                    cameraProviderFuture.get()

                cameraProvider = provider

                var selector = CameraSelector.Builder()
                    .requireLensFacing(cameraLens)
                    .build()

                if (!provider.hasCamera(selector)) {

                    cameraLens =
                        CameraSelector.LENS_FACING_BACK

                    selector = CameraSelector.DEFAULT_BACK_CAMERA
                }

                val frontal =
                    cameraLens ==
                            CameraSelector.LENS_FACING_FRONT

                val preview = Preview.Builder()
                    .build()

                preview.setSurfaceProvider(
                    previewView.surfaceProvider
                )

                val imageAnalysis =
                    ImageAnalysis.Builder()

                        .setBackpressureStrategy(
                            ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST
                        )

                        .setOutputImageFormat(
                            ImageAnalysis.OUTPUT_IMAGE_FORMAT_RGBA_8888
                        )

                        .build()

                imageAnalysis.setAnalyzer(
                    cameraExecutor
                ) { imageProxy ->

                    var bitmapOriginal: Bitmap? = null

                    var bitmapProcesado: Bitmap? = null

                    try {

                        if (
                            destruida ||
                            generacion != generacionCamara
                        ) return@setAnalyzer

                        val original =
                            imageProxy.toBitmap()

                        bitmapOriginal = original

                        val matriz = Matrix()

                        matriz.postRotate(
                            imageProxy.imageInfo
                                .rotationDegrees.toFloat()
                        )

                        // Reflejar imagen de cámara frontal

                        if (frontal) {

                            matriz.postScale(
                                -1f,
                                1f
                            )
                        }

                        val procesado = Bitmap.createBitmap(

                            original,

                            0,
                            0,

                            original.width,
                            original.height,

                            matriz,

                            true
                        )

                        bitmapProcesado = procesado

                        val resultado =
                            handHelper?.detectarManos(

                                procesado,

                                SystemClock.uptimeMillis()

                            ) ?: return@setAnalyzer

                        val ancho = procesado.width
                        val alto = procesado.height

                        val cantidad =
                            resultado.landmarks().size

                        runOnUiThread {

                            if (
                                !destruida &&
                                generacion == generacionCamara
                            ) {

                                handOverlay.actualizarResultados(

                                    resultado,
                                    ancho,
                                    alto
                                )

                                tvDetectionStatus.text =

                                    when (cantidad) {

                                        0 -> "Buscando manos..."

                                        1 -> "1 mano detectada"

                                        else -> "$cantidad manos detectadas"
                                    }
                            }
                        }

                    } catch (e: Exception) {

                        runOnUiThread {

                            if (
                                !destruida &&
                                generacion == generacionCamara
                            ) {

                                handOverlay.limpiar()

                                tvDetectionStatus.text =
                                    "Error de detección: ${e.message}"
                            }
                        }

                    } finally {

                        if (
                            bitmapProcesado != null &&
                            bitmapProcesado !== bitmapOriginal
                        ) {

                            bitmapProcesado.recycle()
                        }

                        bitmapOriginal?.recycle()

                        imageProxy.close()
                    }
                }

                provider.unbindAll()

                provider.bindToLifecycle(

                    this,

                    selector,

                    preview,

                    imageAnalysis
                )

                btnSwitchCamera.isEnabled = true

                tvDetectionStatus.text =
                    "Buscando manos..."

            } catch (e: Exception) {

                tvDetectionStatus.text =
                    "Error de cámara: ${e.message}"

                Toast.makeText(
                    this,
                    "No se pudo iniciar la cámara",
                    Toast.LENGTH_LONG
                ).show()
            }

        }, ContextCompat.getMainExecutor(this))
    }

    override fun onDestroy() {

        destruida = true

        generacionCamara++

        cameraProvider?.unbindAll()

        if (::cameraExecutor.isInitialized) {

            cameraExecutor.execute {

                handHelper?.cerrar()

                handHelper = null
            }

            cameraExecutor.shutdown()
        }

        super.onDestroy()
    }
}