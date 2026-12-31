package com.crystalclear.crm

import com.crystalclear.crm.ui.screens.ArmarPedidoScreen
import com.crystalclear.crm.ui.screens.FotoPiezaScreen
import com.crystalclear.crm.ui.screens.TiendaScreen
import com.crystalclear.crm.data.CatalogoIncluido
import com.crystalclear.crm.ui.screens.FiltrosScreen
import android.Manifest
import android.os.Build
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Column
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Checklist
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Checklist
import androidx.compose.material.icons.outlined.AddShoppingCart
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.MoreHoriz
import androidx.compose.material.icons.outlined.People
import androidx.compose.material.icons.outlined.PersonAdd
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import com.crystalclear.crm.data.LoginGoogle
import com.crystalclear.crm.data.Nube
import com.google.firebase.auth.FirebaseAuth
import kotlinx.coroutines.launch
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.getValue
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.crystalclear.crm.data.Repositorio
import com.crystalclear.crm.ui.components.Formato
import com.crystalclear.crm.ui.screens.AgregarRapidoScreen
import com.crystalclear.crm.ui.screens.ClienteScreen
import com.crystalclear.crm.ui.screens.ClientesScreen
import com.crystalclear.crm.ui.screens.ComprasScreen
import com.crystalclear.crm.ui.screens.EditarClienteScreen
import com.crystalclear.crm.ui.screens.EditarCompraScreen
import com.crystalclear.crm.ui.screens.HoyScreen
import com.crystalclear.crm.ui.screens.InstaladoScreen
import com.crystalclear.crm.ui.screens.ListaScreen
import com.crystalclear.crm.ui.screens.MasScreen
import com.crystalclear.crm.ui.screens.RegistrarScreen
import com.crystalclear.crm.ui.screens.CompraRapidaScreen
import com.crystalclear.crm.ui.screens.LoginScreen
import com.crystalclear.crm.ui.screens.IntroScreen
import com.crystalclear.crm.ui.screens.PerfilScreen
import com.crystalclear.crm.ui.screens.ProveedoresScreen
import com.crystalclear.crm.ui.screens.SistemasScreen
import com.crystalclear.crm.ui.theme.CrystalClearTema
import com.crystalclear.crm.ui.theme.LocalColoresEstado

/** Pantallas de la app. Las pestañas son las 5 de abajo; las demás se abren encima. */
sealed interface Pantalla {
    data object Hoy : Pantalla
    data object Clientes : Pantalla
    data object Compras : Pantalla
    data object Lista : Pantalla
    data object Mas : Pantalla
    data class Cliente(val id: String) : Pantalla
    data class FichaCompleta(val id: String) : Pantalla
    data class Registrar(val id: String) : Pantalla
    data object AgregarRapido : Pantalla
    data object Perfil : Pantalla
    data object Proveedores : Pantalla
    data object Sistemas : Pantalla
    data object CompraRapida : Pantalla
    data object Filtros : Pantalla
    data object ArmarPedido : Pantalla
    data object FotoPieza : Pantalla
    data class Tienda(val proveedorId: String) : Pantalla
    data class EditarCliente(val id: String) : Pantalla
    data class Instalado(val id: String) : Pantalla
    /** compraId null = compra nueva para ese cliente. */
    data class EditarCompra(val compraId: String?, val clienteId: String? = null) : Pantalla
}

private data class Pestana(val pantalla: Pantalla, val texto: String, val icono: ImageVector, val iconoActivo: ImageVector)

private val pestanas = listOf(
    Pestana(Pantalla.Hoy, "Hoy", Icons.Outlined.Schedule, Icons.Filled.Schedule),
    Pestana(Pantalla.Clientes, "Clientes", Icons.Outlined.People, Icons.Filled.People),
    Pestana(Pantalla.Compras, "Compras", Icons.Outlined.Inventory2, Icons.Filled.Inventory2),
    Pestana(Pantalla.Lista, "Lista", Icons.Outlined.Checklist, Icons.Filled.Checklist),
    Pestana(Pantalla.Mas, "Más", Icons.Outlined.MoreHoriz, Icons.Filled.MoreHoriz),
)

