package com.example.diabetis

import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.*
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

object ApiClient {

    private const val TAG = "ApiClient"
    private const val TIMEOUT_CONNECT = 15000
    private const val TIMEOUT_READ = 20000

    // ------------------------------------------------------------------
    // 🔧 Utilidad para leer respuestas HTTP
    // ------------------------------------------------------------------
    private fun readResponse(conn: HttpURLConnection): String {
        val code = conn.responseCode
        val stream = if (code in 200..299) conn.inputStream else conn.errorStream
        return BufferedReader(InputStreamReader(stream, Charsets.UTF_8)).use { it.readText() }
    }

    // ------------------------------------------------------------------
    // 🧑 Crear usuario
    // ------------------------------------------------------------------
    suspend fun createUser(
        nombre: String,
        email: String,
        edad: Int? = null,
        sexo: String? = null,
        pesoKg: Double? = null,
        alturaCm: Double? = null
    ): JSONObject = withContext(Dispatchers.IO) {
        val url = URL("${ApiConfig.BASE_URL}/api/users")
        val body = JSONObject().apply {
            put("nombre", nombre)
            put("email", email)
            if (edad != null) put("edad", edad)
            if (sexo != null) put("sexo", sexo)
            if (pesoKg != null) put("peso_kg", pesoKg)
            if (alturaCm != null) put("altura_cm", alturaCm)
        }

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
            BufferedWriter(OutputStreamWriter(conn.outputStream, Charsets.UTF_8)).use { it.write(body.toString()) }
            val resp = readResponse(conn)
            Log.d(TAG, "POST /api/users (${conn.responseCode}): $resp")
            JSONObject(resp.ifEmpty { "{}" })
        } finally { conn.disconnect() }
    }

    // ------------------------------------------------------------------
    // 🔎 Obtener usuario por email (200 = json; 404 = null)
    // ------------------------------------------------------------------
    suspend fun getUserByEmail(email: String): JSONObject? = withContext(Dispatchers.IO) {
        val q = URLEncoder.encode(email, "UTF-8")
        val url = URL("${ApiConfig.BASE_URL}/api/users/by-email?email=$q")
        val conn = (url.openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = TIMEOUT_CONNECT
            readTimeout = TIMEOUT_READ
            setRequestProperty("Accept", "application/json")
            doInput = true
        }
        try {
            val resp = readResponse(conn)
            Log.d(TAG, "GET /api/users/by-email (${conn.responseCode}): $resp")
            if (conn.responseCode == 404) null else JSONObject(resp.ifEmpty { "{}" })
        } finally { conn.disconnect() }
    }

    // ------------------------------------------------------------------
    // 🔐 Sign-in con Google: verifica idToken en backend y auto-registra
    // Respuesta:
    // { status: "login"|"registered", user: {...} }
    // ------------------------------------------------------------------
    suspend fun signInWithGoogle(idToken: String): JSONObject = withContext(Dispatchers.IO) {
        val url = URL("${ApiConfig.BASE_URL}/api/auth/google")
        val body = JSONObject().apply { put("idToken", idToken) }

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
            BufferedWriter(OutputStreamWriter(conn.outputStream, Charsets.UTF_8)).use { it.write(body.toString()) }
            val resp = readResponse(conn)
            Log.d(TAG, "POST /api/auth/google (${conn.responseCode}): $resp")
            JSONObject(resp.ifEmpty { "{}" })
        } finally { conn.disconnect() }
    }

    // ------------------------------------------------------------------
    // 📋 Listar usuarios
    // ------------------------------------------------------------------
    suspend fun listUsers(): JSONArray = withContext(Dispatchers.IO) {
        val url = URL("${ApiConfig.BASE_URL}/api/users")
        val conn = (url.openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = TIMEOUT_CONNECT
            readTimeout = TIMEOUT_READ
            setRequestProperty("Accept", "application/json")
        }
        try {
            val resp = readResponse(conn)
            Log.d(TAG, "GET /api/users (${conn.responseCode}): $resp")
            JSONObject(resp.ifEmpty { "{}" }).optJSONArray("items") ?: JSONArray()
        } finally { conn.disconnect() }
    }

    // ------------------------------------------------------------------
    // 🍽️ Guardar ingesta (manual)
    // ------------------------------------------------------------------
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
            BufferedWriter(OutputStreamWriter(conn.outputStream, Charsets.UTF_8)).use { it.write(body.toString()) }
            val resp = readResponse(conn)
            Log.d(TAG, "POST /api/ingestas (manual): $resp")
            JSONObject(resp.ifEmpty { "{}" })
        } finally { conn.disconnect() }
    }

    // ------------------------------------------------------------------
    // 🛒 Guardar ingesta (producto)
    // ------------------------------------------------------------------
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
            BufferedWriter(OutputStreamWriter(conn.outputStream, Charsets.UTF_8)).use { it.write(body.toString()) }
            val resp = readResponse(conn)
            Log.d(TAG, "POST /api/ingestas (producto): $resp")
            JSONObject(resp.ifEmpty { "{}" })
        } finally { conn.disconnect() }
    }

    // ------------------------------------------------------------------
    // 🔍 Buscar producto por EAN/UPC
    // ------------------------------------------------------------------
    suspend fun lookupProducto(ean: String): JSONObject = withContext(Dispatchers.IO) {
        val url = URL("${ApiConfig.BASE_URL}/api/ingestas/producto/$ean")
        val conn = (url.openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = TIMEOUT_CONNECT
            readTimeout = TIMEOUT_READ
            setRequestProperty("Accept", "application/json")
            doInput = true
        }
        try {
            val resp = readResponse(conn)
            Log.d(TAG, "GET /api/ingestas/producto/$ean (${conn.responseCode}): $resp")
            JSONObject(resp.ifEmpty { "{}" })
        } finally { conn.disconnect() }
    }

    // ------------------------------------------------------------------
    // 📜 Historial
    // ------------------------------------------------------------------
    suspend fun getHistorial(
        usuarioId: Long,
        fuente: String? = null,
        limit: Int = 50,
        offset: Int = 0
    ): JSONArray = withContext(Dispatchers.IO) {
        val params = mutableListOf("usuario_id=$usuarioId", "limit=$limit", "offset=$offset")
        if (!fuente.isNullOrBlank()) params += "fuente=$fuente"
        val query = params.joinToString("&")

        val url = URL("${ApiConfig.BASE_URL}/api/ingestas?$query")
        val conn = (url.openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = TIMEOUT_CONNECT
            readTimeout = TIMEOUT_READ
            setRequestProperty("Accept", "application/json")
        }
        try {
            val resp = readResponse(conn)
            Log.d(TAG, "GET /api/ingestas?$query (${conn.responseCode}): $resp")
            val obj = JSONObject(resp.ifEmpty { "{}" })
            obj.optJSONArray("items") ?: JSONArray()
        } finally { conn.disconnect() }
    }

    suspend fun getHistorialIngestas(
        usuarioId: Long,
        fuente: String? = null,
        limit: Int = 50,
        offset: Int = 0
    ): JSONObject = withContext(Dispatchers.IO) {
        val arr = getHistorial(usuarioId, fuente, limit, offset)
        JSONObject().put("items", arr)
    }
}
