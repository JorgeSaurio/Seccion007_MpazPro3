package com.mpazpro3.app.viewmodel

import com.mpazpro3.app.data.remote.SaludDto
import com.mpazpro3.app.data.remote.UrlServidor
import com.mpazpro3.app.domain.ReglasAcceso
import com.mpazpro3.app.domain.ReglasEvaluacion
import com.mpazpro3.app.domain.ReglasPlanificacion
import com.mpazpro3.app.model.EstadoAprobacion
import com.mpazpro3.app.model.EstadoValidacion
import com.mpazpro3.app.model.Perfil
import com.mpazpro3.app.model.Resultado
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/**
 * Pruebas del ViewModel (JVM, sin emulador). El ViewModel recibe dependencias en memoria
 * (DependenciasMemoria): mismo RepositorioLocal y mismas reglas que la app, pero sin Room ni Android.
 * Se comprueba lo que es propio del ViewModel: permisos por perfil (RN-01), estado expuesto con
 * StateFlow, cálculos para las pantallas y que cada acción llegue a la fuente correcta.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class MpazProViewModelTest {

    private lateinit var dependencias: DependenciasMemoria
    private lateinit var vm: MpazProViewModel

    @Before
    fun preparar() {
        // viewModelScope usa Dispatchers.Main: en la JVM se reemplaza por un despachador de pruebas.
        Dispatchers.setMain(UnconfinedTestDispatcher())
        dependencias = DependenciasMemoria()
        vm = MpazProViewModel(dependencias)
    }

    @After
    fun limpiar() {
        Dispatchers.resetMain()
    }

    private suspend fun ingresar(usuario: String, clave: String) = assertTrue(vm.login(usuario, clave))

    // ------------------------------------------------------------------ acceso (RF-00, RNF-08)

    @Test
    fun `login con campos vacios marca cada campo y no deja usuario activo`() = runTest {
        val exito = vm.login(" ", "")

        assertFalse(exito)
        assertEquals(ReglasAcceso.MENSAJE_USUARIO_VACIO, vm.erroresLogin.value.usuario)
        assertEquals(ReglasAcceso.MENSAJE_CLAVE_VACIA, vm.erroresLogin.value.clave)
        assertNull(vm.usuarioActivo.value)
    }

    @Test
    fun `login con clave incorrecta deja el mensaje generico y limpiar lo borra`() = runTest {
        assertFalse(vm.login("est001", "9999"))
        assertEquals(ReglasAcceso.MENSAJE_CREDENCIALES, vm.erroresLogin.value.general)

        vm.limpiarErroresLogin()

        assertFalse(vm.erroresLogin.value.hayErrores)
    }

    @Test
    fun `login correcto espera la carga inicial y deja el usuario activo`() = runTest {
        ingresar("EST001", "1234")

        assertEquals(Perfil.ESTUDIANTE, vm.usuarioActivo.value?.perfil)
        assertEquals(1, dependencias.sembrados)
    }

    @Test
    fun `cerrar sesion limpia usuario y selecciones`() = runTest {
        ingresar("est001", "1234")
        vm.seleccionarContenido("C2")
        vm.seleccionarEstudiante("EST-001")

        vm.logout()

        assertNull(vm.usuarioActivo.value)
        assertNull(vm.contenidoSeleccionadoId.value)
        assertNull(vm.estudianteSeleccionadoId.value)
    }

    // ------------------------------------------------------------------ UTP (RF-01, RF-02)

    @Test
    fun `UTP filtra contenidos y otro perfil recibe una lista vacia`() = runTest {
        ingresar("utp@mpazpro3.cl", "utp123")
        assertEquals(listOf("C1", "C3"), vm.contenidosFiltrados(null, EstadoAprobacion.PENDIENTE).map { it.id }.sorted())

        vm.logout()
        ingresar("docente.3basicoA@mpazpro3.cl", "docente123")
        assertTrue(vm.contenidosFiltrados(null, null).isEmpty())
    }

    @Test
    fun `UTP aprueba y el StateFlow de contenidos se actualiza`() = runTest {
        ingresar("utp@mpazpro3.cl", "utp123")

        val r = vm.aprobarContenido("C1", "  Listo  ")

        assertTrue(r.exito)
        val c1 = vm.contenidoPorId("C1")
        assertEquals(EstadoAprobacion.APROBADO, c1?.estado)
        assertEquals("Listo", c1?.observacionUtp)
    }

    @Test
    fun `un docente no puede aprobar ni rechazar contenidos`() = runTest {
        ingresar("docente.3basicoA@mpazpro3.cl", "docente123")

        assertEquals(Resultado.error(ReglasAcceso.MENSAJE_SIN_PERMISO), vm.aprobarContenido("C1", ""))
        assertEquals(Resultado.error(ReglasAcceso.MENSAJE_SIN_PERMISO), vm.rechazarContenido("C1", "x"))
        assertEquals(EstadoAprobacion.PENDIENTE, vm.contenidoPorId("C1")?.estado)
    }

    // ------------------------------------------------------------------ docente (RF-03 a RF-06)

    @Test
    fun `docente ve solo contenidos aprobados y asigna con su maximo de intentos`() = runTest {
        ingresar("docente.3basicoA@mpazpro3.cl", "docente123")
        assertEquals(listOf("C2"), vm.contenidosDisponiblesParaAsignar().map { it.id })

        val r = vm.asignarAlCurso("3° básico A", listOf("C2"), 4)

        assertTrue(r.exito)
        assertEquals(4, vm.asignacionesDelCurso("3° básico A").single().maxIntentosEvaluacion)
    }

    @Test
    fun `asignar con un maximo fuera de rango se rechaza`() = runTest {
        ingresar("docente.3basicoA@mpazpro3.cl", "docente123")

        val r = vm.asignarAlCurso("3° básico A", listOf("C2"), 0)

        assertFalse(r.exito)
        assertEquals(ReglasPlanificacion.errorMaxIntentos(0), r.mensaje)
    }

    @Test
    fun `docente ve el avance de sus estudiantes y descarga el CSV`() = runTest {
        ingresar("docente.3basicoA@mpazpro3.cl", "docente123")

        assertEquals(4, vm.estudiantesDelCurso("3° básico A").size)
        assertEquals(1f, vm.progresoGeneral("EST-002"), 0.0001f)
        assertEquals(0f, vm.progresoGeneral("EST-004"), 0.0001f)
        val csv = vm.descargarResultados("3° básico A")
        assertNotNull(csv)
        assertTrue(csv.orEmpty().startsWith("Curso;Estudiante ID;"))
    }

    @Test
    fun `docente genera y valida el informe y no puede regenerarlo`() = runTest {
        ingresar("docente.3basicoA@mpazpro3.cl", "docente123")

        assertTrue(vm.generarInforme("EST-002").exito)
        val informe = vm.informeDe("EST-002")
        assertEquals(EstadoValidacion.BORRADOR, informe?.estado)

        assertTrue(vm.validarInforme(informe?.id.orEmpty()).exito)
        assertEquals(EstadoValidacion.VALIDADO, vm.informeDe("EST-002")?.estado)
        assertFalse(vm.generarInforme("EST-002").exito)
    }

    // ------------------------------------------------------------------ RN-01: el estudiante nunca ve el informe

    @Test
    fun `el estudiante no ve informes ni puede generarlos ni descargar resultados`() = runTest {
        ingresar("docente.3basicoA@mpazpro3.cl", "docente123")
        vm.generarInforme("EST-002")
        vm.logout()

        ingresar("est002", "1234")

        assertTrue(vm.informes.value.isEmpty())
        assertNull(vm.informeDe("EST-002"))
        assertEquals(Resultado.error(ReglasAcceso.MENSAJE_SIN_PERMISO), vm.generarInforme("EST-002"))
        assertNull(vm.descargarResultados("3° básico A"))
        assertTrue(vm.estudiantesDelCurso("3° básico A").isEmpty())
    }

    // ------------------------------------------------------------------ estudiante (RF-07 a RF-11)

    @Test
    fun `estudiante ve solo lo asignado y los desafios de facil a dificil`() = runTest {
        ingresar("est001", "1234")

        assertEquals(listOf("C2"), vm.contenidosDelEstudiante(vm.usuarioActivo.value).map { it.id })
        assertEquals(listOf("A1", "A2", "A3"), vm.desafiosDe("C2").map { it.id })
        assertEquals(listOf("E1", "E2"), vm.evaluacionFinalDe("C2").map { it.id })
        assertTrue(vm.contenidosDelEstudiante(null).isEmpty())
    }

    @Test
    fun `responder un desafio devuelve si fue correcta y sube el progreso`() = runTest {
        ingresar("est001", "1234")
        val a1 = vm.actividadPorId("A1")
        requireNotNull(a1)

        assertEquals(false, vm.responderDesafio("EST-001", a1, 1))
        assertEquals(true, vm.responderDesafio("EST-001", a1, 0))
        assertTrue(vm.confirmarMaterialRevisado("EST-001", "C2").exito)

        assertEquals(2f / 5, vm.progreso("EST-001", "C2"), 0.0001f)
        assertEquals(true, vm.respuestasDe("EST-001", "C2").single().esCorrecta)
    }

    @Test
    fun `un estudiante no puede responder ni ver respuestas de otro`() = runTest {
        ingresar("est001", "1234")
        val a1 = requireNotNull(vm.actividadPorId("A1"))

        assertNull(vm.responderDesafio("EST-002", a1, 0))
        assertTrue(vm.respuestasDe("EST-002", "C2").isEmpty())
        assertEquals(Resultado.error(ReglasAcceso.MENSAJE_SIN_PERMISO), vm.confirmarMaterialRevisado("EST-002", "C2"))
        assertEquals(Resultado.error(ReglasAcceso.MENSAJE_SIN_PERMISO), vm.enviarEvaluacion("EST-002", "C2", mapOf()))
    }

    @Test
    fun `los intentos se descuentan y al agotarse el envio se rechaza`() = runTest {
        ingresar("est001", "1234")
        val respuestas = mapOf("E1" to 0, "E2" to 0)
        assertEquals(2, vm.intentosRestantes("EST-001", "C2"))

        assertTrue(vm.enviarEvaluacion("EST-001", "C2", respuestas).exito)
        assertTrue(vm.enviarEvaluacion("EST-001", "C2", respuestas).exito)
        val tercero = vm.enviarEvaluacion("EST-001", "C2", respuestas)

        assertEquals(0, vm.intentosRestantes("EST-001", "C2"))
        assertEquals(Resultado.error(ReglasEvaluacion.MENSAJE_SIN_INTENTOS), tercero)
        assertNull(vm.intentosRestantes("EST-001", "C1"))
    }

    @Test
    fun `un desafio con alternativa inexistente devuelve null y publica el motivo`() = runTest {
        ingresar("est001", "1234")
        val a1 = requireNotNull(vm.actividadPorId("A1"))

        assertNull(vm.responderDesafio("EST-001", a1, 9))
        assertEquals(ReglasEvaluacion.MENSAJE_RESPUESTA_INVALIDA, vm.aviso.value)

        vm.descartarAviso()
        assertNull(vm.aviso.value)
    }

    // ------------------------------------------------------------------ modo local / servidor y dirección

    @Test
    fun `en modo local ninguna accion llega al servidor y actualizar no sincroniza`() = runTest {
        ingresar("est001", "1234")
        vm.actualizar(forzar = true)

        assertTrue(vm.modoLocal.value)
        assertTrue(dependencias.servidor.llamadas.isEmpty())
    }

    @Test
    fun `cambiar de modo cierra la sesion y las acciones pasan al servidor`() = runTest {
        ingresar("utp@mpazpro3.cl", "utp123")

        vm.cambiarModoLocal(false)

        assertNull(vm.usuarioActivo.value)
        assertFalse(vm.modoLocal.value)
        assertFalse(vm.login("utp@mpazpro3.cl", "utp123"))
        assertTrue("iniciarSesion" in dependencias.servidor.llamadas)
    }

    @Test
    fun `guardar una direccion valida la publica y una invalida no`() {
        assertEquals("http://10.0.2.2:3000/", vm.urlServidor.value)

        assertTrue(vm.guardarUrlServidor("192.168.1.20:3000").exito)
        assertEquals("http://192.168.1.20:3000/", vm.urlServidor.value)

        assertFalse(vm.guardarUrlServidor("http://servidor-publico.dev").exito)
        assertEquals(UrlServidor.MSG_HTTP_PUBLICO, vm.errorDeUrlServidor("http://servidor-publico.dev"))
        assertNull(vm.errorDeUrlServidor("https://servidor-publico.dev"))

        assertEquals("http://10.0.2.2:3000/", vm.restablecerUrlServidor())
        assertEquals("http://10.0.2.2:3000/", vm.urlServidor.value)
    }

    @Test
    fun `probar conexion valida la direccion antes de llamar`() = runTest {
        dependencias.apiDePrueba.programar("salud") { SaludDto(estado = "ok", version = "1.0.0") }

        assertEquals(Resultado.error(UrlServidor.MSG_VACIA), vm.probarConexion(""))
        assertEquals(0, dependencias.apiDePrueba.cantidad("salud"))
        assertTrue(vm.probarConexion("http://10.0.2.2:3000").exito)
    }

    @Test
    fun `restablecer datos locales vuelve a los datos de ejemplo`() = runTest {
        ingresar("utp@mpazpro3.cl", "utp123")
        vm.aprobarContenido("C1", "")

        assertTrue(vm.restablecerDatosLocales().exito)

        assertEquals(EstadoAprobacion.PENDIENTE, vm.contenidoPorId("C1")?.estado)
    }
}