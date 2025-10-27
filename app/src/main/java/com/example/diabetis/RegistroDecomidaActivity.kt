package com.example.diabetis

import android.os.Bundle
import android.view.View
import android.widget.*
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import com.google.android.material.textfield.TextInputEditText
import kotlinx.coroutines.launch

class RegistroDecomidaActivity : AppCompatActivity() {

    private lateinit var etNombre: TextInputEditText
    private lateinit var spTipo: Spinner
    private lateinit var etGramos: TextInputEditText
    private lateinit var etKcal100: TextInputEditText
    private lateinit var etCarbs100: TextInputEditText
    private lateinit var etProte100: TextInputEditText
    private lateinit var etGrasa100: TextInputEditText
    private lateinit var etFibra100: TextInputEditText
    private lateinit var btnGuardar: Button
    private lateinit var pb: ProgressBar
    private lateinit var tvInfo: TextView

    // TODO: reemplaza por el id real del usuario (SharedPreferences, etc.)
    private fun getUsuarioId(): Long = 1L

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_registrode_comida)

        etNombre   = findViewById(R.id.etNombre)
        spTipo     = findViewById(R.id.spTipoComida)
        etGramos   = findViewById(R.id.etGramos)
        etKcal100  = findViewById(R.id.etKcal100)
        etCarbs100 = findViewById(R.id.etCarbs100)
        etProte100 = findViewById(R.id.etProte100)
        etGrasa100 = findViewById(R.id.etGrasa100)
        etFibra100 = findViewById(R.id.etFibra100)
        btnGuardar = findViewById(R.id.btnGuardarComida)
        pb         = findViewById(R.id.pbComida)
        tvInfo     = findViewById(R.id.tvInfo)

        spTipo.adapter = ArrayAdapter(
            this,
            android.R.layout.simple_spinner_dropdown_item,
            arrayOf("desayuno", "almuerzo", "cena", "otros")
        )

        btnGuardar.setOnClickListener { guardar() }
    }

    private fun strOrNull(v: CharSequence?): String? =
        v?.toString()?.trim()?.takeIf { it.isNotEmpty() }

    private fun numOrNull(v: CharSequence?): Double? =
        v?.toString()?.trim()?.takeIf { it.isNotEmpty() }?.toDoubleOrNull()

    private fun guardar() {
        val nombre = strOrNull(etNombre.text)
        val tipo = spTipo.selectedItem?.toString() ?: "otros"
        val gramos = numOrNull(etGramos.text)

        if (nombre == null) {
            Toast.makeText(this, "Ingresa el nombre de la comida", Toast.LENGTH_SHORT).show(); return
        }
        if (gramos == null || gramos <= 0) {
            Toast.makeText(this, "Ingresa gramos válidos", Toast.LENGTH_SHORT).show(); return
        }

        val kcal100  = numOrNull(etKcal100.text)     // opcional
        val carbs100 = numOrNull(etCarbs100.text)    // opcional
        val prote100 = numOrNull(etProte100.text)    // opcional
        val grasa100 = numOrNull(etGrasa100.text)    // opcional
        val fibra100 = numOrNull(etFibra100.text)    // opcional

        pb.visibility = View.VISIBLE
        tvInfo.text = "Guardando..."

        lifecycleScope.launch {
            try {
                val res = ApiFoodsClient.saveIngestaManual(
                    usuarioId = getUsuarioId(),
                    tipoComida = tipo,
                    nombre = nombre,
                    gramos = gramos,
                    kcal100g = kcal100,
                    carbs100g = carbs100,
                    prote100g = prote100,
                    grasa100g = grasa100,
                    fibra100g = fibra100
                )

                if (res.optBoolean("ok")) {
                    val kcal = res.optDouble("kcal_consumidas", Double.NaN)
                    Toast.makeText(this@RegistroDecomidaActivity, "Comida guardada ✔", Toast.LENGTH_SHORT).show()
                    tvInfo.text = if (kcal.isNaN()) "Guardado." else "Guardado. Kcal consumidas: ${"%.2f".format(kcal)}"
                    limpiar()
                } else {
                    tvInfo.text = "No se pudo guardar"
                    Toast.makeText(this@RegistroDecomidaActivity, "No se pudo guardar", Toast.LENGTH_SHORT).show()
                }
            } catch (e: Exception) {
                tvInfo.text = "Error: ${e.message}"
                Toast.makeText(this@RegistroDecomidaActivity, "Error: ${e.message}", Toast.LENGTH_LONG).show()
            } finally {
                pb.visibility = View.GONE
            }
        }
    }

    private fun limpiar() {
        etNombre.setText("")
        etGramos.setText("")
        etKcal100.setText("")
        etCarbs100.setText("")
        etProte100.setText("")
        etGrasa100.setText("")
        etFibra100.setText("")
        spTipo.setSelection(0)
    }
}
