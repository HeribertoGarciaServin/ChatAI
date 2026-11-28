
package com.example.chatai

import android.content.res.ColorStateList
import android.graphics.Color
import android.net.Uri
import android.os.Bundle
import android.speech.tts.TextToSpeech
import android.text.Editable
import android.text.TextWatcher
import android.view.View
import android.widget.*
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import com.google.android.material.button.MaterialButton
import com.google.android.material.card.MaterialCardView
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.ListenerRegistration
import java.io.File
import java.util.Locale
import java.util.UUID
import java.util.concurrent.Executors

class GlossaryActivity : AppCompatActivity() {

    private lateinit var uid: String

    private val db = FirebaseFirestore.getInstance()

    private lateinit var etSearch: EditText
    private lateinit var rgFilter: RadioGroup
    private lateinit var containerGlossary: LinearLayout
    private lateinit var tvEmpty: TextView
    private lateinit var progressGlossary: ProgressBar
    private lateinit var btnAddSign: Button

    private var listener: ListenerRegistration? = null

    private var textToSpeech: TextToSpeech? = null
    private var ttsReady = false

    private var guardando = false
    private var videoSeleccionado: Uri? = null
    private var tvVideoSeleccionado: TextView? = null

    private val executor =
        Executors.newSingleThreadExecutor()

    private val registros = mutableListOf<Seña>()

    private val morado = Color.parseColor("#4946BA")
    private val oscuro = Color.parseColor("#191A35")

    data class Seña(
        val id: String = "",
        val palabra: String = "",
        val traduccion: String = "",
        val idioma: String = "LSM",
        val video: String = ""
    )

    private val seleccionarVideo =
        registerForActivityResult(
            ActivityResultContracts.GetContent()
        ) { uri ->

            if (uri != null && tvVideoSeleccionado != null) {

                videoSeleccionado = uri

                tvVideoSeleccionado?.text =
                    "Video seleccionado correctamente"
            }
        }

    private fun coleccion() =
        db.collection("usuarios")
            .document(uid)
            .collection("glosario")

    private fun carpetaVideos(): File {

        return File(
            filesDir,
            "glosario/$uid"
        ).apply {
            mkdirs()
        }
    }

    private fun archivoVideo(nombre: String): File {

        require(nombre.matches(
            Regex("[a-f0-9-]+\\.video")
        ))

        return File(carpetaVideos(), nombre)
    }

    override fun onCreate(savedInstanceState: Bundle?) {

        super.onCreate(savedInstanceState)

        setContentView(R.layout.activity_glossary)

        val usuario =
            FirebaseAuth.getInstance().currentUser

        if (usuario == null) {

            mostrarMensaje("Debes iniciar sesión")

            finish()

            return
        }

        uid = usuario.uid

        val root = findViewById<View>(R.id.main)

        val padding = dp(20)

        ViewCompat.setOnApplyWindowInsetsListener(root) {
                view, insets ->

            val bars = insets.getInsets(
                WindowInsetsCompat.Type.systemBars()
            )

            view.setPadding(
                bars.left + padding,
                bars.top + padding,
                bars.right + padding,
                bars.bottom + padding
            )

            insets
        }

        etSearch = findViewById(R.id.etSearch)

        rgFilter = findViewById(R.id.rgFilter)

        containerGlossary =
            findViewById(R.id.containerGlossary)

        tvEmpty = findViewById(R.id.tvEmpty)

        progressGlossary =
            findViewById(R.id.progressGlossary)

        btnAddSign = findViewById(R.id.btnAddSign)

        btnAddSign.setOnClickListener {

            if (!guardando) {
                mostrarFormulario()
            }
        }

        findViewById<Button>(
            R.id.btnBackGlossary
        ).setOnClickListener {

            finish()
        }

        rgFilter.setOnCheckedChangeListener { _, _ ->

            mostrarRegistros()
        }

        etSearch.addTextChangedListener(
            object : TextWatcher {

                override fun beforeTextChanged(
                    s: CharSequence?,
                    start: Int,
                    count: Int,
                    after: Int
                ) {}

                override fun onTextChanged(
                    s: CharSequence?,
                    start: Int,
                    before: Int,
                    count: Int
                ) {

                    mostrarRegistros()
                }

                override fun afterTextChanged(
                    s: Editable?
                ) {}
            }
        )

        inicializarVoz()
    }

    override fun onStart() {

        super.onStart()

        if (::uid.isInitialized) {
            cargarGlosario()
        }
    }

