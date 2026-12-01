package com.mpazpro3.app.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

/**
 * Base de datos local (SQLite a través de Room). UNA sola base con todas las entidades del caso.
 *
 * version = 2: el esquema cambió durante el desarrollo sin subir el número, y los dispositivos que
 * tenían instalada una versión anterior se cerraban al abrir la base ("Room cannot verify the data
 * integrity"). Si se agrega o cambia una columna hay que volver a subir el número.
 *
 * fallbackToDestructiveMigration(): si no hay una Migration para pasar de la versión instalada a
 * la actual, Room borra y recrea la base en vez de cerrar la app. Es seguro aquí porque la base
 * local se vuelve a poblar sola (datos de ejemplo en modo local, copia del servidor en modo
 * servidor).
 *
 * exportSchema = false evita que Room exija una carpeta donde volcar el esquema en JSON.
 */
@Database(
    entities = [
        UsuarioEntity::class,
        EstudianteEntity::class,
        ContenidoEntity::class,
        RecursoEntity::class,
        ActividadEntity::class,
        AlternativaEntity::class,
        AsignacionEntity::class,
        SeguimientoEntity::class,
        RespuestaEntity::class,
        InformeEntity::class
    ],
    version = 2,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {

    abstract fun usuarioDao(): UsuarioDao
    abstract fun estudianteDao(): EstudianteDao
    abstract fun contenidoDao(): ContenidoDao
    abstract fun recursoDao(): RecursoDao
    abstract fun actividadDao(): ActividadDao
    abstract fun asignacionDao(): AsignacionDao
    abstract fun seguimientoDao(): SeguimientoDao
    abstract fun respuestaDao(): RespuestaDao
    abstract fun informeDao(): InformeDao

    companion object {

        /** Base donde se guarda la copia de lo que entrega el servidor (modo servidor). */
        const val NOMBRE_SERVIDOR = "mpazpro3.db"

        /** Base del modo local: independiente de la copia del servidor (mismo esquema, otro archivo). */
        const val NOMBRE_LOCAL = "mpazpro3_local.db"

        private val instancias = mutableMapOf<String, AppDatabase>()

        /**
         * Una sola instancia por archivo: abrir dos veces el mismo archivo provoca bloqueos, por eso
         * se crea una vez y se reutiliza (synchronized evita que dos hilos la creen a la vez).
         */
        fun obtener(context: Context, nombre: String = NOMBRE_SERVIDOR): AppDatabase =
            synchronized(this) {
                instancias.getOrPut(nombre) {
                    Room.databaseBuilder(context.applicationContext, AppDatabase::class.java, nombre)
                        .fallbackToDestructiveMigration()
                        .build()
                }
            }
    }
}
