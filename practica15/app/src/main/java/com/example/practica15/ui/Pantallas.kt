package com.example.practica15.ui

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.NotificationsNone
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.collectAsState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.example.practica15.EstadoFirebase
import com.example.practica15.NotificacionHelper
import com.google.firebase.messaging.FirebaseMessaging

private val Fondo = Color(0xFF101820)
private val Teal = Color(0xFF80CBC4)
private val Naranja = Color(0xFFFF8A65)

/**
 * Practica 15 - Parte A: pantalla principal.
 *
 * Botones que disparan notificaciones locales en los tres canales creados
 * y control del permiso POST_NOTIFICATIONS (Android 13+).
 */
@Composable
fun PantallaInicio() {
    val context = LocalContext.current

    // Estado del permiso de notificaciones (solo aplica en Android 13+)
    var permisoNotificaciones by remember {
        mutableStateOf(NotificacionHelper.puedeNotificar(context))
    }
    var ultimoAviso by remember { mutableStateOf("Sin notificaciones disparadas todavia") }

    val launcherPermiso = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { concedido ->
        permisoNotificaciones = NotificacionHelper.puedeNotificar(context)
        ultimoAviso = if (concedido) {
            "Permiso de notificaciones concedido"
        } else {
            "Permiso de notificaciones denegado"
        }
    }

    // En Android 13+ se pide el permiso al abrir la app por primera vez
    LaunchedEffect(Unit) {
        NotificacionHelper.crearCanales(context)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(
                context, Manifest.permission.POST_NOTIFICATIONS
            ) != PackageManager.PERMISSION_GRANTED
        ) {
            launcherPermiso.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
        permisoNotificaciones = NotificacionHelper.puedeNotificar(context)
    }

    fun disparar(id: Int, canal: String, titulo: String, texto: String) {
        NotificacionHelper.disparar(
            context = context,
            idNotificacion = id,
            titulo = titulo,
            texto = texto,
            canalId = canal,
            pantalla = "local",
            idDato = id.toString()
        )
        permisoNotificaciones = NotificacionHelper.puedeNotificar(context)
        ultimoAviso = if (permisoNotificaciones) {
            "Disparada: $titulo"
        } else {
            "No se pudo mostrar: revisa el permiso de notificaciones"
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Fondo)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 28.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Icon(
            imageVector = Icons.Filled.NotificationsActive,
            contentDescription = null,
            tint = Naranja,
            modifier = Modifier.size(56.dp)
        )
        Text(
            text = "PRACTICA 15",
            color = Teal,
            fontSize = 24.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 3.sp
        )
        Text(
            text = "Notificaciones locales y push (FCM)",
            color = Color.White.copy(alpha = 0.8f),
            fontSize = 15.sp,
            textAlign = TextAlign.Center
        )

        // ---------- Estado del permiso ----------
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(14.dp),
            colors = CardDefaults.cardColors(containerColor = Color(0xE61A2634))
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = if (permisoNotificaciones) "PERMISO: CONCEDIDO"
                    else "PERMISO: PENDIENTE",
                    color = if (permisoNotificaciones) Teal else Naranja,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.sp
                )
                Text(
                    text = ultimoAviso,
                    color = Color.White.copy(alpha = 0.75f),
                    fontSize = 13.sp,
                    textAlign = TextAlign.Center
                )
                if (!permisoNotificaciones) {
                    OutlinedButton(
                        onClick = {
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                launcherPermiso.launch(Manifest.permission.POST_NOTIFICATIONS)
                            }
                        }
                    ) {
                        Text(text = "Solicitar permiso")
                    }
                }
            }
        }

        // ---------- Firebase Cloud Messaging ----------
        val tokenFcm by EstadoFirebase.token.collectAsState()
        val payloadRecibido by EstadoFirebase.ultimoPayload.collectAsState()
        val errorFcm by EstadoFirebase.ultimoError.collectAsState()
        val clipboard = LocalClipboardManager.current
        var intentosToken by remember { mutableIntStateOf(0) }
        var copiado by remember { mutableStateOf(false) }

        // Se solicita el token del dispositivo para poder enviarle mensajes
        // de prueba desde Firebase Console o Postman
        LaunchedEffect(intentosToken) {
            try {
                FirebaseMessaging.getInstance().token.addOnCompleteListener { tarea ->
                    if (tarea.isSuccessful) {
                        EstadoFirebase.actualizarToken(tarea.result)
                    } else {
                        EstadoFirebase.registrarError(
                            tarea.exception?.message ?: "No se pudo obtener el token"
                        )
                    }
                }
            } catch (e: Exception) {
                EstadoFirebase.registrarError(
                    e.message ?: "Firebase no esta configurado en el proyecto"
                )
            }
        }

        Text(
            text = "FIREBASE CLOUD MESSAGING",
            color = Teal,
            fontSize = 13.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 2.sp,
            modifier = Modifier.fillMaxWidth()
        )

        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(14.dp),
            colors = CardDefaults.cardColors(containerColor = Color(0xE61A2634))
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "TOKEN DEL DISPOSITIVO",
                    color = Color.White.copy(alpha = 0.6f),
                    fontSize = 12.sp,
                    letterSpacing = 1.sp
                )
                Text(
                    text = tokenFcm ?: "Obteniendo token...",
                    color = if (tokenFcm != null) Naranja else Color.White.copy(alpha = 0.5f),
                    fontSize = 12.sp,
                    fontFamily = FontFamily.Monospace
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            tokenFcm?.let {
                                clipboard.setText(AnnotatedString(it))
                                copiado = true
                            }
                        },
                        enabled = tokenFcm != null,
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(text = if (copiado) "Copiado" else "Copiar token", fontSize = 12.sp)
                    }
                    OutlinedButton(
                        onClick = {
                            copiado = false
                            intentosToken++
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(text = "Actualizar", fontSize = 12.sp)
                    }
                }

                // Ultimo data payload recibido desde Firebase Console
                if (payloadRecibido != null) {
                    Text(
                        text = "ULTIMO DATA PAYLOAD RECIBIDO",
                        color = Color.White.copy(alpha = 0.6f),
                        fontSize = 12.sp,
                        letterSpacing = 1.sp
                    )
                    payloadRecibido!!.forEach { (clave, valor) ->
                        Text(
                            text = "$clave: $valor",
                            color = Teal,
                            fontSize = 12.sp,
                            fontFamily = FontFamily.Monospace
                        )
                    }
                }

                errorFcm?.let {
                    Text(
                        text = it,
                        color = Naranja,
                        fontSize = 12.sp,
                        textAlign = TextAlign.Center
                    )
                }
            }
        }

        // ---------- Botones de notificaciones locales ----------
        Text(
            text = "NOTIFICACIONES LOCALES",
            color = Teal,
            fontSize = 13.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 2.sp,
            modifier = Modifier.fillMaxWidth()
        )

        TarjetaBoton(
            titulo = "Importancia ALTA",
            detalle = "Canal Urgente: aparece de inmediato con sonido",
            icono = Icons.Filled.NotificationsActive,
            color = Naranja
        ) {
            disparar(
                1,
                NotificacionHelper.CANAL_URGENTE,
                "Aviso urgente",
                "Notificacion de importancia ALTA: se muestra de inmediato sobre la pantalla."
            )
        }

        TarjetaBoton(
            titulo = "Importancia DEFAULT",
            detalle = "Canal General: aparece con sonido normal",
            icono = Icons.Filled.Notifications,
            color = Teal
        ) {
            disparar(
                2,
                NotificacionHelper.CANAL_NORMAL,
                "Aviso general",
                "Notificacion de importancia DEFAULT: entra en la bandeja con sonido."
            )
        }

        TarjetaBoton(
            titulo = "Importancia BAJA",
            detalle = "Canal Informativo: solo bandeja, sin sonido",
            icono = Icons.Filled.NotificationsNone,
            color = Color(0xFF90A4AE)
        ) {
            disparar(
                3,
                NotificacionHelper.CANAL_BAJA,
                "Aviso informativo",
                "Notificacion de importancia BAJA: queda en la bandeja sin molestar."
            )
        }

        Text(
            text = "Toca cualquiera de las notificaciones para abrir la pantalla de detalle.",
            color = Color.White.copy(alpha = 0.55f),
            fontSize = 12.sp,
            textAlign = TextAlign.Center
        )
    }
}

