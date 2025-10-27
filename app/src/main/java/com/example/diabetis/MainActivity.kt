package com.example.diabetis

import android.content.Intent
import android.os.Bundle
import android.view.Menu
import com.google.android.material.snackbar.Snackbar
import com.google.android.material.navigation.NavigationView
import androidx.navigation.findNavController
import androidx.navigation.ui.AppBarConfiguration
import androidx.navigation.ui.navigateUp
import androidx.navigation.ui.setupActionBarWithNavController
import androidx.navigation.ui.setupWithNavController
import androidx.drawerlayout.widget.DrawerLayout
import androidx.appcompat.app.AppCompatActivity
import com.example.diabetis.databinding.ActivityMainBinding
import com.google.firebase.auth.FirebaseAuth

class MainActivity : AppCompatActivity() {

    private lateinit var appBarConfiguration: AppBarConfiguration
    private lateinit var binding: ActivityMainBinding
    private lateinit var auth: FirebaseAuth

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        auth = FirebaseAuth.getInstance()

        // ✅ Si no hay sesión iniciada, vuelve al Login
        val currentUser = auth.currentUser
        if (currentUser == null) {
            startActivity(Intent(this, LoginActivity::class.java))
            finish()
            return
        }

        // ✅ Si sí hay usuario, sigue normal
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        setSupportActionBar(binding.appBarMain.toolbar)

        // (Opcional) Acción del FAB
        binding.appBarMain.fab.setOnClickListener { view ->
            Snackbar.make(view, "Acción rápida", Snackbar.LENGTH_LONG)
                .setAction("OK", null)
                .setAnchorView(R.id.fab)
                .show()
        }

        val drawerLayout: DrawerLayout = binding.drawerLayout
        val navView: NavigationView = binding.navView
        val navController = findNavController(R.id.nav_host_fragment_content_main)

        // Solo destinos manejados por Navigation
        appBarConfiguration = AppBarConfiguration(
            setOf(
                R.id.nav_home,
                R.id.nav_slideshow
            ),
            drawerLayout
        )
        setupActionBarWithNavController(navController, appBarConfiguration)
        navView.setupWithNavController(navController)

        // 🔗 Intercepta los ítems del menú que abren Activities externas
        navView.setNavigationItemSelectedListener { item ->
            val handled = when (item.itemId) {

                R.id.nav_registro_productos -> {
                    startActivity(Intent(this, RegistroDeproductoActivity::class.java))
                    true
                }

                R.id.nav_registro_comidas -> {
                    startActivity(Intent(this, RegistroDecomidaActivity::class.java))
                    true
                }

                R.id.nav_historial_comidas -> {
                    startActivity(Intent(this, HistorialComidasActivity::class.java))
                    true
                }

                R.id.nav_historial_productos -> {
                    startActivity(Intent(this, HistorialProductosActivity::class.java))
                    true
                }

                R.id.nav_calorias_quemadas -> {
                    startActivity(Intent(this, GpsMetsActivity::class.java))
                    true
                }

                else -> {
                    try {
                        navController.navigate(item.itemId)
                        true
                    } catch (_: Exception) {
                        false
                    }
                }
            }

            item.isChecked = handled
            drawerLayout.closeDrawers()
            handled
        }
    }

    override fun onCreateOptionsMenu(menu: Menu): Boolean {
        menuInflater.inflate(R.menu.main, menu)
        return true
    }

    override fun onSupportNavigateUp(): Boolean {
        val navController = findNavController(R.id.nav_host_fragment_content_main)
        return navController.navigateUp(appBarConfiguration) || super.onSupportNavigateUp()
    }
}
