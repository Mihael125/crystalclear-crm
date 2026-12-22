package com.crystalclear.crm.ui.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.Dp
import com.crystalclear.crm.data.Miembro

/** Foto de perfil del miembro; si no tiene, sus iniciales en un círculo de color. */
@Composable
fun FotoMiembro(m: Miembro, tamano: Dp, modifier: Modifier = Modifier) {
    Box(modifier.size(tamano)) {
        Avatar(m.nombre, tamano)
        if (m.foto.isNotBlank()) {
            ImagenArchivo(m.foto, "Foto de ${m.nombre}", Modifier.size(tamano).clip(CircleShape))
        }
    }
}
