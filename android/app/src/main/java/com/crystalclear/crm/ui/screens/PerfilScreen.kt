package com.crystalclear.crm.ui.screens

import android.content.ActivityNotFoundException
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.PhotoCamera
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.crystalclear.crm.data.Repositorio
import com.crystalclear.crm.data.Rol
import com.crystalclear.crm.ui.components.BotonPrincipal
import com.crystalclear.crm.ui.components.CampoForma
import com.crystalclear.crm.ui.components.FilaDato
import com.crystalclear.crm.ui.components.FotoMiembro
import com.crystalclear.crm.ui.components.Imagenes
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun PerfilScreen(repo: Repositorio, padding: PaddingValues, onGuardado: () -> Unit) {
    val context = LocalContext.current
    val vibrar = LocalHapticFeedback.current
    val alcance = rememberCoroutineScope()
    val yo = repo.usuarioActual
    var nombre by remember { mutableStateOf(yo.nombre) }
    var telefono by remember { mutableStateOf(yo.telefono) }
    var foto by remember { mutableStateOf(yo.foto) }
    // La foto nueva se guarda con el mismo nombre de archivo: la versión obliga a volver a dibujarla.
    var version by remember { mutableIntStateOf(0) }
    var guardado by remember { mutableStateOf(false) }

    val elegir = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri: Uri? ->
        if (uri != null) {
            alcance.launch {
                val ruta = withContext(Dispatchers.IO) { Imagenes.guardar(context, uri, "perfil", yo.id) }
                if (ruta == null) {
                    Toast.makeText(context, "No se pudo guardar la foto.", Toast.LENGTH_LONG).show()
                } else {
                    foto = ruta
                    version++
                }
            }
        }
    }

    PantallaForma(
        padding,
        barra = {
            BotonPrincipal(
                "Guardar",
                {
                    if (!guardado) {
                        guardado = true
                        repo.guardarMiembro(
                            yo.copy(nombre = nombre.trim().ifBlank { yo.nombre }, telefono = telefono.trim(), foto = foto),
                        )
                        vibrar.performHapticFeedback(HapticFeedbackType.Confirm)
                        onGuardado()
                    }
                },
                Modifier.fillMaxWidth(),
                icono = Icons.Outlined.Check,
                habilitado = !guardado,
            )
        },
    ) {
        Column(
            Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            key(version) { FotoMiembro(yo.copy(nombre = nombre.ifBlank { yo.nombre }, foto = foto), 116.dp) }
            Text(
                if (yo.rol == Rol.DUENO) "Dueño · administrador" else "Equipo",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            BotonCapsula(
                if (foto.isBlank()) "Agregar foto" else "Cambiar foto",
                Icons.Outlined.PhotoCamera,
                {
                    try {
                        elegir.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                    } catch (e: ActivityNotFoundException) {
                        Toast.makeText(context, "Este dispositivo no tiene una app de fotos.", Toast.LENGTH_LONG).show()
                    }
                },
            )
        }
        GrupoForma(null) {
            CampoForma("Nombre", nombre, { nombre = it })
            CampoForma("Teléfono", telefono, { telefono = it }, teclado = KeyboardType.Phone)
            Column {
                FilaDato("Correo", yo.correo)
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                FilaDato("Empresa", "CrystalClear Water Technology")
            }
        }
    }
}
