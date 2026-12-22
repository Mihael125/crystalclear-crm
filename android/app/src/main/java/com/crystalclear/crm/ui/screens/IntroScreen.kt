package com.crystalclear.crm.ui.screens

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.provider.Settings
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import com.crystalclear.crm.R
import com.crystalclear.crm.ui.components.FondoCristal
import com.crystalclear.crm.ui.theme.LocalColoresEstado
import kotlinx.coroutines.delay
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.math.abs

private const val DURACION = 1.6f          // segundos
private const val AGUA = 92f               // dp: qué tan abajo del centro está el agua
private const val LADO = 270f              // dp: la imagen trae aire, la gota ocupa del 22 % al 79 % del alto
private const val PIE = 0.79f

private val Acelera = CubicBezierEasing(0.42f, 0f, 1f, 1f)
private val Frena = CubicBezierEasing(0f, 0f, 0.58f, 1f)
private val Suave = CubicBezierEasing(0.42f, 0f, 0.58f, 1f)

/** Un tramo de la animación: a qué valor llega y en cuántos segundos. */
private class TramoIntro(val valor: Float, val dura: Float, val curva: Easing = LinearEasing)

private fun pista(t: Float, inicio: Float, tramos: List<TramoIntro>): Float {
    var desde = 0f
    var previo = inicio
    for (x in tramos) {
        if (t < desde + x.dura) return previo + (x.valor - previo) * x.curva.transform((t - desde) / x.dura)
        desde += x.dura
        previo = x.valor
    }
    return previo
}

// Toca el agua a los 0.44 s; todas las pistas cuentan desde el mismo inicio.
private val Altura = listOf(
    TramoIntro(0f, 0.44f, Acelera), TramoIntro(-58f, 0.19f, Frena), TramoIntro(0f, 0.19f, Acelera),
    TramoIntro(-12f, 0.10f, Frena), TramoIntro(0f, 0.10f, Acelera),
)
private val Giro = listOf(TramoIntro(-32f, 0.44f), TramoIntro(0f, 0.52f, Frena))
private val Escala = listOf(TramoIntro(1f, 0.44f, Acelera))
private val Aplaste = listOf(
    TramoIntro(1.06f, 0.42f, Acelera), TramoIntro(0.82f, 0.07f, Frena), TramoIntro(1.05f, 0.13f, Frena),
    TramoIntro(1f, 0.18f), TramoIntro(0.93f, 0.06f, Frena), TramoIntro(1f, 0.16f, Frena),
)
private val Destello = listOf(TramoIntro(-1f, 0.86f), TramoIntro(1f, 0.55f, Suave))
private val Luz = listOf(TramoIntro(0.18f, 0.42f), TramoIntro(0.70f, 0.08f, Frena), TramoIntro(0.42f, 0.60f, Frena))
private val Letras = listOf(TramoIntro(0f, 0.70f), TramoIntro(1f, 0.40f, Frena))

/** Cómo está la gota en un instante de la animación. */
private class PoseGota(
    val altura: Float,    // dp; 0 = tocando el agua
    val giro: Float,
    val escala: Float,
    val aplaste: Float,   // alto de la gota; el ancho compensa
    val destello: Float,  // brillo que cruza las facetas, de -1 a 1
    val luz: Float,       // resplandor del agua
    val ondas: Float,     // segundos desde que tocó el agua
)

private fun poseEn(t: Float) = PoseGota(
    altura = pista(t, -460f, Altura),
    giro = pista(t, -300f, Giro),
    escala = pista(t, 0.72f, Escala),
    aplaste = pista(t, 1f, Aplaste),
    destello = pista(t, -1f, Destello),
    luz = pista(t, 0.18f, Luz),
    ondas = (t - 0.44f).coerceAtLeast(0f),
)

/**
 * Bienvenida: la gota cae girando en 3D, rebota en el agua, suelta ondas y la luz cruza sus facetas.
 * Dura 1.6 s. Con las animaciones apagadas en el sistema, la gota ya está quieta en su lugar.
 */
