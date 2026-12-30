package com.crystalclear.crm.ui.screens

import android.annotation.SuppressLint
import android.content.Intent
import android.net.Uri
import android.os.Message
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.OpenInNew
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.crystalclear.crm.data.LineaLista
import com.crystalclear.crm.data.Repositorio
import com.crystalclear.crm.data.Tienda
import com.crystalclear.crm.ui.components.BotonPrincipal
import kotlinx.coroutines.delay
import kotlinx.coroutines.suspendCancellableCoroutine
import org.json.JSONObject
import org.json.JSONTokener
import kotlin.coroutines.resume

private enum class Paso { CARGANDO, ENVIANDO, TOCA, AGREGANDO, AGREGADA, RECHAZADA, VERIFICAR, BLOQUEADA, FUERA, TARDA, LISTO }

/** Solo para las pruebas: una página que imita a la tienda, sin internet. */
internal var paginaDePrueba: String? = null

/** La tienda dentro de la app: llena el carrito y ahí mismo la persona revisa y paga. La app nunca toca pagar. */
@Composable
fun TiendaScreen(repo: Repositorio, proveedorId: String, padding: PaddingValues, onListo: () -> Unit) {
    val context = LocalContext.current
    val vibrar = LocalHapticFeedback.current
    // El pedido se queda como estaba al abrir, aunque la lista cambie mientras tanto.
    val grupo = remember(proveedorId) { repo.listaDeCompra().firstOrNull { it.proveedor.id == proveedorId } }
    val tienda = grupo?.let { Tienda.de(it.proveedor) }
    if (grupo == null || tienda == null) { LaunchedEffect(Unit) { onListo() }; return }
    val lineas = remember(grupo) { tienda.reconocidas(grupo) }
    val porPieza = tienda == Tienda.HOMEDEPOT

    val ayudante = remember { context.assets.open("tienda.js").bufferedReader().use { it.readText() } }
    val web = remember { crearWeb(context) }
    DisposableEffect(Unit) { onDispose { CookieManager.getInstance().flush(); web.stopLoading(); web.destroy() } }

    var indice by remember { mutableIntStateOf(0) }
    var vuelta by remember { mutableIntStateOf(0) }
    var paso by remember { mutableStateOf(Paso.CARGANDO) }
    var preguntar by remember { mutableStateOf(false) }
    val agregadas = remember { mutableStateListOf<String>() }
    val malos = remember { mutableStateListOf<String>() }
    val linea = if (porPieza) lineas.getOrNull(indice) else null
    val pendientes = if (porPieza) lineas.filter { it.sistema.id !in agregadas } else lineas.filter { it.sistema.codigo.trim() in malos }
    val enCarrito = lineas - pendientes.toSet()
    fun siguiente() { do indice++ while (indice < lineas.size && lineas[indice].sistema.id in agregadas) }

    LaunchedEffect(indice, vuelta) {
        paso = Paso.CARGANDO
        val url = linea?.sistema?.enlace ?: if (porPieza) Tienda.CARRITO_HOMEDEPOT else Tienda.PAGINA_SUPPLYHOUSE
        paginaDePrueba?.let { web.loadDataWithBaseURL(url, it, "text/html", "utf-8", url) } ?: web.loadUrl(url)
        if (porPieza && linea == null) { paso = Paso.LISTO; return@LaunchedEffect }
        val llamada = if (linea != null) "cc.homedepot('${Tienda.numeroHomeDepot(linea.sistema.enlace)}', ${linea.cantidad})"
        else "cc.supplyhouse(${JSONObject.quote(Tienda.listaSupplyHouse(grupo))})"
        var inicio = System.currentTimeMillis()
        while (true) {
            delay(500)
            val segundos = (System.currentTimeMillis() - inicio) / 1000
            val r = web.preguntar("$ayudante\n;$llamada")
            if (r == null) { if (segundos > 25) paso = Paso.TARDA; continue }
            r.optJSONArray("malos")?.let { m -> for (i in 0 until m.length()) m.getString(i).let { if (it !in malos) malos.add(it) } }
            when (r.optString("estado")) {
                "cargando" -> paso = if (segundos > 20) Paso.TARDA else Paso.CARGANDO
                "enviando" -> paso = Paso.ENVIANDO
                "sinrespuesta" -> paso = Paso.TARDA
                "toca" -> if (paso != Paso.RECHAZADA) paso = Paso.TOCA
                "agregando" -> paso = Paso.AGREGANDO
                "rechazada" -> paso = Paso.RECHAZADA
                "verificar" -> { paso = Paso.VERIFICAR; inicio = System.currentTimeMillis() }
                "bloqueada" -> paso = Paso.BLOQUEADA
                "otra" -> paso = if (segundos > 6) Paso.FUERA else Paso.CARGANDO
                "listo" -> { paso = Paso.LISTO; vibrar.performHapticFeedback(HapticFeedbackType.Confirm); return@LaunchedEffect }
                "agregada" -> {
                    paso = Paso.AGREGADA
                    linea?.let { agregadas.add(it.sistema.id) }
                    vibrar.performHapticFeedback(HapticFeedbackType.Confirm)
                    delay(1300)
                    siguiente()
                    return@LaunchedEffect
                }
            }
        }
    }

    Column(Modifier.fillMaxSize().padding(padding).consumeWindowInsets(padding).imePadding()) {
        AndroidView({ web }, Modifier.weight(1f).fillMaxWidth())
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        Column(
            Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surface).animateContentSize().padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (linea != null) Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                FotoPieza(linea.sistema, 52.dp)
                Column(Modifier.weight(1f)) {
                    Text("${indice + 1} de ${lineas.size} · Cantidad ${linea.cantidad}", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(linea.sistema.nombre, style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                if (paso == Paso.CARGANDO || paso == Paso.ENVIANDO || paso == Paso.AGREGANDO) CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
                Text(
                    mensaje(paso, tienda, linea != null, malos, pendientes, enCarrito),
                    Modifier.weight(1f).semantics { liveRegion = LiveRegionMode.Polite },
                    style = MaterialTheme.typography.bodyMedium, fontWeight = if (paso == Paso.TOCA) FontWeight.Bold else FontWeight.Normal,
                )
            }
            if (paso == Paso.LISTO && enCarrito.isNotEmpty()) BotonPrincipal("Ya pagué", { preguntar = true }, Modifier.fillMaxWidth(), icono = Icons.Outlined.Check)
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                val trabado = paso == Paso.FUERA || paso == Paso.BLOQUEADA || paso == Paso.TARDA
                when {
                    paso == Paso.LISTO -> if (porPieza && pendientes.isNotEmpty()) TextButton({ indice = lineas.indexOf(pendientes.first()) }) { Text("Intentar con lo que faltó") }
                    linea != null -> {
                        if (trabado) TextButton({ vuelta++ }) { Text("Volver a la pieza") }
                        TextButton({ siguiente() }) { Text("Saltar esta") }
                    }
                    trabado || paso == Paso.RECHAZADA -> TextButton({ vuelta++ }) { Text("Intentar otra vez") }
                }
                if (trabado) BotonCapsula("Navegador", Icons.Outlined.OpenInNew, {
                    web.url?.let { abrirOtraApp(context, "No hay un navegador para abrir la tienda.", Intent(Intent.ACTION_VIEW, Uri.parse(it))) }
                })
            }
        }
    }

    if (preguntar) AlertDialog(
        onDismissRequest = { preguntar = false },
        title = { Text("¿Ya pagaste en ${tienda.nombre}?") },
        text = { Text(if (enCarrito.size == 1) "Marco 1 producto como comprado." else "Marco ${enCarrito.size} productos como comprados.") },
        confirmButton = {
            TextButton({ preguntar = false; repo.marcarComprado(enCarrito.flatMap { l -> l.compras.map { it.id } }); onListo() }) { Text("Sí, marcar") }
        },
        dismissButton = { TextButton({ preguntar = false }) { Text("Todavía no") } },
    )
}

