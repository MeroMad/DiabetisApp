package com.example.diabetis

import android.content.Intent
import android.os.Bundle
import android.util.Patterns
import android.view.View
import android.widget.*
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import com.google.android.gms.auth.api.identity.BeginSignInRequest
import com.google.android.gms.auth.api.identity.Identity
import com.google.android.gms.auth.api.identity.SignInClient
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthException
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

private fun authErrorMessage(e: Exception?): String {
    val code = (e as? FirebaseAuthException)?.errorCode ?: return e?.localizedMessage ?: "Error"
    return when (code) {
        "ERROR_WRONG_PASSWORD"    -> "Contraseña incorrecta."
        "ERROR_USER_NOT_FOUND"    -> "Esta cuenta no existe. ¡Créala ahora!"
        "ERROR_INVALID_EMAIL"     -> "Correo inválido."
        "ERROR_USER_DISABLED"     -> "La cuenta está deshabilitada."
        "ERROR_TOO_MANY_REQUESTS" -> "Demasiados intentos. Intenta más tarde."
        else -> "[$code] ${e.localizedMessage ?: "Error de autenticación"}"
    }
}

class LoginActivity : AppCompatActivity() {

    // ---------- Firebase & Google One Tap ----------
    private lateinit var oneTapClient: SignInClient
    private lateinit var auth: FirebaseAuth
    private val db: FirebaseFirestore by lazy { FirebaseFirestore.getInstance() }

    // ---------- UI (asegúrate de tener estos IDs en activity_login.xml) ----------
    private lateinit var btnGoogle: Button
    private lateinit var btnLogin: Button
    private lateinit var btnRegister: Button
    private lateinit var tvForgot: TextView
    private lateinit var etEmail: EditText
    private lateinit var etPassword: EditText
    private var progress: View? = null  // puede ser ProgressBar o cualquier View (opcional)

    // Si usas TextInputLayout, dales estos IDs. Si no existen, solo ignoramos los errores por campo.
    private var tilEmail: com.google.android.material.textfield.TextInputLayout? = null
    private var tilPassword: com.google.android.material.textfield.TextInputLayout? = null

    // ---------- Launcher One Tap ----------
    private val launcher = registerForActivityResult(
        ActivityResultContracts.StartIntentSenderForResult()
    ) { result ->
        if (result.resultCode == RESULT_OK) {
            val credential = oneTapClient.getSignInCredentialFromIntent(result.data)
            val idToken = credential.googleIdToken
            val email = credential.id
            val displayName = credential.displayName ?: ""

            if (idToken != null && email != null) {
                val cred = GoogleAuthProvider.getCredential(idToken, null)
                setLoading(true)
                auth.signInWithCredential(cred).addOnCompleteListener { task ->
                    if (task.isSuccessful) {
                        // 1) Guarda/mergea perfil en Firestore como en tu primer código
                        auth.currentUser?.let { user ->
                            val doc = mapOf(
                                "uid" to user.uid,
                                "email" to (user.email ?: email),
                                "displayName" to (user.displayName ?: displayName.ifBlank { (user.email ?: email).substringBefore("@") }),
                                "createdAt" to FieldValue.serverTimestamp()
                            )
                            db.collection("users").document(user.uid).set(doc, SetOptions.merge())
                        }

                        // 2) Conserva tu chequeo con backend
                        CoroutineScope(Dispatchers.Main).launch {
                            try {
                                val user = ApiClient.getUserByEmail(email)
                                setLoading(false)
                                if (user != null) {
                                    goToHome()
                                } else {
                                    val i = Intent(this@LoginActivity, RegisterUserActivity::class.java).apply {
                                        putExtra("prefill_name", displayName)
                                        putExtra("prefill_email", email)
                                    }
                                    startActivity(i)
                                    finish()
                                }
                            } catch (e: Exception) {
                                setLoading(false)
                                Toast.makeText(this@LoginActivity, e.message ?: "Error", Toast.LENGTH_LONG).show()
                                // Aun con error del backend, ya estás autenticado → puedes decidir ir a Home
                                goToHome()
                            }
                        }
                    } else {
                        setLoading(false)
                        val msg = authErrorMessage(task.exception)
                        Toast.makeText(this, "Error autenticando con Firebase: $msg", Toast.LENGTH_LONG).show()
                    }
                }
            } else {
                Toast.makeText(this, "No se obtuvo idToken de Google", Toast.LENGTH_LONG).show()
            }
        } else {
            Toast.makeText(this, "Inicio cancelado", Toast.LENGTH_SHORT).show()
        }
    }

