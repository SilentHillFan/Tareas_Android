package com.example.practica15

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat

/**
 * Practica 15 - Parte A: notificaciones locales.
 *
 * Se encarga de:
 *   1. Crear y registrar los canales de notificacion (NotificationChannel),
 *      obligatorio en Android 8.0 (API 26) o superior: sin canal no se
 *      muestra nada.
 *   2. Construir la notificacion con NotificationCompat y asociarle un
 *      PendingIntent. Al tocarla, el PendingIntent abre MainActivity con un
 *      deep link practica15://detalle/... para que la app navegue a una
 *      pantalla especifica.
 */
object NotificacionHelper {

    private const val TAG = "NotificacionHelper"

    // Identificadores de los tres canales (uno por nivel de importancia)
    const val CANAL_URGENTE = "canal_urgente"
    const val CANAL_NORMAL = "canal_normal"
    const val CANAL_BAJA = "canal_baja"

    // Extras que viajan en el PendingIntent
    const val EXTRA_PANTALLA = "pantalla"
    const val EXTRA_ID = "id"
    const val EXTRA_ORIGEN = "origen"

    /** Crea los canales de notificacion. Se llama una sola vez al iniciar. */
    fun crearCanales(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return

        val manager =
            context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

        val canales = listOf(
            NotificationChannel(
                CANAL_URGENTE,
                "Urgente",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Avisos importantes: aparecen con sonido y vibracion"
                enableVibration(true)
            },
            NotificationChannel(
                CANAL_NORMAL,
                "General",
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = "Avisos normales: aparecen con sonido"
            },
            NotificationChannel(
                CANAL_BAJA,
                "Informativo",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Avisos tranquilos: solo aparecen en la bandeja, sin sonido"
            }
        )

        canales.forEach { manager.createNotificationChannel(it) }
        Log.d(TAG, "Canales registrados: " + canales.joinToString { it.id })
    }

    /**
     * Comprueba si la app puede mostrar notificaciones.
     * En Android 13+ (API 33) ademas se necesita el permiso POST_NOTIFICATIONS
     * concedido en tiempo de ejecucion.
     */
    fun puedeNotificar(context: Context): Boolean {
        val sinPermisoDeSistema = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.POST_NOTIFICATIONS
                ) != PackageManager.PERMISSION_GRANTED

        if (sinPermisoDeSistema) return false

        return NotificationManagerCompat.from(context).areNotificationsEnabled()
    }

    /**
     * Construye y dispara una notificacion local.
     *
     * @param idNotificacion identificador: sirve para actualizar o cancelar
     * @param canalId uno de [CANAL_URGENTE], [CANAL_NORMAL] o [CANAL_BAJA]
     * @param pantalla destino interno al que lleva el toque sobre la notificacion
     * @param idDato dato que viaja hasta esa pantalla
     * @param origen describe de donde vino: notificacion local o push de FCM
     */
    fun disparar(
        context: Context,
        idNotificacion: Int,
        titulo: String,
        texto: String,
        canalId: String,
        pantalla: String = "local",
        idDato: String = "0",
        origen: String = "notificacion local"
    ) {
        if (!puedeNotificar(context)) {
            Log.w(TAG, "Notificacion bloqueada: sin permiso o bandeja desactivada")
            return
        }

        val contenido = crearPendingIntent(context, pantalla, idDato, origen)

        val notificacion = NotificationCompat.Builder(context, canalId)
            .setSmallIcon(R.drawable.ic_notificacion)
            .setContentTitle(titulo)
            .setContentText(texto)
            .setStyle(NotificationCompat.BigTextStyle().bigText(texto))
            .setContentIntent(contenido)
            .setAutoCancel(true)
            // Solo aplica en Android 7.1 o anterior; en 8+ manda el canal
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .build()

        // Se verifica el permiso manualmente arriba (aviso de lint)
        NotificationManagerCompat.from(context).notify(idNotificacion, notificacion)
        Log.d(TAG, "Notificacion #$idNotificacion disparada en $canalId")
    }

    /**
     * PendingIntent que abre la app en una pantalla concreta.
     *
     * Se usa un deep link con el esquema declarado en el Manifest
     * (practica15://detalle/...) de modo que el NavHost lo resuelve solo.
     */
    private fun crearPendingIntent(
        context: Context,
        pantalla: String,
        id: String,
        origen: String
    ): PendingIntent {
        val destino = Uri.parse(
            "practica15://detalle/$pantalla?id=$id&origen=${Uri.encode(origen)}"
        )

        val intent = Intent(Intent.ACTION_VIEW, destino).apply {
            setClass(context, MainActivity::class.java)
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                    Intent.FLAG_ACTIVITY_CLEAR_TOP or
                    Intent.FLAG_ACTIVITY_SINGLE_TOP
        }

        val codigoSolicitud = (pantalla + id + origen).hashCode()

        return PendingIntent.getActivity(
            context,
            codigoSolicitud,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }
}
