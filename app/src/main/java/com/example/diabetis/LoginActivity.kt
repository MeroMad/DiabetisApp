package com.example.diabetis

import android.content.Intent
import android.os.Bundle
import android.util.Patterns
import android.view.View
import android.widget.*
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import com.google.android.gms.auth.api.identity.BeginSignInRequest
import com.google.android.gms.auth.api.identity.Identity
import com.google.android.gms.auth.api.identity.SignInClient
import com.google.android.material.appbar.MaterialToolbar
import com.google.android.material.textfield.TextInputLayout
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthException
import com.google.firebase.auth.GoogleAuthProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

private fun authErrorMessage(e: Exception?): String {
    val code = (e as? FirebaseAuthException)?.errorCode ?: return e?.localizedMessage ?: "Error"
    return when (code) {
        "ERROR_WRONG_PASSWORD" -> "Contraseña incorrecta."
        "ERROR_USER_NOT_FOUND" -> "Esta cuenta no existe."
        "ERROR_INVALID_EMAIL" -> "Correo inválido."
        "ERROR_USER_DISABLED" -> "La cuenta está deshabilitada."
        "ERROR_TOO_MANY_REQUESTS" -> "Demasiados intentos. Intenta más tarde."
        "ERROR_INVALID_CREDENTIAL",
        "ERROR_INVALID_LOGIN_CREDENTIAL" -> "Credenciales inválidas."
        else -> "[$code] ${e.localizedMessage ?: "Error de autenticación"}"
    }
}

class LoginActivity : AppCompatActivity() {

    // En producción déjalo en false: si ya hay sesión, saltamos el Login.
    private val FORCE_LOGIN_FOR_TESTS = false

    private lateinit var auth: FirebaseAuth
    private lateinit var oneTapClient: SignInClient

    private lateinit var toolbar: MaterialToolbar
    private lateinit var tilEmail: TextInputLayout
    private lateinit var tilPassword: TextInputLayout
    private lateinit var etEmail: EditText
    private lateinit var etPassword: EditText
    private lateinit var btnLogin: Button
    private lateinit var btnRegister: Button
    private lateinit var btnGoogle: Button
    private lateinit var tvForgot: TextView
    private lateinit var progress: ProgressBar

    private val launcher = registerForActivityResult(
        ActivityResultContracts.StartIntentSenderForResult()
    ) { result ->
        if (result.resultCode == RESULT_OK) {
            val credential = oneTapClient.getSignInCredentialFromIntent(result.data)
            val idToken = credential.googleIdToken
            val email = credential.id
            val displayName = credential.displayName ?: ""

            if (idToken != null && !email.isNullOrBlank()) {
                val cred = GoogleAuthProvider.getCredential(idToken, null)
                setLoading(true)
                auth.signInWithCredential(cred).addOnCompleteListener { task ->
                    if (task.isSuccessful) {
                        routeWithBackend(email, displayName)
                    } else {
                        setLoading(false)
                        Toast.makeText(this, "Error autenticando con Firebase", Toast.LENGTH_LONG).show()
                    }
                }
            } else {
                Toast.makeText(this, "No se obtuvo idToken de Google", Toast.LENGTH_LONG).show()
            }
        } else {
            Toast.makeText(this, "Inicio cancelado", Toast.LENGTH_SHORT).show()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_login)

        toolbar     = findViewById(R.id.toolbar)
        tilEmail    = findViewById(R.id.tilEmail)
        tilPassword = findViewById(R.id.tilPassword)
        etEmail     = findViewById(R.id.etEmail)
        etPassword  = findViewById(R.id.etPassword)
        btnLogin    = findViewById(R.id.btnLogin)
        btnRegister = findViewById(R.id.btnRegister)
        btnGoogle   = findViewById(R.id.btnGoogle)
        tvForgot    = findViewById(R.id.tvForgot)
        progress    = findViewById(R.id.progress)

        setSupportActionBar(toolbar)
        // Sin flecha back en Login
        supportActionBar?.setDisplayHomeAsUpEnabled(false)

        auth = FirebaseAuth.getInstance()
        oneTapClient = Identity.getSignInClient(this)

        // Si hay sesión y NO estás forzando login, decide:
        if (!FORCE_LOGIN_FOR_TESTS) {
            val currentEmail = auth.currentUser?.email
            if (!currentEmail.isNullOrBlank()) {
                routeWithBackend(currentEmail, auth.currentUser?.displayName ?: "")
                return
            }
        }

        btnLogin.setOnClickListener { signInWithEmail() }
        btnRegister.setOnClickListener { signUpWithEmail() }
        tvForgot.setOnClickListener { resetPassword() }
        btnGoogle.setOnClickListener { startGoogleOneTap() }
    }

