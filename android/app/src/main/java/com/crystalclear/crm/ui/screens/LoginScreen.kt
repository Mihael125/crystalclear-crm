package com.crystalclear.crm.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccountCircle
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.crystalclear.crm.R
import com.crystalclear.crm.ui.components.Tarjeta
import com.crystalclear.crm.ui.theme.LocalColoresEstado

/**
 * Inicio de sesión con la cuenta de Google. La app reconoce sola si el correo es del Dueño
 * o del equipo. La primera persona que entra queda como Dueño.
 */
@Composable
fun LoginScreen(cargando: Boolean, error: String?, onGoogle: () -> Unit) {
    val c = LocalColoresEstado.current
    val oscuro = isSystemInDarkTheme()
    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(
            Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Spacer(Modifier.height(32.dp))
            Box(contentAlignment = Alignment.Center) {
                Image(
                    painterResource(R.drawable.fondo_ondas), null,
                    Modifier.width(360.dp).height(240.dp), contentScale = ContentScale.Fit,
                )
                Image(
                    painterResource(if (oscuro) R.drawable.logo_completo_oscuro else R.drawable.logo_completo_claro),
                    contentDescription = "CrystalClear Water Technology",
                    modifier = Modifier.width(240.dp),
                    contentScale = ContentScale.Fit,
                )
            }
            Spacer(Modifier.height(16.dp))
            Text(
                "Clientes y compras del equipo",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(40.dp))

            Button(
                onClick = onGoogle,
                enabled = !cargando,
                modifier = Modifier.fillMaxWidth().height(56.dp),
                shape = MaterialTheme.shapes.medium,
            ) {
                if (cargando) {
                    CircularProgressIndicator(Modifier.size(22.dp), color = MaterialTheme.colorScheme.onPrimary, strokeWidth = 2.5.dp)
                    Spacer(Modifier.size(10.dp))
                    Text("Entrando…", fontWeight = FontWeight.SemiBold)
                } else {
                    Icon(Icons.Outlined.AccountCircle, null)
                    Spacer(Modifier.size(10.dp))
                    Text("Entrar con Google", fontWeight = FontWeight.SemiBold)
                }
            }
            Text(
                "Solo para el equipo de CrystalClear. Si tu correo no está registrado, pídele acceso al Dueño.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(top = 10.dp),
            )

            if (error != null) {
                Spacer(Modifier.height(20.dp))
                Tarjeta(fondo = c.alertaFondo, borde = c.alertaBorde) {
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(Icons.Outlined.WarningAmber, null, tint = c.alertaTexto)
                        Text(error, style = MaterialTheme.typography.bodyMedium, color = c.alertaTexto)
                    }
                }
            }
        }
    }
}
