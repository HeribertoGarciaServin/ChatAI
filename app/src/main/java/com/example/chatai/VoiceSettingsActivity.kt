package com.example.chatai

import android.os.Bundle
import android.speech.tts.TextToSpeech
import android.speech.tts.Voice
import android.view.View
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.RadioGroup
import android.widget.SeekBar
import android.widget.Spinner
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import com.google.firebase.auth.FirebaseAuth
import java.util.Locale

class VoiceSettingsActivity : AppCompatActivity() {

    private lateinit var rgLanguage: RadioGroup
    private lateinit var spinnerVoices: Spinner
    private lateinit var seekSpeed: SeekBar
    private lateinit var seekPitch: SeekBar

    private lateinit var tvSpeed: TextView
    private lateinit var tvPitch: TextView
    private lateinit var tvSample: TextView

    private lateinit var btnTest: Button
    private lateinit var btnSave: Button

    private var tts: TextToSpeech? = null
    private var ttsReady = false

    private var idioma = "es-MX"
    private var velocidad = 1.0f
    private var tono = 1.0f

    private var vocesDisponibles = listOf<Voice>()

    private val vocesSeleccionadas =
        mutableMapOf<String, String>()

    private val preferencias by lazy {

        val uid = FirebaseAuth.getInstance()
            .currentUser?.uid ?: "local"

        getSharedPreferences(
            "ChatAI_Voice_$uid",
            MODE_PRIVATE
        )
    }