@Composable
fun IntroScreen(nombre: String, onTerminar: () -> Unit) {
    val context = LocalContext.current
    val quieta = remember(context) {
        Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
    }
    val tiempo = remember { Animatable(if (quieta) DURACION else 0f) }
    val terminar by rememberUpdatedState(onTerminar)

    LaunchedEffect(Unit) {
        if (quieta) {
            delay(1300)
        } else {
            // Con las animaciones del sistema más lentas no se espera de más.
            withTimeoutOrNull(1900) {
                tiempo.animateTo(DURACION, tween((DURACION * 1000).toInt(), easing = LinearEasing))
            }
        }
        terminar()
    }
    BarrasClaras()

    val agua = colorLuzDeAgua(LocalColoresEstado.current.oscuro)
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        FondoCristal(Modifier.matchParentSize(), semilla = 7, columnas = 5, filas = 9, brillo = 0.6f)
        Column(
            Modifier.safeDrawingPadding().padding(horizontal = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Box(
                Modifier
                    .requiredSize(width = 300.dp, height = 290.dp)
                    .drawBehind { escena(poseEn(tiempo.value), agua, quieta) },
                contentAlignment = Alignment.Center,
            ) {
                Gota { poseEn(tiempo.value) }
            }
            Column(
                Modifier
                    .graphicsLayer {
                        val v = pista(tiempo.value, 0f, Letras)
                        alpha = v
                        translationY = (1f - v) * 14.dp.toPx()
                    }
                    .verticalScroll(rememberScrollState()),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text("Hola, $nombre", style = MaterialTheme.typography.headlineMedium, color = Color.White, textAlign = TextAlign.Center)
                Text(
                    "CrystalClear CRM",
                    style = MaterialTheme.typography.titleSmall,
                    color = Color.White.copy(alpha = 0.92f),
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}

/** La gota: gira en 3D, se aplasta desde el pie y la cruza una franja de luz. */
@Composable
private fun Gota(pose: () -> PoseGota) {
    Image(
        painterResource(R.drawable.ic_launcher_foreground),
        contentDescription = null,
        modifier = Modifier
            .requiredSize(LADO.dp)
            .graphicsLayer {
                val p = pose()
                transformOrigin = TransformOrigin(0.5f, PIE)
                rotationY = p.giro
                cameraDistance = 14f * density
                scaleX = (1f + (1f - p.aplaste) * 0.7f) * p.escala
                scaleY = p.aplaste * p.escala
                translationY = (AGUA - LADO * (PIE - 0.5f) + p.altura).dp.toPx()
                // Capa propia: así la luz se queda solo sobre la gota.
                compositingStrategy = CompositingStrategy.Offscreen
            }
            .drawWithContent {
                drawContent()
                val destello = pose().destello
                if (abs(destello) < 0.99f) {
                    val ancho = 46.dp.toPx()
                    val alto = size.height * 1.3f
                    val centro = Offset(center.x + destello * size.width * 0.5f, center.y)
                    rotate(22f, centro) {
                        drawRect(
                            brush = Brush.horizontalGradient(
                                listOf(Color.White.copy(alpha = 0f), Color.White.copy(alpha = 0.85f), Color.White.copy(alpha = 0f)),
                                startX = centro.x - ancho / 2,
                                endX = centro.x + ancho / 2,
                            ),
                            topLeft = Offset(centro.x - ancho / 2, centro.y - alto / 2),
                            size = Size(ancho, alto),
                            blendMode = BlendMode.SrcAtop,
                        )
                    }
                }
            },
    )
}

/** El resplandor, las ondas y la sombra debajo de la gota. */
private fun DrawScope.escena(p: PoseGota, agua: Color, quieta: Boolean) {
    luzDeAgua(agua, p.luz, Offset(center.x, center.y + 10.dp.toPx()), 170.dp.toPx())
    val orilla = Offset(center.x, center.y + AGUA.dp.toPx())
    if (quieta) {
        ondasQuietas(Offset(center.x, orilla.y - 22.dp.toPx()), Size(300.dp.toPx(), 180.dp.toPx()))
    } else {
        // Cada onda sale un poco después de la anterior, corre rápido y se apaga.
        repeat(3) { i ->
            val avance = ((p.ondas - i * 0.18f) / 0.9f).coerceIn(0f, 1f)
            if (avance > 0f) {
                val abierta = 1f - (1f - avance) * (1f - avance)
                val ancho = (50f + 280f * abierta).dp.toPx()
                val alto = (10f + 58f * abierta).dp.toPx()
                drawOval(
                    color = Color.White.copy(alpha = 0.8f * (1f - avance)),
                    topLeft = Offset(orilla.x - ancho / 2, orilla.y - alto / 2),
                    size = Size(ancho, alto),
                    style = Stroke(width = 2.dp.toPx()),
                )
            }
        }
    }
    // La sombra se junta y oscurece cuando la gota se acerca al agua.
    val lejos = (abs(p.altura) / 460f).coerceAtMost(1f)
    val radio = (124f + 90f * lejos).dp.toPx() / 2
    val aplastada = 24.dp.toPx() / (radio * 2)
    scale(scaleX = 1f, scaleY = aplastada, pivot = orilla) {
        drawCircle(
            brush = Brush.radialGradient(
                listOf(Color.Black.copy(alpha = 0.42f * (1f - lejos)), Color.Transparent),
                center = orilla,
                radius = radio,
            ),
            radius = radio,
            center = orilla,
        )
    }
}

/** Mientras dura la bienvenida, los íconos del sistema van en blanco sobre las facetas. */
@Composable
private fun BarrasClaras() {
    val view = LocalView.current
    val context = LocalContext.current
    DisposableEffect(view, context) {
        val barras = context.actividad()?.let { WindowCompat.getInsetsController(it.window, view) }
        val estado = barras?.isAppearanceLightStatusBars ?: false
        val navegacion = barras?.isAppearanceLightNavigationBars ?: false
        barras?.isAppearanceLightStatusBars = false
        barras?.isAppearanceLightNavigationBars = false
        onDispose {
            barras?.isAppearanceLightStatusBars = estado
            barras?.isAppearanceLightNavigationBars = navegacion
        }
    }
}

private fun Context.actividad(): Activity? {
    var actual: Context? = this
    while (actual != null) {
        if (actual is Activity) return actual
        actual = (actual as? ContextWrapper)?.baseContext
    }
    return null
}
