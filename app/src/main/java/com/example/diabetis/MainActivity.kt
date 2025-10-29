package com.example.diabetis

import android.content.Intent
import android.os.Bundle
import android.view.Menu
import android.widget.ImageButton
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.drawerlayout.widget.DrawerLayout
import androidx.navigation.findNavController
import androidx.navigation.ui.AppBarConfiguration
import androidx.navigation.ui.navigateUp
import androidx.navigation.ui.setupActionBarWithNavController
import androidx.navigation.ui.setupWithNavController
import com.example.diabetis.databinding.ActivityMainBinding
import com.google.android.gms.auth.api.identity.Identity
import com.google.android.material.navigation.NavigationView
import com.google.android.material.snackbar.Snackbar
import com.google.firebase.auth.FirebaseAuth

class MainActivity : AppCompatActivity() {

    private lateinit var appBarConfiguration: AppBarConfiguration
    private lateinit var binding: ActivityMainBinding
    private lateinit var auth: FirebaseAuth

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        auth = FirebaseAuth.getInstance()

        // Sin sesión: vuelve a Login
        val currentUser = auth.currentUser
        if (currentUser == null) {
            startActivity(Intent(this, LoginActivity::class.java))
            finish()
            return
        }

        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        setSupportActionBar(binding.appBarMain.toolbar)

        binding.appBarMain.fab.setOnClickListener { view ->
            Snackbar.make(view, "Acción rápida", Snackbar.LENGTH_LONG)
                .setAction("OK", null)
                .setAnchorView(R.id.fab)
                .show()
        }

        val drawerLayout: DrawerLayout = binding.drawerLayout
        val navView: NavigationView = binding.navView
        val navController = findNavController(R.id.nav_host_fragment_content_main)

        appBarConfiguration = AppBarConfiguration(
            setOf(
                R.id.nav_home,
                R.id.nav_slideshow
            ),
            drawerLayout
        )
        setupActionBarWithNavController(navController, appBarConfiguration)
        navView.setupWithNavController(navController)

        // Header: mostrar nombre sin correo
        val header = navView.getHeaderView(0)
        val tvHeaderName = header.findViewById<TextView>(R.id.tvHeaderName)
        val btnHeaderEdit = header.findViewById<ImageButton>(R.id.btnHeaderEdit)

        val displayName = currentUser.displayName
            ?: currentUser.email?.substringBefore("@")
            ?: getString(R.string.header_user_placeholder)
        tvHeaderName.text = displayName

        btnHeaderEdit.setOnClickListener {
            startActivity(Intent(this, EditProfileActivity::class.java))
        }

        // Items del menú lateral (actividades y logout)
        navView.setNavigationItemSelectedListener { item ->
            val handled = when (item.itemId) {
                R.id.nav_registro_productos -> {
                    startActivity(Intent(this, RegistroDeproductoActivity::class.java)); true
                }
                R.id.nav_registro_comidas -> {
                    startActivity(Intent(this, RegistroDecomidaActivity::class.java)); true
                }
                R.id.nav_historial_comidas -> {
                    startActivity(Intent(this, HistorialComidasActivity::class.java)); true
                }
                R.id.nav_historial_productos -> {
                    startActivity(Intent(this, HistorialProductosActivity::class.java)); true
                }
                R.id.nav_calorias_quemadas -> {
                    startActivity(Intent(this, GpsMetsActivity::class.java)); true
                }
                R.id.nav_logout -> {
                    doLogout(); true
                }
                else -> {
                    try { navController.navigate(item.itemId); true } catch (_: Exception) { false }
                }
            }
            item.isChecked = handled
            drawerLayout.closeDrawers()
            handled
        }
    }

    // Ocultar overflow de los 3 puntos (no usamos menú aquí)
    override fun onCreateOptionsMenu(menu: Menu): Boolean = false

    override fun onSupportNavigateUp(): Boolean {
        val navController = findNavController(R.id.nav_host_fragment_content_main)
        return navController.navigateUp(appBarConfiguration) || super.onSupportNavigateUp()
    }

    private fun doLogout() {
        FirebaseAuth.getInstance().signOut()
        try { Identity.getSignInClient(this).signOut() } catch (_: Exception) {}

        val i = Intent(this, LoginActivity::class.java)
        i.flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
        startActivity(i)
        finish()
    }
}