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

        // ---------------- Prefill nombre/email ----------------
        // 1) Toma primero de Firebase la sesión actual si existe
        val emailFromAuth = FirebaseAuth.getInstance().currentUser?.email
        // 2) Toma del intent (enviado por LoginActivity)
        val emailFromIntent = intent.getStringExtra("prefill_email")
        val nameFromIntent  = intent.getStringExtra("prefill_name")

        // 3) Decide qué mostrar
        val emailToShow = emailFromAuth ?: emailFromIntent ?: ""
        if (!nameFromIntent.isNullOrBlank()) etNombre.setText(nameFromIntent)
        etEmail.setText(emailToShow)

        // 4) Dejar el email en SOLO LECTURA (sin “grisar” el control)
        etEmail.keyListener = null           // bloquea tecleo
        etEmail.isFocusable = false
        etEmail.isCursorVisible = false
        etEmail.isLongClickable = true       // se puede copiar
        etEmail.setTextIsSelectable(true)

        // ---------------- Toggle Sexo ----------------
        val tgSexo = findViewById<MaterialButtonToggleGroup>(R.id.tgSexo)

        var sexoSeleccionado: String? = null  // "F", "M", "O" o null
        tgSexo.addOnButtonCheckedListener { _, checkedId, isChecked ->
            if (isChecked) {
                sexoSeleccionado = when (checkedId) {
                    R.id.btnFem  -> "F"
                    R.id.btnMas  -> "M"
                    R.id.btnOtro -> "O"
                    else -> null
                }
            } else if (tgSexo.checkedButtonId == View.NO_ID) {
                sexoSeleccionado = null
            }
        }

        // ---------------- Guardar ----------------
        btnGuardar.setOnClickListener {
            val nombre = etNombre.text.toString().trim()
            val email  = etEmail.text.toString().trim()
            val edad   = etEdad.text.toString().trim().toIntOrNull()
            val peso   = etPeso.text.toString().trim().toDoubleOrNull()
            val altura = etAltura.text.toString().trim().toDoubleOrNull()

            // Validaciones mínimas
            if (nombre.isEmpty() || email.isEmpty()) {
                Toast.makeText(this, "Nombre y email son requeridos", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            pb.visibility = View.VISIBLE
            lifecycleScope.launch {
                try {
                    val resp = ApiClient.createUser(
                        nombre = nombre,
                        email = email,
                        edad = edad,
                        sexo = sexoSeleccionado, // "F" | "M" | "O" | null
                        pesoKg = peso,
                        alturaCm = altura
                    )
                    Toast.makeText(
                        this@RegisterUserActivity,
                        "Creado: ${resp.optString("nombre")}",
                        Toast.LENGTH_SHORT
                    ).show()

                    startActivity(Intent(this@RegisterUserActivity, MainActivity::class.java))
                    finish()

                } catch (e: Exception) {
                    Toast.makeText(
                        this@RegisterUserActivity,
                        e.message ?: "Error al crear",
                        Toast.LENGTH_LONG
                    ).show()
                } finally {
                    pb.visibility = View.GONE
                }
            }
        }
    }
}