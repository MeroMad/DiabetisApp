package com.example.diabetis

import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.BufferedWriter
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL

object ApiFoodsClient {
    private const val TAG = "ApiFoodsClient"
    private const val TIMEOUT_CONNECT = 15000
    private const val TIMEOUT_READ = 20000

    private fun readBody(conn: HttpURLConnection): String {
        val code = conn.responseCode
        val stream = if (code in 200..299) conn.inputStream else conn.errorStream
        return stream.bufferedReader(Charsets.UTF_8).use { it.readText() }
    }

    /** 🔍 Buscar producto por EAN (backend) */
    suspend fun lookupBarcode(ean: String): JSONObject = withContext(Dispatchers.IO) {
        val url = URL("${ApiConfig.BASE_URL}/api/ingestas/producto/$ean")
        val conn = (url.openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = TIMEOUT_CONNECT
            readTimeout = TIMEOUT_READ
            setRequestProperty("Accept", "application/json")
            doInput = true
        }
        try {
            val resp = readBody(conn)
            Log.d(TAG, "GET /api/ingestas/producto/$ean (${conn.responseCode}): $resp")
            JSONObject(resp.ifEmpty { "{}" })
        } finally {
            conn.disconnect()
        }
    }

    /** 💾 Guardar ingesta de PRODUCTO en el backend */
    suspend fun saveIngestaProducto(
        usuarioId: Long,
        tipoComida: String,
        ean: String,
        gramos: Double?,
        porciones: Double? = null,
        tamPorcionG: Double? = null
    ): JSONObject = withContext(Dispatchers.IO) {
        val body = JSONObject().apply {
            put("usuario_id", usuarioId)
            put("tipo_comida", tipoComida)
            put("fuente", "producto")
            put("ean", ean)
            if (gramos != null) put("gramos", gramos)
            if (porciones != null) put("porciones", porciones)
            if (tamPorcionG != null) put("tam_porcion_g", tamPorcionG)
        }

        val url = URL("${ApiConfig.BASE_URL}/api/ingestas")
        val conn = (url.openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            connectTimeout = TIMEOUT_CONNECT
            readTimeout = TIMEOUT_READ
            doInput = true
            doOutput = true
            setRequestProperty("Content-Type", "application/json; charset=utf-8")
            setRequestProperty("Accept", "application/json")
        }
        try {
            BufferedWriter(OutputStreamWriter(conn.outputStream, Charsets.UTF_8)).use {
                it.write(body.toString())
            }
            val resp = readBody(conn)
            Log.d(TAG, "POST /api/ingestas (${conn.responseCode}): $resp")
            JSONObject(resp.ifEmpty { "{}" })
        } finally {
            conn.disconnect()
        }
    }

    /** 💾 Guardar ingesta MANUAL en el backend */
    suspend fun saveIngestaManual(
        usuarioId: Long,
        tipoComida: String,
        nombre: String,
        gramos: Double,
        kcal100g: Double? = null,
        carbs100g: Double? = null,
        prote100g: Double? = null,
        grasa100g: Double? = null,
        fibra100g: Double? = null
    ): JSONObject = withContext(Dispatchers.IO) {
        val body = JSONObject().apply {
            put("usuario_id", usuarioId)
            put("tipo_comida", tipoComida)
            put("fuente", "manual")
            put("nombre", nombre)
            put("gramos", gramos)
            if (kcal100g != null) put("kcal_100g", kcal100g)
            if (carbs100g != null) put("carbs_100g", carbs100g)
            if (prote100g != null) put("prote_100g", prote100g)
            if (grasa100g != null) put("grasa_100g", grasa100g)
            if (fibra100g != null) put("fibra_100g", fibra100g)
        }

        val url = URL("${ApiConfig.BASE_URL}/api/ingestas")
        val conn = (url.openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            connectTimeout = TIMEOUT_CONNECT
            readTimeout = TIMEOUT_READ
            doInput = true
            doOutput = true
            setRequestProperty("Content-Type", "application/json; charset=utf-8")
            setRequestProperty("Accept", "application/json")
        }
        try {
            BufferedWriter(OutputStreamWriter(conn.outputStream, Charsets.UTF_8)).use {
                it.write(body.toString())
            }
            val resp = readBody(conn)
            Log.d(TAG, "POST /api/ingestas (${conn.responseCode}): $resp")
            JSONObject(resp.ifEmpty { "{}" })
        } finally {
            conn.disconnect()
        }
    }
}
