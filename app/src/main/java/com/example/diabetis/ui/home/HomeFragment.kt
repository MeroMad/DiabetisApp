package com.example.diabetis.ui.home

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import androidx.navigation.fragment.findNavController
import com.example.diabetis.R
import com.example.diabetis.databinding.FragmentHomeBinding
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

class HomeFragment : Fragment() {

    private var _binding: FragmentHomeBinding? = null
    private val binding get() = _binding!!

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentHomeBinding.inflate(inflater, container, false)

        // Footer: navegación usando los IDs reales del XML
        binding.navHome.setOnClickListener {
            loadMockFor(binding.calendarView.date)
        }
        binding.navComidas.setOnClickListener {
            safeNavigate(R.id.nav_registro_comidas)
        }
        binding.navActividad.setOnClickListener {
            safeNavigate(R.id.nav_calorias_quemadas)
        }
        binding.navMas.setOnClickListener {
            safeNavigate(R.id.nav_slideshow)
        }

        // Escucha cambio de fecha
        binding.calendarView.setOnDateChangeListener { _, year, month, dayOfMonth ->
            val cal = Calendar.getInstance().apply {
                set(Calendar.YEAR, year)
                set(Calendar.MONTH, month)
                set(Calendar.DAY_OF_MONTH, dayOfMonth)
                set(Calendar.HOUR_OF_DAY, 0)
                set(Calendar.MINUTE, 0)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }
            loadMockFor(cal.timeInMillis)
        }

        // Carga inicial (usa la fecha actual del CalendarView)
        loadMockFor(binding.calendarView.date)
        return binding.root
    }

    private fun safeNavigate(destId: Int) {
        val navController = findNavController()
        val hasDest = runCatching {
            navController.graph.findNode(destId) != null
        }.getOrDefault(false)

        if (hasDest) {
            navController.navigate(destId)
        } else {
            Toast.makeText(
                requireContext(),
                "Destino de navegación no encontrado (id=$destId). Verifica tu navigation graph.",
                Toast.LENGTH_SHORT
            ).show()
        }
    }

    /**
     * Simula datos según la fecha seleccionada.
     * Como quitaste los IDs de métricas, solo actualizamos el subtítulo del topBar
     * y mostramos un Toast con los valores simulados. Las tarjetas quedan estáticas.
     */
    private fun loadMockFor(dayMillis: Long) {
        val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault())
        val fecha = sdf.format(dayMillis)

        viewLifecycleOwner.lifecycleScope.launch {
            // feedback visual rápido
            binding.topBar.subtitle = "Cargando…"

            delay(250)

            val cal = Calendar.getInstance().apply { timeInMillis = dayMillis }
            val d = cal.get(Calendar.DAY_OF_MONTH)

            val nombre = when (d % 4) {
                0 -> "Avena con leche"
                1 -> "Ensalada de pollo"
                2 -> "Arroz con frijoles"
                else -> "Yogurt con fruta"
            }
            val kcalCons = 180 + (d % 5) * 40
            val kcalQuem = 150 + (d % 6) * 30
            val carbsG  = 20 + (d % 7) * 5

            // Mostramos todo en el subtítulo del TopBar (único id disponible para texto dinámico)
            binding.topBar.subtitle = "Resumen $fecha · $nombre · ${kcalCons} kcal · ${carbsG} g CH"

            // Y también en un Toast (opcional, para confirmar al usuario que cambió la fecha)
            Toast.makeText(
                requireContext(),
                "($fecha) $nombre | In: ${kcalCons} kcal · Out: ${kcalQuem} kcal · CH: ${carbsG} g",
                Toast.LENGTH_SHORT
            ).show()
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