    // Email/Password
    private fun signInWithEmail() {
        val email = etEmail.text.toString().trim()
        val pass  = etPassword.text.toString().trim()

        if (!validate(email, pass)) return
        setLoading(true)

        tilEmail.error = null; tilPassword.error = null
        auth.signInWithEmailAndPassword(email, pass).addOnCompleteListener { task ->
            if (task.isSuccessful) {
                routeWithBackend(email, auth.currentUser?.displayName ?: email.substringBefore("@"))
            } else {
                setLoading(false)
                Toast.makeText(this, authErrorMessage(task.exception), Toast.LENGTH_LONG).show()
            }
        }
    }

    private fun signUpWithEmail() {
        val email = etEmail.text.toString().trim()
        val pass  = etPassword.text.toString().trim()

        if (!validate(email, pass)) return
        setLoading(true)

        auth.createUserWithEmailAndPassword(email, pass).addOnCompleteListener { task ->
            if (task.isSuccessful) {
                goToRegisterPrefilled(
                    displayName = email.substringBefore("@"),
                    email = email
                )
            } else {
                setLoading(false)
                Toast.makeText(this, authErrorMessage(task.exception), Toast.LENGTH_LONG).show()
            }
        }
    }

    private fun resetPassword() {
        val email = etEmail.text.toString().trim()
        tilEmail.error = null
        if (email.isEmpty() || !Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
            tilEmail.error = "Ingresa un correo válido"
            return
        }
        setLoading(true)
        auth.sendPasswordResetEmail(email).addOnCompleteListener { t ->
            setLoading(false)
            if (t.isSuccessful) {
                Toast.makeText(this, "Si existe una cuenta con ese correo, recibirás instrucciones.", Toast.LENGTH_LONG).show()
            } else {
                Toast.makeText(this, authErrorMessage(t.exception), Toast.LENGTH_LONG).show()
            }
        }
    }

    // Google One Tap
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
                Toast.makeText(this, "No fue posible iniciar One Tap: ${it.localizedMessage}", Toast.LENGTH_LONG).show()
            }
    }

    // Routing según backend
    private fun routeWithBackend(email: String, displayName: String) {
        lifecycleScope.launch {
            try {
                val exists = ApiClient.userExists(email)
                if (exists) goToHome()
                else goToRegisterPrefilled(displayName.ifBlank { email.substringBefore("@") }, email)
            } catch (e: Exception) {
                Toast.makeText(this@LoginActivity, e.message ?: "Error de red", Toast.LENGTH_LONG).show()
            } finally {
                setLoading(false)
            }
        }
    }

    private fun goToRegisterPrefilled(displayName: String, email: String) {
        setLoading(false)
        startActivity(
            Intent(this, RegisterUserActivity::class.java)
                .putExtra("prefill_name", displayName)
                .putExtra("prefill_email", email)
        )
        finish()
    }

    private fun goToHome() {
        setLoading(false)
        startActivity(Intent(this, MainActivity::class.java))
        finish()
    }

    // Utils
    private fun validate(email: String, pass: String): Boolean {
        var ok = true
        tilEmail.error = null
        tilPassword.error = null
        if (email.isEmpty() || !Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
            tilEmail.error = "Correo no válido"; ok = false
        }
        if (pass.length < 6) {
            tilPassword.error = "Mínimo 6 caracteres"; ok = false
        }
        return ok
    }

    private fun setLoading(loading: Boolean) {
        progress.visibility = if (loading) View.VISIBLE else View.GONE
        btnLogin.isEnabled = !loading
        btnRegister.isEnabled = !loading
        btnGoogle.isEnabled = !loading
        tvForgot.isEnabled = !loading
    }

    private fun serverClientId(): String {
        return try { getString(R.string.default_web_client_id) }
        catch (_: Exception) { "TU_WEB_CLIENT_ID.apps.googleusercontent.com" }
    }
}