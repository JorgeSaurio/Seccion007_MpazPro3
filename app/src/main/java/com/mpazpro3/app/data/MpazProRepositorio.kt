package com.mpazpro3.app.data

import androidx.room.withTransaction
import com.mpazpro3.app.data.local.AppDatabase
import com.mpazpro3.app.data.local.RespuestaEntity
import com.mpazpro3.app.data.local.aDominio
import com.mpazpro3.app.data.local.aEntidad
import com.mpazpro3.app.data.local.alternativasAEntidad
import com.mpazpro3.app.model.Actividad
import com.mpazpro3.app.model.Asignacion
import com.mpazpro3.app.model.Contenido
import com.mpazpro3.app.model.Estudiante
import com.mpazpro3.app.model.InformeDocente
import com.mpazpro3.app.model.RecursoDidactico
import com.mpazpro3.app.model.SeguimientoAvance
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map

/**
 * Lecturas observables (Flow) de una base Room y carga inicial de los datos de ejemplo.
 *
 * Flujo de datos: Pantalla -> ViewModel -> SelectorFuente -> (modo local) RepositorioLocal -> Room local
 *                                                          -> (modo servidor) RepositorioSincronizado -> API + Room
 * Hay una instancia por base Room (la local y la copia del servidor). Aquí solo viven las lecturas que la
 * interfaz observa y el sembrado inicial; las escrituras las hacen RepositorioLocal (modo local) y
 * RepositorioSincronizado/CacheRoom (modo servidor), reutilizando las funciones puras de domain/.
 */
class MpazProRepositorio(private val db: AppDatabase) : LecturasObservables {

    // =====================================================================
    // Lecturas observables (Flow): se vuelven a emitir cuando cambia la tabla
    // =====================================================================

    override fun contenidos(): Flow<List<Contenido>> =
        db.contenidoDao().observarTodos().map { lista -> lista.map { it.aDominio() } }

    override fun recursos(): Flow<List<RecursoDidactico>> =
        db.recursoDao().observarTodos().map { lista -> lista.map { it.aDominio() } }

    override fun actividades(): Flow<List<Actividad>> =
        db.actividadDao().observarTodas().map { lista -> lista.map { it.aDominio() } }

    override fun asignaciones(): Flow<List<Asignacion>> =
        db.asignacionDao().observarTodas().map { lista -> lista.map { it.aDominio() } }

    override fun estudiantes(): Flow<List<Estudiante>> =
        db.estudianteDao().observarTodos().map { lista -> lista.map { it.aDominio() } }

    override fun informes(): Flow<List<InformeDocente>> =
        db.informeDao().observarTodos().map { lista -> lista.map { it.aDominio() } }

    /** Seguimientos con sus respuestas ya unidas (las respuestas viven en su propia tabla). */
    override fun seguimientos(): Flow<List<SeguimientoAvance>> =
        combine(db.seguimientoDao().observarTodos(), db.respuestaDao().observarTodas()) { seguimientos, respuestas ->
            val porClave = respuestas.groupBy { it.estudianteId to it.contenidoId }
            seguimientos.map { seguimiento ->
                val propias = porClave[seguimiento.estudianteId to seguimiento.contenidoId].orEmpty()
                seguimiento.aDominio(propias.map { it.aDominio() })
            }
        }

    // =====================================================================
    // Carga inicial
    // =====================================================================

    /**
     * Siembra la base con los datos ficticios de DatosIniciales la primera vez que se abre la
     * app. En las ejecuciones siguientes no hace nada: las tablas ya tienen filas.
     *
     * El orden importa: primero las tablas de las que dependen otras por llave foránea.
     */
    suspend fun sembrarSiEstaVacia() {
        if (db.contenidoDao().contar() > 0) return
        db.withTransaction {
            db.estudianteDao().insertarTodos(DatosIniciales.estudiantes.map { it.aEntidad() })
            db.contenidoDao().insertarTodos(DatosIniciales.contenidos.map { it.aEntidad() })
            db.recursoDao().insertarTodos(DatosIniciales.recursos.map { it.aEntidad() })
            db.actividadDao().insertarActividades(DatosIniciales.actividades.map { it.aEntidad() })
            db.actividadDao().insertarAlternativas(DatosIniciales.actividades.flatMap { it.alternativasAEntidad() })
            db.asignacionDao().insertarTodas(DatosIniciales.asignaciones.map { it.aEntidad() })
            if (db.usuarioDao().contar() == 0) {
                db.usuarioDao().insertarTodos(DatosIniciales.usuarios.map { it.aEntidad() })
            }
            db.seguimientoDao().insertarTodos(DatosIniciales.seguimientos.map { it.aEntidad() })
            db.respuestaDao().insertarTodas(
                DatosIniciales.seguimientos.flatMap { seguimiento ->
                    seguimiento.respuestas.map { respuesta ->
                        RespuestaEntity(
                            estudianteId = seguimiento.estudianteId,
                            actividadId = respuesta.actividadId,
                            contenidoId = seguimiento.contenidoId,
                            alternativaElegida = respuesta.alternativaElegida,
                            esCorrecta = respuesta.esCorrecta,
                            numeroIntento = respuesta.numeroIntento,
                            fecha = respuesta.fecha
                        )
                    }
                }
            )
        }
    }
}
