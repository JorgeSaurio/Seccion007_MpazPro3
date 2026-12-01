package com.mpazpro3.app.data.remote

import com.mpazpro3.app.model.Actividad
import com.mpazpro3.app.model.Alternativa
import com.mpazpro3.app.model.Asignacion
import com.mpazpro3.app.model.Asignatura
import com.mpazpro3.app.model.Contenido
import com.mpazpro3.app.model.Dificultad
import com.mpazpro3.app.model.EstadoAprobacion
import com.mpazpro3.app.model.EstadoAvance
import com.mpazpro3.app.model.EstadoValidacion
import com.mpazpro3.app.model.Estudiante
import com.mpazpro3.app.model.InformeDocente
import com.mpazpro3.app.model.Perfil
import com.mpazpro3.app.model.RecursoDidactico
import com.mpazpro3.app.model.RespuestaEstudiante
import com.mpazpro3.app.model.SeguimientoAvance
import com.mpazpro3.app.model.Usuario

/*
 * Mapeadores DTO <-> modelo de dominio (E3-4).
 *  - Los enums viajan como texto: valueOf(...) al leer y .name al escribir. Un valor desconocido lanza
 *    IllegalArgumentException a propósito: ApiResult.transformar lo convierte en "respuesta inválida".
 *  - El servidor nunca envía el hash de la clave: UsuarioDto.aDominio recibe el que calcula la app.
 */

// ---- DTO -> dominio ------------------------------------------------------------------------

/** El servidor no envía el hash de la clave; la app lo calcula con la clave escrita (para el ingreso sin conexión). */
fun UsuarioDto.aDominio(claveHash: String) = Usuario(
    id = id, nombre = nombre, usuario = usuario, claveHash = claveHash, perfil = Perfil.valueOf(perfil), curso = curso
)

fun EstudianteDto.aDominio() = Estudiante(id = id, nombreFicticio = nombreFicticio, curso = curso)

fun ContenidoDto.aDominio() = Contenido(
    id = id, nivel = nivel, asignatura = Asignatura.valueOf(asignatura), unidad = unidad,
    objetivoAprendizaje = objetivoAprendizaje, codigoOA = codigoOA, ejeCurricular = ejeCurricular,
    recursoReferencia = recursoReferencia, estado = EstadoAprobacion.valueOf(estado), observacionUtp = observacionUtp
)

fun RecursoDto.aDominio() = RecursoDidactico(
    id = id, contenidoId = contenidoId, titulo = titulo, explicacion = explicacion, ejemplo = ejemplo,
    instrucciones = instrucciones, descripcionImagen = descripcionImagen, audioDisponible = audioDisponible
)

fun ActividadDto.aDominio() = Actividad(
    id = id, contenidoId = contenidoId, enunciado = enunciado,
    alternativas = alternativas.map { Alternativa(texto = it.texto, esCorrecta = it.esCorrecta) },
    dificultad = Dificultad.valueOf(dificultad), orden = orden, esEvaluacionFinal = esEvaluacionFinal
)

fun AsignacionDto.aDominio() = Asignacion(
    id = id, curso = curso, contenidoId = contenidoId, maxIntentosEvaluacion = maxIntentosEvaluacion
)

fun RespuestaDto.aDominio() = RespuestaEstudiante(
    actividadId = actividadId, alternativaElegida = alternativaElegida, esCorrecta = esCorrecta,
    numeroIntento = numeroIntento, fecha = fecha
)

fun SeguimientoDto.aDominio() = SeguimientoAvance(
    estudianteId = estudianteId, contenidoId = contenidoId, respuestas = respuestas.map { it.aDominio() },
    intentosEvaluacionUsados = intentosEvaluacionUsados, estado = EstadoAvance.valueOf(estado),
    materialRevisado = materialRevisado
)

fun InformeDto.aDominio() = InformeDocente(
    id = id, estudianteId = estudianteId, rendimiento = rendimiento, fortalezas = fortalezas,
    aspectosAReforzar = aspectosAReforzar, fecha = fecha, estado = EstadoValidacion.valueOf(estado)
)

// ---- Dominio -> DTO ------------------------------------------------------------------------

/** La clave (ni su hash) nunca se envía al servidor. */
fun Usuario.aDto() = UsuarioDto(id = id, nombre = nombre, usuario = usuario, perfil = perfil.name, curso = curso)

fun Estudiante.aDto() = EstudianteDto(id = id, nombreFicticio = nombreFicticio, curso = curso)

fun Contenido.aDto() = ContenidoDto(
    id = id, nivel = nivel, asignatura = asignatura.name, unidad = unidad,
    objetivoAprendizaje = objetivoAprendizaje, codigoOA = codigoOA, ejeCurricular = ejeCurricular,
    recursoReferencia = recursoReferencia, estado = estado.name, observacionUtp = observacionUtp
)

fun RecursoDidactico.aDto() = RecursoDto(
    id = id, contenidoId = contenidoId, titulo = titulo, explicacion = explicacion, ejemplo = ejemplo,
    instrucciones = instrucciones, descripcionImagen = descripcionImagen, audioDisponible = audioDisponible
)

fun Actividad.aDto() = ActividadDto(
    id = id, contenidoId = contenidoId, enunciado = enunciado,
    alternativas = alternativas.map { AlternativaDto(texto = it.texto, esCorrecta = it.esCorrecta) },
    dificultad = dificultad.name, orden = orden, esEvaluacionFinal = esEvaluacionFinal
)

fun Asignacion.aDto() = AsignacionDto(
    id = id, curso = curso, contenidoId = contenidoId, maxIntentosEvaluacion = maxIntentosEvaluacion
)

fun RespuestaEstudiante.aDto() = RespuestaDto(
    actividadId = actividadId, alternativaElegida = alternativaElegida, esCorrecta = esCorrecta,
    numeroIntento = numeroIntento, fecha = fecha
)

fun SeguimientoAvance.aDto() = SeguimientoDto(
    estudianteId = estudianteId, contenidoId = contenidoId, materialRevisado = materialRevisado,
    intentosEvaluacionUsados = intentosEvaluacionUsados, estado = estado.name, respuestas = respuestas.map { it.aDto() }
)

fun InformeDocente.aDto() = InformeDto(
    id = id, estudianteId = estudianteId, rendimiento = rendimiento, fortalezas = fortalezas,
    aspectosAReforzar = aspectosAReforzar, fecha = fecha, estado = estado.name
)