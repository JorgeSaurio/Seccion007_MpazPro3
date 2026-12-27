package com.mpazpro3.app.ui.screen.estudiante

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Error
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.navigation.NavHostController
import com.mpazpro3.app.domain.ReglasDesafio
import com.mpazpro3.app.domain.ReglasProgreso
import com.mpazpro3.app.model.Actividad
import com.mpazpro3.app.navigation.Rutas
import com.mpazpro3.app.ui.components.BarraSuperior
import com.mpazpro3.app.ui.components.PantallaCentrada
import com.mpazpro3.app.ui.components.vibrarRespuesta
import com.mpazpro3.app.viewmodel.MpazProViewModel
import kotlinx.coroutines.launch

private const val DURACION_ANIMACION_MS = 350

/**
 * RF-08: desafíos de práctica de dificultad progresiva. Cada respuesta se registra en Room, da
 * retroalimentación inmediata (mensaje animado y vibración) y se puede repetir el desafío.
 *
 * El paso de un desafío a otro se anima (desliza hacia la izquierda al avanzar y hacia la derecha
 * al retroceder) y una barra de progreso animada muestra cuánto falta.
 */
@Composable
fun DesafiosScreen(navController: NavHostController, viewModel: MpazProViewModel) {
    val usuario by viewModel.usuarioActivo.collectAsState()
    val contenidoId by viewModel.contenidoSeleccionadoId.collectAsState()
    val actividades by viewModel.actividades.collectAsState()
    val desafios = remember(actividades, contenidoId) { viewModel.desafiosDe(contenidoId) }

    var indice by remember(contenidoId) { mutableIntStateOf(0) }
    var elegida by remember(contenidoId) { mutableStateOf<Int?>(null) }
    var fueCorrecta by remember(contenidoId) { mutableStateOf<Boolean?>(null) }
    var respondiendo by remember(contenidoId) { mutableStateOf(false) }
    var terminado by remember(contenidoId) { mutableStateOf(false) }

    val contexto = LocalContext.current
    val alcance = rememberCoroutineScope()

    fun irAlDesafio(nuevo: Int) {
        indice = nuevo
        elegida = null
        fueCorrecta = null
    }

    Scaffold(topBar = { BarraSuperior("Desafíos", navController) }) { padding ->
        PantallaCentrada(padding) {
            if (desafios.isEmpty()) {
                Text("Este contenido todavía no tiene desafíos.", style = MaterialTheme.typography.bodyLarge)
                return@PantallaCentrada
            }
            val actual = indice.coerceIn(0, desafios.lastIndex)
            EncabezadoDesafios(actual, desafios.size, ReglasDesafio.fraccionAvance(actual, fueCorrecta != null, desafios.size))

            AnimatedContent(
                targetState = actual,
                transitionSpec = {
                    val avanza = targetState > initialState
                    val entrada = slideInHorizontally(tween(DURACION_ANIMACION_MS)) { ancho -> if (avanza) ancho else -ancho }
                    val salida = slideOutHorizontally(tween(DURACION_ANIMACION_MS)) { ancho -> if (avanza) -ancho else ancho }
                    (entrada + fadeIn(tween(DURACION_ANIMACION_MS)))
                        .togetherWith(salida + fadeOut(tween(DURACION_ANIMACION_MS)))
                        .using(SizeTransform(clip = false))
                },
                label = "pasoEntreDesafios"
            ) { posicion ->
                TarjetaDesafio(
                    desafio = desafios[posicion],
                    elegida = elegida,
                    fueCorrecta = fueCorrecta,
                    habilitada = fueCorrecta == null && !respondiendo,
                    onElegir = { alternativa ->
                        respondiendo = true
                        alcance.launch {
                            val correcta = viewModel.responderDesafio(usuario?.id.orEmpty(), desafios[posicion], alternativa)
                            if (correcta != null) {
                                elegida = alternativa
                                fueCorrecta = correcta
                                vibrarRespuesta(contexto, correcta)
                            }
                            respondiendo = false
                        }
                    }
                )
            }

            MensajeRetroalimentacion(fueCorrecta)

            ControlesDesafio(
                hayAnterior = actual > 0,
                esUltimo = actual == desafios.lastIndex,
                fueCorrecta = fueCorrecta,
                onAnterior = { irAlDesafio(actual - 1) },
                onReintentar = {
                    elegida = null
                    fueCorrecta = null
                },
                onSiguiente = { if (actual < desafios.lastIndex) irAlDesafio(actual + 1) else terminado = true }
            )

            TextButton(
                onClick = { navController.navigate(Rutas.EST_EVALUACION) },
                modifier = Modifier.fillMaxWidth()
            ) { Text("Ir a la evaluación final") }
        }

        if (terminado) {
            DialogoFinDesafios(
                onEvaluacion = {
                    terminado = false
                    navController.navigate(Rutas.EST_EVALUACION) {
                        popUpTo(Rutas.EST_MATERIAL) { inclusive = true }
                    }
                },
                onInicio = {
                    terminado = false
                    navController.popBackStack(Rutas.EST_HOME, inclusive = false)
                }
            )
        }
    }
}

