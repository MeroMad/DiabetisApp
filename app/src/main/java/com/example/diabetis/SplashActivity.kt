package com.example.diabetis

import android.content.Intent
import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import com.google.firebase.auth.FirebaseAuth
import kotlinx.coroutines.launch

class SplashActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val user = FirebaseAuth.getInstance().currentUser
        if (user == null) {
            startActivity(Intent(this, LoginActivity::class.java))
            finish()
            return
        }

        val email = user.email
        val display = user.displayName ?: email?.substringBefore("@") ?: getString(R.string.header_user_placeholder)

        if (email.isNullOrBlank()) {
            startActivity(Intent(this, LoginActivity::class.java))
            finish()
            return
        }

        lifecycleScope.launch {
            val exists = ApiClient.userExists(email)
            if (exists) {
                startActivity(Intent(this@SplashActivity, MainActivity::class.java))
            } else {
                startActivity(
                    Intent(this@SplashActivity, RegisterUserActivity::class.java)
                        .putExtra("prefill_name", display)
                        .putExtra("prefill_email", email)
                )
            }
            finish()
        }
    }
}