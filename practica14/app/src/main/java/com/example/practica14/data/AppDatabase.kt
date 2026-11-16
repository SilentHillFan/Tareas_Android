package com.example.practica14.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

/**
 * RETO Fase 2 - Base de datos Room con patron Singleton.
 *
 * Se crea una sola vez y se reutiliza en toda la aplicacion.
 */
@Database(entities = [MarcadorEntity::class], version = 1, exportSchema = false)
abstract class AppDatabase : RoomDatabase() {

    abstract fun marcadorDao(): MarcadorDao

    companion object {
        @Volatile
        private var instancia: AppDatabase? = null

        fun obtener(contexto: Context): AppDatabase =
            instancia ?: synchronized(this) {
                instancia ?: Room.databaseBuilder(
                    contexto.applicationContext,
                    AppDatabase::class.java,
                    "practica14.db"
                ).build().also { instancia = it }
            }
    }
}
