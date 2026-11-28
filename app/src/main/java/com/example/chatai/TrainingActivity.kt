package com.example.chatai

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Matrix
import android.os.Bundle
import android.os.SystemClock
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.EditText
import android.widget.ProgressBar
import android.widget.Spinner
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
import com.google.firebase.auth.FirebaseAuth
import com.google.mediapipe.tasks.vision.handlandmarker.HandLandmarkerResult
import java.io.File
import java.util.Locale
import java.util.UUID
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors

class TrainingActivity : AppCompatActivity() {

    private lateinit var previewView: PreviewView
    private lateinit var spinnerLanguage: Spinner
    private lateinit var etSignLabel: EditText
    private lateinit var tvStatus: TextView
    private lateinit var tvSampleCount: TextView
    private lateinit var progressTraining: ProgressBar

    private lateinit var btnCapture: Button
    private lateinit var btnStop: Button
    private lateinit var btnExport: Button
    private lateinit var btnBack: Button

    private lateinit var cameraExecutor: ExecutorService

    private var cameraProvider: ProcessCameraProvider? = null
    private var handHelper: HandLandmarkerHelper? = null

    private lateinit var datasetFile: File

    private var capturando = false
    private var muestras = 0

    private val objetivoMuestras = 200

    private var ultimoRegistro = 0L
    private var idiomaCaptura = "LSM"
    private var etiquetaCaptura = ""
    private var sesionCaptura = ""

    private var manoDetectada = false
    private var camaraLista = false

    // Solicitar permiso de cámara
    private val permisoCamara =
        registerForActivityResult(
            ActivityResultContracts.RequestPermission()
        ) { concedido ->

            if (concedido) {
                iniciarCamara()
            } else {
                mostrarMensaje(
                    "Se necesita permiso de cámara"
                )
            }
        }

    // Exportar el archivo CSV
    private val exportarArchivo =
        registerForActivityResult(
            ActivityResultContracts.CreateDocument(
                "text/csv"
            )
        ) { uri ->

            if (uri != null) {

                try {

                    val salida =
                        contentResolver.openOutputStream(uri)
                            ?: error("No se pudo abrir el archivo")

                    salida.use { output ->

                        datasetFile.inputStream().use { input ->
                            input.copyTo(output)
                        }
                    }

                    mostrarMensaje(
                        "Datos exportados correctamente"
                    )

                } catch (e: Exception) {

                    mostrarMensaje(
                        "Error al exportar: ${e.message}"
                    )
                }
            }
        }

    override fun onCreate(savedInstanceState: Bundle?) {

        super.onCreate(savedInstanceState)

        setContentView(R.layout.activity_training)

        val root = findViewById<android.view.View>(
            R.id.trainingRoot
        )

        val paddingLeft = root.paddingLeft
        val paddingTop = root.paddingTop
        val paddingRight = root.paddingRight
        val paddingBottom = root.paddingBottom

        ViewCompat.setOnApplyWindowInsetsListener(root) {
                view, insets ->

            val bars = insets.getInsets(
                WindowInsetsCompat.Type.systemBars()
            )

            view.setPadding(
                paddingLeft + bars.left,
                paddingTop + bars.top,
                paddingRight + bars.right,
                paddingBottom + bars.bottom
            )

            insets
        }

        vincularElementos()
        configurarIdiomas()

        cameraExecutor =
            Executors.newSingleThreadExecutor()

        val uid = FirebaseAuth.getInstance()
            .currentUser?.uid

        if (uid == null) {
            mostrarMensaje("Debes iniciar sesión")
            finish()
            return
        }

        val carpeta = File(
            filesDir,
            "training/$uid"
        )

        carpeta.mkdirs()

        datasetFile = File(
            carpeta,
            "chatai_dataset.csv"
        )

        try {
            crearArchivoCSV()
        } catch (e: Exception) {
            mostrarMensaje("No se pudo crear el CSV")
            finish()
            return
        }

        configurarBotones()

        try {

            handHelper = HandLandmarkerHelper(this)

        } catch (e: Exception) {

            mostrarMensaje(
                "Error al iniciar MediaPipe: ${e.message}"
            )

            finish()
            return
        }

        verificarPermisoCamara()
    }

