package com.example.practica15

import android.util.Log
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage

/**
 * Practica 15 - Parte B: servicio de recepcion de mensajes de FCM.
 *
 * Se ejecuta tanto en primer plano como en segundo plano:
 *   - [onNewToken] publica el token del dispositivo para poder enviarle
 *     mensajes de prueba desde Firebase Console o Postman.
 *   - [onMessageReceived] procesa el data payload, lo publica en la interfaz
 *     y muestra una notificacion local cuyo PendingIntent abre la app en el
 *     destino indicado por los datos (navegacion por deep link).
 */
class MiFirebaseMessagingService : FirebaseMessagingService() {

    companion object {
        private const val TAG = "FCMService"
        private const val ID_NOTIFICACION_PUSH = 900
    }

    override fun onNewToken(token: String) {
        Log.d(TAG, "Nuevo token FCM: $token")
        EstadoFirebase.actualizarToken(token)
    }

    override fun onMessageReceived(remoteMessage: RemoteMessage) {
        Log.d(TAG, "Mensaje recibido de: ${remoteMessage.from}")

        // Los canales deben existir antes de construir la notificacion
        NotificacionHelper.crearCanales(this)

        // --- Data payload: clave/valor enviados por Firebase Console ---
        val data = remoteMessage.data
        val pantalla = data["pantalla"] ?: "push"
        val id = data["id"] ?: remoteMessage.messageId ?: "sin-id"
        val titulo = data["titulo"]
            ?: remoteMessage.notification?.title
            ?: "Notificacion push"
        val texto = data["mensaje"]
            ?: remoteMessage.notification?.body
            ?: "Mensaje recibido desde Firebase"

        // Se publica el payload completo para que la app lo muestre
        val payload = buildMap {
            data.forEach { (clave, valor) -> put("data.$clave", valor) }
            remoteMessage.messageId?.let { put("messageId", it) }
            remoteMessage.from?.let { put("from", it) }
            remoteMessage.notification?.title?.let { put("notification.title", it) }
            remoteMessage.notification?.body?.let { put("notification.body", it) }
        }
        EstadoFirebase.registrarMensaje(payload)
        Log.d(TAG, "Payload: $payload")

        if (!NotificacionHelper.puedeNotificar(this)) {
            EstadoFirebase.registrarError("Sin permiso de notificaciones; solo se proceso el payload")
            Log.w(TAG, "Notificacion bloqueada por permisos")
            return
        }

        // La notificacion abre la app en el destino que indico el payload
        NotificacionHelper.disparar(
            context = this,
            idNotificacion = ID_NOTIFICACION_PUSH,
            titulo = titulo,
            texto = texto,
            canalId = NotificacionHelper.CANAL_URGENTE,
            pantalla = pantalla,
            idDato = id,
            origen = "push (FCM)"
        )
    }
}
