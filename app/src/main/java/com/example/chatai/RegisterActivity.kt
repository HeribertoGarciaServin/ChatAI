package com.example.chatai

import android.content.Intent
import android.os.Bundle
import android.util.Patterns
import android.view.View
import android.widget.Button
import android.widget.EditText
import android.widget.ProgressBar
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthUserCollisionException
import com.google.firebase.auth.FirebaseAuthWeakPasswordException
import com.google.firebase.auth.UserProfileChangeRequest

class RegisterActivity : AppCompatActivity() {

    private lateinit var auth: FirebaseAuth

    private lateinit var etName: EditText
    private lateinit var etEmail: EditText
    private lateinit var etPassword: EditText
    private lateinit var etConfirmPassword: EditText

    private lateinit var btnCreateAccount: Button
    private lateinit var btnBackLogin: Button
    private lateinit var progressRegister: ProgressBar

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        setContentView(R.layout.activity_register)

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

        // Inicializar Firebase
        auth = FirebaseAuth.getInstance()

        // Vincular elementos XML
        etName = findViewById(R.id.etName)
        etEmail = findViewById(R.id.etRegisterEmail)
        etPassword = findViewById(R.id.etRegisterPassword)
        etConfirmPassword = findViewById(R.id.etConfirmPassword)

        btnCreateAccount = findViewById(R.id.btnCreateAccount)
        btnBackLogin = findViewById(R.id.btnBackLogin)
        progressRegister = findViewById(R.id.progressRegister)

        // Registrar usuario
        btnCreateAccount.setOnClickListener {
            registrarUsuario()
        }

        // Regresar al inicio de sesión
        btnBackLogin.setOnClickListener {
            finish()
        }
    }

    private fun registrarUsuario() {

        val nombre = etName.text.toString().trim()
        val email = etEmail.text.toString().trim()
        val password = etPassword.text.toString()
        val confirmPassword = etConfirmPassword.text.toString()

        // Validar nombre
        if (nombre.isEmpty()) {
            etName.error = "Ingresa tu nombre completo"
            etName.requestFocus()
            return
        }

        // Validar correo
        if (email.isEmpty()) {
            etEmail.error = "Ingresa tu correo electrónico"
            etEmail.requestFocus()
            return
        }

        if (!Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
            etEmail.error = "Ingresa un correo válido"
            etEmail.requestFocus()
            return
        }

        // Validar contraseña
        if (password.isEmpty()) {
            etPassword.error = "Ingresa una contraseña"
            etPassword.requestFocus()
            return
        }

        if (password.length < 6) {
            etPassword.error = "Mínimo 6 caracteres"
            etPassword.requestFocus()
            return
        }

        // Confirmar contraseña
        if (password != confirmPassword) {
            etConfirmPassword.error = "Las contraseñas no coinciden"
            etConfirmPassword.requestFocus()
            return
        }

        mostrarCarga(true)

        // Crear cuenta en Firebase Authentication
        auth.createUserWithEmailAndPassword(email, password)
            .addOnCompleteListener(this) { task ->

                if (task.isSuccessful) {

                    val usuario = task.result?.user

                    if (usuario != null) {

                        // Guardar el nombre en el perfil
                        val perfil = UserProfileChangeRequest.Builder()
                            .setDisplayName(nombre)
                            .build()

                        usuario.updateProfile(perfil)
                            .addOnCompleteListener(this) { profileTask ->

                                mostrarCarga(false)

                                if (profileTask.isSuccessful) {

                                    Toast.makeText(
                                        this,
                                        "Cuenta creada correctamente",
                                        Toast.LENGTH_LONG
                                    ).show()

                                } else {

                                    Toast.makeText(
                                        this,
                                        "Cuenta creada, pero no se pudo guardar el nombre",
                                        Toast.LENGTH_LONG
                                    ).show()
                                }

                                regresarLogin()
                            }

                    } else {

                        mostrarCarga(false)

                        Toast.makeText(
                            this,
                            "No se pudo recuperar el usuario",
                            Toast.LENGTH_LONG
                        ).show()
                    }

                } else {

                    mostrarCarga(false)

                    val mensaje = when (task.exception) {

                        is FirebaseAuthUserCollisionException ->
                            "Este correo ya está registrado"

                        is FirebaseAuthWeakPasswordException ->
                            "La contraseña no cumple los requisitos de seguridad"

                        else ->
                            "No se pudo crear la cuenta. Verifica tus datos y conexión."
                    }

                    Toast.makeText(
                        this,
                        mensaje,
                        Toast.LENGTH_LONG
                    ).show()
                }
            }
    }

    private fun mostrarCarga(cargando: Boolean) {

        progressRegister.visibility = if (cargando) {
            View.VISIBLE
        } else {
            View.GONE
        }

        btnCreateAccount.isEnabled = !cargando
        btnBackLogin.isEnabled = !cargando

        etName.isEnabled = !cargando
        etEmail.isEnabled = !cargando
        etPassword.isEnabled = !cargando
        etConfirmPassword.isEnabled = !cargando
    }

    private fun regresarLogin() {

        // Firebase inicia sesión automáticamente al registrar.
        // Cerramos esa sesión para regresar al Login.
        auth.signOut()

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