    private fun vincularElementos() {

        previewView = findViewById(
            R.id.trainingPreview
        )

        spinnerLanguage = findViewById(
            R.id.spinnerTrainingLanguage
        )

        etSignLabel = findViewById(
            R.id.etSignLabel
        )

        tvStatus = findViewById(
            R.id.tvTrainingStatus
        )

        tvSampleCount = findViewById(
            R.id.tvSampleCount
        )

        progressTraining = findViewById(
            R.id.progressTraining
        )

        btnCapture = findViewById(
            R.id.btnCaptureSamples
        )

        btnStop = findViewById(
            R.id.btnStopCapture
        )

        btnExport = findViewById(
            R.id.btnExportDataset
        )

        btnBack = findViewById(
            R.id.btnBackTraining
        )

        progressTraining.max = objetivoMuestras

        btnCapture.isEnabled = false
        btnStop.isEnabled = false
    }

    private fun configurarIdiomas() {

        val idiomas = arrayOf(
            "Lengua de Señas Mexicana (LSM)",
            "American Sign Language (ASL)"
        )

        val adapter = ArrayAdapter(
            this,
            android.R.layout.simple_spinner_item,
            idiomas
        )

        adapter.setDropDownViewResource(
            android.R.layout.simple_spinner_dropdown_item
        )

        spinnerLanguage.adapter = adapter
    }

    private fun configurarBotones() {

        btnCapture.setOnClickListener {
            iniciarCaptura()
        }

        btnStop.setOnClickListener {
            detenerCaptura()
        }

        btnExport.setOnClickListener {

            if (capturando) {
                detenerCaptura()
            }

            exportarArchivo.launch(
                "ChatAI_dataset.csv"
            )
        }

        btnBack.setOnClickListener {
            finish()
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

            permisoCamara.launch(
                Manifest.permission.CAMERA
            )
        }
    }

