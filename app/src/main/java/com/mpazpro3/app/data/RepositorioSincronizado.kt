package com.mpazpro3.app.data

import com.mpazpro3.app.data.remote.ApiResult
import com.mpazpro3.app.data.remote.AsignarRequest
import com.mpazpro3.app.data.remote.ColaPendientes
import com.mpazpro3.app.data.remote.Conectividad
import com.mpazpro3.app.data.remote.ErroresApi
import com.mpazpro3.app.data.remote.EvaluacionRequest
import com.mpazpro3.app.data.remote.FuenteRemota
import com.mpazpro3.app.data.remote.LoginRequest
import com.mpazpro3.app.data.remote.ObservacionRequest
import com.mpazpro3.app.data.remote.OperacionPendiente
import com.mpazpro3.app.data.remote.RespuestaRequest
import com.mpazpro3.app.data.remote.SesionApi
import com.mpazpro3.app.data.remote.aDominio
import com.mpazpro3.app.domain.ReglasAcceso
import com.mpazpro3.app.domain.ReglasContenido
import com.mpazpro3.app.domain.ReglasPlanificacion
import com.mpazpro3.app.model.Resultado
import com.mpazpro3.app.model.Usuario
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Repositorio que integra la API con la copia local (Room). Es la fuente del MODO SERVIDOR: SelectorFuente lo usa
 * mientras el interruptor "Modo local" está apagado (BuildConfig.USAR_API solo define el valor inicial del
 * interruptor). En modo local la app trabaja con RepositorioLocal (solo Room) y nada de esto se ejecuta.
 *
 * Comportamiento:
 *  - lectura: API -> actualiza la copia local (Room) -> la interfaz observa Room (sincronizar);
 *  - escritura: primero la API (fuente de verdad); si sale bien, se refleja en Room. Si el servidor rechaza
 *    la acción (400/403/404/409/422) se muestra SU mensaje; sin conexión se avisa con claridad y NO se
 *    guarda nada, salvo en las dos acciones del estudiante que admiten cola de pendientes (opcionales, E3-8c/d);
 *  - las reglas de negocio las valida el servidor; aquí solo se hacen las comprobaciones baratas (motivo
 *    obligatorio, rango de intentos) con las mismas funciones puras de domain/ para responder sin esperar a la red.
 *
 * Cada operación indica el endpoint que usa (ver ApiService). Las conversiones DTO -> modelo pasan por
 * ApiResult.transformar: un dato desconocido del servidor se informa como "respuesta inválida" y no cierra la app.
 */
