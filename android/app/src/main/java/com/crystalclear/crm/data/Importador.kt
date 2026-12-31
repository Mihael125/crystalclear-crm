package com.crystalclear.crm.data

import org.json.JSONObject

/** Las piezas de las facturas de cada tienda, que vienen dentro de la app. La muestra dice si ya se cargó. */
enum class CatalogoIncluido(val archivo: String, val tienda: String, val cuantas: Int, val muestraId: String, val muestraCodigo: String) {
    SUPPLYHOUSE("catalogo-supplyhouse.json", "SupplyHouse", 17, "sh_UC594LF", "UC594LF"),
    HOMEDEPOT("catalogo-homedepot.json", "Home Depot", 91, "hd_301541234", "301541234"),
    AMAZON("catalogo-amazon.json", "Amazon", 6, "amz_B0DP4KGFL1", "B0DP4KGFL1"),
}

/** Carga un catálogo desde un archivo (.json): el proveedor y sus productos con foto, sin tener que escribirlos. */
object Importador {
    class Archivo(val proveedor: Proveedor, val productos: List<Sistema>)

    /** `proveedor` es null si ya existía. */
    class Resultado(val proveedor: Proveedor?, val sistemas: List<Sistema>, val nuevos: Int)

    private fun idValido(id: String) = id.isNotEmpty() && "/" !in id && !id.startsWith(".") && !id.startsWith("__")

    /** null si el archivo no es un catálogo de esta app. */
    fun leer(texto: String): Archivo? = runCatching {
        val d = JSONObject(texto)
        if (d.optString("formato") != "catalogo-crystalclear") return null
        fun datos(o: JSONObject): CamposNube = o.keys().asSequence().associateWith { k -> o.get(k).takeIf { it != JSONObject.NULL } }
        val p = d.getJSONObject("proveedor")
        val proveedor = Proveedor.deNube(p.getString("id"), datos(p)).copy(original = null)
        val lista = d.getJSONArray("productos")
        val productos = (0 until lista.length()).map { lista.getJSONObject(it) }
            .map { Sistema.deNube(it.optString("id"), datos(it)).copy(original = null) }
            .filter { it.nombre.isNotBlank() && idValido(it.id) }
        if (proveedor.nombre.isBlank() || !idValido(proveedor.id) || productos.isEmpty()) null else Archivo(proveedor, productos)
    }.getOrNull()

    /** Lo que ya estaba conserva el nombre y la categoría que le hayan puesto; se actualiza lo demás. */
    fun combinar(a: Archivo, proveedores: List<Proveedor>, sistemas: List<Sistema>): Resultado {
        val actual = proveedores.firstOrNull { it.id == a.proveedor.id }
            ?: proveedores.firstOrNull { a.proveedor.tienda.isNotEmpty() && it.tienda == a.proveedor.tienda }
            ?: proveedores.firstOrNull { it.nombre.equals(a.proveedor.nombre, ignoreCase = true) }
        val provId = actual?.id ?: a.proveedor.id
        var nuevos = 0
        val salida = a.productos.map { x ->
            val s = x.copy(proveedorId = provId)
            val ya = sistemas.firstOrNull { it.id == s.id }
                ?: sistemas.firstOrNull { it.proveedorId == provId && s.codigo.isNotEmpty() && it.codigo == s.codigo }
            if (ya != null) ya.copy(costo = s.costo, enlace = s.enlace, descripcion = s.descripcion, caja = s.caja, foto = s.foto)
            else { nuevos++; s }
        }
        return Resultado(if (actual == null) a.proveedor else null, salida, nuevos)
    }
}
