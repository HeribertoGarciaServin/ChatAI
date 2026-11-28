
package com.example.chatai

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.view.View
import android.widget.Button
import android.widget.EditText
import android.widget.ProgressBar
import android.widget.RadioGroup
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import com.google.firebase.auth.FirebaseAuth
import com.google.mlkit.common.model.DownloadConditions
import com.google.mlkit.nl.translate.TranslateLanguage
import com.google.mlkit.nl.translate.Translation
import com.google.mlkit.nl.translate.Translator
import com.google.mlkit.nl.translate.TranslatorOptions
import java.util.Locale

class CommunicationActivity : AppCompatActivity() {

    // Controles de la pantalla

    private lateinit var rgLanguage: RadioGroup
    private lateinit var etMessage: EditText
    private lateinit var tvVoiceStatus: TextView

    private lateinit var btnMicrophone: Button
    private lateinit var btnSpeak: Button
    private lateinit var btnTranslate: Button
    private lateinit var btnClear: Button
    private lateinit var btnBack: Button

    private lateinit var progressTranslation: ProgressBar

    // Motor de voz

    private var textToSpeech: TextToSpeech? = null
    private var ttsReady = false

    // Reconocimiento de voz

    private var speechRecognizer: SpeechRecognizer? = null
    private var escuchando = false

    // Traductor

    private var translator: Translator? = null
    private var traduciendo = false

    // Idioma seleccionado

    private var idiomaActual = "es-MX"

    // Preferencias de voz del usuario

    private val preferencias by lazy {

        val uid = FirebaseAuth.getInstance()
            .currentUser?.uid ?: "local"

        getSharedPreferences(
            "ChatAI_Voice_$uid",
            MODE_PRIVATE
        )
    }

    // Solicitud de permiso del micrófono

    private val permisoMicrofono =
        registerForActivityResult(
            ActivityResultContracts.RequestPermission()
        ) { concedido ->

            if (concedido) {

                iniciarReconocimiento()

            } else {

                mostrarMensaje(
                    "Debes permitir el acceso al micrófono"
                )
            }
        }

    override fun onCreate(savedInstanceState: Bundle?) {

        super.onCreate(savedInstanceState)

        setContentView(R.layout.activity_communication)

        // Ajustar pantalla a las barras del sistema

        val root = findViewById<View>(
            android.R.id.content
        )

        ViewCompat.setOnApplyWindowInsetsListener(root) {
                view, insets ->

            val bars = insets.getInsets(
                WindowInsetsCompat.Type.systemBars()
            )

            view.setPadding(
                bars.left,
                bars.top,
                bars.right,
                bars.bottom
            )

            insets
        }

        // Vincular controles

        rgLanguage = findViewById(R.id.rgLanguage)

        etMessage = findViewById(R.id.etMessage)

        tvVoiceStatus = findViewById(R.id.tvVoiceStatus)

        btnMicrophone = findViewById(R.id.btnMicrophone)

        btnSpeak = findViewById(R.id.btnSpeak)

        btnTranslate = findViewById(R.id.btnTranslate)

        btnClear = findViewById(R.id.btnClear)

        btnBack = findViewById(R.id.btnBack)

        progressTranslation = findViewById(
            R.id.progressTranslation
        )

        progressTranslation.visibility = View.GONE

        btnSpeak.isEnabled = false

        // Cargar idioma guardado

        idiomaActual = preferencias.getString(
            "language",
            "es-MX"
        ) ?: "es-MX"

        rgLanguage.check(
            if (idiomaActual == "en-US") {
                R.id.rbEnglish
            } else {
                R.id.rbSpanish
            }
        )

        // Inicializar servicios

        inicializarVoz()

        inicializarReconocimiento()

        // Cambiar idioma

        rgLanguage.setOnCheckedChangeListener { _, id ->

            cancelarReconocimiento()

            textToSpeech?.stop()

            idiomaActual = if (id == R.id.rbEnglish) {

                "en-US"

            } else {

                "es-MX"
            }

            actualizarIdiomaVoz()

            tvVoiceStatus.text = if (
                idiomaActual == "es-MX"
            ) {

                "Idioma seleccionado: Español"

            } else {

                "Idioma seleccionado: English"
            }
        }

        // Botón micrófono

        btnMicrophone.setOnClickListener {

            if (escuchando) {

                speechRecognizer?.stopListening()

                tvVoiceStatus.text = "Procesando voz..."

            } else {

                verificarPermisoMicrofono()
            }
        }

        // Botón reproducir texto

        btnSpeak.setOnClickListener {

            reproducirMensaje()
        }

        // Botón traducir

        btnTranslate.setOnClickListener {

            traducirMensaje()
        }

        // Botón limpiar

        btnClear.setOnClickListener {

            cancelarReconocimiento()

            textToSpeech?.stop()

            etMessage.text.clear()

            tvVoiceStatus.text = "Listo para escuchar"
        }

        // Regresar al menú principal

        btnBack.setOnClickListener {

            finish()
        }
    }