/** Boton con titulo, descripcion e icono, usado en la pantalla principal. */
@Composable
private fun TarjetaBoton(
    titulo: String,
    detalle: String,
    icono: androidx.compose.ui.graphics.vector.ImageVector,
    color: Color,
    onClick: () -> Unit
) {
    Button(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        colors = ButtonDefaults.buttonColors(containerColor = color)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icono,
                contentDescription = null,
                modifier = Modifier.size(30.dp),
                tint = Color(0xFF101820)
            )
            Spacer(modifier = Modifier.size(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = titulo,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFF101820)
                )
                Text(
                    text = detalle,
                    fontSize = 12.sp,
                    color = Color(0xFF101820).copy(alpha = 0.75f)
                )
            }
        }
    }
}

/**
 * Practica 15 - Pantalla de destino.
 *
 * Es a donde llega el usuario al tocar la notificacion (PendingIntent) o
 * cuando el deep link del data payload indica navegar aqui.
 *
 * @param pantalla nombre del destino que viajo en la notificacion
 * @param id dato que viajo en la notificacion (data payload o extra)
 * @param origen "notificacion local" o "push (FCM)"
 */
@Composable
fun PantallaDetalle(
    pantalla: String,
    id: String,
    origen: String = "notificacion local",
    onVolver: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Fondo)
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(
            imageVector = Icons.Filled.NotificationsActive,
            contentDescription = null,
            tint = Teal,
            modifier = Modifier.size(64.dp)
        )
        Spacer(modifier = Modifier.height(20.dp))
        Text(
            text = "PANTALLA DE DESTINO",
            color = Teal,
            fontSize = 20.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 2.sp,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(24.dp))

        DatoDetalle(etiqueta = "Destino", valor = pantalla)
        DatoDetalle(etiqueta = "Id recibido", valor = id)
        DatoDetalle(etiqueta = "Abierta desde", valor = origen)

        Spacer(modifier = Modifier.height(32.dp))
        Button(onClick = onVolver, shape = RoundedCornerShape(12.dp)) {
            Icon(
                imageVector = Icons.Filled.ArrowBack,
                contentDescription = null,
                modifier = Modifier.size(18.dp)
            )
            Text(text = "  Volver al inicio")
        }
    }
}

@Composable
private fun DatoDetalle(etiqueta: String, valor: String) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = Color(0xE61A2634))
    ) {
        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
            Text(
                text = etiqueta,
                color = Color.White.copy(alpha = 0.6f),
                fontSize = 12.sp,
                letterSpacing = 1.sp
            )
            Text(
                text = valor,
                color = Naranja,
                fontSize = 16.sp,
                fontFamily = FontFamily.Monospace
            )
        }
    }
}
