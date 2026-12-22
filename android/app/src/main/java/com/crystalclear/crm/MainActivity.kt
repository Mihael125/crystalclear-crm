package com.crystalclear.crm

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
import com.crystalclear.crm.ui.screens.HoyScreen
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

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        Avisos.crearCanal(this)
        val desdeAviso = intent.getStringExtra("clienteId")
        val nube = Nube(repo)
        repo.nube = nube
        repo.carpetaPerfil = java.io.File(filesDir, "perfil")
        val actividad = this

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
                    Fase.APP -> App(repo, desdeAviso) {
                        alcance.launch {
                            nube.desconectar()
                            LoginGoogle.salir(actividad)
                            repo.sesionId = null
                            fase = Fase.LOGIN
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun App(repo: Repositorio, abrirCliente: String?, onCerrarSesion: () -> Unit) {
    val context = LocalContext.current
    val pila = remember {
        mutableStateListOf<Pantalla>(Pantalla.Hoy).apply { if (abrirCliente != null) add(Pantalla.Cliente(abrirCliente)) }
    }
    val actual = pila.last()
    fun ir(p: Pantalla) { pila.add(p) }
    fun atras() { if (pila.size > 1) pila.removeAt(pila.lastIndex) }
    fun pestana(p: Pantalla) { pila.clear(); pila.add(p) }

    val permisoNotificaciones = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }
    LaunchedEffect(Unit) {
        if (Build.VERSION.SDK_INT >= 33) permisoNotificaciones.launch(Manifest.permission.POST_NOTIFICATIONS)
    }

    BackHandler(enabled = pila.size > 1) { atras() }

    val esPestana = pestanas.any { it.pantalla == actual }
    val titulo = when (actual) {
        is Pantalla.Cliente -> "Cliente"
        is Pantalla.FichaCompleta -> "Ficha completa"
        is Pantalla.Registrar -> "Registrar llamada"
        Pantalla.AgregarRapido -> "Agregar cliente rápido"
        Pantalla.Perfil -> "Mi perfil"
        Pantalla.Proveedores -> "Proveedores"
        Pantalla.Sistemas -> "Catálogo de sistemas"
        Pantalla.CompraRapida -> "Compra rápida"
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
                        IconButton(::atras) {
                            val cerrar = actual is Pantalla.Registrar || actual == Pantalla.AgregarRapido || actual == Pantalla.CompraRapida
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
                                    Text(
                                        p.texto,
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = if (seleccionada) FontWeight.Bold else FontWeight.Medium,
                                    )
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
            if (actual == Pantalla.Hoy || actual == Pantalla.Clientes) {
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
        Crossfade(targetState = actual, animationSpec = tween(220), label = "pantalla") { pantalla ->
            when (pantalla) {
                Pantalla.Hoy -> HoyScreen(repo, padding, { ir(Pantalla.Cliente(it)) }, { ir(Pantalla.Registrar(it)) }, { pestana(Pantalla.Lista) })
                Pantalla.Clientes -> ClientesScreen(repo, padding) { ir(Pantalla.Cliente(it)) }
                Pantalla.Compras -> ComprasScreen(repo, padding)
                Pantalla.Lista -> ListaScreen(repo, padding)
                Pantalla.Mas -> MasScreen(
                    repo, padding,
                    onPerfil = { ir(Pantalla.Perfil) },
                    onProveedores = { ir(Pantalla.Proveedores) },
                    onSistemas = { ir(Pantalla.Sistemas) },
                    onCompraRapida = { ir(Pantalla.CompraRapida) },
                    onCerrarSesion = onCerrarSesion,
                )
                Pantalla.Perfil -> PerfilScreen(repo, padding) { atras() }
                Pantalla.Proveedores -> ProveedoresScreen(repo, padding)
                Pantalla.Sistemas -> SistemasScreen(repo, padding)
                Pantalla.CompraRapida -> CompraRapidaScreen(repo, padding) { n ->
                    Toast.makeText(context, if (n == 1) "1 compra guardada" else "$n compras guardadas", Toast.LENGTH_SHORT).show()
                    atras()
                }
                is Pantalla.Cliente -> ClienteScreen(repo, pantalla.id, false, padding,
                    onFichaCompleta = { ir(Pantalla.FichaCompleta(pantalla.id)) },
                    onRegistrar = { ir(Pantalla.Registrar(pantalla.id)) })
                is Pantalla.FichaCompleta -> ClienteScreen(repo, pantalla.id, true, padding, {}, {})
                is Pantalla.Registrar -> RegistrarScreen(repo, pantalla.id, padding) { proxima, nombre ->
                    if (proxima != null) {
                        Avisos.programarLlamada(context, pantalla.id, nombre, proxima)
                        Toast.makeText(context, "Te aviso: ${Formato.diaYHora(proxima)}", Toast.LENGTH_SHORT).show()
                    }
                    atras()
                }
                Pantalla.AgregarRapido -> AgregarRapidoScreen(repo, padding) { id ->
                    atras(); ir(Pantalla.Cliente(id))
                }
            }
        }
    }
}