private fun mensaje(p: Paso, t: Tienda, conPieza: Boolean, malos: List<String>, pendientes: List<LineaLista>, enCarrito: List<LineaLista>): String = when (p) {
    Paso.CARGANDO -> if (conPieza) "Abriendo la pieza…" else "Abriendo ${t.nombre}…"
    Paso.ENVIANDO -> "Pasando tu lista al carrito…"
    Paso.TOCA -> "La cantidad ya está puesta. Toca el botón “Add to Cart” de la página."
    Paso.AGREGANDO -> "Agregando…"
    Paso.AGREGADA -> "Agregada."
    Paso.RECHAZADA -> if (conPieza) "${t.nombre} no la aceptó. Toca otra vez “Add to Cart” o sáltala."
        else "${t.nombre} no reconoció estos códigos: ${malos.joinToString(", ")}. Corrígelos en Más → Catálogo."
    Paso.VERIFICAR -> "${t.nombre} quiere comprobar que eres una persona. Haz lo que pide la página y yo sigo solo."
    Paso.BLOQUEADA -> "${t.nombre} no dejó abrir la página. Espera unos minutos o ábrela en el navegador."
    Paso.FUERA -> "Estás en otra página de la tienda. Si estabas entrando a tu cuenta, termina y vuelve a la pieza."
    Paso.TARDA -> if (!conPieza) "La página no contestó. Mira si te pide algo o intenta otra vez." else "No encontré el botón de agregar. Agrégala tú en la página o sáltala."
    Paso.LISTO -> when {
        enCarrito.isEmpty() -> "No se agregó nada al carrito."
        pendientes.isEmpty() -> "Carrito listo. Revísalo y paga aquí mismo."
        else -> "Carrito listo. No se agregó: ${pendientes.joinToString(", ") { it.sistema.nombre }}."
    }
}

@SuppressLint("SetJavaScriptEnabled")
private fun crearWeb(context: android.content.Context): WebView = WebView(context).apply {
    layoutParams = ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
    settings.javaScriptEnabled = true
    settings.domStorageEnabled = true
    settings.setSupportMultipleWindows(true)
    CookieManager.getInstance().setAcceptCookie(true)
    webViewClient = object : WebViewClient() {
        // Solo páginas web: los enlaces que abren otras apps no hacen nada aquí.
        override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean = request.url.scheme != "https" && request.url.scheme != "http"
    }
    webChromeClient = object : WebChromeClient() {
        // Lo que la tienda abre en otra ventana se queda en esta misma.
        override fun onCreateWindow(view: WebView, isDialog: Boolean, isUserGesture: Boolean, resultMsg: Message): Boolean {
            val otra = WebView(view.context)
            otra.webViewClient = object : WebViewClient() {
                override fun shouldOverrideUrlLoading(v: WebView, request: WebResourceRequest): Boolean { view.loadUrl(request.url.toString()); v.destroy(); return true }
            }
            (resultMsg.obj as WebView.WebViewTransport).webView = otra
            resultMsg.sendToTarget()
            return true
        }
    }
}

/** Lo que contesta el ayudante de la página, o null si todavía no puede. */
private suspend fun WebView.preguntar(codigo: String): JSONObject? = suspendCancellableCoroutine { c ->
    evaluateJavascript(codigo) { r ->
        val texto = runCatching { JSONTokener(r).nextValue() as? String }.getOrNull()
        if (c.isActive) c.resume(texto?.let { t -> runCatching { JSONObject(t) }.getOrNull() })
    }
}