    // =========================================
    // INICIALIZAR MOTOR DE VOZ
    // =========================================

    private fun inicializarVoz() {

        textToSpeech = TextToSpeech(this) { status ->

            if (isDestroyed || isFinishing) {

                return@TextToSpeech
            }

            if (status == TextToSpeech.SUCCESS) {

                ttsReady = true

                btnSpeak.isEnabled =
                    actualizarIdiomaVoz()

            } else {

                mostrarMensaje(
                    "No se pudo inicializar el motor de voz"
                )
            }
        }
    }

    // =========================================
    // ACTUALIZAR IDIOMA DE LA VOZ
    // =========================================

    private fun actualizarIdiomaVoz(): Boolean {

        if (!ttsReady) return false

        val locale = Locale.forLanguageTag(
            idiomaActual
        )

        val resultado = textToSpeech?.setLanguage(
            locale
        )

        if (
            resultado == null ||
            resultado == TextToSpeech.LANG_MISSING_DATA ||
            resultado == TextToSpeech.LANG_NOT_SUPPORTED
        ) {

            btnSpeak.isEnabled = false

            mostrarMensaje(
                "La voz para este idioma no está disponible"
            )

            return false
        }

        aplicarConfiguracionVoz()

        btnSpeak.isEnabled = !traduciendo

        return true
    }

    // =========================================
    // APLICAR CONFIGURACIÓN DE VOZ GUARDADA
    // =========================================

    private fun aplicarConfiguracionVoz() {

        val velocidad = preferencias.getFloat(
            "speed",
            1.0f
        ).coerceIn(0.5f, 1.5f)

        val tono = preferencias.getFloat(
            "pitch",
            1.0f
        ).coerceIn(0.5f, 1.5f)

        val nombreVoz = preferencias.getString(
            "voice_$idiomaActual",
            ""
        )

        val motor = textToSpeech ?: return

        val vozSeleccionada =
            motor.voices?.firstOrNull {

                it.name == nombreVoz &&
                        it.locale.language ==
                        Locale.forLanguageTag(
                            idiomaActual
                        ).language
            }

        if (vozSeleccionada != null) {

            motor.setVoice(vozSeleccionada)
        }

        motor.setSpeechRate(velocidad)

        motor.setPitch(tono)
    }

    // =========================================
    // REPRODUCIR MENSAJE
    // =========================================

    private fun reproducirMensaje() {

        val mensaje = etMessage.text
            .toString()
            .trim()

        if (mensaje.isEmpty()) {

            mostrarMensaje(
                "Escribe o dicta un mensaje primero"
            )

            return
        }

        if (!ttsReady) {

            mostrarMensaje(
                "El motor de voz no está disponible"
            )

            return
        }

        cancelarReconocimiento()

        if (!actualizarIdiomaVoz()) {

            return
        }

        val resultado = textToSpeech?.speak(

            mensaje,

            TextToSpeech.QUEUE_FLUSH,

            null,

            "ChatAI_Message"
        )

        if (resultado == TextToSpeech.SUCCESS) {

            tvVoiceStatus.text =
                "Reproduciendo mensaje"

        } else {

            mostrarMensaje(
                "No se pudo reproducir el mensaje"
            )
        }
    }

    // =========================================
    // VERIFICAR PERMISO DEL MICRÓFONO
    // =========================================

    private fun verificarPermisoMicrofono() {

        val permiso = ContextCompat.checkSelfPermission(

            this,

            Manifest.permission.RECORD_AUDIO
        )

        if (permiso == PackageManager.PERMISSION_GRANTED) {

            iniciarReconocimiento()

        } else {

            permisoMicrofono.launch(
                Manifest.permission.RECORD_AUDIO
            )
        }
    }

    // =========================================
    // INICIALIZAR RECONOCIMIENTO DE VOZ
    // =========================================

