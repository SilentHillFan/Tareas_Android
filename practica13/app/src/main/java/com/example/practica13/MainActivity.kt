package com.example.practica13

import android.content.Context
import android.hardware.SensorManager
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.example.practica13.presentation.BurbujaScreen
import com.example.practica13.ui.theme.practica13Theme

/**
 * Practica 13 - Manejo de Sensores.
 *
 * Aqui obtenemos el servicio nativo de sensores de Android y se lo pasamos
 * a la pantalla. Es el enlace entre el hardware y la interfaz.
 */
class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        // Obtenemos el servicio nativo de Sensores de Android
        val sensorManager = getSystemService(Context.SENSOR_SERVICE) as SensorManager

        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            practica13Theme {
                BurbujaScreen(sensorManager = sensorManager)
            }
        }
    }
}
