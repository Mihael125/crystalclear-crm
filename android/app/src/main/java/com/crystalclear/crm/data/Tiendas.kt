package com.crystalclear.crm.data

import java.net.HttpURLConnection
import java.net.URL
import java.time.LocalDate
import java.time.temporal.ChronoUnit

/** Tiendas en línea donde la app puede dejar listo el carrito. Nunca paga: eso lo hace la persona en la tienda. */
enum class Tienda(val nombre: String) {
    AMAZON("Amazon"),
    SUPPLYHOUSE("SupplyHouse"),
    HOMEDEPOT("Home Depot");

    /** Lo que hay que ponerle al producto para que la tienda lo reconozca. */
    val queFalta: String get() = if (this == SUPPLYHOUSE) "el código" else "el enlace"

    /** Líneas que la tienda va a poder reconocer. */
    fun reconocidas(g: GrupoProveedor): List<LineaLista> =
        g.lineas.filter {
            when (this) {
                AMAZON -> asin(it.sistema) != null
                SUPPLYHOUSE -> it.sistema.codigo.isNotBlank()
                HOMEDEPOT -> numeroHomeDepot(it.sistema.enlace) != null
            }
        }

    fun faltantes(g: GrupoProveedor): List<LineaLista> = g.lineas - reconocidas(g).toSet()

    companion object {
        const val PAGINA_SUPPLYHOUSE = "https://www.supplyhouse.com/sh/control/quickOrder"
        const val CARRITO_HOMEDEPOT = "https://www.homedepot.com/cart"
        private val NUMERO_HD = Regex("""homedepot\.com/p/(?:[^/?#]+/)?(\d{9})(?!\d)""", RegexOption.IGNORE_CASE)

        /** El Internet # de Home Depot: los 9 números al final del enlace del producto. */
        fun numeroHomeDepot(enlace: String): String? = NUMERO_HD.find(enlace)?.groupValues?.get(1)

        private val EN_ENLACE = Regex("""/(?:dp|gp/product|gp/aw/d|product|exec/obidos/asin)/(?:[^/?#]+/)?([A-Z0-9]{10})(?![A-Z0-9])""", RegexOption.IGNORE_CASE)
        private val EN_CODIGO = Regex("B0[A-Z0-9]{8}")
        private val CORTO = Regex("""https?://(?:www\.)?(?:a\.co|amzn\.to|amzn\.com)/.*""", RegexOption.IGNORE_CASE)

        fun de(p: Proveedor): Tienda? = entries.firstOrNull { it.name == p.tienda }

        /** El código de Amazon (ASIN) sale del enlace del producto o del código del catálogo. */
        fun asin(s: Sistema): String? = asinDeEnlace(s.enlace) ?: s.codigo.trim().uppercase().takeIf { EN_CODIGO.matches(it) }

        fun asinDeEnlace(enlace: String): String? = EN_ENLACE.find(enlace)?.groupValues?.get(1)?.uppercase()

        /** Abre Amazon con todos los productos y cantidades; allá se confirma. */
        fun carritoAmazon(g: GrupoProveedor): String? {
            val cantidades = linkedMapOf<String, Int>()
            AMAZON.reconocidas(g).forEach { l -> asin(l.sistema)?.let { cantidades[it] = (cantidades[it] ?: 0) + l.cantidad } }
            if (cantidades.isEmpty()) return null
            return "https://www.amazon.com/gp/aws/cart/add.html?" +
                cantidades.entries.withIndex().joinToString("&") { (i, e) -> "ASIN.${i + 1}=${e.key}&Quantity.${i + 1}=${e.value}" }
        }

        /** "PXE050, 4": así lo pide el cuadro Paste Your List de Quick Order. */
        fun listaSupplyHouse(g: GrupoProveedor): String =
            SUPPLYHOUSE.reconocidas(g).joinToString("\n") { "${it.sistema.codigo.trim()}, ${it.cantidad}" }

        /** De "Mira esto https://a.co/d/abc" deja solo el enlace. */
        fun soloEnlace(t: String): String = Regex("""https?://\S+""").find(t)?.value ?: t.trim()
        fun esEnlaceCorto(t: String): Boolean = CORTO.matches(t) && asinDeEnlace(t) == null

        /**
         * Los enlaces cortos de "Compartir" no traen el código: se siguen hasta el producto.
         * Usa internet: no llamar en el hilo de la pantalla. Si no se puede, devuelve el mismo enlace.
         */
        fun resolver(texto: String): String {
            val inicial = soloEnlace(texto)
            asinDeEnlace(inicial)?.let { return "https://www.amazon.com/dp/$it" }
            if (!esEnlaceCorto(inicial)) return inicial
            var actual = inicial.replaceFirst("http://", "https://")
            repeat(6) {
                val siguiente = runCatching {
                    val c = URL(actual).openConnection() as HttpURLConnection
                    try {
                        c.instanceFollowRedirects = false; c.connectTimeout = 8000; c.readTimeout = 8000
                        if (c.responseCode in 300..399) c.getHeaderField("Location")?.let { URL(URL(actual), it).toString() } else null
                    } finally { c.disconnect() }
                }.getOrNull() ?: return inicial
                asinDeEnlace(siguiente)?.let { return "https://www.amazon.com/dp/$it" }
                actual = siguiente.replaceFirst("http://", "https://")
            }
            return inicial
        }
    }
}

/** Cambio de filtros de los clientes que ya tienen su sistema. No se mezcla con las llamadas de venta. */
object Filtros {
    val OPCIONES_MESES = listOf(3, 6, 12, 18, 24)
    const val DIAS_AVISO = 7L

    fun cada(meses: Int): String = when (meses) { 12 -> "Cada año"; 24 -> "Cada 2 años"; else -> "Cada $meses meses" }

    fun mensaje(c: Cliente, yo: String): String =
        "Hola ${c.nombre.trim().substringBefore(" ")}, le saluda $yo de CrystalClear Water. Ya le toca el cambio de filtros de su sistema. ¿Qué día le queda bien?"
}

val Cliente.llevaFiltros: Boolean get() = estado == EstadoCliente.INSTALADO && filtrosCadaMeses > 0

/** Desde el último cambio o, si no ha habido, desde la instalación. */
val Cliente.proximoCambioFiltros: LocalDate?
    get() = if (!llevaFiltros) null else (ultimoCambioFiltros ?: fechaInstalacion)?.plusMonths(filtrosCadaMeses.toLong())

/** Ya toca o toca en los próximos 7 días. */
fun Cliente.tocanFiltros(hoy: LocalDate = LocalDate.now()): Boolean =
    proximoCambioFiltros?.let { ChronoUnit.DAYS.between(hoy, it) <= Filtros.DIAS_AVISO } ?: llevaFiltros
