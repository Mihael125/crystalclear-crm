package com.crystalclear.crm.ui.screens

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.crystalclear.crm.R
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Animación de bienvenida después de iniciar sesión: la gota de cristal entra girando
 * en 3D, cae y rebota sobre su sombra, y salen ondas de agua. Dura unos 2 segundos.
 * La imagen se muestra completa (ContentScale.Fit), sin recortes.
 */
@Composable
fun IntroScreen(nombre: String, onTerminar: () -> Unit) {
    val giro = remember { Animatable(-110f) }      // rotación en Y (3D)
    val caida = remember { Animatable(-180f) }     // desplazamiento vertical en dp
    val escala = remember { Animatable(0.55f) }
    val ondas = remember { Animatable(0f) }
    val texto = remember { Animatable(0f) }
    val salida = remember { Animatable(1f) }

    LaunchedEffect(Unit) {
        launch { giro.animateTo(0f, spring(dampingRatio = 0.55f, stiffness = 90f)) }
        launch { escala.animateTo(1f, spring(dampingRatio = 0.5f, stiffness = Spring.StiffnessLow)) }
        caida.animateTo(0f, spring(dampingRatio = 0.42f, stiffness = 260f))
        launch { ondas.animateTo(1f, tween(1100, easing = LinearEasing)) }
        texto.animateTo(1f, tween(400))
        delay(550)
        salida.animateTo(0f, tween(300))
        onTerminar()
    }

    val acento = MaterialTheme.colorScheme.primary
    Surface(Modifier.fillMaxSize().graphicsLayer { alpha = salida.value }, color = MaterialTheme.colorScheme.background) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            // Ondas que se expanden desde donde cae la gota.
            Canvas(Modifier.size(320.dp)) {
                val centro = Offset(size.width / 2, size.height / 2 + 28.dp.toPx())
                repeat(3) { i ->
                    val p = ((ondas.value - i * 0.22f) / 0.78f).coerceIn(0f, 1f)
                    if (p > 0f) {
                        val ancho = size.width * (0.25f + 0.75f * p)
                        drawOval(
                            color = acento.copy(alpha = 0.45f * (1f - p)),
                            topLeft = Offset(centro.x - ancho / 2, centro.y - ancho * 0.11f),
                            size = Size(ancho, ancho * 0.22f),
                            style = Stroke(width = 2.5.dp.toPx()),
                        )
                    }
                }
                // Sombra bajo la gota: se hace más chica cuanto más alto está la gota.
                val alto = (-caida.value / 180f).coerceIn(0f, 1f)
                val anchoSombra = size.width * 0.42f * (1f - 0.5f * alto) * escala.value
                drawOval(
                    brush = Brush.radialGradient(
                        listOf(Color.Black.copy(alpha = 0.28f * (1f - alto)), Color.Transparent),
                        center = centro,
                        radius = anchoSombra / 2,
                    ),
                    topLeft = Offset(centro.x - anchoSombra / 2, centro.y - anchoSombra * 0.09f),
                    size = Size(anchoSombra, anchoSombra * 0.18f),
                )
            }

            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                Box(contentAlignment = Alignment.Center) {
                    Image(
                        painter = painterResource(R.drawable.ic_launcher_foreground),
                        contentDescription = "CrystalClear",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .size(220.dp)
                            .graphicsLayer {
                                rotationY = giro.value
                                cameraDistance = 14f * density
                                translationY = caida.value * density
                                scaleX = escala.value
                                scaleY = escala.value
                            },
                    )
                }
                Spacer(Modifier.height(24.dp))
                Text(
                    "Hola, $nombre",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.graphicsLayer { alpha = texto.value; translationY = (1f - texto.value) * 16f * density },
                )
                Text(
                    "CrystalClear CRM",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.graphicsLayer { alpha = texto.value },
                )
            }
        }
    }
}
