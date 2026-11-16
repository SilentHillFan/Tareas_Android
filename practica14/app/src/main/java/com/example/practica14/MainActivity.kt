package com.example.practica14

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.example.practica14.ui.theme.practica14Theme
import org.osmdroid.config.Configuration

/**
 * Practica 14 - GPS y Mapas.
 *
 * Configura OSMdroid una sola vez (preferencias y user agent) y luego
 * muestra la pantalla del mapa.
 */
class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val ctx = applicationContext
        Configuration.getInstance().load(
            ctx,
            ctx.getSharedPreferences("osmdroid", 0)
        )
        // User agent propio, obligatorio por la politica de uso de OpenStreetMap
        Configuration.getInstance().userAgentValue = "Practica14_AyalaHumberto/1.0"

        setContent {
            practica14Theme {
                MapaOSMScreen()
            }
        }
    }
}
