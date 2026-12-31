package com.crystalclear.crm.ui.screens

import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.OpenInNew
import androidx.compose.material.icons.outlined.PhotoCamera
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import com.crystalclear.crm.data.PiezaVista
import com.crystalclear.crm.data.ProblemaIA
import com.crystalclear.crm.data.Reconocedor
import com.crystalclear.crm.data.Repositorio
import com.crystalclear.crm.data.Sistema
import com.crystalclear.crm.ui.components.AvisoAlerta
import com.crystalclear.crm.ui.components.BotonPrincipal
import com.crystalclear.crm.ui.components.Imagenes
import com.crystalclear.crm.ui.components.Tarjeta
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/** Solo para la muestra y las pruebas: la foto con la que abre la pantalla. */
internal var fotoDemo: ByteArray? = null

/** Lo que contestaría la IA con la foto de un codo sin medida a la vista. */
internal fun respuestaDemo(piezas: List<Sistema>): String {
    val n = piezas.filter { it.activo }.mapIndexedNotNull { i, s -> if (s.id == "hd_305103988" || s.id == "hd_301541103") i + 1 else null }
    val dentro = org.json.JSONObject().put("es_pieza", true).put("descripcion", "Codo negro de 90° para tubo PEX").put("medida", "")
        .put("busqueda", "PEX-B poly alloy 90 elbow").put("numeros", org.json.JSONArray(n))
    return org.json.JSONObject().put("candidates", org.json.JSONArray().put(org.json.JSONObject().put("content",
        org.json.JSONObject().put("parts", org.json.JSONArray().put(org.json.JSONObject().put("text", dentro.toString())))))).toString()
}

private fun archivoCamara(c: Context) = File(File(c.cacheDir, "fotos").apply { mkdirs() }, "pieza.jpg")

