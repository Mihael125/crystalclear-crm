package com.crystalclear.crm.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.crystalclear.crm.R
import com.crystalclear.crm.ui.components.AvisoAlerta
import com.crystalclear.crm.ui.components.BotonPrincipal
import com.crystalclear.crm.ui.components.FondoCristal
import com.crystalclear.crm.ui.components.sombraSuave
import com.crystalclear.crm.ui.theme.LocalColoresEstado

/**
 * Inicio de sesión con la cuenta de Google. La app reconoce sola si el correo es del Dueño
 * o del equipo. La primera persona que entra queda como Dueño.
 */
@Composable
fun LoginScreen(cargando: Boolean, error: String?, onGoogle: () -> Unit) {
    BoxWithConstraints(
        Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .safeDrawingPadding(),
        contentAlignment = Alignment.TopCenter,
    ) {
        // Crece con la pantalla.
        val altoPortada = (maxHeight * 0.56f).coerceAtLeast(330.dp)
        Column(
            Modifier
                .widthIn(max = 560.dp)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(24.dp),
        ) {
            Portada(altoPortada)
            Column(
                Modifier.fillMaxWidth().padding(horizontal = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Text(
                    "Clientes y compras del equipo",
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onBackground,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.semantics { heading() },
                )
                if (error != null) AvisoAlerta(error)
                BotonPrincipal(
                    if (cargando) "Entrando…" else "Entrar con Google",
                    onGoogle,
                    icono = Icons.Filled.AccountCircle,
                    ocupado = cargando,
                )
                Text(
                    "Solo para el equipo de CrystalClear. Si tu correo no está registrado, pídele acceso al Dueño.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}

/** El logo sobre las facetas, con luz detrás de la gota. */
@Composable
private fun Portada(alto: Dp) {
    val forma = RoundedCornerShape(32.dp)
    val agua = colorLuzDeAgua(LocalColoresEstado.current.oscuro)
    Box(
        Modifier
            .fillMaxWidth()
            .sombraSuave(forma, 10.dp)
            .clip(forma)
            .height(alto),
        contentAlignment = Alignment.Center,
    ) {
        FondoCristal(Modifier.matchParentSize(), semilla = 11, columnas = 5, filas = 6, brillo = 0.8f)
        Spacer(
            Modifier.matchParentSize().drawBehind {
                luzDeAgua(agua, 0.42f, Offset(center.x, center.y - 46.dp.toPx()), 180.dp.toPx())
                ondasQuietas(Offset(center.x, center.y + 8.dp.toPx()), Size(330.dp.toPx(), 210.dp.toPx()))
            },
        )
        Image(
            painterResource(R.drawable.logo_completo_oscuro),
            contentDescription = "CrystalClear Water Technology",
            modifier = Modifier.width(220.dp),
            contentScale = ContentScale.Fit,
        )
    }
}

internal fun colorLuzDeAgua(oscuro: Boolean): Color = if (oscuro) Color(0xFF6FC4DB) else Color(0xFF9FE6F5)

/** Resplandor redondo detrás de la gota. */
internal fun DrawScope.luzDeAgua(agua: Color, intensidad: Float, centro: Offset, radio: Float) {
    drawCircle(
        brush = Brush.radialGradient(
            listOf(agua.copy(alpha = intensidad), agua.copy(alpha = intensidad * 0.35f), agua.copy(alpha = 0f)),
            center = centro,
            radius = radio,
        ),
        radius = radio,
        center = centro,
    )
}

/** Ondas de agua suaves, ya formadas. Las de afuera se apagan, como en el agua. */
internal fun DrawScope.ondasQuietas(centro: Offset, tam: Size) {
    val arriba = centro.y - tam.height / 2
    repeat(4) { i ->
        val f = 1f - i * 0.2f
        drawOval(
            color = Color.White.copy(alpha = 0.10f + i * 0.06f),
            topLeft = Offset(centro.x - tam.width * f / 2, arriba + tam.height * 0.62f - tam.height * 0.16f * f),
            size = Size(tam.width * f, tam.height * 0.32f * f),
            style = Stroke(width = 1.5.dp.toPx()),
        )
    }
}
