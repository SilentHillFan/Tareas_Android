package com.example.practica15

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import androidx.navigation.navDeepLink
import com.example.practica15.ui.PantallaDetalle
import com.example.practica15.ui.PantallaInicio
import com.example.practica15.ui.theme.practica15Theme
import kotlinx.coroutines.delay

private const val TAG = "MainActivityNav"

/**
 * Practica 15 - Notificaciones locales y push.
 *
 * Parte A: crea los canales al arrancar y navega a la pantalla de destino
 * cuando el usuario toca una notificacion (PendingIntent con deep link).
 *
 * Parte B: cuando llega un push de FCM, el servicio construye una
 * notificacion con el mismo deep link y la app abre el destino indicado
 * en el data payload.
 */
class MainActivity : ComponentActivity() {

    /**
     * Intent pendiente de procesar. Se guarda en estado para que Compose lo
     * consuma cuando el NavHost ya tenga el grafo cargado.
     */
    private val intentPendiente = mutableStateOf<Intent?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        // Los canales deben existir antes de cualquier notificacion
        NotificacionHelper.crearCanales(this)

        // Arranque desde launcher o desde una notificacion / deep link
        capturarIntent(intent)

        setContent {
            practica15Theme {
                val navController = rememberNavController()

                AppNavegacion(navController, intentPendiente)
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        capturarIntent(intent)
    }

    private fun capturarIntent(intent: Intent?) {
        if (intent == null) {
            Log.d(TAG, "capturarIntent: intent nulo")
            return
        }
        val esDestino = intent.data != null ||
                intent.hasExtra(NotificacionHelper.EXTRA_PANTALLA)
        Log.d(
            TAG,
            "capturarIntent: data=${intent.data} extras=" +
                    "pantalla=${intent.getStringExtra(NotificacionHelper.EXTRA_PANTALLA)} " +
                    "esDestino=$esDestino componente=${intent.component}"
        )
        if (esDestino) intentPendiente.value = intent
    }
}

/**
 * Grafo de navegacion:
 *   inicio  -> pantalla principal con los botones
 *   detalle -> destino de la notificacion y del deep link
 *
 * El deep link practica15://detalle/{pantalla}?id={id} esta declarado tanto
 * en el Manifest como en la ruta, y viaja dentro del PendingIntent de la
 * notificacion y del data payload de FCM.
 */
@Composable
private fun AppNavegacion(
    navController: NavHostController,
    intentPendiente: androidx.compose.runtime.MutableState<Intent?>
) {
    val destinoPendiente by intentPendiente

    LaunchedEffect(destinoPendiente) {
        val intent = destinoPendiente ?: return@LaunchedEffect

        // Espera a que el NavHost cargue su grafo
        var intentos = 0
        while (navController.currentDestination == null && intentos < 40) {
            delay(50)
            intentos++
        }

        val abierto = intent.data != null && navController.handleDeepLink(intent)
        Log.d(
            TAG,
            "navegacion: data=${intent.data} handleDeepLink=$abierto " +
                    "destinoActual=${navController.currentDestination?.route}"
        )

        if (!abierto) {
            // Respaldo si el deep link no coincide: se navega con los extras
            val pantalla = intent.getStringExtra(NotificacionHelper.EXTRA_PANTALLA)
            if (pantalla != null) {
                val idExtra = intent.getStringExtra(NotificacionHelper.EXTRA_ID) ?: "sin-datos"
                val origenExtra =
                    intent.getStringExtra(NotificacionHelper.EXTRA_ORIGEN) ?: "push (FCM)"
                val ruta = "detalle/$pantalla?id=$idExtra&origen=${Uri.encode(origenExtra)}"
                if (navController.currentDestination?.route != ruta) {
                    navController.navigate(ruta)
                }
            }
        }

        intentPendiente.value = null
    }

    NavHost(navController = navController, startDestination = "inicio") {
        composable("inicio") {
            PantallaInicio()
        }

        composable(
            route = "detalle/{pantalla}?id={id}&origen={origen}",
            arguments = listOf(
                navArgument("pantalla") { type = NavType.StringType },
                navArgument("id") {
                    type = NavType.StringType
                    defaultValue = "sin-datos"
                },
                navArgument("origen") {
                    type = NavType.StringType
                    defaultValue = "notificacion local"
                }
            ),
            deepLinks = listOf(
                navDeepLink {
                    uriPattern = "practica15://detalle/{pantalla}?id={id}&origen={origen}"
                },
                // Sin el parametro origen (notificaciones antiguas o payload simple)
                navDeepLink {
                    uriPattern = "practica15://detalle/{pantalla}?id={id}"
                }
            )
        ) { entrada ->
            PantallaDetalle(
                pantalla = entrada.arguments?.getString("pantalla") ?: "desconocido",
                id = entrada.arguments?.getString("id") ?: "sin-datos",
                origen = entrada.arguments?.getString("origen") ?: "notificacion local",
                onVolver = { navController.popBackStack() }
            )
        }
    }
}