/** Una foto de la pieza real → las del catálogo que se le parecen → al pedido. La persona escoge; la app no decide sola. */
@Composable
fun FotoPiezaScreen(repo: Repositorio, padding: PaddingValues, onListo: () -> Unit) {
    val context = LocalContext.current
    var foto by remember { mutableStateOf(fotoDemo) }
    var intento by remember { mutableIntStateOf(0) }
    var elegida by remember { mutableStateOf<Uri?>(null) }
    var vista by remember { mutableStateOf<PiezaVista?>(null) }
    var problema by remember { mutableStateOf<ProblemaIA?>(null) }
    var viendo by remember { mutableStateOf<Sistema?>(null) }

    val camara = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { si -> if (si) elegida = Uri.fromFile(archivoCamara(context)) }
    val galeria = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { u -> if (u != null) elegida = u }
    fun tomar() {
        try { camara.launch(FileProvider.getUriForFile(context, context.packageName + ".fotos", archivoCamara(context))) }
        catch (e: ActivityNotFoundException) { problema = ProblemaIA("No encontré la cámara. Usa una foto de la galería.") }
    }

    // La foto se reduce, se usa y se borra: no queda guardada en la app.
    LaunchedEffect(elegida) {
        val u = elegida ?: return@LaunchedEffect
        vista = null; problema = null
        foto = withContext(Dispatchers.IO) {
            val f = Imagenes.guardar(context, u, "pieza", "foto")?.let(::File)
            f?.readBytes().also { f?.delete(); archivoCamara(context).delete() }
        }
        if (foto == null) problema = ProblemaIA("No pude abrir esa foto. Prueba con otra.") else intento++
        elegida = null
    }
    LaunchedEffect(foto, intento) {
        val f = foto ?: return@LaunchedEffect
        vista = null; problema = null
        try {
            vista = Reconocedor.reconocer(context, repo.nube?.permisoIA(), f, repo.sistemas.toList())
        } catch (e: CancellationException) { throw e } catch (e: ProblemaIA) { problema = e }
        catch (e: Exception) { problema = ProblemaIA("La IA no pudo contestar. Intenta otra vez.", e.message.orEmpty()) }
    }

    val piezas = repo.pedido.values.sum()
    Column(Modifier.fillMaxSize().padding(padding).consumeWindowInsets(padding).imePadding()) {
        LazyColumn(
            Modifier.weight(1f).fillMaxWidth(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            val f = foto
            if (f == null) item(key = "inicio") {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Tómale una foto y la busco en tu catálogo", style = MaterialTheme.typography.titleLarge)
                    Text(
                        "Ponla sobre algo liso y con buena luz. Si tiene la medida escrita, o la bolsa con la etiqueta, que salga en la foto. La foto se manda a Google para reconocerla: que no salgan personas ni papeles.",
                        style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            } else item(key = "foto") {
                val imagen = remember(f) { BitmapFactory.decodeByteArray(f, 0, f.size)?.asImageBitmap() }
                if (imagen != null) Image(
                    imagen, "Tu foto", Modifier.fillMaxWidth().height(200.dp).clip(RoundedCornerShape(20.dp)), contentScale = ContentScale.Fit,
                )
            }
            item(key = "botones") {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (f == null) BotonPrincipal("Tomar foto", { tomar() }, Modifier.weight(1f), icono = Icons.Outlined.PhotoCamera)
                    else BotonCapsula("Otra foto", Icons.Outlined.PhotoCamera, { tomar() })
                    BotonCapsula("Galería", Icons.Outlined.PhotoLibrary, { galeria.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) })
                }
            }
            val v = vista; val p = problema
            if (p != null) {
                item(key = "problema") { AvisoAlerta(p.message.orEmpty()) }
                if (p.autorizar) item(key = "autorizar") { AutorizarIA(repo) }
                if (f != null) item(key = "otra") { BotonCapsula("Intentar otra vez", Icons.Outlined.Refresh, { intento++ }) }
                if (p.detalle.isNotBlank()) item(key = "detalle") {
                    SelectionContainer { Text("Detalle: ${p.detalle}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                }
            } else if (v == null && f != null) item(key = "pensando") {
                Row(Modifier.semantics { liveRegion = LiveRegionMode.Polite }, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    CircularProgressIndicator(Modifier.size(22.dp), strokeWidth = 2.5.dp)
                    Text("Buscándola en tu catálogo…", style = MaterialTheme.typography.bodyLarge)
                }
            } else if (v != null) {
                item(key = "vista") {
                    Column(Modifier.semantics { liveRegion = LiveRegionMode.Polite }, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(if (!v.esPieza) "No veo una pieza en la foto" else v.descripcion.ifEmpty { "Pieza encontrada" }, style = MaterialTheme.typography.titleLarge)
                        Text(explicacion(v), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                items(v.piezas, key = { "s" + it.id }) { s -> TarjetaPieza(s, repo.pedido[s.id] ?: 0, onVer = { viendo = s }) { repo.pedir(s.id, it) } }
                if (v.esPieza && v.busqueda.isNotEmpty()) item(key = "tiendas") {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (v.piezas.isNotEmpty()) Text("¿No es ninguna? Búscala en la tienda", style = MaterialTheme.typography.titleMedium)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            BotonCapsula("Home Depot", Icons.Outlined.OpenInNew, { abrirProducto(context, "https://www.homedepot.com/s/" + Uri.encode(v.busqueda)) })
                            BotonCapsula("Amazon", Icons.Outlined.OpenInNew, { abrirProducto(context, "https://www.amazon.com/s?k=" + Uri.encode(v.busqueda)) })
                        }
                    }
                }
            }
        }
        if (piezas > 0) BotonPrincipal(
            if (piezas == 1) "Seguir con el pedido (1 pieza)" else "Seguir con el pedido ($piezas piezas)", onListo,
            Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp), icono = Icons.Outlined.Check,
        )
    }
    viendo?.let { FichaPieza(it) { viendo = null } }
}

private fun explicacion(v: PiezaVista): String = when {
    !v.esPieza -> "Acércate más y que la pieza ocupe casi toda la foto."
    v.piezas.isEmpty() -> "No está en tu catálogo. Búscala en la tienda:"
    v.medida.isNotEmpty() -> "Leí la medida ${v.medida}. Revisa que sea la tuya y pon la cantidad."
    v.piezas.size == 1 -> "La medida no se lee en la foto. Revisa que sea la tuya y pon la cantidad."
    else -> "La medida no se lee en la foto. Escoge la tuya y pon la cantidad."
}

/** Se hace una sola vez, y lo hace el Dueño: registrar en Firebase la clave que usa todo el equipo. */
@Composable
internal fun AutorizarIA(repo: Repositorio) {
    val context = LocalContext.current
    if (!repo.esDueno) {
        Text("Pídele al Dueño que entre aquí y autorice la app. Se hace una sola vez y sirve para todos.", style = MaterialTheme.typography.bodyMedium)
        return
    }
    var clave by remember { mutableStateOf<String?>(null) }
    var fallo by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { clave = repo.nube?.crearPermisoIA()?.clave; fallo = clave == null }
    Tarjeta {
        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("Autorizar la app (una sola vez)", style = MaterialTheme.typography.titleMedium)
            Text(
                "1. Copia esta clave.\n2. En la computadora entra a console.firebase.google.com → Seguridad → App Check → Apps.\n3. En la app de Android toca ⋮ → Administrar tokens de depuración → Agregar, y pega la clave.\n4. Haz lo mismo con la app de iOS, con la misma clave.",
                style = MaterialTheme.typography.bodyMedium,
            )
            val k = clave
            if (k != null) {
                SelectionContainer { Text(k, style = MaterialTheme.typography.bodyMedium, fontFamily = FontFamily.Monospace) }
                BotonCapsula("Copiar clave", Icons.Outlined.ContentCopy, {
                    context.getSystemService(ClipboardManager::class.java)?.setPrimaryClip(ClipData.newPlainText("Clave", k))
                })
            } else Text(if (fallo) "No pude crear la clave. Revisa el internet y vuelve a entrar." else "Creando la clave…", style = MaterialTheme.typography.bodyMedium)
            Text("Es como una contraseña: no la compartas fuera de Firebase.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