private enum class Fase { CARGANDO, LOGIN, INTRO, APP }

class MainActivity : ComponentActivity() {
    private val repo = Repositorio()
    private var nube: Nube? = null
    private var abrirCliente by mutableStateOf<String?>(null)

    /** Los calendarios y relojes salen en español aunque el teléfono esté en inglés. */
    override fun attachBaseContext(base: android.content.Context) {
        super.attachBaseContext(base)
        applyOverrideConfiguration(android.content.res.Configuration().apply {
            fontScale = 0f // 0 = respetar el tamaño de letra del teléfono
            setLocale(java.util.Locale.forLanguageTag("es-US"))
        })
    }

    /** Tocar un aviso con la app abierta abre la ficha de ese cliente. */
    override fun onNewIntent(intent: android.content.Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        abrirCliente = intent.getStringExtra("clienteId")
    }

    override fun onResume() {
        super.onResume()
        repo.alVolver()
    }

    override fun onDestroy() {
        nube?.soltar()
        super.onDestroy()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        Avisos.crearCanal(this)
        repo.carpetaPerfil = java.io.File(filesDir, "perfil")
        val actividad = this
        // Solo en la versión de prueba: abre una pantalla con datos inventados, sin nube.
        val esPrueba = applicationInfo.flags and android.content.pm.ApplicationInfo.FLAG_DEBUGGABLE != 0
        val demo = if (esPrueba) intent.getStringExtra("demo") else null
        if (demo != null) {
            val captura = intent.getStringExtra("captura")?.let(android.net.Uri::parse)
            repo.cargarDemo(vacio = demo == "vacio")
            if (demo == "tienda" || demo == "tiendahd" || demo == "tiendash" || demo == "pedido" || demo == "foto" || demo == "sistemas") CatalogoIncluido.entries.forEach { com.crystalclear.crm.ui.screens.cargarCatalogo(this, repo, it) }
            if (demo == "pedido") { repo.pedir("sh_UC594LF", 60); repo.pedir("sh_970-112", 40) }
            if (demo == "foto") {
                com.crystalclear.crm.data.Reconocedor.respuestaDePrueba = { com.crystalclear.crm.ui.screens.respuestaDemo(repo.sistemas) }
                com.crystalclear.crm.ui.screens.fotoDemo = android.util.Base64.decode(repo.sistemas.first { it.id == "hd_305103988" }.foto, 0)
            }
            if (demo == "pitch") {
                com.crystalclear.crm.data.Reconocedor.respuestaDePrueba = { com.crystalclear.crm.ui.screens.PITCH_DEMO }
                com.crystalclear.crm.ui.screens.pitchAbierto = true
            }
            if (demo == "mensaje") {
                com.crystalclear.crm.data.Reconocedor.respuestaDePrueba = { com.crystalclear.crm.ui.screens.MENSAJE_DEMO }
                com.crystalclear.crm.ui.screens.mensajeAbierto = true
            }
            if (demo.startsWith("tienda")) { repo.pedir("sh_PXLE075", 25); repo.pedir("hd_301541234", 10); repo.pedir("hd_100344359", 2); repo.pasarPedidoALista(); repo.compras.removeAll { it.id in listOf("k1", "k2", "k3", "k4") } }
            setContent {
                CrystalClearTema {
                    when (demo) {
                        "login" -> LoginScreen(cargando = false, error = null) {}
                        "intro" -> IntroScreen("Mihael") {}
                        else -> App(repo, inicial = pantallaDemo(demo), capturaInicial = captura) {}
                    }
                }
            }
            return
        }

        // Volver desde "Recientes" repite el aviso viejo: ese ya no cuenta.
        val deHistorial = intent.flags and android.content.Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY != 0
        abrirCliente = if (savedInstanceState == null && !deHistorial) intent.getStringExtra("clienteId") else null
        val nube = Nube(repo)
        this.nube = nube
        repo.nube = nube
        setContent {
            CrystalClearTema {
                val alcance = rememberCoroutineScope()
                var fase by remember {
                    mutableStateOf(if (FirebaseAuth.getInstance().currentUser != null) Fase.CARGANDO else Fase.LOGIN)
                }
                var cargando by remember { mutableStateOf(false) }
                var error by remember { mutableStateOf<String?>(null) }

                suspend fun conectar() {
                    when (val r = nube.conectar()) {
                        is Nube.Resultado.Dentro -> { error = null; fase = Fase.INTRO }
                        is Nube.Resultado.SinAcceso -> {
                            LoginGoogle.salir(actividad)
                            error = "El correo ${r.correo} no está en el equipo. Pídele al Dueño que te agregue en Más → Equipo."
                            fase = Fase.LOGIN
                        }
                        is Nube.Resultado.Error -> { error = r.mensaje; fase = Fase.LOGIN }
                    }
                }

                fun salir(mensaje: String? = null) {
                    alcance.launch {
                        nube.desconectar()
                        LoginGoogle.salir(actividad)
                        repo.sesionId = null
                        error = mensaje
                        fase = Fase.LOGIN
                    }
                }
                // Si le quitaron el acceso con la app abierta, sale y se le explica.
                LaunchedEffect(repo.accesoPerdido) {
                    repo.accesoPerdido?.let { repo.accesoPerdido = null; salir(it) }
                }

                // Si ya había entrado antes, se conecta solo al abrir la app.
                LaunchedEffect(Unit) { if (fase == Fase.CARGANDO) conectar() }

                when (fase) {
                    Fase.CARGANDO, Fase.LOGIN -> LoginScreen(cargando = cargando || fase == Fase.CARGANDO, error = error) {
                        alcance.launch {
                            cargando = true
                            val problema = LoginGoogle.entrar(actividad)
                            if (problema == null) conectar() else error = problema
                            cargando = false
                        }
                    }
                    Fase.INTRO -> IntroScreen(repo.usuarioActual.nombre) { fase = Fase.APP }
                    Fase.APP -> App(repo, abrirCliente, onAbierto = { abrirCliente = null }) { salir() }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun App(
    repo: Repositorio,
    abrirCliente: String? = null,
    onAbierto: () -> Unit = {},
    inicial: Pantalla = Pantalla.Hoy,
    capturaInicial: android.net.Uri? = null,
    onCerrarSesion: () -> Unit,
) {
    val context = LocalContext.current
    val guardadas = rememberSaveableStateHolder()
    val pila = remember {
        mutableStateListOf<Pantalla>(Pantalla.Hoy).apply {
            if (inicial != Pantalla.Hoy) { if (inicial in pestanas.map { it.pantalla }) clear(); add(inicial) }
        }
    }
    val actual = pila.last()
    fun ir(p: Pantalla) { pila.add(p) }
    // Lo que se cierra empieza limpio la próxima vez.
    fun atras() { if (pila.size > 1) guardadas.removeState(pila.removeAt(pila.lastIndex).toString()) }
    fun pestana(p: Pantalla) { pila.clear(); pila.add(p) }
    // Si se toca un aviso a media captura de datos, la ficha espera: abrirla encima borraría lo escrito.
    val enForma = actual is Pantalla.Registrar || actual is Pantalla.EditarCliente || actual is Pantalla.Instalado ||
        actual is Pantalla.EditarCompra || actual is Pantalla.Tienda || actual == Pantalla.AgregarRapido || actual == Pantalla.CompraRapida || actual == Pantalla.Perfil
    LaunchedEffect(abrirCliente, enForma) {
        val id = abrirCliente ?: return@LaunchedEffect
        if (enForma) {
            Toast.makeText(context, "Termina o cierra esto y te abro la ficha.", Toast.LENGTH_LONG).show()
            return@LaunchedEffect
        }
        if (pila.last() != Pantalla.Cliente(id)) ir(Pantalla.Cliente(id))
        onAbierto()
    }
    // Un doble toque en "guardar" no debe cerrar también la pantalla de abajo.
    fun cerrar(p: Pantalla) { if (pila.last() == p) atras() }

    val permisoNotificaciones = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }
    LaunchedEffect(Unit) {
        if (Build.VERSION.SDK_INT >= 33) permisoNotificaciones.launch(Manifest.permission.POST_NOTIFICATIONS)
    }

    BackHandler(enabled = pila.size > 1) { atras() }
    // La X hace lo mismo que el botón de atrás del teléfono: si hay algo sin guardar, pregunta.
    val atrasSistema = androidx.activity.compose.LocalOnBackPressedDispatcherOwner.current?.onBackPressedDispatcher

    repo.problema?.let { mensaje ->
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { repo.problema = null },
            title = { Text("No se guardó el cambio") },
            text = { Text(mensaje) },
            confirmButton = { androidx.compose.material3.TextButton({ repo.problema = null }) { Text("Entendido") } },
        )
    }

    val esPestana = pestanas.any { it.pantalla == actual }
    val titulo = when (actual) {
        is Pantalla.Cliente -> "Cliente"
        is Pantalla.FichaCompleta -> "Ficha completa"
        is Pantalla.Registrar -> "Registrar llamada"
        Pantalla.AgregarRapido -> "Cliente nuevo"
        is Pantalla.EditarCliente -> "Editar cliente"
        is Pantalla.Instalado -> "Instalado"
        is Pantalla.EditarCompra -> if (actual.compraId == null) "Agregar compra" else "Compra"
        Pantalla.Perfil -> "Mi perfil"
        Pantalla.Proveedores -> "Proveedores"
        Pantalla.Sistemas -> "Catálogo de sistemas"
        Pantalla.CompraRapida -> "Compra rápida"
        Pantalla.Filtros -> "Cambio de filtros"
        Pantalla.ArmarPedido -> "Armar pedido"
        Pantalla.FotoPieza -> "Foto de la pieza"
        is Pantalla.Tienda -> repo.proveedor(actual.proveedorId)?.nombre ?: "Tienda"
        else -> ""
    }

    Scaffold(
        topBar = {
            if (!esPestana) {
                TopAppBar(
                    title = { Text(titulo, style = MaterialTheme.typography.titleLarge) },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.background,
                        scrolledContainerColor = MaterialTheme.colorScheme.background,
                        titleContentColor = MaterialTheme.colorScheme.onBackground,
                        navigationIconContentColor = MaterialTheme.colorScheme.onBackground,
                    ),
                    navigationIcon = {
                        IconButton({ atrasSistema?.onBackPressed() ?: atras() }) {
                            val cerrar = actual is Pantalla.Registrar || actual == Pantalla.AgregarRapido || actual == Pantalla.CompraRapida ||
                                actual is Pantalla.EditarCliente || actual is Pantalla.Instalado || actual is Pantalla.EditarCompra
                            Icon(if (cerrar) Icons.Outlined.Close else Icons.AutoMirrored.Outlined.ArrowBack,
                                contentDescription = if (cerrar) "Cerrar" else "Volver")
                        }
                    },
                )
            }
        },
        bottomBar = {
            if (esPestana) {
                Column {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    NavigationBar(
                        containerColor = MaterialTheme.colorScheme.surface,
                        tonalElevation = 0.dp,
                    ) {
                        pestanas.forEach { p ->
                            val seleccionada = actual == p.pantalla
                            NavigationBarItem(
                                selected = seleccionada,
                                onClick = { pestana(p.pantalla) },
                                icon = { Icon(if (seleccionada) p.iconoActivo else p.icono, null) },
                                label = {
                                    // Con letra muy grande, "Compras" se partía en dos renglones.
                                    val d = LocalDensity.current
                                    CompositionLocalProvider(LocalDensity provides Density(d.density, d.fontScale.coerceAtMost(1.15f))) {
                                        Text(
                                            p.texto,
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = if (seleccionada) FontWeight.Bold else FontWeight.Medium,
                                            maxLines = 1, softWrap = false,
                                        )
                                    }
                                },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                    selectedTextColor = LocalColoresEstado.current.acentoTexto,
                                    indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                ),
                            )
                        }
                    }
                }
            }
        },
        floatingActionButton = {
            if (actual == Pantalla.Compras) {
                FloatingActionButton(
                    onClick = { ir(Pantalla.CompraRapida) },
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                    shape = MaterialTheme.shapes.large,
                ) {
                    Icon(Icons.Outlined.AddShoppingCart, contentDescription = "Compra rápida")
                }
            }
            if (actual == Pantalla.Clientes) {
                FloatingActionButton(
                    onClick = { ir(Pantalla.AgregarRapido) },
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                    shape = MaterialTheme.shapes.large,
                ) {
                    Icon(Icons.Outlined.PersonAdd, contentDescription = "Agregar cliente rápido")
                }
            }
        },
    ) { padding ->
        // Al volver de una ficha se conservan la búsqueda y el lugar de la lista.
        Crossfade(targetState = actual, animationSpec = tween(220), label = "pantalla") { pantalla -> guardadas.SaveableStateProvider(pantalla.toString()) {
            when (pantalla) {
                Pantalla.Hoy -> HoyScreen(
                    repo, padding,
                    onAbrirCliente = { ir(Pantalla.Cliente(it)) },
                    onRegistrar = { ir(Pantalla.Registrar(it)) },
                    onVerLista = { pestana(Pantalla.Lista) },
                    onAgregar = { ir(Pantalla.AgregarRapido) },
                    onInstalado = { ir(Pantalla.Instalado(it)) },
                    onFiltros = { ir(Pantalla.Filtros) },
                )
                Pantalla.Filtros -> FiltrosScreen(repo, padding) { ir(Pantalla.Cliente(it)) }
                Pantalla.Clientes -> ClientesScreen(repo, padding) { ir(Pantalla.Cliente(it)) }
                Pantalla.Compras -> ComprasScreen(repo, padding) { ir(Pantalla.EditarCompra(it)) }
                Pantalla.Lista -> ListaScreen(repo, padding, onTienda = { ir(Pantalla.Tienda(it)) }) { ir(Pantalla.ArmarPedido) }
                is Pantalla.Tienda -> TiendaScreen(repo, pantalla.proveedorId, padding) { cerrar(pantalla) }
                Pantalla.ArmarPedido -> ArmarPedidoScreen(repo, padding, onFoto = { ir(Pantalla.FotoPieza) }) { pestana(Pantalla.Lista) }
                Pantalla.FotoPieza -> FotoPiezaScreen(repo, padding) { cerrar(pantalla) }
                Pantalla.Mas -> MasScreen(
                    repo, padding,
                    onPerfil = { ir(Pantalla.Perfil) },
                    onProveedores = { ir(Pantalla.Proveedores) },
                    onSistemas = { ir(Pantalla.Sistemas) },
                    onCompraRapida = { ir(Pantalla.CompraRapida) },
                    onFiltros = { ir(Pantalla.Filtros) },
                    onArmar = { ir(Pantalla.ArmarPedido) },
                    onCerrarSesion = onCerrarSesion,
                )
                Pantalla.Perfil -> PerfilScreen(repo, padding) { cerrar(Pantalla.Perfil) }
                Pantalla.Proveedores -> ProveedoresScreen(repo, padding)
                Pantalla.Sistemas -> SistemasScreen(repo, padding)
                Pantalla.CompraRapida -> CompraRapidaScreen(repo, padding) { n ->
                    Toast.makeText(context, if (n == 1) "1 compra guardada" else "$n compras guardadas", Toast.LENGTH_SHORT).show()
                    cerrar(Pantalla.CompraRapida)
                }
                is Pantalla.Cliente -> ClienteScreen(
                    repo, pantalla.id, false, padding,
                    onFichaCompleta = { ir(Pantalla.FichaCompleta(pantalla.id)) },
                    onRegistrar = { ir(Pantalla.Registrar(pantalla.id)) },
                    onEditar = { ir(Pantalla.EditarCliente(pantalla.id)) },
                    onInstalado = { ir(Pantalla.Instalado(pantalla.id)) },
                )
                is Pantalla.FichaCompleta -> ClienteScreen(
                    repo, pantalla.id, true, padding,
                    onFichaCompleta = {},
                    onRegistrar = { ir(Pantalla.Registrar(pantalla.id)) },
                    onEditar = { ir(Pantalla.EditarCliente(pantalla.id)) },
                    onInstalado = { ir(Pantalla.Instalado(pantalla.id)) },
                )
                is Pantalla.EditarCliente -> EditarClienteScreen(
                    repo, pantalla.id, padding,
                    onListo = { cerrar(pantalla) },
                    onEliminado = { pila.removeAll { it != Pantalla.Hoy && it != Pantalla.Clientes }; if (pila.isEmpty()) pila.add(Pantalla.Clientes) },
                )
                is Pantalla.Instalado -> InstaladoScreen(repo, pantalla.id, padding) { cerrar(pantalla) }
                is Pantalla.EditarCompra -> EditarCompraScreen(repo, pantalla.compraId, pantalla.clienteId, padding) { cerrar(pantalla) }
                is Pantalla.Registrar -> RegistrarScreen(
                    repo, pantalla.id, padding,
                    onAgregarCompra = { if (pila.last() == pantalla) { atras(); ir(Pantalla.EditarCompra(null, pantalla.id)) } },
                ) { proxima, _ ->
                    if (proxima != null && pila.last() == pantalla) {
                        val conAvisos = androidx.core.app.NotificationManagerCompat.from(context).areNotificationsEnabled()
                        val texto = if (conAvisos) "Te aviso: ${Formato.diaYHora(proxima)}" else "Llamada agendada. Activa las notificaciones de la app para recibir el aviso."
                        Toast.makeText(context, texto, Toast.LENGTH_LONG).show()
                    }
                    cerrar(pantalla)
                }
                Pantalla.AgregarRapido -> AgregarRapidoScreen(repo, padding, capturaInicial) { id ->
                    if (pila.last() == Pantalla.AgregarRapido) { atras(); ir(Pantalla.Cliente(id)) }
                }
            }
        } }
    }
}

private fun pantallaDemo(nombre: String): Pantalla = when (nombre) {
    "cliente", "pitch", "mensaje" -> Pantalla.Cliente("1")
    "completa" -> Pantalla.FichaCompleta("1")
    "editar" -> Pantalla.EditarCliente("1")
    "registrar" -> Pantalla.Registrar("1")
    "captura", "rapido" -> Pantalla.AgregarRapido
    "clientes" -> Pantalla.Clientes
    "compras" -> Pantalla.Compras
    "compra" -> Pantalla.EditarCompra("k1")
    "comprarapida" -> Pantalla.CompraRapida
    "lista" -> Pantalla.Lista
    "mas" -> Pantalla.Mas
    "sistemas" -> Pantalla.Sistemas
    "filtros" -> Pantalla.Filtros
    "proveedores" -> Pantalla.Proveedores
    "tienda" -> Pantalla.Lista
    "tiendahd" -> Pantalla.Tienda("homedepot")
    "tiendash" -> Pantalla.Tienda("sh")
    "pedido" -> Pantalla.ArmarPedido
    "foto" -> Pantalla.FotoPieza
    else -> Pantalla.Hoy
}