    private fun iniciarCamara() {

        val providerFuture =
            ProcessCameraProvider.getInstance(this)

        providerFuture.addListener({

            if (isDestroyed || isFinishing) {
                return@addListener
            }

            try {

                val provider = providerFuture.get()

                cameraProvider = provider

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

                    var bitmap: Bitmap? = null
                    var bitmapRotado: Bitmap? = null

                    try {

                        val rotacion =
                            imageProxy.imageInfo.rotationDegrees

                        bitmap = imageProxy.toBitmap()

                        val matrix = Matrix().apply {
                            postRotate(rotacion.toFloat())
                        }

                        bitmapRotado = Bitmap.createBitmap(
                            bitmap,
                            0,
                            0,
                            bitmap.width,
                            bitmap.height,
                            matrix,
                            true
                        )

                        val tiempo =
                            SystemClock.uptimeMillis()

                        val resultado =
                            handHelper?.detectarManos(
                                bitmapRotado,
                                tiempo
                            )

                        if (resultado != null) {

                            runOnUiThread {

                                if (!isDestroyed && !isFinishing) {
                                    procesarResultado(resultado)
                                }
                            }
                        }

                    } catch (e: Exception) {

                        runOnUiThread {

                            if (!isDestroyed && !isFinishing) {

                                if (capturando) {
                                    detenerCaptura()
                                }

                                tvStatus.text =
                                    "Error de detección: ${e.message}"
                            }
                        }

                    } finally {

                        if (bitmapRotado !== bitmap) {
                            bitmapRotado?.recycle()
                        }

                        bitmap?.recycle()

                        imageProxy.close()
                    }
                }

                val selector =
                    if (
                        provider.hasCamera(
                            CameraSelector.DEFAULT_FRONT_CAMERA
                        )
                    ) {
                        CameraSelector.DEFAULT_FRONT_CAMERA
                    } else {
                        CameraSelector.DEFAULT_BACK_CAMERA
                    }

                provider.unbindAll()

                provider.bindToLifecycle(
                    this,
                    selector,
                    preview,
                    imageAnalysis
                )

                camaraLista = true

                btnCapture.isEnabled = true

            } catch (e: Exception) {

                mostrarMensaje(
                    "Error de cámara: ${e.message}"
                )
            }

        }, ContextCompat.getMainExecutor(this))
    }

    private fun procesarResultado(
        resultado: HandLandmarkerResult
    ) {

        val manos = resultado.landmarks()

        manoDetectada = manos.isNotEmpty()

        if (manoDetectada) {

            tvStatus.text =
                "Manos detectadas: ${manos.size}"

            tvStatus.setTextColor(
                android.graphics.Color.rgb(0, 130, 70)
            )

        } else {

            tvStatus.text =
                "Coloca tus manos frente a la cámara"

            tvStatus.setTextColor(
                android.graphics.Color.RED
            )
        }

        if (!capturando || !manoDetectada) {
            return
        }

        val tiempoActual =
            SystemClock.elapsedRealtime()

        // Guardar una muestra cada 200 milisegundos
        if (tiempoActual - ultimoRegistro < 200L) {
            return
        }

        ultimoRegistro = tiempoActual

        guardarMuestra(resultado)
    }

    private fun iniciarCaptura() {

        if (!camaraLista) {

            mostrarMensaje("La cámara no está lista")
            return
        }

        val etiqueta = etSignLabel.text
            .toString()
            .trim()
            .uppercase(Locale.ROOT)

        if (etiqueta.isEmpty()) {

            etSignLabel.error =
                "Escribe una letra o palabra"

            return
        }

        if (!manoDetectada) {

            mostrarMensaje(
                "Primero coloca tu mano frente a la cámara"
            )

            return
        }

        idiomaCaptura =
            if (spinnerLanguage.selectedItemPosition == 0) {
                "LSM"
            } else {
                "ASL"
            }

        etiquetaCaptura = etiqueta

        sesionCaptura = UUID.randomUUID().toString()

        muestras = 0
        ultimoRegistro = 0L
        capturando = true

        progressTraining.progress = 0

        actualizarContador()

        btnCapture.isEnabled = false
        btnStop.isEnabled = true
        btnExport.isEnabled = false

        spinnerLanguage.isEnabled = false
        etSignLabel.isEnabled = false

        mostrarMensaje(
            "Capturando: $etiquetaCaptura"
        )
    }

    private fun detenerCaptura() {

        capturando = false

        btnCapture.isEnabled = camaraLista
        btnStop.isEnabled = false
        btnExport.isEnabled = true

        spinnerLanguage.isEnabled = true
        etSignLabel.isEnabled = true

        mostrarMensaje(
            "Captura finalizada: $muestras muestras"
        )
    }

    private fun crearArchivoCSV() {

        if (datasetFile.exists() &&
            datasetFile.length() > 0
        ) {
            return
        }

        val encabezado = mutableListOf(
            "idioma",
            "etiqueta",
            "sesion",
            "timestamp",
            "numero_manos"
        )

        // 21 puntos por cada una de las dos manos
        for (mano in 1..2) {

            encabezado.add(
                "mano_${mano}_lateralidad"
            )

            for (punto in 0..20) {

                encabezado.add(
                    "mano_${mano}_x$punto"
                )

                encabezado.add(
                    "mano_${mano}_y$punto"
                )

                encabezado.add(
                    "mano_${mano}_z$punto"
                )
            }
        }

        datasetFile.writeText(
            encabezado.joinToString(",") + "\n"
        )
    }

    private fun guardarMuestra(
        resultado: HandLandmarkerResult
    ) {

        if (muestras >= objetivoMuestras) {
            detenerCaptura()
            return
        }

        val manos = resultado.landmarks()

        val lateralidades = resultado.handedness()

        val fila = mutableListOf<String>()

        fila.add(idiomaCaptura)

        fila.add(
            escaparCSV(etiquetaCaptura)
        )

        fila.add(sesionCaptura)

        fila.add(
            System.currentTimeMillis().toString()
        )

        fila.add(manos.size.toString())

        // Guardar las coordenadas de hasta dos manos
        for (indice in 0..1) {

            val puntos = manos.getOrNull(indice)

            val lateralidad =
                lateralidades.getOrNull(indice)
                    ?.firstOrNull()
                    ?.categoryName()
                    ?: "NONE"

            fila.add(lateralidad)

            for (punto in 0..20) {

                val landmark =
                    puntos?.getOrNull(punto)

                fila.add(
                    landmark?.x()?.toString() ?: "0"
                )

                fila.add(
                    landmark?.y()?.toString() ?: "0"
                )

                fila.add(
                    landmark?.z()?.toString() ?: "0"
                )
            }
        }

        try {

            datasetFile.appendText(
                fila.joinToString(",") + "\n"
            )

            muestras++

            actualizarContador()

            if (muestras >= objetivoMuestras) {

                detenerCaptura()

                mostrarMensaje(
                    "¡200 muestras guardadas correctamente!"
                )
            }

        } catch (e: Exception) {

            detenerCaptura()

            mostrarMensaje(
                "Error al guardar: ${e.message}"
            )
        }
    }

    private fun escaparCSV(texto: String): String {

        return "\"" +
                texto.replace("\"", "\"\"") +
                "\""
    }

    private fun actualizarContador() {

        tvSampleCount.text =
            "Muestras: $muestras / $objetivoMuestras"

        progressTraining.progress = muestras
    }

    private fun mostrarMensaje(mensaje: String) {

        Toast.makeText(
            this,
            mensaje,
            Toast.LENGTH_SHORT
        ).show()
    }

    override fun onStop() {

        if (capturando) {
            detenerCaptura()
        }

        super.onStop()
    }

    override fun onDestroy() {

        capturando = false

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