package com.example.vitalband

import android.content.Intent
import android.os.Bundle
import android.view.MenuItem
import android.widget.Toast
import androidx.activity.OnBackPressedCallback
import androidx.appcompat.app.ActionBarDrawerToggle
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.widget.Toolbar
import androidx.core.view.GravityCompat
import androidx.drawerlayout.widget.DrawerLayout
import com.example.vitalband.ConecxionBluethoot.FilterInfoFragment
import com.example.vitalband.ConecxionBluethoot.MonitoringFragment // ✅ Descomentado ya que estamos usando el Fragment
import com.example.vitalband.ConecxionBluethoot.OverlayUiCallback // ✅ Aseguramos la importación de la Interfaz
import com.example.vitalband.Login.LoginActivity
import com.google.android.material.navigation.NavigationView

class MainActivity : AppCompatActivity(), NavigationView.OnNavigationItemSelectedListener, OverlayUiCallback { // 👈 ✅ Ahora implementa la Interfaz

    private lateinit var drawerLayout: DrawerLayout
    private lateinit var navView: NavigationView
    private lateinit var toolbar: Toolbar

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        // 1. Vincular la Toolbar personalizada
        toolbar = findViewById(R.id.toolbar)
        setSupportActionBar(toolbar)

        // 2. Vincular componentes del Drawer
        drawerLayout = findViewById(R.id.drawerLayout)
        navView = findViewById(R.id.navView)

        // 3. Crear el botón de las 3 barritas (Hamburger Icon) animado
        val toggle = ActionBarDrawerToggle(
            this, drawerLayout, toolbar,
            R.string.navigation_drawer_open,
            R.string.navigation_drawer_close
        )
        drawerLayout.addDrawerListener(toggle)
        toggle.syncState()

        // Cambiar el color de las 3 barritas a blanco
        toggle.drawerArrowDrawable.color = resources.getColor(android.R.color.white, theme)

        // 4. Escuchar los clics del menú lateral
        navView.setNavigationItemSelectedListener(this)

        // 💡 CARGA INICIAL: Si la app arranca limpia, inyectamos el Fragment de inmediato
        if (savedInstanceState == null) {
            cargarFragmentoMonitoreo()
        }

        // 5. Manejar de forma segura el botón "Atrás" nativo del dispositivo
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                if (drawerLayout.isDrawerOpen(GravityCompat.START)) {
                    drawerLayout.closeDrawer(GravityCompat.START)
                } else {
                    isEnabled = false
                    onBackPressedDispatcher.onBackPressed()
                }
            }
        })
    }

    /**
     * Captura y procesa los clics de cada opción del menú desplegable
     */
    override fun onNavigationItemSelected(item: MenuItem): Boolean {
        when (item.itemId) {
            R.id.nav_monitor -> {
                // ✅ Activado de forma dinámica
                cargarFragmentoMonitoreo()
            }
            R.id.nav_clinical -> {
                val intent = Intent(this, ClinicalRegisterActivity::class.java)
                startActivity(intent)
            }
            // Cambia esto dentro del onNavigationItemSelected de tu MainActivity:
            R.id.nav_filter_info -> {
                supportFragmentManager.beginTransaction()
                    .replace(R.id.fragment_container, FilterInfoFragment())
                    .commit()
                supportActionBar?.title = "Algoritmo de Filtrado"
            }
            R.id.nav_logout -> {
                Toast.makeText(this, "Sesión Cerrada", Toast.LENGTH_SHORT).show()
                val intent = Intent(this, LoginActivity::class.java)
                intent.flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
                startActivity(intent)
                finish()
            }
        }

        // Cierra el menú automáticamente
        drawerLayout.closeDrawer(GravityCompat.START)
        return true
    }

    /**
     * Lanza de forma limpia e integra el fragmento pasándole los datos del Onboarding en memoria
     */
    private fun cargarFragmentoMonitoreo() {
        val fragmentoMonitor = MonitoringFragment()
        val datos = Bundle().apply {
            putString("TOKEN_SESION", intent.getStringExtra("TOKEN_SESION"))
            putInt("PACIENTE_ID", intent.getIntExtra("PACIENTE_ID", -1))
            putString("TELEFONO_EMERGENCIA", intent.getStringExtra("TELEFONO_EMERGENCIA"))
        }
        fragmentoMonitor.arguments = datos

        supportFragmentManager.beginTransaction()
            .replace(R.id.fragment_container, fragmentoMonitor)
            .commit()

        supportActionBar?.title = "Panel de Telemetría"
    }

    // ====================================================================
    // 🎛️ ACCIÓN DEL BOTÓN DE CANCELAR CRISIS DESDE LA OVERLAY DE ALTA PRIORIDAD
    // ====================================================================
    override fun onCrisisCancelada() {
        // Buscamos si el fragmento de monitoreo está en pantalla y le pasamos la orden de detener alertas
        val fragmentoActivo = supportFragmentManager.findFragmentById(R.id.fragment_container) as? MonitoringFragment
        fragmentoActivo?.onCrisisCancelada()
    }
}