package com.example.diabetis

import android.app.AlertDialog
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import com.google.android.material.appbar.MaterialToolbar
import com.google.android.material.button.MaterialButtonToggleGroup
import com.google.android.material.chip.Chip
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.progressindicator.CircularProgressIndicator
import com.google.android.material.textfield.TextInputEditText
import com.google.firebase.auth.EmailAuthProvider
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.UserProfileChangeRequest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject

class EditProfileActivity : AppCompatActivity() {

    private lateinit var toolbar: MaterialToolbar
    private lateinit var etNombre: TextInputEditText
    private lateinit var etEmail: TextInputEditText
    private lateinit var tgSexo: MaterialButtonToggleGroup
    private lateinit var etPeso: TextInputEditText
    private lateinit var etAltura: TextInputEditText
    private lateinit var chipVerified: Chip
    private lateinit var btnGuardar: View
    private lateinit var btnVerify: View
    private lateinit var pb: CircularProgressIndicator

    // NUEVO: botones de contraseña
    private lateinit var btnSendResetEmail: View
    private lateinit var btnChangePassword: View

    private val auth by lazy { FirebaseAuth.getInstance() }
    private var sexoSeleccionado: String? = null // "F"|"M"|"O"|null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_edit_profile)

        // UI
        toolbar            = findViewById(R.id.toolbar)
        etNombre           = findViewById(R.id.etNombre)
        etEmail            = findViewById(R.id.etEmail)
        tgSexo             = findViewById(R.id.tgSexo)
        etPeso             = findViewById(R.id.etPeso)
        etAltura           = findViewById(R.id.etAltura)
        chipVerified       = findViewById(R.id.chipVerified)
        btnGuardar         = findViewById(R.id.btnGuardar)
        btnVerify          = findViewById(R.id.btnVerify)
        pb                 = findViewById(R.id.pb)
        btnSendResetEmail  = findViewById(R.id.btnSendResetEmail)   // NUEVO
        btnChangePassword  = findViewById(R.id.btnChangePassword)   // NUEVO

        setSupportActionBar(toolbar)
        toolbar.setNavigationIcon(R.drawable.ic_arrow_back_24)
        toolbar.setNavigationOnClickListener { finish() }
        toolbar.title = getString(R.string.edit_profile)

        tgSexo.addOnButtonCheckedListener { _, id, checked ->
            if (checked) {
                sexoSeleccionado = when (id) {
                    R.id.btnFem  -> "F"
                    R.id.btnMas  -> "M"
                    R.id.btnOtro -> "O"
                    else -> null
                }
            } else if (tgSexo.checkedButtonId == View.NO_ID) {
                sexoSeleccionado = null
            }
        }

        preload()

        btnGuardar.setOnClickListener { saveChanges() }
        btnVerify.setOnClickListener { sendVerification() }

