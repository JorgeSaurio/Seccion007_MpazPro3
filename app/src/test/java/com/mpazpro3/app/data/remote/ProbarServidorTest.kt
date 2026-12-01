package com.mpazpro3.app.data.remote

import com.mpazpro3.app.data.FakeApiService
import com.mpazpro3.app.data.errorServidor
import com.mpazpro3.app.model.Resultado
import java.io.IOException
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

/** E3-10c: "Probar conexión" explica en español qué hay en la dirección escrita. */
class ProbarServidorTest {

    private val api = FakeApiService()

    @Test
    fun `servidor de la app responde ok con su version`() = runTest {
        api.programar("salud") { SaludDto(estado = "OK", version = "1.2.0") }

        assertEquals(Resultado.ok("Conexión exitosa con el servidor (versión 1.2.0)."), probarServidor(api))
    }

    @Test
    fun `otro servidor o un 404 no son el de la app`() = runTest {
        api.programar("salud") { SaludDto(estado = "mantenimiento") }
        assertEquals(Resultado.error(MSG_OTRO_SERVIDOR), probarServidor(api))

        api.programar("salud") { throw errorServidor(404, "Not Found") }
        assertEquals(Resultado.error(MSG_OTRO_SERVIDOR), probarServidor(api))
    }

    @Test
    fun `servidor apagado muestra el mensaje de sin conexion`() = runTest {
        api.programar("salud") { throw IOException("rechazada") }

        assertEquals(Resultado.error(ErroresApi.MSG_SIN_CONEXION), probarServidor(api))
    }
}
