package com.example.practica15

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/**
 * Practica 15 - Estado compartido de Firebase Cloud Messaging.
 *
 * El servicio [MiFirebaseMessagingService] corre en el mismo proceso que la
 * actividad, asi que publica aqui el token FCM y el ultimo data payload
 * recibido para que la interfaz los muestre en tiempo real.
 */
object EstadoFirebase {

    private val _token = MutableStateFlow<String?>(null)
    val token: StateFlow<String?> = _token

    private val _ultimoPayload = MutableStateFlow<Map<String, String>?>(null)
    val ultimoPayload: StateFlow<Map<String, String>?> = _ultimoPayload

    private val _ultimoError = MutableStateFlow<String?>(null)
    val ultimoError: StateFlow<String?> = _ultimoError

    fun actualizarToken(valor: String?) {
        _token.value = valor
    }

    fun registrarMensaje(payload: Map<String, String>) {
        _ultimoPayload.value = payload
        _ultimoError.value = null
    }

    fun registrarError(mensaje: String) {
        _ultimoError.value = mensaje
    }
}
