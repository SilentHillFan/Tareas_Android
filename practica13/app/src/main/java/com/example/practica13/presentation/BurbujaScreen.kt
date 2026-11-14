package com.example.practica13.presentation

import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.sqrt

/**
 * Practica 13 - Manejo de Sensores.
 *
 * Pantalla unica que hace tres cosas a la vez:
 *   1. Mueve una burbuja dentro de un circulo como un "nivel de burbuja".
 *   2. Muestra en tiempo real los valores de los ejes X, Y y Z.
 *   3. Detecta una sacudida (shake) y reacciona visualmente.
 *
 * El sensor se enciende con DisposableEffect y se apaga en onDispose,
 * para no gastar bateria cuando la pantalla se cierra.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BurbujaScreen(sensorManager: SensorManager) {

    // --- 1. Posicion de la burbuja (nivel) ---
    var offsetX by remember { mutableFloatStateOf(0f) }
    var offsetY by remember { mutableFloatStateOf(0f) }

    // --- 2. Lectura cruda de los tres ejes ---
    var ejeX by remember { mutableFloatStateOf(0f) }
    var ejeY by remember { mutableFloatStateOf(0f) }
    var ejeZ by remember { mutableFloatStateOf(0f) }

    // --- 3. Estado de la sacudida ---
    var sacudidaDetectada by remember { mutableStateOf(false) }
    var contadorSacudidas by remember { mutableIntStateOf(0) }
    var fuerzaActual by remember { mutableFloatStateOf(0f) }

    // Factor de sensibilidad de la burbuja
    val sensibilidad = 50f

    // Limite del circulo exterior (250dp / 2 = 125 aprox)
    val radioMaximo = 250f

    // Umbral de sacudida en m/s2 y tiempo minimo entre disparos
    val umbralSacudida = 8f
    val cooldownMs = 1200L
    val ultimoShake = remember { longArrayOf(0L) }

    // Animacion del fondo: gris oscuro en reposo, rojo durante la sacudida
    val fondo by animateColorAsState(
        targetValue = if (sacudidaDetectada) Color(0xFFB71C1C) else Color.DarkGray,
        animationSpec = tween(durationMillis = 250),
        label = "fondoSacudida"
    )

    // El mensaje flotante se oculta solo despues de un momento
    LaunchedEffect(sacudidaDetectada) {
        if (sacudidaDetectada) {
            delay(1500)
            sacudidaDetectada = false
        }
    }

    DisposableEffect(Unit) {
        val listener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent?) {
                event?.let {
                    val x = it.values[0]
                    val y = it.values[1]
                    val z = it.values[2]

                    // 1. Lectura en vivo de los tres ejes
                    ejeX = x
                    ejeY = y
                    ejeZ = z

                    // 2. Burbuja: se desplaza segun X e Y con sensibilidad
                    val rawX = -x * sensibilidad
                    val rawY = y * sensibilidad

                    // Distancia real desde el centro (Teorema de Pitagoras)
                    val distancia = sqrt((rawX * rawX) + (rawY * rawY))

                    if (distancia > radioMaximo) {
                        // Se mantiene la burbuja justo en la orilla
                        val proporcion = radioMaximo / distancia
                        offsetX = rawX * proporcion
                        offsetY = rawY * proporcion
                    } else {
                        offsetX = rawX
                        offsetY = rawY
                    }

                    // 3. Sacudida: aceleracion vectorial menos la gravedad
                    val fuerza = sqrt((x * x) + (y * y) + (z * z))
                    fuerzaActual = fuerza

                    val delta = abs(fuerza - SensorManager.GRAVITY_EARTH)
                    val ahora = System.currentTimeMillis()

                    // Cooldown para que no dispare en rafaga
                    if (delta > umbralSacudida && ahora - ultimoShake[0] > cooldownMs) {
                        ultimoShake[0] = ahora
                        contadorSacudidas += 1
                        sacudidaDetectada = true
                    }
                }
            }

            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}
        }

        val acelerometro = sensorManager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
        sensorManager.registerListener(
            listener,
            acelerometro,
            SensorManager.SENSOR_DELAY_GAME
        )

        onDispose {
            sensorManager.unregisterListener(listener)
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Nivel de Burbuja") },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.primaryContainer
                )
            )
        }
    ) { paddingValues ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .background(fondo),
            contentAlignment = Alignment.Center
        ) {

            // ---------- Circulo exterior + burbuja ----------
            Box(
                modifier = Modifier
                    .size(250.dp)
                    .border(4.dp, Color.White, CircleShape)
                    .background(Color.Black, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                // Anillo de referencia en el centro
                Box(
                    modifier = Modifier
                        .size(50.dp)
                        .border(2.dp, Color.Red, CircleShape)
                )

                // La burbuja verde que se mueve con los ejes X e Y
                Box(
                    modifier = Modifier
                        .offset { IntOffset(offsetX.roundToInt(), offsetY.roundToInt()) }
                        .size(40.dp)
                        .background(Color(0xFF00FF00), CircleShape)
                )
            }

            // ---------- Lectura de los tres ejes ----------
            Card(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 24.dp)
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(
                    containerColor = Color(0xE6101820)
                )
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = "ACELEROMETRO",
                        color = Color(0xFF80CBC4),
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 2.sp
                    )
                    FilaEje("Eje X", ejeX, Color(0xFFFF8A65))
                    FilaEje("Eje Y", ejeY, Color(0xFF64B5F6))
                    FilaEje("Eje Z", ejeZ, Color(0xFFAED581))

                    Text(
                        text = "Fuerza: %.2f m/s2  |  Sacudidas: %d".format(
                            fuerzaActual,
                            contadorSacudidas
                        ),
                        color = Color.White.copy(alpha = 0.7f),
                        fontSize = 12.sp,
                        fontFamily = FontFamily.Monospace
                    )
                }
            }

            // ---------- Mensaje flotante al sacudir ----------
            AnimatedVisibility(
                visible = sacudidaDetectada,
                enter = slideInVertically(animationSpec = tween(250)) { -it } + fadeIn(),
                exit = slideOutVertically(animationSpec = tween(250)) { -it } + fadeOut(),
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 16.dp)
            ) {
                Card(
                    shape = RoundedCornerShape(24.dp),
                    colors = CardDefaults.cardColors(containerColor = Color(0xFFFFD54F))
                ) {
                    Text(
                        text = "  ¡Sacudida detectada!  ",
                        color = Color(0xFF3E2723),
                        fontSize = 18.sp,
                        fontWeight = FontWeight.ExtraBold,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                    )
                }
            }
        }
    }
}

/** Fila de lectura de un eje: etiqueta a la izquierda y valor a la derecha. */
@Composable
private fun FilaEje(etiqueta: String, valor: Float, color: Color) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = etiqueta,
            color = color,
            fontSize = 18.sp,
            fontWeight = FontWeight.Bold
        )
        Text(
            text = "%.2f".format(valor),
            color = Color.White,
            fontSize = 18.sp,
            fontFamily = FontFamily.Monospace
        )
    }
}