@Composable
private fun EncabezadoDesafios(indice: Int, total: Int, avance: Float) {
    val avanceAnimado by animateFloatAsState(
        targetValue = avance,
        animationSpec = tween(DURACION_ANIMACION_MS),
        label = "avanceDesafios"
    )
    val porcentaje = ReglasProgreso.porcentaje(avance)
    Text("Desafío ${indice + 1} de $total · $porcentaje % completado", style = MaterialTheme.typography.titleMedium)
    LinearProgressIndicator(
        progress = { avanceAnimado },
        modifier = Modifier
            .fillMaxWidth()
            .height(10.dp)
            .semantics { contentDescription = "Avance de los desafíos $porcentaje por ciento" }
    )
}

@Composable
private fun TarjetaDesafio(
    desafio: Actividad,
    elegida: Int?,
    fueCorrecta: Boolean?,
    habilitada: Boolean,
    onElegir: (Int) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(desafio.dificultad.etiqueta, style = MaterialTheme.typography.labelLarge)
        Text(desafio.enunciado, style = MaterialTheme.typography.headlineSmall)
        desafio.alternativas.forEachIndexed { posicion, alternativa ->
            val esLaElegida = posicion == elegida
            val color = colorAlternativa(esLaElegida, fueCorrecta)
            Button(
                onClick = { onElegir(posicion) },
                enabled = habilitada,
                colors = ButtonDefaults.buttonColors(
                    containerColor = color,
                    disabledContainerColor = color,
                    disabledContentColor = MaterialTheme.colorScheme.onPrimary
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 56.dp)
                    .semantics { contentDescription = descripcionAlternativa(alternativa.texto, esLaElegida, fueCorrecta) }
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        alternativa.texto,
                        style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    // Señal no cromática (ícono) para no depender solo del color al indicar si la
                    // alternativa elegida fue correcta o incorrecta.
                    if (esLaElegida && fueCorrecta != null) {
                        Icon(
                            imageVector = if (fueCorrecta) Icons.Filled.CheckCircle else Icons.Filled.Cancel,
                            contentDescription = if (fueCorrecta) "Respuesta correcta" else "Respuesta incorrecta"
                        )
                    }
                }
            }
        }
    }
}

/** Texto que lee el lector de pantalla: incluye el estado de la alternativa, no solo su color. */
private fun descripcionAlternativa(texto: String, esLaElegida: Boolean, fueCorrecta: Boolean?): String =
    when {
        esLaElegida && fueCorrecta == true -> "$texto. Tu respuesta, correcta."
        esLaElegida && fueCorrecta == false -> "$texto. Tu respuesta, incorrecta."
        else -> texto
    }

@Composable
private fun colorAlternativa(esLaElegida: Boolean, fueCorrecta: Boolean?): Color {
    val destino = when {
        fueCorrecta == null -> MaterialTheme.colorScheme.primary
        esLaElegida && fueCorrecta -> MaterialTheme.colorScheme.secondary
        esLaElegida -> MaterialTheme.colorScheme.error
        else -> MaterialTheme.colorScheme.outline
    }
    val color by animateColorAsState(destino, tween(DURACION_ANIMACION_MS), label = "colorAlternativa")
    return color
}

@Composable
private fun MensajeRetroalimentacion(fueCorrecta: Boolean?) {
    AnimatedVisibility(
        visible = fueCorrecta != null,
        enter = fadeIn(tween(DURACION_ANIMACION_MS)) + slideInVertically { it / 2 }
    ) {
        val bien = fueCorrecta == true
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Icon(
                imageVector = if (bien) Icons.Filled.CheckCircle else Icons.Filled.Error,
                contentDescription = null,
                tint = if (bien) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.error
            )
            Text(
                if (bien) "¡Muy bien! Respuesta correcta." else "Casi. Puedes intentarlo de nuevo.",
                style = MaterialTheme.typography.titleMedium
            )
        }
    }
}

@Composable
private fun ControlesDesafio(
    hayAnterior: Boolean,
    esUltimo: Boolean,
    fueCorrecta: Boolean?,
    onAnterior: () -> Unit,
    onReintentar: () -> Unit,
    onSiguiente: () -> Unit
) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
        OutlinedButton(onClick = onAnterior, enabled = hayAnterior, modifier = Modifier.weight(1f)) { Text("Anterior") }
        if (fueCorrecta == false) {
            OutlinedButton(onClick = onReintentar, modifier = Modifier.weight(1f)) { Text("Reintentar") }
        }
        Button(onClick = onSiguiente, enabled = fueCorrecta != null, modifier = Modifier.weight(1f)) {
            Text(if (esUltimo) "Terminar" else "Siguiente")
        }
    }
}

@Composable
private fun DialogoFinDesafios(onEvaluacion: () -> Unit, onInicio: () -> Unit) {
    AlertDialog(
        onDismissRequest = { },
        title = { Text("¡Terminaste los desafíos!") },
        text = { Text("Ya puedes rendir la evaluación final.") },
        confirmButton = { TextButton(onClick = onEvaluacion) { Text("Ir a la evaluación") } },
        dismissButton = { TextButton(onClick = onInicio) { Text("Volver al inicio") } }
    )
}