        // NUEVO: RESTABLECIMIENTO
        btnSendResetEmail.setOnClickListener { sendResetEmail() }
        btnChangePassword.setOnClickListener { showChangePasswordDialog() }
    }

    private fun setLoading(show: Boolean) {
        pb.visibility = if (show) View.VISIBLE else View.GONE
        btnGuardar.isEnabled = !show
        btnVerify.isEnabled = !show
        btnSendResetEmail.isEnabled = !show
        btnChangePassword.isEnabled = !show
    }

    private fun preload() {
        val user = auth.currentUser ?: return
        val email = user.email ?: return
        val name = user.displayName ?: email.substringBefore("@")

        etNombre.setText(name)
        etEmail.setText(email)   // deja este campo no editable en el XML
        chipVerified.text = if (user.isEmailVerified)
            getString(R.string.email_verified) else getString(R.string.email_not_verified)
        chipVerified.isChecked = user.isEmailVerified

        setLoading(true)
        lifecycleScope.launch {
            try {
                val js = withContext(Dispatchers.IO) { ApiClient.getUserByEmail(email) }
                js?.let { fillFromBackend(it) }
            } catch (e: Exception) {
                Toast.makeText(this@EditProfileActivity, e.message ?: "Error al cargar perfil", Toast.LENGTH_LONG).show()
            } finally {
                setLoading(false)
            }
        }
    }

    private fun fillFromBackend(js: JSONObject) {
        etNombre.setText(js.optString("nombre", etNombre.text?.toString() ?: ""))

        when (js.optString("sexo", "")) {
            "F" -> tgSexo.check(R.id.btnFem).also { sexoSeleccionado = "F" }
            "M" -> tgSexo.check(R.id.btnMas).also { sexoSeleccionado = "M" }
            "O" -> tgSexo.check(R.id.btnOtro).also { sexoSeleccionado = "O" }
        }

        js.optDouble("peso_kg", Double.NaN).let { if (!it.isNaN()) etPeso.setText(it.toString()) }
        js.optDouble("altura_cm", Double.NaN).let { if (!it.isNaN()) etAltura.setText(it.toString()) }
    }

    private fun saveChanges() {
        val nombre = etNombre.text?.toString()?.trim().orEmpty()
        if (nombre.isEmpty()) {
            Toast.makeText(this, "El nombre es requerido", Toast.LENGTH_SHORT).show()
            return
        }

        setLoading(true)
        lifecycleScope.launch {
            try {
                auth.currentUser?.updateProfile(
                    UserProfileChangeRequest.Builder()
                        .setDisplayName(nombre)
                        .build()
                )
                Toast.makeText(this@EditProfileActivity, "Nombre actualizado", Toast.LENGTH_LONG).show()
                finish()
            } catch (e: Exception) {
                Toast.makeText(this@EditProfileActivity, e.message ?: "No se pudo guardar", Toast.LENGTH_LONG).show()
            } finally {
                setLoading(false)
            }
        }
    }

    private fun sendVerification() {
        val user = auth.currentUser ?: return
        if (user.isEmailVerified) {
            Toast.makeText(this, "Tu correo ya está verificado", Toast.LENGTH_SHORT).show()
            return
        }
        setLoading(true)
        user.sendEmailVerification().addOnCompleteListener {
            setLoading(false)
            if (it.isSuccessful) {
                Toast.makeText(this, "Te enviamos un correo de verificación", Toast.LENGTH_LONG).show()
            } else {
                Toast.makeText(this, it.exception?.localizedMessage ?: "No se pudo enviar el correo", Toast.LENGTH_LONG).show()
            }
        }
    }

    // ========= NUEVO: opción 1 – enviar email de restablecimiento =========
    private fun sendResetEmail() {
        val email = auth.currentUser?.email
        if (email.isNullOrBlank()) {
            Toast.makeText(this, "No se encontró tu correo", Toast.LENGTH_LONG).show()
            return
        }
        setLoading(true)
        auth.sendPasswordResetEmail(email).addOnCompleteListener {
            setLoading(false)
            if (it.isSuccessful) {
                Toast.makeText(this, "Te enviamos un enlace para restablecer tu contraseña", Toast.LENGTH_LONG).show()
            } else {
                Toast.makeText(this, it.exception?.localizedMessage ?: "No se pudo enviar el enlace", Toast.LENGTH_LONG).show()
            }
        }
    }

    // ========= NUEVO: opción 2 – cambiar contraseña desde la app =========
    private fun showChangePasswordDialog() {
        val ctx = this
        val view = LayoutInflater.from(ctx).inflate(R.layout.dialog_change_password, null, false)
        val etCurrent = view.findViewById<TextInputEditText>(R.id.etCurrentPassword)
        val etNew     = view.findViewById<TextInputEditText>(R.id.etNewPassword)
        val etConfirm = view.findViewById<TextInputEditText>(R.id.etConfirmPassword)

        MaterialAlertDialogBuilder(ctx)
            .setTitle(R.string.change_password)
            .setView(view)
            .setNegativeButton(android.R.string.cancel, null)
            .setPositiveButton(R.string.save, null) // asignamos listener manualmente
            .create()
            .also { dialog ->
                dialog.setOnShowListener {
                    dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
                        val current = etCurrent.text?.toString()?.trim().orEmpty()
                        val newPass = etNew.text?.toString()?.trim().orEmpty()
                        val confirm = etConfirm.text?.toString()?.trim().orEmpty()

                        if (newPass.length < 6) {
                            Toast.makeText(ctx, R.string.password_min_len, Toast.LENGTH_LONG).show()
                            return@setOnClickListener
                        }
                        if (newPass != confirm) {
                            Toast.makeText(ctx, R.string.password_mismatch, Toast.LENGTH_LONG).show()
                            return@setOnClickListener
                        }

                        val user = auth.currentUser
                        val email = user?.email
                        if (user == null || email.isNullOrBlank()) {
                            Toast.makeText(ctx, "Sesión inválida", Toast.LENGTH_LONG).show()
                            return@setOnClickListener
                        }

                        setLoading(true)
                        // Reautenticar con email+password actuales; si la cuenta es de Google sin password, fallará.
                        val credential = EmailAuthProvider.getCredential(email, current)
                        user.reauthenticate(credential).addOnCompleteListener { reauth ->
                            if (reauth.isSuccessful) {
                                user.updatePassword(newPass).addOnCompleteListener { upd ->
                                    setLoading(false)
                                    if (upd.isSuccessful) {
                                        Toast.makeText(ctx, R.string.password_updated, Toast.LENGTH_LONG).show()
                                        dialog.dismiss()
                                    } else {
                                        Toast.makeText(ctx, upd.exception?.localizedMessage ?: "No se pudo actualizar", Toast.LENGTH_LONG).show()
                                    }
                                }
                            } else {
                                setLoading(false)
                                Toast.makeText(
                                    ctx,
                                    getString(R.string.reauth_failed_use_reset),
                                    Toast.LENGTH_LONG
                                ).show()
                            }
                        }
                    }
                }
                dialog.show()
            }
    }
}