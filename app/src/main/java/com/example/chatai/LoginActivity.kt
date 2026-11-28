package com.example.chatai

import android.content.Intent
import android.os.Bundle
import android.util.Patterns
import android.view.View
import android.widget.Button
import android.widget.EditText
import android.widget.ProgressBar
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import com.google.firebase.auth.FirebaseAuth

class LoginActivity : AppCompatActivity() {

    private lateinit var auth: FirebaseAuth

    private lateinit var etEmail: EditText
    private lateinit var etPassword: EditText
    private lateinit var btnLogin: Button
    private lateinit var btnRegister: Button
    private lateinit var tvForgotPassword: TextView
    private lateinit var progressBar: ProgressBar

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        setContentView(R.layout.activity_login)

        // Evitar que el contenido quede debajo
        // de las barras del sistema.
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

        // Inicializar Firebase Authentication
        auth = FirebaseAuth.getInstance()

        // Vincular los elementos de la interfaz
        etEmail = findViewById(R.id.etEmail)
        etPassword = findViewById(R.id.etPassword)
        btnLogin = findViewById(R.id.btnLogin)
        btnRegister = findViewById(R.id.btnRegister)
        tvForgotPassword = findViewById(R.id.tvForgotPassword)
        progressBar = findViewById(R.id.progressBar)

        // Comprobar si existe una sesión activa
        if (auth.currentUser != null) {
            abrirMenuPrincipal()
            return
        }

        // Botón de inicio de sesión
        btnLogin.setOnClickListener {
            iniciarSesion()
        }

        // Abrir pantalla de registro
        btnRegister.setOnClickListener {
            val intent = Intent(
                this,
                RegisterActivity::class.java
            )
            startActivity(intent)
        }

        // Abrir pantalla de recuperación
        tvForgotPassword.setOnClickListener {
            val intent = Intent(
                this,
                ForgotPasswordActivity::class.java
            )
            startActivity(intent)
        }
    }

    private fun iniciarSesion() {

        val email = etEmail.text.toString().trim()
        val password = etPassword.text.toString()

        // Validar correo vacío
        if (email.isEmpty()) {
            etEmail.error = "Ingresa tu correo electrónico"
            etEmail.requestFocus()
            return
        }

        // Validar formato del correo
        if (!Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
            etEmail.error = "Ingresa un correo válido"
            etEmail.requestFocus()
            return
        }

        // Validar contraseña vacía
        if (password.isEmpty()) {
            etPassword.error = "Ingresa tu contraseña"
            etPassword.requestFocus()
            return
        }

        // Mostrar indicador de carga
        mostrarCarga(true)

        // Iniciar sesión con Firebase
        auth.signInWithEmailAndPassword(email, password)
            .addOnCompleteListener(this) { task ->

                mostrarCarga(false)

                if (task.isSuccessful) {

                    Toast.makeText(
                        this,
                        "Bienvenido a ChatAI",
                        Toast.LENGTH_SHORT
                    ).show()

                    abrirMenuPrincipal()

                } else {

                    Toast.makeText(
                        this,
                        "No se pudo iniciar sesión. " +
                                "Verifica tus datos y conexión.",
                        Toast.LENGTH_LONG
                    ).show()
                }
            }
    }

    private fun mostrarCarga(cargando: Boolean) {

        progressBar.visibility = if (cargando) {
            View.VISIBLE
        } else {
            View.GONE
        }

        btnLogin.isEnabled = !cargando
        btnRegister.isEnabled = !cargando
        tvForgotPassword.isEnabled = !cargando
        etEmail.isEnabled = !cargando
        etPassword.isEnabled = !cargando
    }

    private fun abrirMenuPrincipal() {

        val intent = Intent(
            this,
            MainActivity::class.java
        )

        intent.flags =
            Intent.FLAG_ACTIVITY_NEW_TASK or
                    Intent.FLAG_ACTIVITY_CLEAR_TASK

        startActivity(intent)
        finish()
    }
}
