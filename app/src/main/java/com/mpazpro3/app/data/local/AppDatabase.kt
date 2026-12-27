package com.mpazpro3.app.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import com.mpazpro3.app.BuildConfig

/**
 * Base de datos local (SQLite a través de Room). UNA sola base con todas las entidades del caso.
 *
 * version = 2: el esquema cambió durante el desarrollo. Si se agrega o cambia una columna hay que
 * subir este número y **escribir una Migration** que transforme los datos existentes.
 *
 * exportSchema = true: Room vuelca el esquema de cada versión en `app/schemas/` (configurado en
 * build.gradle.kts). Ese JSON se versiona para poder revisar los cambios de esquema y escribir
 * pruebas de migración.
 *
 * Migraciones destructivas: SOLO en depuración. En release nunca se borra la base; si falta una
 * Migration, Room falla de forma explícita (mejor un error visible que perder datos del alumno en
 * silencio). En debug se mantiene `fallbackToDestructiveMigration()` para poder iterar el esquema
 * sin escribir migraciones, ya que ahí los datos son de ejemplo y se repueblan solos.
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
    exportSchema = true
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
                    val constructor = Room.databaseBuilder(
                        context.applicationContext,
                        AppDatabase::class.java,
                        nombre
                    )
                    // Solo en depuración se permite recrear la base si falta una migración.
                    if (BuildConfig.DEBUG) constructor.fallbackToDestructiveMigration()
                    constructor.build()
                }
            }
    }
}
