package com.example.chatai

import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.Button
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import com.google.android.material.card.MaterialCardView
import com.google.firebase.auth.FirebaseAuth

class MainActivity : AppCompatActivity() {

    private lateinit var auth: FirebaseAuth

    private lateinit var tvWelcome: TextView
    private lateinit var tvUserEmail: TextView

    private lateinit var cardTranslator: MaterialCardView
    private lateinit var cardCommunication: MaterialCardView
    private lateinit var cardGlossary: MaterialCardView
    private lateinit var cardSettings: MaterialCardView

    private lateinit var btnLogout: Button

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Inicializar Firebase Authentication
        auth = FirebaseAuth.getInstance()

        // Comprobar que exista una sesión activa
        if (auth.currentUser == null) {
            regresarLogin()
            return
        }

        setContentView(R.layout.activity_main)

        // Ajustar las barras del sistema
        val root = findViewById<View>(android.R.id.content)

        ViewCompat.setOnApplyWindowInsetsListener(root) { view, insets ->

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

        // Vincular elementos XML
        tvWelcome = findViewById(R.id.tvWelcome)
        tvUserEmail = findViewById(R.id.tvUserEmail)

        cardTranslator = findViewById(R.id.cardTranslator)
        cardCommunication = findViewById(R.id.cardCommunication)
        cardGlossary = findViewById(R.id.cardGlossary)
        cardSettings = findViewById(R.id.cardSettings)

        btnLogout = findViewById(R.id.btnLogout)

        // Mostrar información del usuario
        mostrarUsuario()

        // Traductor de señas
        cardTranslator.setOnClickListener {

            val intent = Intent(
                this,
                SignRecognitionActivity::class.java
            )

            startActivity(intent)
        }

        // Comunicación por voz y texto
        cardCommunication.setOnClickListener {

            val intent = Intent(
                this,
                CommunicationActivity::class.java
            )

            startActivity(intent)
        }

        // Glosario personal
        cardGlossary.setOnClickListener {

            val intent = Intent(
                this,
                GlossaryActivity::class.java
            )

            startActivity(intent)
        }

        // Configuración de voz
        cardSettings.setOnClickListener {

            val intent = Intent(
                this,
                VoiceSettingsActivity::class.java
            )

            startActivity(intent)
        }

        // Cerrar sesión
        btnLogout.setOnClickListener {
            confirmarCerrarSesion()
        }
    }

    override fun onStart() {
        super.onStart()

        if (auth.currentUser == null && !isFinishing) {
            regresarLogin()
        }
    }

    private fun mostrarUsuario() {

        val usuario = auth.currentUser

        val nombre = usuario?.displayName
            ?.takeIf { it.isNotBlank() }
            ?: "Usuario"

        val correo = usuario?.email ?: ""

        tvWelcome.text = "¡Bienvenido, $nombre!"
        tvUserEmail.text = correo
    }

    private fun confirmarCerrarSesion() {

        AlertDialog.Builder(this)
            .setTitle("Cerrar sesión")
            .setMessage(
                "¿Estás seguro de que deseas cerrar sesión en ChatAI?"
            )
            .setPositiveButton("Cerrar sesión") { _, _ ->

                cerrarSesion()
            }
            .setNegativeButton("Cancelar", null)
            .show()
    }

    private fun cerrarSesion() {

        // Cerrar sesión en Firebase
        auth.signOut()

        Toast.makeText(
            this,
            "Sesión cerrada correctamente",
            Toast.LENGTH_SHORT
        ).show()

        regresarLogin()
    }

    private fun regresarLogin() {

        val intent = Intent(
            this,
            LoginActivity::class.java
        )

        intent.flags =
            Intent.FLAG_ACTIVITY_NEW_TASK or
                    Intent.FLAG_ACTIVITY_CLEAR_TASK

        startActivity(intent)
        finish()
    }
}