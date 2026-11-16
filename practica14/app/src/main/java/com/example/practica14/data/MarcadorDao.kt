package com.example.practica14.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

/**
 * RETO Fase 2 - Acceso a los marcadores persistidos.
 *
 * [insertar] es suspend para no bloquear el hilo principal y
 * [todos] devuelve un Flow: cada insercion vuelve a emitir la lista,
 * de modo que el mapa se repinta solo.
 */
@Dao
interface MarcadorDao {

    @Insert
    suspend fun insertar(marcador: MarcadorEntity): Long

    @Query("SELECT * FROM marcadores ORDER BY id ASC")
    fun todos(): Flow<List<MarcadorEntity>>

    @Query("DELETE FROM marcadores")
    suspend fun borrarTodos()
}
