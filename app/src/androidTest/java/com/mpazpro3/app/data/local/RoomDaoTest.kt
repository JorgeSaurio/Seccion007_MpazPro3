package com.mpazpro3.app.data.local

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Pruebas de instrumentación de los DAO sobre una base Room real en memoria.
 *
 * Sirven para detectar errores que los dobles en memoria no ven: consultas SQL mal escritas,
 * índices únicos, claves foráneas con CASCADE y el comportamiento de REPLACE. Se ejecutan en un
 * emulador/dispositivo (`connectedDebugAndroidTest`) y en CI se compila con
 * `assembleDebugAndroidTest`.
 */
@RunWith(AndroidJUnit4::class)
class RoomDaoTest {

    private lateinit var db: AppDatabase

    @Before
    fun crearBase() {
        db = Room.inMemoryDatabaseBuilder(
            ApplicationProvider.getApplicationContext(),
            AppDatabase::class.java
        ).allowMainThreadQueries().build()
    }

    @After
    fun cerrarBase() {
        db.close()
    }

    private fun contenido(id: String, estado: String = "PENDIENTE") = ContenidoEntity(
        id = id,
        nivel = "3° básico",
        asignatura = "Matemática",
        unidad = "Números",
        objetivoAprendizaje = "OA1",
        codigoOA = "MA03 OA 01",
        ejeCurricular = "Números y operaciones",
        recursoReferencia = "Texto",
        estado = estado,
        observacionUtp = ""
    )

    @Test
    fun contenido_seInsertaCuentaYActualizaEstado() = runBlocking {
        db.contenidoDao().insertarTodos(listOf(contenido("C1"), contenido("C2")))

        assertEquals(2, db.contenidoDao().contar())

        db.contenidoDao().actualizarEstado("C1", "APROBADO", "ok")
        assertEquals("APROBADO", db.contenidoDao().porId("C1")?.estado)
        assertEquals("ok", db.contenidoDao().porId("C1")?.observacionUtp)
    }

    @Test
    fun usuario_buscaCredencialesIgnorandoMayusculasEnElUsuario() = runBlocking {
        db.usuarioDao().insertarTodos(
            listOf(
                UsuarioEntity(
                    id = "U1",
                    nombre = "UTP",
                    usuario = "utp",
                    claveHash = "abc123",
                    perfil = "UTP",
                    curso = null
                )
            )
        )

        // COLLATE NOCASE: "UTP" debe encontrar "utp"; el hash sí distingue mayúsculas.
        assertNotNull(db.usuarioDao().buscarPorCredenciales("UTP", "abc123"))
        assertNull(db.usuarioDao().buscarPorCredenciales("utp", "ABC123"))
        assertNull(db.usuarioDao().buscarPorCredenciales("otro", "abc123"))
    }

    @Test
    fun borrarContenido_eliminaEnCascadaActividadesYAlternativas() = runBlocking {
        db.contenidoDao().insertarTodos(listOf(contenido("C1")))
        db.actividadDao().insertarActividades(
            listOf(ActividadEntity("A1", "C1", "¿2+2?", "FACIL", 0, false))
        )
        db.actividadDao().insertarAlternativas(
            listOf(AlternativaEntity(actividadId = "A1", texto = "4", esCorrecta = true, posicion = 0))
        )
        assertEquals(1, db.actividadDao().observarTodas().first().size)

        // onDelete = CASCADE: al borrar el contenido desaparecen sus actividades (y alternativas).
        db.contenidoDao().borrarTodos()

        assertTrue(db.actividadDao().observarTodas().first().isEmpty())
    }

    @Test
    fun respuestas_ultimoIntentoCuentaElMaximoPorActividad() = runBlocking {
        db.estudianteDao().insertarTodos(listOf(EstudianteEntity("EST-1", "Alumno", "3A")))
        db.contenidoDao().insertarTodos(listOf(contenido("C1")))
        db.actividadDao().insertarActividades(
            listOf(ActividadEntity("A1", "C1", "¿2+2?", "FACIL", 0, true))
        )
        db.respuestaDao().insertarTodas(
            listOf(
                RespuestaEntity(estudianteId = "EST-1", actividadId = "A1", contenidoId = "C1", alternativaElegida = 0, esCorrecta = false, numeroIntento = 1, fecha = 1L),
                RespuestaEntity(estudianteId = "EST-1", actividadId = "A1", contenidoId = "C1", alternativaElegida = 1, esCorrecta = true, numeroIntento = 2, fecha = 2L)
            )
        )

        assertEquals(2, db.respuestaDao().ultimoIntento("EST-1", "A1"))

        // Sin respuestas previas el máximo es 0 (COALESCE), clave para RN-03 (intentos).
        assertEquals(0, db.respuestaDao().ultimoIntento("EST-1", "A2"))
    }
}
