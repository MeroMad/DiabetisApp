package com.example.diabetis

import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.*
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import com.google.android.material.button.MaterialButtonToggleGroup
import com.google.firebase.auth.FirebaseAuth
import kotlinx.coroutines.launch

class RegisterUserActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_register_user)

        val etNombre   = findViewById<EditText>(R.id.etNombre)
        val etEmail    = findViewById<EditText>(R.id.etEmail)
        val etEdad     = findViewById<EditText>(R.id.etEdad)
        val etPeso     = findViewById<EditText>(R.id.etPeso)
        val etAltura   = findViewById<EditText>(R.id.etAltura)
        val btnGuardar = findViewById<Button>(R.id.btnGuardar)
        val pb         = findViewById<ProgressBar>(R.id.pb)
        val tgSexo     = findViewById<MaterialButtonToggleGroup>(R.id.tgSexo)

        // -------- Prefill desde Intent o Firebase --------
        val fromIntentName  = intent.getStringExtra("prefill_name")
        val fromIntentEmail = intent.getStringExtra("prefill_email")

        if (!fromIntentName.isNullOrBlank()) etNombre.setText(fromIntentName)
        if (!fromIntentEmail.isNullOrBlank()) {
            etEmail.setText(fromIntentEmail)
        } else {
            // Fallback: usuario actual de Firebase
            val fb = FirebaseAuth.getInstance().currentUser
            val fbEmail = fb?.email
            val fbName  = fb?.displayName ?: fbEmail?.substringBefore("@")
            if (!fbName.isNullOrBlank() && etNombre.text.isNullOrBlank()) etNombre.setText(fbName)
            if (!fbEmail.isNullOrBlank()) etEmail.setText(fbEmail)
        }

        // Email solo lectura
        etEmail.isEnabled = false
        etEmail.isFocusable = false
        etEmail.isFocusableInTouchMode = false

        // -------- Sexo (toggle) --------
        var sexoSeleccionado: String? = null
        tgSexo.addOnButtonCheckedListener { group, checkedId, isChecked ->
            if (isChecked) {
                sexoSeleccionado = when (checkedId) {
                    R.id.btnFem -> "F"
                    R.id.btnMas -> "M"
                    R.id.btnOtro -> "O"
                    else -> null
                }
            } else if (group.checkedButtonId == View.NO_ID) {
                sexoSeleccionado = null
            }
        }

        fun setLoading(loading: Boolean) {
            pb.visibility = if (loading) View.VISIBLE else View.GONE
            btnGuardar.isEnabled = !loading
        }

        btnGuardar.setOnClickListener {
            val nombre = etNombre.text.toString().trim()
            val email  = etEmail.text.toString().trim()
            val edad   = etEdad.text.toString().trim().toIntOrNull()
            val peso   = etPeso.text.toString().trim().toDoubleOrNull()
            val altura = etAltura.text.toString().trim().toDoubleOrNull()

            if (nombre.isEmpty() || email.isEmpty()) {
                Toast.makeText(this, "Nombre y email son requeridos", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            setLoading(true)
            lifecycleScope.launch {
                try {
                    // Intento crear en backend
                    ApiClient.createUser(
                        nombre = nombre,
                        email = email,
                        edad = edad,
                        sexo = sexoSeleccionado,
                        pesoKg = peso,
                        alturaCm = altura
                    )
                    // OK → a Home
                    startActivity(
                        Intent(this@RegisterUserActivity, MainActivity::class.java)
                            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
                    )
                } catch (e: Exception) {
                    // Si falla (ej. email ya existe), verificamos existencia
                    try {
                        val exists = ApiClient.userExists(email)
                        if (exists) {
                            // Ya está registrado → saltar a Home
                            startActivity(
                                Intent(this@RegisterUserActivity, MainActivity::class.java)
                                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
                            )
                        } else {
                            Toast.makeText(
                                this@RegisterUserActivity,
                                e.message ?: "Error al crear el usuario",
                                Toast.LENGTH_LONG
                            ).show()
                        }
                    } catch (_: Exception) {
                        Toast.makeText(
                            this@RegisterUserActivity,
                            e.message ?: "Error al crear el usuario",
                            Toast.LENGTH_LONG
                        ).show()
                    }
                } finally {
                    setLoading(false)
                }
            }
        }
    }
}