package com.mpazpro3.app.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Error
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.mpazpro3.app.domain.EstadoCampo

private val TAMANO_ICONO_APOYO = 16.dp

/**
 * Ícono al final de un campo según su estado: error (rojo) o completo (verde). Junto con el
 * color y el texto de apoyo, el estado no depende solo del color (accesibilidad).
 */
@Composable
fun IconoEstadoCampo(estado: EstadoCampo) {
    when (estado) {
        EstadoCampo.ERROR -> Icon(
            Icons.Filled.Error,
            contentDescription = "Dato con error",
            tint = MaterialTheme.colorScheme.error
        )
        EstadoCampo.VALIDO -> Icon(
            Icons.Filled.CheckCircle,
            contentDescription = "Dato completo",
            tint = MaterialTheme.colorScheme.secondary
        )
        EstadoCampo.NEUTRO -> Unit
    }
}

/**
 * Texto de apoyo de un campo con su ícono: el error (en rojo) tiene prioridad sobre la ayuda.
 * Devuelve null si no hay nada que mostrar, para que el campo no reserve espacio vacío.
 */
fun apoyoCampo(error: String?, ayuda: String? = null): (@Composable () -> Unit)? {
    val texto = error ?: ayuda ?: return null
    val esError = error != null
    return {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            Icon(
                imageVector = if (esError) Icons.Filled.Error else Icons.Outlined.Info,
                contentDescription = null,
                tint = if (esError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(TAMANO_ICONO_APOYO)
            )
            Text(texto)
        }
    }
}