    private fun inicializarReconocimiento() {

        if (!SpeechRecognizer.isRecognitionAvailable(this)) {

            btnMicrophone.isEnabled = false

            tvVoiceStatus.text =
                "Reconocimiento de voz no disponible"

            return
        }

        speechRecognizer =
            SpeechRecognizer.createSpeechRecognizer(this)

        speechRecognizer?.setRecognitionListener(

            object : RecognitionListener {

                override fun onReadyForSpeech(
                    params: Bundle?
                ) {

                    escuchando = true

                    tvVoiceStatus.text = "Escuchando..."
                }

                override fun onBeginningOfSpeech() {

                    tvVoiceStatus.text =
                        "Detectando tu voz..."
                }

                override fun onRmsChanged(
                    rmsdB: Float
                ) {}

                override fun onBufferReceived(
                    buffer: ByteArray?
                ) {}

                override fun onEndOfSpeech() {

                    tvVoiceStatus.text =
                        "Procesando mensaje..."
                }

                override fun onError(error: Int) {

                    escuchando = false

                    btnMicrophone.isEnabled =
                        !traduciendo

                    val mensaje = when (error) {

                        SpeechRecognizer.ERROR_AUDIO ->
                            "Error de audio"

                        SpeechRecognizer.ERROR_CLIENT ->
                            "Reconocimiento cancelado"

                        SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS ->
                            "Permiso de micrófono denegado"

                        SpeechRecognizer.ERROR_NETWORK ->
                            "Error de conexión a Internet"

                        SpeechRecognizer.ERROR_NETWORK_TIMEOUT ->
                            "Tiempo de conexión agotado"

                        SpeechRecognizer.ERROR_NO_MATCH ->
                            "No se reconoció ninguna palabra"

                        SpeechRecognizer.ERROR_RECOGNIZER_BUSY ->
                            "El reconocedor está ocupado"

                        SpeechRecognizer.ERROR_SERVER ->
                            "Error del servicio de voz"

                        SpeechRecognizer.ERROR_SPEECH_TIMEOUT ->
                            "No se detectó ninguna voz"

                        else ->
                            "No se pudo reconocer la voz"
                    }

                    tvVoiceStatus.text = mensaje
                }

                override fun onResults(
                    results: Bundle?
                ) {

                    escuchando = false

                    btnMicrophone.isEnabled =
                        !traduciendo

                    val resultados =
                        results?.getStringArrayList(

                            SpeechRecognizer.RESULTS_RECOGNITION
                        )

                    val texto = resultados
                        ?.firstOrNull()
                        .orEmpty()

                    if (texto.isNotBlank()) {

                        etMessage.setText(texto)

                        etMessage.setSelection(
                            etMessage.text.length
                        )

                        tvVoiceStatus.text =
                            "Mensaje reconocido correctamente"

                    } else {

                        tvVoiceStatus.text =
                            "No se reconoció ninguna palabra"
                    }
                }

                override fun onPartialResults(
                    partialResults: Bundle?
                ) {

                    val resultados =
                        partialResults?.getStringArrayList(

                            SpeechRecognizer.RESULTS_RECOGNITION
                        )

                    val texto = resultados
                        ?.firstOrNull()
                        .orEmpty()

                    if (texto.isNotBlank()) {

                        tvVoiceStatus.text =
                            "Escuchando: $texto"
                    }
                }

                override fun onEvent(
                    eventType: Int,
                    params: Bundle?
                ) {}
            }
        )
    }

    // =========================================
    // INICIAR RECONOCIMIENTO DE VOZ
    // =========================================

    private fun iniciarReconocimiento() {

        if (escuchando || traduciendo) return

        val reconocedor = speechRecognizer

        if (reconocedor == null) {

            mostrarMensaje(
                "Reconocimiento de voz no disponible"
            )

            return
        }

        textToSpeech?.stop()

        val intent = Intent(
            RecognizerIntent.ACTION_RECOGNIZE_SPEECH
        )

        intent.putExtra(

            RecognizerIntent.EXTRA_LANGUAGE_MODEL,

            RecognizerIntent.LANGUAGE_MODEL_FREE_FORM
        )

        intent.putExtra(

            RecognizerIntent.EXTRA_LANGUAGE,

            idiomaActual
        )

        intent.putExtra(

            RecognizerIntent.EXTRA_PARTIAL_RESULTS,

            true
        )

        intent.putExtra(

            RecognizerIntent.EXTRA_MAX_RESULTS,

            1
        )

        try {

            escuchando = true

            tvVoiceStatus.text = "Iniciando micrófono..."

            reconocedor.startListening(intent)

        } catch (e: Exception) {

            escuchando = false

            tvVoiceStatus.text = "Error del micrófono"

            mostrarMensaje(
                "No se pudo iniciar el reconocimiento"
            )
        }
    }

    // =========================================
    // CANCELAR RECONOCIMIENTO
    // =========================================

    private fun cancelarReconocimiento() {

        if (escuchando) {

            speechRecognizer?.cancel()
        }

        escuchando = false
    }

    // =========================================
    // TRADUCIR ESPAÑOL E INGLÉS
    // =========================================

