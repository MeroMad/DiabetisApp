package com.example.diabetis

import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.*
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import com.google.android.material.button.MaterialButtonToggleGroup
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

        // ➜ Nuevo control de sexo (reemplaza al Spinner)
        val tgSexo     = findViewById<MaterialButtonToggleGroup>(R.id.tgSexo)

        // Variable para almacenar la selección de sexo
        var sexoSeleccionado: String? = null  // "F", "M", "O" o null

        // Listener del toggle group
        tgSexo.addOnButtonCheckedListener { _, checkedId, isChecked ->
            if (isChecked) {
                sexoSeleccionado = when (checkedId) {
                    R.id.btnFem -> "F"
                    R.id.btnMas -> "M"
                    R.id.btnOtro -> "O"
                    else -> null
                }
            } else {
                // Si se des-selecciona el único botón seleccionado
                // y no hay ninguno activo, deja null
                if (tgSexo.checkedButtonId == View.NO_ID) {
                    sexoSeleccionado = null
                }
            }
        }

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
