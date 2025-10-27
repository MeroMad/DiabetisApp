package com.example.diabetis

import android.app.AlertDialog
import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.*
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import com.bumptech.glide.Glide
import kotlinx.coroutines.launch
import org.json.JSONObject

class RegistroDeproductoActivity : AppCompatActivity() {

    private lateinit var etCodigo: EditText
    private lateinit var btnBuscar: Button
    private lateinit var btnGuardar: Button
    private lateinit var btnEscanear: Button
    private lateinit var imgProducto: ImageView
    private lateinit var tvResultado: TextView
    private lateinit var chipEnergia: TextView
    private lateinit var chipCarbs: TextView
    private lateinit var chipAzucar: TextView
    private lateinit var pb: ProgressBar

    private var ultimoEAN: String? = null
    private var ultimoProducto: JSONObject? = null

    // TODO: reemplaza por el ID real del usuario logueado
    private fun getUsuarioId(): Long = 1L

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_registrode_producto)

        etCodigo     = findViewById(R.id.etCodigo)
        btnBuscar    = findViewById(R.id.btnBuscar)
        btnGuardar   = findViewById(R.id.btnGuardar)
        btnEscanear  = findViewById(R.id.btnEscanear)
        imgProducto  = findViewById(R.id.imgProducto)
        tvResultado  = findViewById(R.id.tvResultado)
        chipEnergia  = findViewById(R.id.chipEnergia)
        chipCarbs    = findViewById(R.id.chipCarbs)
        chipAzucar   = findViewById(R.id.chipAzucar)
        pb           = findViewById(R.id.pb)

        btnBuscar.setOnClickListener { buscarProducto() }
        btnGuardar.setOnClickListener { solicitarDatosYGuardar() }
        btnEscanear.setOnClickListener { abrirEscaner() }
    }

    /** 🔎 Buscar producto por código */
    private fun buscarProducto() {
        val code = etCodigo.text.toString().trim()
        if (code.length !in 8..14 || !code.all { it.isDigit() }) {
            Toast.makeText(this, "Código inválido (8–14 dígitos)", Toast.LENGTH_SHORT).show()
            return
        }

        pb.visibility = View.VISIBLE
        tvResultado.text = "Buscando..."
        imgProducto.setImageDrawable(null)
        ultimoEAN = null
        ultimoProducto = null
        chipEnergia.text = "kcal —"
        chipCarbs.text   = "carbs —"
        chipAzucar.text  = "azúcar —"

        lifecycleScope.launch {
            try {
                val prod = ApiFoodsClient.lookupBarcode(code)
                if (!prod.has("ean")) {
                    tvResultado.text = "No encontrado"
                } else {
                    ultimoEAN = prod.optString("ean")
                    ultimoProducto = prod
                    renderProducto(prod)
                }
            } catch (e: Exception) {
                tvResultado.text = "Error: ${e.message}"
            } finally {
                pb.visibility = View.GONE
            }
        }
    }

    /** 🧾 Renderiza toda la información del producto */
    private fun renderProducto(p: JSONObject) {
        val kcal100 = p.opt("kcal_100g")?.toString()?.takeIf { it.isNotBlank() } ?: "-"
        val carbs100 = p.opt("carbs_100g")?.toString()?.takeIf { it.isNotBlank() } ?: "-"
        val azucar100 = p.opt("azucares_100g")?.toString()?.takeIf { it.isNotBlank() } ?: "-"

        chipEnergia.text = "kcal $kcal100"
        chipCarbs.text   = "carbs $carbs100 g"
        chipAzucar.text  = "azúcar $azucar100 g"

        val sb = StringBuilder().apply {
            appendLine("EAN: ${p.optString("ean", "-")}")
            appendLine("Nombre: ${p.optString("nombre", "-")}")
            appendLine("Marca: ${p.optString("marca", "-")}")
            appendLine("Cantidad: ${p.optString("cantidad_label", "-")}")
            appendLine("Países: ${p.optString("paises_text", "-")}")
            appendLine("Categorías: ${p.optString("categorias_text", "-")}")
            appendLine()
            appendLine("Nutrientes por 100 g:")
            appendLine("  Energía (kcal): $kcal100")
            appendLine("  Carbohidratos (g): $carbs100")
            appendLine("  Azúcares (g): $azucar100")
            appendLine("  Proteína (g): ${p.opt("prote_100g") ?: "-"}")
            appendLine("  Grasa (g): ${p.opt("grasa_100g") ?: "-"}")
            appendLine("  Grasa saturada (g): ${p.opt("grasa_sat_100g") ?: "-"}")
            appendLine("  Fibra (g): ${p.opt("fibra_100g") ?: "-"}")
            appendLine("  Sodio (mg): ${p.opt("sodio_mg_100g") ?: "-"}")
            appendLine("  Sal (g): ${p.opt("sal_100g") ?: "-"}")
        }
        tvResultado.text = sb.toString()

        val img = p.optString("imagen", "")
        if (img.isNotBlank()) Glide.with(this).load(img).into(imgProducto)
    }

    /** 💾 Pide tipo de comida y gramos antes de guardar */
    private fun solicitarDatosYGuardar() {
        val ean = ultimoEAN ?: run {
            Toast.makeText(this, "Primero busca o escanea un producto", Toast.LENGTH_SHORT).show()
            return
        }

        val tipos = arrayOf("desayuno", "almuerzo", "cena", "otros")
        var tipoSel = tipos[0]

        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(48, 24, 48, 8)
        }

        val spTipo = Spinner(this).apply {
            adapter = ArrayAdapter(this@RegistroDeproductoActivity, android.R.layout.simple_spinner_dropdown_item, tipos)
            onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
                override fun onItemSelected(p: AdapterView<*>?, v: View?, pos: Int, id: Long) { tipoSel = tipos[pos] }
                override fun onNothingSelected(p: AdapterView<*>?) {}
            }
        }
        val etGramos = EditText(this).apply {
            hint = "Gramos consumidos (ej. 330)"
            inputType = android.text.InputType.TYPE_CLASS_NUMBER or android.text.InputType.TYPE_NUMBER_FLAG_DECIMAL
        }

        layout.addView(TextView(this).apply { text = "Tipo de comida" })
        layout.addView(spTipo)
        layout.addView(TextView(this).apply { text = "Gramos consumidos" })
        layout.addView(etGramos)

        AlertDialog.Builder(this)
            .setTitle("Guardar consumo")
            .setView(layout)
            .setPositiveButton("Guardar") { d, _ ->
                val gramos = etGramos.text.toString().toDoubleOrNull()
                if (gramos == null || gramos <= 0) {
                    Toast.makeText(this, "Ingresa gramos válidos", Toast.LENGTH_SHORT).show()
                } else {
                    guardarProducto(ean, tipoSel, gramos)
                }
                d.dismiss()
            }
            .setNegativeButton("Cancelar") { d, _ -> d.dismiss() }
            .show()
    }

    /** 📤 Envia la ingesta al backend */
    private fun guardarProducto(ean: String, tipoComida: String, gramos: Double) {
        pb.visibility = View.VISIBLE
        lifecycleScope.launch {
            try {
                val res = ApiFoodsClient.saveIngestaProducto(
                    usuarioId = getUsuarioId(),
                    tipoComida = tipoComida,
                    ean = ean,
                    gramos = gramos
                )
                if (res.optBoolean("ok")) {
                    Toast.makeText(this@RegistroDeproductoActivity, "Guardado ✔ (#${res.optLong("id")})", Toast.LENGTH_SHORT).show()
                } else {
                    Toast.makeText(this@RegistroDeproductoActivity, "No se pudo guardar", Toast.LENGTH_SHORT).show()
                }
            } catch (e: Exception) {
                Toast.makeText(this@RegistroDeproductoActivity, "Error: ${e.message}", Toast.LENGTH_LONG).show()
            } finally {
                pb.visibility = View.GONE
            }
        }
    }

    /** 📷 Escanear código de barras */
    private fun abrirEscaner() {
        startActivityForResult(Intent(this, ScannerActivity::class.java), 101)
    }

    @Deprecated("Deprecated in Java")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == 101 && resultCode == RESULT_OK) {
            val code = data?.getStringExtra("barcode") ?: return
            etCodigo.setText(code)
            buscarProducto()
        }
    }
}
