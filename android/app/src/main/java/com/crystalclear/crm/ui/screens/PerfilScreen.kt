package com.crystalclear.crm.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AddAPhoto
import androidx.compose.material.icons.outlined.Badge
import androidx.compose.material.icons.outlined.Email
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Phone
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.unit.dp
import com.crystalclear.crm.data.Repositorio
import com.crystalclear.crm.data.Rol
import com.crystalclear.crm.ui.components.FotoMiembro
import com.crystalclear.crm.ui.components.Imagenes

@Composable
fun PerfilScreen(repo: Repositorio, padding: PaddingValues, onGuardado: () -> Unit) {
    val context = LocalContext.current
    val yo = repo.usuarioActual
    var nombre by remember { mutableStateOf(yo.nombre) }
    var telefono by remember { mutableStateOf(yo.telefono) }
    var foto by remember { mutableStateOf(yo.foto) }

    val elegir = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri: Uri? ->
        if (uri != null) {
            Imagenes.guardar(context, uri, "perfil", yo.id)?.let { foto = it }
        }
    }

    Column(Modifier.fillMaxSize().padding(padding)) {
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(contentAlignment = Alignment.Center) {
                FotoMiembro(yo.copy(nombre = nombre.ifBlank { yo.nombre }, foto = foto), 112.dp)
            }
            TextButton({ elegir.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }) {
                Icon(Icons.Outlined.AddAPhoto, null, Modifier.size(18.dp))
                Spacer(Modifier.size(8.dp))
                Text(if (foto.isBlank()) "Agregar foto" else "Cambiar foto")
            }
            Text(
                if (yo.rol == Rol.DUENO) "Dueño · administrador" else "Equipo",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(4.dp))
            OutlinedTextField(
                nombre, { nombre = it }, Modifier.fillMaxWidth(),
                label = { Text("Nombre") }, singleLine = true,
                leadingIcon = { Icon(Icons.Outlined.Person, null) },
            )
            OutlinedTextField(
                telefono, { telefono = it }, Modifier.fillMaxWidth(),
                label = { Text("Teléfono") }, singleLine = true,
                leadingIcon = { Icon(Icons.Outlined.Phone, null) },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
            )
            OutlinedTextField(
                yo.correo.ifBlank { "Se llena al entrar con Google" }, {}, Modifier.fillMaxWidth(),
                label = { Text("Correo") }, singleLine = true, enabled = false,
                leadingIcon = { Icon(Icons.Outlined.Email, null) },
            )
            OutlinedTextField(
                "CrystalClear Water Technology", {}, Modifier.fillMaxWidth(),
                label = { Text("Empresa") }, singleLine = true, enabled = false,
                leadingIcon = { Icon(Icons.Outlined.Badge, null) },
            )
        }
        Button(
            onClick = {
                repo.guardarMiembro(yo.copy(nombre = nombre.trim().ifBlank { yo.nombre }, telefono = telefono.trim(), foto = foto))
                onGuardado()
            },
            modifier = Modifier.fillMaxWidth().padding(16.dp).height(52.dp),
            shape = MaterialTheme.shapes.medium,
        ) { Text("Guardar", fontWeight = FontWeight.SemiBold) }
    }
}