    override fun onCreate(savedInstanceState: Bundle?) {

        super.onCreate(savedInstanceState)

        setContentView(R.layout.activity_voice_settings)

        val root = findViewById<View>(
            R.id.voiceSettingsRoot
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

        rgLanguage = findViewById(R.id.rgVoiceLanguage)
        spinnerVoices = findViewById(R.id.spinnerVoices)

        seekSpeed = findViewById(R.id.seekSpeed)
        seekPitch = findViewById(R.id.seekPitch)

        tvSpeed = findViewById(R.id.tvSpeed)
        tvPitch = findViewById(R.id.tvPitch)
        tvSample = findViewById(R.id.tvVoiceSample)

        btnTest = findViewById(R.id.btnTestVoice)
        btnSave = findViewById(R.id.btnSaveVoice)

        val btnReset = findViewById<Button>(
            R.id.btnResetVoice
        )

        val btnBack = findViewById<Button>(
            R.id.btnBackVoice
        )

        btnTest.isEnabled = false
        btnSave.isEnabled = false

        cargarConfiguracion()

        configurarControles()

        inicializarTTS()

        btnTest.setOnClickListener {
            reproducirMuestra()
        }

        btnSave.setOnClickListener {
            guardarConfiguracion()
        }

        btnReset.setOnClickListener {
            restablecerConfiguracion()
        }

        btnBack.setOnClickListener {
            finish()
        }
    }

    // Inicializar motor de voz

    private fun inicializarTTS() {

        tts = TextToSpeech(this) { status ->

            if (isDestroyed || isFinishing) {
                return@TextToSpeech
            }

            if (status == TextToSpeech.SUCCESS) {

                ttsReady = true

                cargarVoces()

            } else {

                mostrarMensaje(
                    "No se pudo inicializar el motor de voz"
                )
            }
        }
    }

    // Configurar controles

    private fun configurarControles() {

        rgLanguage.setOnCheckedChangeListener { _, id ->

            recordarSeleccion()

            tts?.stop()

            idioma = if (id == R.id.rbVoiceEnglish) {
                "en-US"
            } else {
                "es-MX"
            }

            actualizarMuestra()

            if (ttsReady) {
                cargarVoces()
            }
        }

        seekSpeed.setOnSeekBarChangeListener(
            object : SeekBar.OnSeekBarChangeListener {

                override fun onProgressChanged(
                    seekBar: SeekBar?,
                    progress: Int,
                    fromUser: Boolean
                ) {

                    velocidad = 0.5f + progress / 100f

                    tvSpeed.text = String.format(
                        Locale.US,
                        "Velocidad: %.2fx",
                        velocidad
                    )
                }

                override fun onStartTrackingTouch(
                    seekBar: SeekBar?
                ) {}

                override fun onStopTrackingTouch(
                    seekBar: SeekBar?
                ) {}
            }
        )

        seekPitch.setOnSeekBarChangeListener(
            object : SeekBar.OnSeekBarChangeListener {

                override fun onProgressChanged(
                    seekBar: SeekBar?,
                    progress: Int,
                    fromUser: Boolean
                ) {

                    tono = 0.5f + progress / 100f

                    tvPitch.text = String.format(
                        Locale.US,
                        "Tono: %.2f",
                        tono
                    )
                }

                override fun onStartTrackingTouch(
                    seekBar: SeekBar?
                ) {}

                override fun onStopTrackingTouch(
                    seekBar: SeekBar?
                ) {}
            }
        )
    }

    // Obtener voces instaladas

    private fun cargarVoces() {

        val locale = Locale.forLanguageTag(idioma)

        val motor = tts ?: return

        val resultado = motor.setLanguage(locale)

        val idiomaDisponible =
            resultado != TextToSpeech.LANG_MISSING_DATA &&
                    resultado != TextToSpeech.LANG_NOT_SUPPORTED

        vocesDisponibles = if (idiomaDisponible) {

            motor.voices
                ?.filter { voz ->

                    voz.locale.language == locale.language &&
                            !voz.isNetworkConnectionRequired &&
                            !voz.features.contains(
                                TextToSpeech.Engine.KEY_FEATURE_NOT_INSTALLED
                            )
                }
                ?.sortedWith(
                    compareByDescending<Voice> {
                        it.locale.country == locale.country
                    }.thenBy {
                        it.name
                    }
                )
                ?: emptyList()

        } else {
            emptyList()
        }

        val nombres = if (vocesDisponibles.isEmpty()) {

            listOf("Voz predeterminada")

        } else {

            vocesDisponibles.mapIndexed { index, voz ->

                "Voz ${index + 1} - " +
                        voz.locale.getDisplayName(Locale("es"))
            }
        }

        val adapter = ArrayAdapter(
            this,
            android.R.layout.simple_spinner_item,
            nombres
        )

        adapter.setDropDownViewResource(
            android.R.layout.simple_spinner_dropdown_item
        )

        spinnerVoices.adapter = adapter

        val vozGuardada = vocesSeleccionadas[idioma]

        val posicion = vocesDisponibles.indexOfFirst {
            it.name == vozGuardada
        }

        spinnerVoices.setSelection(
            if (posicion >= 0) posicion else 0
        )

        spinnerVoices.isEnabled =
            vocesDisponibles.isNotEmpty()

        btnTest.isEnabled = idiomaDisponible
        btnSave.isEnabled = idiomaDisponible

        if (!idiomaDisponible) {

            mostrarMensaje(
                "Instala una voz para este idioma"
            )
        }
    }

    // Recordar voz elegida para cada idioma

    private fun recordarSeleccion() {

        val voz = vocesDisponibles.getOrNull(
            spinnerVoices.selectedItemPosition
        )

        if (voz != null) {
            vocesSeleccionadas[idioma] = voz.name
        }
    }

    // Actualizar mensaje de prueba

    private fun actualizarMuestra() {

        tvSample.text = if (idioma == "es-MX") {

            "Hola, soy ChatAI. Estoy aquí para " +
                    "ayudarte a comunicarte sin barreras."

        } else {

            "Hello, I am ChatAI. I am here to " +
                    "help you communicate without barriers."
        }
    }

    // Reproducir muestra de voz

    private fun reproducirMuestra() {

        if (!ttsReady) {

            mostrarMensaje("La voz no está disponible")

            return
        }

        val motor = tts ?: return

        val resultado = motor.setLanguage(
            Locale.forLanguageTag(idioma)
        )

        if (
            resultado == TextToSpeech.LANG_MISSING_DATA ||
            resultado == TextToSpeech.LANG_NOT_SUPPORTED
        ) {

            mostrarMensaje("Idioma no disponible")

            return
        }

        val voz = vocesDisponibles.getOrNull(
            spinnerVoices.selectedItemPosition
        )

        if (voz != null) {

            if (motor.setVoice(voz) == TextToSpeech.ERROR) {

                mostrarMensaje("No se pudo seleccionar la voz")

                return
            }
        }

        motor.setSpeechRate(velocidad)
        motor.setPitch(tono)

        val reproduccion = motor.speak(
            tvSample.text.toString(),
            TextToSpeech.QUEUE_FLUSH,
            null,
            "ChatAI_Voice_Test"
        )

        if (reproduccion == TextToSpeech.ERROR) {

            mostrarMensaje("No se pudo reproducir la muestra")
        }
    }

    // Guardar configuración

    private fun guardarConfiguracion() {

        recordarSeleccion()

        preferencias.edit()
            .putString("language", idioma)
            .putString(
                "voice_es-MX",
                vocesSeleccionadas["es-MX"] ?: ""
            )
            .putString(
                "voice_en-US",
                vocesSeleccionadas["en-US"] ?: ""
            )
            .putFloat("speed", velocidad)
            .putFloat("pitch", tono)
            .apply()

        mostrarMensaje(
            "Configuración guardada correctamente"
        )

        finish()
    }

    // Cargar configuración guardada

    private fun cargarConfiguracion() {

        idioma = preferencias.getString(
            "language",
            "es-MX"
        ) ?: "es-MX"

        velocidad = preferencias.getFloat(
            "speed",
            1.0f
        ).coerceIn(0.5f, 1.5f)

        tono = preferencias.getFloat(
            "pitch",
            1.0f
        ).coerceIn(0.5f, 1.5f)

        vocesSeleccionadas["es-MX"] =
            preferencias.getString(
                "voice_es-MX",
                ""
            ) ?: ""

        vocesSeleccionadas["en-US"] =
            preferencias.getString(
                "voice_en-US",
                ""
            ) ?: ""

        rgLanguage.check(
            if (idioma == "en-US") {
                R.id.rbVoiceEnglish
            } else {
                R.id.rbVoiceSpanish
            }
        )

        seekSpeed.progress =
            ((velocidad - 0.5f) * 100).toInt()

        seekPitch.progress =
            ((tono - 0.5f) * 100).toInt()

        tvSpeed.text = String.format(
            Locale.US,
            "Velocidad: %.2fx",
            velocidad
        )

        tvPitch.text = String.format(
            Locale.US,
            "Tono: %.2f",
            tono
        )

        actualizarMuestra()
    }

    // Restablecer configuración

    private fun restablecerConfiguracion() {

        tts?.stop()

        rgLanguage.check(R.id.rbVoiceSpanish)

        idioma = "es-MX"
        velocidad = 1.0f
        tono = 1.0f

        vocesSeleccionadas.clear()

        seekSpeed.progress = 50
        seekPitch.progress = 50

        actualizarMuestra()

        if (ttsReady) {
            cargarVoces()
        }

        mostrarMensaje(
            "Configuración restablecida. Presiona Guardar."
        )
    }

    private fun mostrarMensaje(mensaje: String) {

        Toast.makeText(
            this,
            mensaje,
            Toast.LENGTH_SHORT
        ).show()
    }

    override fun onStop() {

        tts?.stop()

        super.onStop()
    }

    override fun onDestroy() {

        ttsReady = false

        tts?.stop()
        tts?.shutdown()

        super.onDestroy()
    }
}