    // CARGAR REGISTROS DESDE FIREBASE

    private fun cargarGlosario() {

        listener?.remove()

        progressGlossary.visibility = View.VISIBLE

        listener = coleccion()
            .addSnapshotListener { snapshot, error ->

                if (isFinishing || isDestroyed) {
                    return@addSnapshotListener
                }

                progressGlossary.visibility =
                    if (guardando) View.VISIBLE
                    else View.GONE

                if (error != null) {

                    mostrarMensaje(
                        "Error al cargar: ${error.message}"
                    )

                    return@addSnapshotListener
                }

                registros.clear()

                snapshot?.documents?.forEach { doc ->

                    registros.add(
                        Seña(
                            id = doc.id,
                            palabra = doc.getString(
                                "palabra"
                            ).orEmpty(),

                            traduccion = doc.getString(
                                "traduccion"
                            ).orEmpty(),

                            idioma = doc.getString(
                                "idioma"
                            ) ?: "LSM",

                            video = doc.getString(
                                "video"
                            ).orEmpty()
                        )
                    )
                }

                mostrarRegistros()
            }
    }

    // BUSCAR Y FILTRAR REGISTROS

    private fun mostrarRegistros() {

        containerGlossary.removeAllViews()

        val busqueda = etSearch.text
            .toString()
            .trim()

        val filtro = when (
            rgFilter.checkedRadioButtonId
        ) {

            R.id.rbLSM -> "LSM"

            R.id.rbASL -> "ASL"

            else -> "Todos"
        }

        val resultados = registros.filter { seña ->

            val coincideTexto =
                seña.palabra.contains(
                    busqueda,
                    ignoreCase = true
                ) ||
                        seña.traduccion.contains(
                            busqueda,
                            ignoreCase = true
                        )

            val coincideIdioma =
                filtro == "Todos" ||
                        seña.idioma == filtro

            coincideTexto && coincideIdioma

        }.sortedBy {

            it.palabra.lowercase(Locale.ROOT)
        }

        tvEmpty.visibility =
            if (resultados.isEmpty()) {
                View.VISIBLE
            } else {
                View.GONE
            }

        tvEmpty.text =
            if (registros.isEmpty()) {
                "Todavía no tienes señas guardadas"
            } else {
                "No se encontraron resultados"
            }

        resultados.forEach { seña ->

            crearTarjeta(seña)
        }
    }

    // CREAR TARJETA DE CADA SEÑA

    private fun crearTarjeta(seña: Seña) {

        val card = MaterialCardView(this)

        card.radius = dp(14).toFloat()

        card.cardElevation = dp(2).toFloat()

        card.setCardBackgroundColor(Color.WHITE)

        val parametros = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        )

        parametros.bottomMargin = dp(12)

        card.layoutParams = parametros

        val contenido = LinearLayout(this).apply {

            orientation = LinearLayout.VERTICAL

            setPadding(
                dp(16), dp(16),
                dp(16), dp(12)
            )
        }

        val palabra = TextView(this).apply {

            text = seña.palabra

            textSize = 21f

            setTextColor(oscuro)

            setTypeface(
                null,
                android.graphics.Typeface.BOLD
            )
        }

        val traduccion = TextView(this).apply {

            text = seña.traduccion

            textSize = 16f

            setTextColor(Color.DKGRAY)
        }

        val videoDisponible =
            obtenerVideo(seña)?.exists() == true

        val informacion = TextView(this).apply {

            text = seña.idioma + " • " +
                    if (videoDisponible) {
                        "Video disponible"
                    } else {
                        "Sin video en este teléfono"
                    }

            textSize = 13f

            setTextColor(morado)

            setPadding(0, dp(8), 0, dp(8))
        }

        contenido.addView(palabra)

        contenido.addView(traduccion)

        contenido.addView(informacion)

        val fila1 = LinearLayout(this).apply {

            orientation = LinearLayout.HORIZONTAL
        }

        val fila2 = LinearLayout(this).apply {

            orientation = LinearLayout.HORIZONTAL
        }

        val btnVideo = crearBoton("Ver video") {

            reproducirVideo(seña)
        }

        btnVideo.isEnabled = videoDisponible

        fila1.addView(btnVideo)

        fila1.addView(
            crearBoton("Escuchar") {

                elegirTextoVoz(seña)
            }
        )

