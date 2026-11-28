package com.example.chatai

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

class ForgotPasswordActivity : AppCompatActivity() {

    private lateinit var auth: FirebaseAuth

    private lateinit var etRecoveryEmail: EditText
    private lateinit var btnSendEmail: Button
    private lateinit var btnBackToLogin: Button
    private lateinit var progressRecovery: ProgressBar
    private lateinit var tvRecoveryMessage: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        setContentView(R.layout.activity_forgot_password)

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

        // Inicializar Firebase Authentication
        auth = FirebaseAuth.getInstance()

        // Configurar los correos en español
        auth.setLanguageCode("es")

        // Vincular los elementos XML
        etRecoveryEmail = findViewById(R.id.etRecoveryEmail)
        btnSendEmail = findViewById(R.id.btnSendEmail)
        btnBackToLogin = findViewById(R.id.btnBackToLogin)
        progressRecovery = findViewById(R.id.progressRecovery)
        tvRecoveryMessage = findViewById(R.id.tvRecoveryMessage)

        // Enviar correo de recuperación
        btnSendEmail.setOnClickListener {
            recuperarPassword()
        }

        // Regresar al inicio de sesión
        btnBackToLogin.setOnClickListener {
            finish()
        }
    }

    private fun recuperarPassword() {

        val email = etRecoveryEmail.text.toString().trim()

        tvRecoveryMessage.visibility = View.GONE

        // Validar correo vacío
        if (email.isEmpty()) {
            etRecoveryEmail.error = "Ingresa tu correo electrónico"
            etRecoveryEmail.requestFocus()
            return
        }

        // Validar formato del correo
        if (!Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
            etRecoveryEmail.error = "Ingresa un correo válido"
            etRecoveryEmail.requestFocus()
            return
        }

        mostrarCarga(true)

        // Enviar enlace de recuperación mediante Firebase
        auth.sendPasswordResetEmail(email)
            .addOnCompleteListener(this) { task ->

                mostrarCarga(false)

                if (task.isSuccessful) {

                    tvRecoveryMessage.text =
                        "Si existe una cuenta asociada a este correo, " +
                                "recibirás un enlace para restablecer tu contraseña. " +
                                "Revisa también la carpeta de correo no deseado."

                    tvRecoveryMessage.visibility = View.VISIBLE

                    Toast.makeText(
                        this,
                        "Solicitud procesada correctamente",
                        Toast.LENGTH_LONG
                    ).show()

                } else {

                    Toast.makeText(
                        this,
                        "No se pudo procesar la solicitud. " +
                                "Verifica tu conexión e inténtalo nuevamente.",
                        Toast.LENGTH_LONG
                    ).show()
                }
            }
    }

    private fun mostrarCarga(cargando: Boolean) {

        progressRecovery.visibility = if (cargando) {
            View.VISIBLE
        } else {
            View.GONE
        }

        btnSendEmail.isEnabled = !cargando
        btnBackToLogin.isEnabled = !cargando
        etRecoveryEmail.isEnabled = !cargando
    }
}
