package com.mpazpro3.app.data.local

import androidx.room.withTransaction
import com.mpazpro3.app.data.CacheLocal
import com.mpazpro3.app.data.Instantanea
import com.mpazpro3.app.data.RespuestaLocal
import com.mpazpro3.app.domain.ReglasDesafio
import com.mpazpro3.app.model.Asignacion
import com.mpazpro3.app.model.Contenido
import com.mpazpro3.app.model.EstadoAprobacion
import com.mpazpro3.app.model.EstadoAvance
import com.mpazpro3.app.model.InformeDocente
import com.mpazpro3.app.model.SeguimientoAvance
import com.mpazpro3.app.model.Usuario

/**
 * Copia local de los datos del servidor en Room. Sirve de caché de lectura (la interfaz observa
 * estas tablas) y de respaldo cuando no hay conexión.
 *
 * Cuidado con las claves foráneas: reemplazar una fila de "contenidos" borra en cascada sus recursos,
 * actividades, asignaciones y seguimientos. Por eso los contenidos existentes se actualizan con
 * actualizarEstado (UPDATE) y no con insertarTodos (REPLACE).
 */
class CacheRoom(
    private val db: AppDatabase,
    private val ahora: () -> Long = { System.currentTimeMillis() }
) : CacheLocal {

    /** Reemplaza toda la copia en UNA transacción: si algo falla, la copia anterior queda intacta (E3-6a). */
    override suspend fun reemplazarTodo(instantanea: Instantanea) {
        db.withTransaction {
            db.respuestaDao().borrarTodas()
            db.seguimientoDao().borrarTodos()
            db.informeDao().borrarTodos()
            db.asignacionDao().borrarTodas()
            db.actividadDao().borrarAlternativas()
            db.actividadDao().borrarActividades()
            db.recursoDao().borrarTodos()
            db.contenidoDao().borrarTodos()
            db.estudianteDao().borrarTodos()

            db.estudianteDao().insertarTodos(instantanea.estudiantes.map { it.aEntidad() })
            db.contenidoDao().insertarTodos(instantanea.contenidos.map { it.aEntidad() })
            db.recursoDao().insertarTodos(instantanea.recursos.map { it.aEntidad() })
            db.actividadDao().insertarActividades(instantanea.actividades.map { it.aEntidad() })
            db.actividadDao().insertarAlternativas(instantanea.actividades.flatMap { it.alternativasAEntidad() })
            db.asignacionDao().insertarTodas(instantanea.asignaciones.map { it.aEntidad() })
            db.seguimientoDao().insertarTodos(instantanea.seguimientos.map { it.aEntidad() })
            db.respuestaDao().insertarTodas(instantanea.seguimientos.flatMap { it.respuestasAEntidad() })
            instantanea.informes.forEach { db.informeDao().guardar(it.aEntidad()) }
        }
    }

    /** Cambia estado y observación sin borrar lo que depende del contenido (E3-6b). */
    override suspend fun guardarContenido(contenido: Contenido) {
        db.withTransaction {
            if (db.contenidoDao().porId(contenido.id) == null) {
                db.contenidoDao().insertarTodos(listOf(contenido.aEntidad()))
            } else {
                db.contenidoDao().actualizarEstado(contenido.id, contenido.estado.name, contenido.observacionUtp)
            }
        }
    }

    /** Deja como asignaciones del curso las recibidas cuyo contenido existe en la copia (E3-6c). */
    override suspend fun guardarAsignaciones(curso: String, asignaciones: List<Asignacion>) {
        db.withTransaction {
            db.asignacionDao().borrarDelCurso(curso)
            val validas = asignaciones.filter { db.contenidoDao().porId(it.contenidoId) != null }
            db.asignacionDao().insertarTodas(validas.map { it.aEntidad() })
        }
    }

    /** Reemplaza el seguimiento y sus respuestas; guardarlo dos veces no duplica respuestas (E3-6d). */
    override suspend fun guardarSeguimiento(seguimiento: SeguimientoAvance) {
        db.withTransaction {
            val existenAmbos = db.estudianteDao().porId(seguimiento.estudianteId) != null &&
                    db.contenidoDao().porId(seguimiento.contenidoId) != null
            if (existenAmbos) {
                db.seguimientoDao().guardar(seguimiento.aEntidad())
                db.respuestaDao().borrarDe(seguimiento.estudianteId, seguimiento.contenidoId)
                val respuestas = seguimiento.respuestasAEntidad().filter { db.actividadDao().porId(it.actividadId) != null }
                db.respuestaDao().insertarTodas(respuestas)
            }
        }
    }

    /** Inserta o reemplaza el informe (hay uno por estudiante) si el estudiante existe (E3-6e). */
    override suspend fun guardarInforme(informe: InformeDocente) {
        db.withTransaction {
            if (db.estudianteDao().porId(informe.estudianteId) != null) db.informeDao().guardar(informe.aEntidad())
        }
    }

    /** Recuerda al usuario que ingresó para permitir el ingreso sin conexión (E3-8a). */
    override suspend fun guardarUsuario(usuario: Usuario) {
        db.usuarioDao().insertarTodos(listOf(usuario.aEntidad()))
    }

    /** Ingreso sin conexión con el usuario ya normalizado y el SHA-256 de la clave (E3-8b). */
    override suspend fun autenticarLocal(usuarioNormalizado: String, claveHash: String): Usuario? =
        db.usuarioDao().buscarPorCredenciales(usuarioNormalizado, claveHash)?.aDominio()

    /** Material revisado de forma provisional, con las mismas reglas que el servidor (E3-8c). */
    override suspend fun marcarMaterialLocal(estudianteId: String, contenidoId: String): Boolean =
        db.withTransaction {
            if (!asignadoYAprobado(estudianteId, contenidoId)) return@withTransaction false
            val actual = seguimientoActual(estudianteId, contenidoId)
            db.seguimientoDao().guardar(actual.copy(materialRevisado = true, estado = estadoAlTrabajar(actual.estado)))
            true
        }

    /** Respuesta provisional a un desafío hecha sin conexión; null si no es válida (E3-8d). */
    override suspend fun registrarRespuestaLocal(estudianteId: String, actividadId: String, alternativa: Int): RespuestaLocal? =
        db.withTransaction {
            val actividad = db.actividadDao().porId(actividadId)?.aDominio() ?: return@withTransaction null
            val correcta = ReglasDesafio.esRespuestaCorrecta(actividad, alternativa)
            if (actividad.esEvaluacionFinal || correcta == null || !asignadoYAprobado(estudianteId, actividad.contenidoId)) {
                return@withTransaction null
            }
            val previos = db.respuestaDao().ultimoIntento(estudianteId, actividadId)
            db.respuestaDao().insertar(
                RespuestaEntity(
                    estudianteId = estudianteId,
                    actividadId = actividadId,
                    contenidoId = actividad.contenidoId,
                    alternativaElegida = alternativa,
                    esCorrecta = correcta,
                    numeroIntento = ReglasDesafio.siguienteNumeroIntento(previos),
                    fecha = ahora()
                )
            )
            val actual = seguimientoActual(estudianteId, actividad.contenidoId)
            db.seguimientoDao().guardar(actual.copy(estado = estadoAlTrabajar(actual.estado)))
            RespuestaLocal(correcta, actividad.contenidoId)
        }

    /** RN-02: el contenido debe estar asignado al curso del estudiante y seguir APROBADO. */
    private suspend fun asignadoYAprobado(estudianteId: String, contenidoId: String): Boolean {
        val estudiante = db.estudianteDao().porId(estudianteId) ?: return false
        val contenido = db.contenidoDao().porId(contenidoId) ?: return false
        return contenido.estado == EstadoAprobacion.APROBADO.name &&
                db.asignacionDao().buscar(estudiante.curso, contenidoId) != null
    }

    private suspend fun seguimientoActual(estudianteId: String, contenidoId: String): SeguimientoEntity =
        db.seguimientoDao().buscar(estudianteId, contenidoId) ?: SeguimientoEntity(
            estudianteId = estudianteId,
            contenidoId = contenidoId,
            materialRevisado = false,
            intentosEvaluacionUsados = 0,
            estado = EstadoAvance.NO_INICIADO.name
        )

    private fun estadoAlTrabajar(estado: String): String =
        if (estado == EstadoAvance.NO_INICIADO.name) EstadoAvance.EN_PROGRESO.name else estado
}