        fila2.addView(
            crearBoton("Editar") {

                if (!guardando) {
                    mostrarFormulario(seña)
                }
            }
        )

        fila2.addView(
            crearBoton("Eliminar") {

                if (!guardando) {
                    confirmarEliminar(seña)
                }
            }
        )

        contenido.addView(fila1)

        contenido.addView(fila2)

        card.addView(contenido)

        containerGlossary.addView(card)
    }

    private fun crearBoton(
        titulo: String,
        accion: () -> Unit
    ): MaterialButton {

        return MaterialButton(this).apply {

            text = titulo

            isAllCaps = false

            textSize = 12f

            setTextColor(Color.WHITE)

            backgroundTintList =
                ColorStateList.valueOf(morado)

            cornerRadius = dp(10)

            layoutParams =
                LinearLayout.LayoutParams(
                    0,
                    dp(48),
                    1f
                ).apply {

                    setMargins(
                        dp(3), dp(2),
                        dp(3), dp(2)
                    )
                }

            setOnClickListener {

                accion()
            }
        }
    }

    // FORMULARIO PARA AGREGAR O EDITAR

    private fun mostrarFormulario(
        existente: Seña? = null
    ) {

        videoSeleccionado = null

        val formulario = LinearLayout(this).apply {

            orientation = LinearLayout.VERTICAL

            setPadding(
                dp(24), dp(12),
                dp(24), dp(12)
            )
        }

        val etPalabra = EditText(this).apply {

            hint = "Palabra o frase"

            setText(existente?.palabra.orEmpty())
        }

        val etTraduccion = EditText(this).apply {

            hint = "Traducción"

            setText(existente?.traduccion.orEmpty())
        }

        val tituloIdioma = TextView(this).apply {

            text = "Lengua de señas"

            textSize = 16f

            setPadding(0, dp(12), 0, dp(4))
        }

        val spinner = Spinner(this)

        val opciones = arrayOf(
            "LSM",
            "ASL"
        )

        val adapter = ArrayAdapter(
            this,
            android.R.layout.simple_spinner_item,
            opciones
        )

        adapter.setDropDownViewResource(
            android.R.layout.simple_spinner_dropdown_item
        )

        spinner.adapter = adapter

        spinner.setSelection(
            if (existente?.idioma == "ASL") 1
            else 0
        )

        val btnVideo = Button(this).apply {

            text = "Seleccionar video"

            isAllCaps = false
        }

        val estadoVideo = TextView(this).apply {

            text =
                if (existente != null &&
                    obtenerVideo(existente)?.exists() == true
                ) {

                    "Video guardado anteriormente"

                } else {

                    "Ningún video seleccionado"
                }

            textSize = 13f
        }

        tvVideoSeleccionado = estadoVideo

        btnVideo.setOnClickListener {

            seleccionarVideo.launch("video/*")
        }

        formulario.addView(etPalabra)

        formulario.addView(etTraduccion)

        formulario.addView(tituloIdioma)

        formulario.addView(spinner)

        formulario.addView(btnVideo)

        formulario.addView(estadoVideo)

        val scroll = ScrollView(this).apply {

            addView(formulario)
        }

        val dialogo = AlertDialog.Builder(this)

            .setTitle(
                if (existente == null) {
                    "Agregar nueva seña"
                } else {
                    "Editar seña"
                }
            )

            .setView(scroll)

            .setNegativeButton("Cancelar", null)

            .setPositiveButton("Guardar", null)

            .create()

        dialogo.setOnDismissListener {

            tvVideoSeleccionado = null

            videoSeleccionado = null
        }

        dialogo.show()

        dialogo.getButton(
            AlertDialog.BUTTON_POSITIVE
        ).setOnClickListener {

            val palabra = etPalabra.text
                .toString().trim()

            val traduccion = etTraduccion.text
                .toString().trim()

            val idioma =
                spinner.selectedItem.toString()

            if (palabra.isEmpty()) {

                etPalabra.error =
                    "Ingresa una palabra o frase"

                return@setOnClickListener
            }

            if (palabra.length > 500 ||
                traduccion.length > 500
            ) {

                mostrarMensaje(
                    "Máximo 500 caracteres por campo"
                )

                return@setOnClickListener
            }

            val uri = videoSeleccionado

            guardarSeña(
                existente,
                palabra,
                traduccion,
                idioma,
                uri
            )

            dialogo.dismiss()
        }
    }

    // GUARDAR VIDEO Y REGISTRO

    private fun guardarSeña(
        existente: Seña?,
        palabra: String,
        traduccion: String,
        idioma: String,
        uri: Uri?
    ) {

        if (guardando) return

        cambiarCarga(true)

        val documento =
            if (existente == null) {

                coleccion().document()

            } else {

                coleccion().document(existente.id)
            }

        executor.execute {

            val nombreVideo = try {

                if (uri != null) {

                    copiarVideo(uri)

                } else {

                    existente?.video.orEmpty()
                }

            } catch (e: Exception) {

                runOnUiThread {

                    if (!isDestroyed) {

                        cambiarCarga(false)

                        mostrarMensaje(
                            "Error al copiar video: ${e.message}"
                        )
                    }
                }

                return@execute
            }

            val datos = hashMapOf<String, Any>(

                "palabra" to palabra,

                "traduccion" to traduccion,

                "idioma" to idioma,

                "video" to nombreVideo,

                "actualizado" to
                        FieldValue.serverTimestamp()
            )

            documento.set(datos)

                .addOnSuccessListener {

                    if (uri != null &&
                        existente != null &&
                        existente.video != nombreVideo
                    ) {

                        eliminarArchivo(existente.video)
                    }

                    if (!isDestroyed && !isFinishing) {

                        cambiarCarga(false)

                        mostrarMensaje(
                            "Seña guardada correctamente"
                        )
                    }
                }

                .addOnFailureListener { error ->

                    if (uri != null) {

                        eliminarArchivo(nombreVideo)
                    }

                    if (!isDestroyed && !isFinishing) {

                        cambiarCarga(false)

                        mostrarMensaje(
                            "Error al guardar: ${error.message}"
                        )
                    }
                }
        }
    }

    // COPIAR VIDEO AL ALMACENAMIENTO PRIVADO

    private fun copiarVideo(uri: Uri): String {

        val nombre = "${UUID.randomUUID()}.video"

        val destino = archivoVideo(nombre)

        val limite = 50L * 1024 * 1024

        try {

            val entrada =
                contentResolver.openInputStream(uri)
                    ?: error("No se pudo abrir el video")

            entrada.use { input ->

                destino.outputStream().use { output ->

                    val buffer = ByteArray(8192)

                    var total = 0L

                    while (true) {

                        val cantidad = input.read(buffer)

                        if (cantidad == -1) break

                        total += cantidad

                        if (total > limite) {

                            error(
                                "El video supera los 50 MB"
                            )
                        }

                        output.write(
                            buffer,
                            0,
                            cantidad
                        )
                    }

                    if (total == 0L) {

                        error("El archivo está vacío")
                    }
                }
            }

            return nombre

        } catch (e: Exception) {

            destino.delete()

            throw e
        }
    }

    private fun obtenerVideo(seña: Seña): File? {

        if (seña.video.isBlank()) return null

        return runCatching {

            archivoVideo(seña.video)

        }.getOrNull()
    }

    private fun eliminarArchivo(nombre: String) {

        if (nombre.isNotBlank()) {

            runCatching {

                archivoVideo(nombre).delete()
            }
        }
    }

    // REPRODUCIR VIDEO

    private fun reproducirVideo(seña: Seña) {

        val archivo = obtenerVideo(seña)

        if (archivo == null || !archivo.exists()) {

            mostrarMensaje(
                "El video no está disponible en este teléfono"
            )

            return
        }

        textToSpeech?.stop()

        val videoView = VideoView(this)

        videoView.layoutParams =
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                dp(280)
            )

        val controlador = MediaController(this)

        controlador.setAnchorView(videoView)

        videoView.setMediaController(controlador)

        videoView.setVideoPath(archivo.absolutePath)

        videoView.setOnErrorListener { _, _, _ ->

            mostrarMensaje(
                "No se pudo reproducir este formato de video"
            )

            true
        }

        val dialogo = AlertDialog.Builder(this)

            .setTitle(seña.palabra)

            .setView(videoView)

            .setPositiveButton("Cerrar", null)

            .create()

        dialogo.setOnDismissListener {

            videoView.stopPlayback()
        }

        dialogo.show()

        videoView.setOnPreparedListener {

            videoView.start()
        }
    }

    // ELIMINAR REGISTRO

    private fun confirmarEliminar(seña: Seña) {

        AlertDialog.Builder(this)

            .setTitle("Eliminar seña")

            .setMessage(
                "¿Deseas eliminar \"${seña.palabra}\"?"
            )

            .setNegativeButton("Cancelar", null)

            .setPositiveButton("Eliminar") { _, _ ->

                if (!guardando) {

                    cambiarCarga(true)

                    coleccion()
                        .document(seña.id)
                        .delete()

                        .addOnSuccessListener {

                            eliminarArchivo(seña.video)

                            if (!isDestroyed) {

                                cambiarCarga(false)

                                mostrarMensaje(
                                    "Seña eliminada"
                                )
                            }
                        }

                        .addOnFailureListener {

                            if (!isDestroyed) {

                                cambiarCarga(false)

                                mostrarMensaje(
                                    "No se pudo eliminar"
                                )
                            }
                        }
                }
            }

            .show()
    }

    // INICIALIZAR MOTOR DE VOZ

    private fun inicializarVoz() {

        textToSpeech = TextToSpeech(this) { status ->

            if (!isDestroyed && !isFinishing) {

                ttsReady =
                    status == TextToSpeech.SUCCESS
            }
        }
    }

    // ELEGIR PALABRA O TRADUCCIÓN

    private fun elegirTextoVoz(seña: Seña) {

        val textos = listOf(
            seña.palabra,
            seña.traduccion
        ).filter {

            it.isNotBlank()

        }.distinct()

        AlertDialog.Builder(this)

            .setTitle("¿Qué deseas escuchar?")

            .setItems(textos.toTypedArray()) { _, posicion ->

                elegirIdiomaVoz(textos[posicion])
            }

            .setNegativeButton("Cancelar", null)

            .show()
    }

    private fun elegirIdiomaVoz(texto: String) {

        AlertDialog.Builder(this)

            .setTitle("Idioma de reproducción")

            .setItems(
                arrayOf("Español", "Inglés")
            ) { _, posicion ->

                val idioma =
                    if (posicion == 0) "es-MX"
                    else "en-US"

                reproducirVoz(texto, idioma)
            }

            .setNegativeButton("Cancelar", null)

            .show()
    }

    // UTILIZAR VOZ PERSONALIZADA

    private fun reproducirVoz(
        texto: String,
        idioma: String
    ) {

        if (!ttsReady) {

            mostrarMensaje(
                "Motor de voz no disponible"
            )

            return
        }

        val motor = textToSpeech ?: return

        val locale = Locale.forLanguageTag(idioma)

        val resultado = motor.setLanguage(locale)

        if (resultado < 0) {

            mostrarMensaje(
                "Idioma de voz no disponible"
            )

            return
        }

        val preferencias = getSharedPreferences(
            "ChatAI_Voice_$uid",
            MODE_PRIVATE
        )

        val nombreVoz = preferencias.getString(
            "voice_$idioma",
            ""
        )

        val voz = motor.voices?.firstOrNull {

            it.name == nombreVoz &&
                    it.locale.language == locale.language
        }

        if (voz != null) {

            motor.setVoice(voz)
        }

        motor.setSpeechRate(
            preferencias.getFloat(
                "speed",
                1.0f
            ).coerceIn(0.5f, 1.5f)
        )

        motor.setPitch(
            preferencias.getFloat(
                "pitch",
                1.0f
            ).coerceIn(0.5f, 1.5f)
        )

        val estado = motor.speak(

            texto,

            TextToSpeech.QUEUE_FLUSH,

            null,

            "Glossary_${UUID.randomUUID()}"
        )

        if (estado == TextToSpeech.ERROR) {

            mostrarMensaje(
                "No se pudo reproducir el texto"
            )
        }
    }

    // MOSTRAR PROGRESO

    private fun cambiarCarga(cargando: Boolean) {

        guardando = cargando

        progressGlossary.visibility =
            if (cargando) View.VISIBLE
            else View.GONE

        btnAddSign.isEnabled = !cargando
    }

    private fun mostrarMensaje(mensaje: String) {

        Toast.makeText(
            this,
            mensaje,
            Toast.LENGTH_LONG
        ).show()
    }

    private fun dp(valor: Int): Int {

        return (
                valor * resources.displayMetrics.density
                ).toInt()
    }

    override fun onStop() {

        listener?.remove()

        listener = null

        textToSpeech?.stop()

        super.onStop()
    }

    override fun onDestroy() {

        listener?.remove()

        textToSpeech?.stop()

        textToSpeech?.shutdown()

        textToSpeech = null

        executor.shutdown()

        super.onDestroy()
    }
}