class RepositorioSincronizado(
    private val fuente: FuenteRemota,
    private val cache: CacheLocal,
    private val cola: ColaPendientes,
    private val conectividad: Conectividad,
    private val sesion: SesionApi
) : FuenteDatos {
    private val _estado = MutableStateFlow<EstadoSync>(EstadoSync.Inactivo)
    override val estado: StateFlow<EstadoSync> = _estado.asStateFlow()

    private val _pendientes = MutableStateFlow(cola.todas().size)
    override val pendientes: StateFlow<Int> = _pendientes.asStateFlow()

    private val _aviso = MutableStateFlow<String?>(null)
    override val aviso: StateFlow<String?> = _aviso.asStateFlow()

    override fun publicarAviso(texto: String?) {
        _aviso.value = texto
    }

    override fun descartarAviso() {
        _aviso.value = null
    }

    // =====================================================================
    // Auxiliares
    // =====================================================================

    /** Mensaje para una acción de escritura que no se pudo enviar por falta de conexión. */
    private fun sinConexionEnAccion(mensaje: String) = "$mensaje No se guardó ningún cambio."

    /** Refleja en la copia local lo que el servidor ya aceptó; si falla, la próxima sincronización lo corrige. */
    private suspend fun reflejar(accion: suspend () -> Unit) {
        try {
            accion()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Registro.error("No se pudo reflejar en la copia local lo aceptado por el servidor", e)
            _aviso.value = "Se guardó en el servidor, pero no se pudo actualizar la copia del dispositivo. Actualiza los datos."
        }
    }

    /** Agrega una acción hecha sin conexión a la cola de pendientes (solo material revisado y desafíos de práctica). */
    private fun encolar(operacion: OperacionPendiente) {
        cola.agregar(operacion)
        _pendientes.value = cola.todas().size
    }

    /** Traduce el resultado de una escritura: Exito -> mensaje del servidor; Error -> su mensaje; sin red -> nada guardado. */
    private suspend fun <T> accion(resultado: ApiResult<T>, alAceptar: suspend (T) -> String): Resultado =
        when (resultado) {
            is ApiResult.Exito -> Resultado.ok(alAceptar(resultado.datos))
            is ApiResult.Error -> Resultado.error(resultado.mensaje)
            is ApiResult.SinConexion -> Resultado.error(sinConexionEnAccion(resultado.mensaje))
        }

    // =====================================================================
    // Acceso (RF-00)
    // =====================================================================

    /**
     * POST /auth/login (E3-9a). El hash local de la clave se guarda con el usuario para permitir el
     * ingreso sin conexión la próxima vez. Un 4xx es un rechazo (datos incorrectos); lo demás, una falla.
     */
    override suspend fun iniciarSesion(usuario: String, clave: String): ResultadoLogin {
        val hash = ReglasAcceso.hashClave(clave)
        val resultado = fuente.llamar(requiereSesion = false) { it.login(LoginRequest(usuario.trim(), clave)) }
            .transformar { it.token to it.usuario.aDominio(hash) }
        return when (resultado) {
            is ApiResult.Exito -> {
                val (token, encontrado) = resultado.datos
                if (token.isBlank()) {
                    ResultadoLogin.Falla(ErroresApi.MSG_RESPUESTA_INVALIDA)
                } else {
                    sesion.token = token
                    reflejar { cache.guardarUsuario(encontrado) }
                    ResultadoLogin.Exito(encontrado, enLinea = true)
                }
            }
            is ApiResult.Error ->
                if (resultado.codigo in ERRORES_DEL_CLIENTE) {
                    ResultadoLogin.Rechazado(resultado.mensaje, resultado.campo)
                } else {
                    ResultadoLogin.Falla(resultado.mensaje)
                }
            is ApiResult.SinConexion -> ingresoSinConexion(usuario, hash, resultado.mensaje)
        }
    }

    /** Sin conexión entra solo quien ya ingresó antes en este dispositivo, y sin token (E3-8e). */
    private suspend fun ingresoSinConexion(usuario: String, hash: String, motivo: String): ResultadoLogin {
        val local = cache.autenticarLocal(ReglasAcceso.normalizarUsuario(usuario), hash)
            ?: return ResultadoLogin.Falla("$motivo Tampoco hay datos guardados en este dispositivo para ese usuario y clave.")
        sesion.limpiar()
        return ResultadoLogin.Exito(local, enLinea = false)
    }

    /** El cierre local nunca falla; si había token y hay red, se avisa al servidor e ignora su respuesta (E3-9b). */
    override suspend fun cerrarSesion() {
        val token = sesion.token
        sesion.limpiar()
        _estado.value = EstadoSync.Inactivo
        _aviso.value = null
        if (!token.isNullOrBlank() && conectividad.hayRed()) {
            fuente.llamar(requiereSesion = false) { it.logout("Bearer $token") }
        }
    }

    // =====================================================================
    // Lectura: API -> copia local
    // =====================================================================

    /** Envía lo pendiente, descarga lo del perfil y reemplaza la copia local; la pantalla observa Room (E3-6f). */
    override suspend fun sincronizar(usuario: Usuario): EstadoSync {
        _estado.value = EstadoSync.Cargando
        val resultado = when {
            !conectividad.hayRed() -> EstadoSync.SinConexion(ErroresApi.MSG_SIN_CONEXION)
            !sesion.activa -> EstadoSync.SinConexion(ErroresApi.MSG_SIN_SESION_REMOTA)
            else -> {
                vaciarPendientes(usuario)
                descargarYGuardar(usuario)
            }
        }
        _estado.value = resultado
        return resultado
    }

    private suspend fun descargarYGuardar(usuario: Usuario): EstadoSync =
        when (val r = fuente.descargarInstantanea(usuario.perfil)) {
            is ApiResult.Exito -> try {
                cache.reemplazarTodo(r.datos.coherente())
                EstadoSync.Ok
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Registro.error("No se pudo guardar la descarga en la copia local", e)
                EstadoSync.Error(MSG_COPIA_NO_GUARDADA)
            }
            is ApiResult.SinConexion -> EstadoSync.SinConexion(r.mensaje)
            is ApiResult.Error -> EstadoSync.Error(r.mensaje)
        }

    /**
     * Reenvía en orden lo hecho sin conexión (E3-8f). Se detiene sin red o si el servidor falla; un rechazo
     * definitivo (4xx que no sea 401, 408 ni 429) descarta la operación y lo avisa.
     */
    private suspend fun vaciarPendientes(usuario: Usuario) {
        for (operacion in cola.todas().filter { it.estudianteId == usuario.id }) {
            val resultado = reenviar(operacion)
            val seguir = when {
                resultado is ApiResult.Exito -> true
                resultado is ApiResult.Error && esRechazoDefinitivo(resultado) -> {
                    _aviso.value = "Una acción guardada sin conexión no se pudo enviar: ${resultado.mensaje}"
                    true
                }
                else -> false
            }
            if (!seguir) break
            cola.quitar(operacion.id)
        }
        _pendientes.value = cola.todas().size
    }

    private suspend fun reenviar(operacion: OperacionPendiente): ApiResult<Any> {
        val actividadId = operacion.actividadId
        val alternativa = operacion.alternativa
        return when (operacion.tipo) {
            OperacionPendiente.Tipo.MATERIAL_REVISADO ->
                fuente.llamar { it.materialRevisado(operacion.estudianteId, operacion.contenidoId) }
            OperacionPendiente.Tipo.RESPUESTA_DESAFIO ->
                if (actividadId == null || alternativa == null) {
                    ApiResult.Error(HTTP_SOLICITUD, ErroresApi.MSG_SOLICITUD)
                } else {
                    fuente.llamar { it.responderDesafio(operacion.estudianteId, actividadId, RespuestaRequest(alternativa)) }
                }
        }
    }

    private fun esRechazoDefinitivo(error: ApiResult.Error): Boolean =
        error.codigo in ERRORES_DEL_CLIENTE && error.codigo !in ERRORES_REINTENTABLES

    // =====================================================================
    // Autorización de contenidos (RF-01, RN-02, RN-04)
    // =====================================================================

    /** POST contenidos/{id}/aprobar (E3-7a). Un 409 (RN-04) muestra el mensaje del servidor y no toca Room. */
    override suspend fun aprobarContenido(contenidoId: String, observacion: String): Resultado {
        val r = fuente.llamar { it.aprobarContenido(contenidoId, ObservacionRequest(observacion)) }
            .transformar { it.mensaje to it.contenido.aDominio() }
        return accion(r) { (mensaje, contenido) ->
            reflejar { cache.guardarContenido(contenido) }
            mensaje
        }
    }

    /** POST contenidos/{id}/rechazar (E3-7b). Sin motivo responde de inmediato, sin llamar al servidor. */
    override suspend fun rechazarContenido(contenidoId: String, observacion: String): Resultado {
        ReglasContenido.errorObservacionAlRechazar(observacion)?.let { return Resultado.error(it) }
        val r = fuente.llamar { it.rechazarContenido(contenidoId, ObservacionRequest(observacion)) }
            .transformar { it.mensaje to it.contenido.aDominio() }
        return accion(r) { (mensaje, contenido) ->
            reflejar { cache.guardarContenido(contenido) }
            mensaje
        }
    }

    // =====================================================================
    // Planificación docente (RF-04, RF-05, RN-02)
    // =====================================================================

    /** PUT cursos/{curso}/asignaciones (E3-7c). Todo o nada: el servidor decide con RN-02. */
    override suspend fun asignarAlCurso(curso: String, contenidoIds: List<String>, maxIntentos: Int): Resultado {
        val errorLocal = when {
            curso.isBlank() -> ReglasPlanificacion.MENSAJE_SIN_CURSO
            contenidoIds.isEmpty() -> ReglasPlanificacion.MENSAJE_SIN_SELECCION
            else -> ReglasPlanificacion.errorMaxIntentos(maxIntentos)
        }
        if (errorLocal != null) return Resultado.error(errorLocal)
        val r = fuente.llamar { it.asignar(curso, AsignarRequest(contenidoIds.distinct(), maxIntentos)) }
            .transformar { respuesta -> respuesta.mensaje to respuesta.asignaciones.map { it.aDominio() } }
        return accion(r) { (mensaje, asignaciones) ->
            reflejar { cache.guardarAsignaciones(curso, asignaciones) }
            mensaje
        }
    }

    // =====================================================================
    // Experiencia del estudiante (RF-08, RF-09, RF-11, RN-03)
    // =====================================================================

    /** POST .../material-revisado (E3-7d). Sin conexión queda guardado en el dispositivo y en la cola (E3-8c). */
    override suspend fun confirmarMaterialRevisado(estudianteId: String, contenidoId: String): Resultado {
        val r = fuente.llamar { it.materialRevisado(estudianteId, contenidoId) }
            .transformar { it.mensaje to it.seguimiento.aDominio() }
        return when (r) {
            is ApiResult.Exito -> {
                val (mensaje, seguimiento) = r.datos
                reflejar { cache.guardarSeguimiento(seguimiento) }
                Resultado.ok(mensaje.ifBlank { MSG_MATERIAL_REVISADO })
            }
            is ApiResult.Error -> Resultado.error(r.mensaje)
            is ApiResult.SinConexion ->
                if (cache.marcarMaterialLocal(estudianteId, contenidoId)) {
                    encolar(
                        OperacionPendiente(
                            tipo = OperacionPendiente.Tipo.MATERIAL_REVISADO,
                            estudianteId = estudianteId,
                            contenidoId = contenidoId
                        )
                    )
                    Resultado.ok(MSG_GUARDADO_SIN_CONEXION)
                } else {
                    Resultado.error(sinConexionEnAccion(r.mensaje))
                }
        }
    }

    /** POST .../respuestas (E3-7e). Sin conexión se registra en el dispositivo y se reenvía después (E3-8d). */
    override suspend fun responderDesafio(estudianteId: String, actividadId: String, alternativa: Int): RespuestaDesafio {
        val r = fuente.llamar { it.responderDesafio(estudianteId, actividadId, RespuestaRequest(alternativa)) }
            .transformar { it.esCorrecta to it.seguimiento.aDominio() }
        return when (r) {
            is ApiResult.Exito -> {
                val (esCorrecta, seguimiento) = r.datos
                reflejar { cache.guardarSeguimiento(seguimiento) }
                RespuestaDesafio(esCorrecta)
            }
            is ApiResult.Error -> RespuestaDesafio(null, r.mensaje)
            is ApiResult.SinConexion -> {
                val local = cache.registrarRespuestaLocal(estudianteId, actividadId, alternativa)
                    ?: return RespuestaDesafio(null, sinConexionEnAccion(r.mensaje))
                encolar(
                    OperacionPendiente(
                        tipo = OperacionPendiente.Tipo.RESPUESTA_DESAFIO,
                        estudianteId = estudianteId,
                        contenidoId = local.contenidoId,
                        actividadId = actividadId,
                        alternativa = alternativa
                    )
                )
                RespuestaDesafio(local.esCorrecta, MSG_GUARDADO_SIN_CONEXION, guardadaSinConexion = true)
            }
        }
    }

    /** POST .../evaluacion (E3-7f). RN-03: el servidor cuenta los intentos; sin conexión nunca se registra uno. */
    override suspend fun enviarEvaluacion(estudianteId: String, contenidoId: String, respuestas: Map<String, Int>): Resultado {
        val r = fuente.llamar { it.enviarEvaluacion(estudianteId, contenidoId, EvaluacionRequest(respuestas)) }
            .transformar { it.mensaje to it.seguimiento.aDominio() }
        return when (r) {
            is ApiResult.Exito -> {
                val (mensaje, seguimiento) = r.datos
                reflejar { cache.guardarSeguimiento(seguimiento) }
                Resultado.ok(mensaje)
            }
            is ApiResult.Error -> Resultado.error(r.mensaje)
            is ApiResult.SinConexion -> Resultado.error("${r.mensaje} $MSG_EVALUACION_SIN_CONEXION")
        }
    }

    // =====================================================================
    // Resultados (RF-06) e informe (RF-12, RF-13)
    // =====================================================================

    /** GET cursos/{curso}/resultados.csv (E3-7g): el CSV lo arma el servidor. */
    override suspend fun descargarResultadosCsv(curso: String): ApiResult<String> =
        fuente.llamar { it.resultadosCsv(curso).string() }

    /** POST estudiantes/{id}/informe (E3-7h). Un 409 indica que el informe ya está validado. */
    override suspend fun generarInforme(estudianteId: String): Resultado {
        val r = fuente.llamar { it.generarInforme(estudianteId) }.transformar { it.mensaje to it.informe.aDominio() }
        return accion(r) { (mensaje, informe) ->
            reflejar { cache.guardarInforme(informe) }
            mensaje
        }
    }

    /** POST informes/{id}/validar (E3-7i). */
    override suspend fun validarInforme(informeId: String): Resultado {
        val r = fuente.llamar { it.validarInforme(informeId) }.transformar { it.mensaje to it.informe.aDominio() }
        return accion(r) { (mensaje, informe) ->
            reflejar { cache.guardarInforme(informe) }
            mensaje
        }
    }

    companion object {
        const val MSG_MATERIAL_REVISADO = "Material revisado"
        const val MSG_GUARDADO_SIN_CONEXION =
            "Sin conexión: quedó guardado en el dispositivo y se enviará al servidor cuando vuelva la conexión."
        const val MSG_EVALUACION_SIN_CONEXION =
            "La evaluación final necesita conexión para respetar el máximo de intentos. No se registró ningún intento."
        const val MSG_COPIA_NO_GUARDADA = "No se pudieron guardar los datos en el dispositivo."

        private const val HTTP_SOLICITUD = 400
        private val ERRORES_DEL_CLIENTE = 400..499
        private val ERRORES_REINTENTABLES = setOf(401, 408, 429)
    }
}