    private fun traducirMensaje() {

        if (traduciendo) return

        val mensaje = etMessage.text
            .toString()
            .trim()

        if (mensaje.isEmpty()) {

            mostrarMensaje(
                "Escribe o dicta un mensaje para traducir"
            )

            return
        }

        cancelarReconocimiento()

        textToSpeech?.stop()

        val idiomaOrigen = if (
            idiomaActual == "es-MX"
        ) {

            TranslateLanguage.SPANISH

        } else {

            TranslateLanguage.ENGLISH
        }

        val idiomaDestino = if (
            idiomaActual == "es-MX"
        ) {

            TranslateLanguage.ENGLISH

        } else {

            TranslateLanguage.SPANISH
        }

        val nuevoIdioma = if (
            idiomaActual == "es-MX"
        ) {

            "en-US"

        } else {

            "es-MX"
        }

        translator?.close()

        val opciones = TranslatorOptions.Builder()

            .setSourceLanguage(idiomaOrigen)

            .setTargetLanguage(idiomaDestino)

            .build()

        val traductorActual = Translation.getClient(
            opciones
        )

        translator = traductorActual

        mostrarCarga(true)

        tvVoiceStatus.text =
            "Preparando modelo de traducción..."

        val condiciones = DownloadConditions.Builder()
            .build()

        traductorActual
            .downloadModelIfNeeded(condiciones)

            .addOnSuccessListener {

                if (
                    isDestroyed ||
                    isFinishing ||
                    translator !== traductorActual
                ) {

                    return@addOnSuccessListener
                }

                tvVoiceStatus.text =
                    "Traduciendo mensaje..."

                traductorActual.translate(mensaje)

                    .addOnSuccessListener { traduccion ->

                        if (
                            !isDestroyed &&
                            !isFinishing &&
                            translator === traductorActual
                        ) {

                            etMessage.setText(traduccion)

                            idiomaActual = nuevoIdioma

                            rgLanguage.check(

                                if (
                                    nuevoIdioma == "en-US"
                                ) {

                                    R.id.rbEnglish

                                } else {

                                    R.id.rbSpanish
                                }
                            )

                            mostrarCarga(false)

                            actualizarIdiomaVoz()

                            tvVoiceStatus.text =
                                "Traducción completada"

                            mostrarMensaje(
                                "Mensaje traducido correctamente"
                            )
                        }
                    }

                    .addOnFailureListener { error ->

                        if (
                            !isDestroyed &&
                            !isFinishing &&
                            translator === traductorActual
                        ) {

                            mostrarCarga(false)

                            tvVoiceStatus.text =
                                "Error de traducción"

                            mostrarMensaje(
                                "Error: ${error.localizedMessage}"
                            )
                        }
                    }
            }

            .addOnFailureListener {

                if (
                    !isDestroyed &&
                    !isFinishing &&
                    translator === traductorActual
                ) {

                    mostrarCarga(false)

                    tvVoiceStatus.text =
                        "No se pudo descargar el modelo"

                    mostrarMensaje(
                        "Verifica tu conexión a Internet"
                    )
                }
            }
    }

    // =========================================
    // MOSTRAR PROGRESO DE TRADUCCIÓN
    // =========================================

    private fun mostrarCarga(cargando: Boolean) {

        traduciendo = cargando

        progressTranslation.visibility = if (cargando) {

            View.VISIBLE

        } else {

            View.GONE
        }

        btnTranslate.isEnabled = !cargando

        btnSpeak.isEnabled =
            !cargando && ttsReady

        btnMicrophone.isEnabled =
            !cargando && speechRecognizer != null

        btnClear.isEnabled = !cargando

        etMessage.isEnabled = !cargando

        findViewById<View>(
            R.id.rbSpanish
        ).isEnabled = !cargando

        findViewById<View>(
            R.id.rbEnglish
        ).isEnabled = !cargando
    }

    // =========================================
    // MOSTRAR MENSAJES
    // =========================================

    private fun mostrarMensaje(mensaje: String) {

        Toast.makeText(

            this,

            mensaje,

            Toast.LENGTH_SHORT

        ).show()
    }

    // =========================================
    // ACTUALIZAR PREFERENCIAS AL REGRESAR
    // =========================================

    override fun onResume() {

        super.onResume()

        if (ttsReady && !traduciendo) {

            actualizarIdiomaVoz()
        }
    }

    // =========================================
    // DETENER SERVICIOS AL SALIR
    // =========================================

    override fun onStop() {

        cancelarReconocimiento()

        textToSpeech?.stop()

        super.onStop()
    }

    // =========================================
    // LIBERAR RECURSOS
    // =========================================

    override fun onDestroy() {

        ttsReady = false

        speechRecognizer?.cancel()

        speechRecognizer?.destroy()

        speechRecognizer = null

        textToSpeech?.stop()

        textToSpeech?.shutdown()

        textToSpeech = null

        translator?.close()

        translator = null

        super.onDestroy()
    }
}