    // ---------- Ciclo de vida ----------
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_login)

        // Firebase
        auth = FirebaseAuth.getInstance()
        oneTapClient = Identity.getSignInClient(this)

        // UI
        btnGoogle   = findViewById(R.id.btnGoogle)
        btnLogin    = findViewById(R.id.btnLogin)
        btnRegister = findViewById(R.id.btnRegister)
        tvForgot    = findViewById(R.id.tvForgot)
        etEmail     = findViewById(R.id.etEmail)
        etPassword  = findViewById(R.id.etPassword)
        progress    = findViewById(R.id.progress) // opcional

        // TextInputLayout (opcional)
        tilEmail    = findViewById(R.id.tilEmail)
        tilPassword = findViewById(R.id.tilPassword)

        // Autologin: si ya hay sesión y tu backend lo reconoce, directo a Home
        auth.currentUser?.email?.let { email ->
            CoroutineScope(Dispatchers.Main).launch {
                try {
                    val user = ApiClient.getUserByEmail(email)
                    if (user != null) {
                        goToHome()
                        return@launch
                    }
                } catch (_: Exception) { /* Ignorar */ }
            }
        }

        // Listeners
        btnGoogle.setOnClickListener { startGoogleOneTap() }
        btnLogin.setOnClickListener { signInWithEmail() }
        btnRegister.setOnClickListener { signUpWithEmail() }
        tvForgot.setOnClickListener { resetPassword() }
    }

    override fun onStart() {
        super.onStart()
        // Si quieres saltar siempre que haya sesión Firebase (sin consultar backend), descomenta:
        // auth.currentUser?.let { goToHome() }
    }

    // ---------- One Tap ----------
    private fun startGoogleOneTap() {
        val request = BeginSignInRequest.Builder()
            .setGoogleIdTokenRequestOptions(
                BeginSignInRequest.GoogleIdTokenRequestOptions.Builder()
                    .setSupported(true)
                    .setServerClientId(serverClientId())
                    .setFilterByAuthorizedAccounts(false)
                    .build()
            )
            .setAutoSelectEnabled(false)
            .build()

        oneTapClient.beginSignIn(request)
            .addOnSuccessListener { result ->
                val intentSenderRequest =
                    IntentSenderRequest.Builder(result.pendingIntent.intentSender).build()
                launcher.launch(intentSenderRequest)
            }
            .addOnFailureListener {
                Toast.makeText(
                    this,
                    "No fue posible iniciar One Tap: ${it.localizedMessage}",
                    Toast.LENGTH_LONG
                ).show()
            }
    }

    private fun serverClientId(): String {
        return try {
            getString(R.string.default_web_client_id)
        } catch (_: Exception) {
            CLIENT_ID_FALLBACK
        }
    }

    // ---------- Correo / Contraseña ----------
    private fun signInWithEmail() {
        val email = etEmail.text.toString().trim()
        val pass  = etPassword.text.toString().trim()

        if (!validate(email, pass)) return

        clearFieldErrors()
        setLoading(true)

        auth.signInWithEmailAndPassword(email, pass).addOnCompleteListener { task ->
            setLoading(false)
            if (task.isSuccessful) {
                goToHome()
                return@addOnCompleteListener
            }

            val e = task.exception as? FirebaseAuthException
            when (e?.errorCode) {
                "ERROR_WRONG_PASSWORD" -> {
                    fieldError(tilPassword, etPassword, "Contraseña incorrecta.")
                    toast("Contraseña incorrecta.")
                }
                "ERROR_USER_NOT_FOUND" -> {
                    fieldError(tilEmail, etEmail, "Esta cuenta no existe. ¡Créala ahora!")
                    toast("Esta cuenta no existe. ¡Créala ahora!")
                }
                "ERROR_INVALID_EMAIL" -> {
                    fieldError(tilEmail, etEmail, "Correo inválido.")
                    toast("Correo inválido.")
                }
                "ERROR_TOO_MANY_REQUESTS" -> {
                    toast("Demasiados intentos. Intenta más tarde.")
                }
                "ERROR_INVALID_CREDENTIAL", "ERROR_INVALID_LOGIN_CREDENTIAL", null -> {
                    resolveWithAuthCheck(email)
                }
                else -> toast(authErrorMessage(task.exception))
            }
        }
    }

    private fun resolveWithAuthCheck(email: String) {
        setLoading(true)
        auth.fetchSignInMethodsForEmail(email)
            .addOnSuccessListener { res ->
                setLoading(false)
                val methods = res.signInMethods ?: emptyList()
                when {
                    methods.isEmpty() -> {
                        fieldError(tilEmail, etEmail, "Esta cuenta no existe. ¡Créala ahora!")
                        toast("Esta cuenta no existe. ¡Créala ahora!")
                    }
                    methods.contains("password") -> {
                        fieldError(tilPassword, etPassword, "Contraseña incorrecta.")
                        toast("Contraseña incorrecta.")
                    }
                    else -> {
                        val prov = methods.joinToString()
                        fieldError(tilEmail, etEmail, "Esta cuenta no usa contraseña (proveedor: $prov).")
                        toast("Esta cuenta no usa contraseña (proveedor: $prov).")
                    }
                }
            }
            .addOnFailureListener {
                setLoading(false)
                toast("No se pudo verificar el estado de la cuenta. Intenta más tarde.")
            }
    }

    private fun signUpWithEmail() {
        val email = etEmail.text.toString().trim()
        val pass  = etPassword.text.toString().trim()
        if (!validate(email, pass)) return

        setLoading(true)
        auth.createUserWithEmailAndPassword(email, pass).addOnCompleteListener { task ->
            if (!task.isSuccessful) {
                setLoading(false)
                toast(task.exception?.localizedMessage ?: "No se pudo crear la cuenta")
                return@addOnCompleteListener
            }

            val uid = auth.currentUser?.uid
            if (uid == null) {
                setLoading(false)
                toast("No se pudo obtener el UID del usuario.")
                return@addOnCompleteListener
            }

            val doc = mapOf(
                "uid" to uid,
                "email" to email,
                "displayName" to email.substringBefore("@"),
                "createdAt" to FieldValue.serverTimestamp()
            )

            db.collection("users").document(uid)
                .set(doc, SetOptions.merge())
                .addOnSuccessListener {
                    setLoading(false)
                    goToHome()
                }
                .addOnFailureListener { e ->
                    setLoading(false)
                    toast("Cuenta creada, pero falló guardar el perfil: ${e.localizedMessage}")
                    goToHome() // aún así navega si quieres
                }
        }
    }

    private fun resetPassword() {
        val email = etEmail.text.toString().trim()
        clearFieldErrors()

        if (email.isEmpty()) {
            fieldError(tilEmail, etEmail, "Ingresa tu correo para recuperar")
            return
        }
        if (!Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
            fieldError(tilEmail, etEmail, "Correo no válido")
            return
        }

        setLoading(true)
        auth.sendPasswordResetEmail(email).addOnCompleteListener { t ->
            setLoading(false)
            if (t.isSuccessful) {
                Toast.makeText(
                    this,
                    "Si existe una cuenta con ese correo, recibirás instrucciones para restablecer la contraseña.",
                    Toast.LENGTH_LONG
                ).show()
            } else {
                val code = (t.exception as? FirebaseAuthException)?.errorCode
                val msg = when (code) {
                    "ERROR_TOO_MANY_REQUESTS" -> "Demasiados intentos desde este dispositivo. Intenta más tarde."
                    "ERROR_INVALID_EMAIL" -> "Correo inválido."
                    "ERROR_OPERATION_NOT_ALLOWED" -> "El restablecimiento está deshabilitado en el proyecto."
                    else -> t.exception?.localizedMessage ?: "No se pudo enviar el correo"
                }
                toast(msg)
            }
        }
    }

    // ---------- Utils ----------
    private fun validate(email: String, pass: String): Boolean {
        var ok = true
        clearFieldErrors()
        if (email.isEmpty()) { fieldError(tilEmail, etEmail, "Ingresa tu correo"); ok = false }
        else if (!Patterns.EMAIL_ADDRESS.matcher(email).matches()) { fieldError(tilEmail, etEmail, "Correo no válido"); ok = false }
        if (pass.length < 6) { fieldError(tilPassword, etPassword, "Mínimo 6 caracteres"); ok = false }
        return ok
    }

    private fun clearFieldErrors() {
        tilEmail?.error = null
        tilPassword?.error = null
    }

    private fun fieldError(
        til: com.google.android.material.textfield.TextInputLayout?,
        et: EditText,
        msg: String
    ) {
        til?.error = msg
        if (til == null) toast(msg)
        et.requestFocus()
    }

    private fun setLoading(loading: Boolean) {
        progress?.visibility = if (loading) View.VISIBLE else View.GONE
        btnLogin.isEnabled = !loading
        btnRegister.isEnabled = !loading
        tvForgot.isEnabled = !loading
        btnGoogle.isEnabled = !loading
    }

    private fun toast(msg: String) =
        Toast.makeText(this, msg, Toast.LENGTH_LONG).show()

    private fun goToHome() {
        startActivity(Intent(this, MainActivity::class.java))
        finish()
    }

    companion object {
        // Reemplaza por tu Web Client ID si aún no tienes el recurso generado
        private const val CLIENT_ID_FALLBACK =
            "TU_WEB_CLIENT_ID.apps.googleusercontent.com"
    }
}