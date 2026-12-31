import Foundation
import FirebaseAuth
import FirebaseFirestore

/// Todos los datos de la app, sincronizados en tiempo real con Firestore
/// (los mismos que ve la app de Android). Firestore guarda copia en el teléfono
/// para que funcione sin internet.
@MainActor
final class Repositorio: ObservableObject {
    @Published var miembros: [Miembro] = []
    @Published var clientes: [Cliente] = []
    @Published var llamadas: [Llamada] = []
    @Published var compras: [Compra] = []
    @Published var proveedores: [Proveedor] = []
    @Published var sistemas: [Sistema] = []
    /// Armar pedido: cuántas de cada pieza, por id. Se queda aunque se cambie de pantalla.
    @Published var pedido: [String: Int] = [:]
    @Published var sesionId: String?
    /// Mensaje para mostrar cuando la nube rechaza un cambio.
    @Published var problema: String?
    /// El Dueño quitó el acceso con la app abierta: trae el correo, y la app cierra la sesión.
    @Published var accesoPerdido: String?
    private(set) var esDemo = false

    private lazy var db = Firestore.firestore()
    private var empresa: DocumentReference { db.collection("empresas").document("crystalclear") }
    private var escuchas: [ListenerRegistration] = []
    /// Colecciones que ya llegaron al menos una vez (del teléfono o de la nube).
    private var cargadas: Set<String> = []
    /// Firestore apaga una escucha cuando la nube la rechaza; hay que volver a pedirla.
    private var escuchasCaidas = false
    private var verificando = false
    private var zona = TimeZone.current.identifier

    var usuarioActual: Miembro {
        miembros.first { $0.id == sesionId }
            ?? Miembro(id: sesionId ?? "", nombre: Auth.auth().currentUser?.displayName ?? "Yo", correo: sesionId ?? "", rol: .EQUIPO)
    }
    var esDueno: Bool { usuarioActual.rol == .DUENO }

    // MARK: Conexión

    enum Resultado { case dentro, sinAcceso(String), error(String) }

    func conectar() async -> Resultado {
        guard let usuario = Auth.auth().currentUser else { return .error("No hay sesión de Google.") }
        guard let correo = usuario.email?.lowercased() else { return .error("La cuenta de Google no tiene correo.") }
        do {
            let yo: Miembro
            let doc = try await empresa.collection("miembros").document(correo).getDocument()
            if doc.exists, let datos = doc.data() {
                // Las reglas piden activo == true: sin eso no se podría leer nada.
                guard (datos["activo"] as? Bool) == true else { return doc.metadata.isFromCache ? .error(Self.sinInternet) : .sinAcceso(correo) }
                yo = Miembro(id: correo, datos: datos)
            } else {
                // Sin internet no se puede saber si es la primera vez, y crear al Dueño se quedaría esperando para siempre.
                if doc.metadata.isFromCache { return .error(Self.sinInternet) }
                let dueno = try await empresa.collection("config").document("dueno").getDocument()
                if dueno.exists { return .sinAcceso(correo) }
                if dueno.metadata.isFromCache { return .error(Self.sinInternet) }
                let nombre = (usuario.displayName ?? "").trimmingCharacters(in: .whitespaces)
                yo = Miembro(id: correo, nombre: nombre.isEmpty ? String(correo.split(separator: "@").first ?? "") : nombre, correo: correo, rol: .DUENO).con([:])
                let lote = db.batch()
                lote.setData(["correo": correo], forDocument: empresa.collection("config").document("dueno"))
                lote.setData(yo.campos.paraNube, forDocument: empresa.collection("miembros").document(correo))
                try await lote.commit()
            }
            // Desde el primer momento se sabe quién es y si es Dueño, sin esperar la lista del equipo.
            if !miembros.contains(where: { $0.id == correo }) { miembros.append(yo) }
            sesionId = correo
            escuchar()
            return .dentro
        } catch {
            let e = error as NSError
            if e.domain == FirestoreErrorDomain && e.code == FirestoreErrorCode.unavailable.rawValue { return .error(Self.sinInternet) }
            return .error(error.localizedDescription)
        }
    }
    private static let sinInternet = "No hay internet. Conéctate para entrar la primera vez."

    func desconectar() {
        escuchas.forEach { $0.remove() }
        escuchas = []
        cargadas = []
        escuchasCaidas = false
        tareaAvisos?.cancel()
        try? Auth.auth().signOut()
        sesionId = nil
        accesoPerdido = nil
        miembros = []; clientes = []; llamadas = []; compras = []; proveedores = []; sistemas = []; pedido = [:]
        Avisos.quitarTodos()
    }

    private func escuchar() {
        escuchas.forEach { $0.remove() }
        escuchas = []
        escuchasCaidas = false
        func escucha<T>(_ col: String, _ convertir: @escaping (String, [String: Any]) -> T?, _ aplicar: @escaping ([T]) -> Void) {
            escuchas.append(empresa.collection(col).addSnapshotListener { [weak self] snap, error in
                // Firestore avisa en el hilo principal: se aplica enseguida, sin que se cuele un cierre de sesión.
                MainActor.assumeIsolated {
                    guard let self, self.sesionId != nil else { return }
                    if error != nil {
                        self.escuchasCaidas = true
                        self.verificarAcceso()
                        return
                    }
                    guard let snap else { return }
                    self.cargadas.insert(col)
                    aplicar(snap.documents.compactMap { convertir($0.documentID, $0.data()) })
                    self.sincronizarAvisos()
                }
            })
        }
        escucha("miembros", { id, d -> Miembro? in Miembro(id: id, datos: d) }) { [weak self] (x: [Miembro]) in
            self?.miembros = x
            self?.revisarMiAcceso()
        }
        escucha("clientes", { id, d -> Cliente? in Cliente(id: id, datos: d) }) { [weak self] (x: [Cliente]) in self?.clientes = x }
        escucha("llamadas", Self.llamada) { [weak self] (x: [Llamada]) in self?.llamadas = x }
        escucha("compras", Self.compra) { [weak self] (x: [Compra]) in self?.compras = x }
        escucha("proveedores", { id, d -> Proveedor? in Proveedor(id: id, datos: d) }) { [weak self] (x: [Proveedor]) in
            self?.proveedores = x.sorted { $0.nombre < $1.nombre }
        }
        escucha("sistemas", { id, d -> Sistema? in Sistema(id: id, datos: d) }) { [weak self] (x: [Sistema]) in self?.sistemas = x }
    }

    // MARK: Acceso

    /// Si en la lista del equipo ya no estoy, o estoy sin acceso, se confirma con la nube.
    private func revisarMiAcceso() {
        guard let correo = sesionId else { return }
        if miembros.first(where: { $0.id == correo })?.activo != true { verificarAcceso() }
    }
    private func verificarAcceso() {
        guard !esDemo, !verificando, let correo = sesionId else { return }
        verificando = true
        Task { [weak self] in
            guard let self else { return }
            var quitado = false, vigente = false
            // Sin internet no se decide nada: se vuelve a revisar al regresar a la app.
            if let doc = try? await self.empresa.collection("miembros").document(correo).getDocument(source: .server) {
                vigente = doc.exists && (doc.data()?["activo"] as? Bool) == true
                quitado = !vigente
            }
            if vigente && self.escuchasCaidas { try? await Task.sleep(for: .seconds(10)) }
            self.verificando = false
            guard self.sesionId == correo else { return }
            if quitado { self.accesoPerdido = correo }
            else if vigente && self.escuchasCaidas { self.escuchar() }
        }
    }

    /// Al regresar a la app: avisos al día y, si se cayó la conexión con los datos, se vuelve a pedir.
    func alVolver() {
        if escuchasCaidas { verificarAcceso() }
        // Las horas se guardan sin zona ("6 p. m."): si cambió la zona del teléfono, se vuelven a leer.
        if sesionId != nil, !esDemo, zona != TimeZone.current.identifier {
            zona = TimeZone.current.identifier
            escuchar()
        }
        sincronizarAvisos()
    }

    private var tareaAvisos: Task<Void, Never>?
    func sincronizarAvisos() {
        // Con datos a medias se borrarían avisos que sí van.
        guard !esDemo, sesionId != nil, cargadas.isSuperset(of: ["miembros", "clientes", "compras", "sistemas"]) else { return }
        tareaAvisos?.cancel()
        tareaAvisos = Task { [weak self] in
            try? await Task.sleep(for: .seconds(1))
            guard !Task.isCancelled, let self, self.miembros.contains(where: { $0.id == self.sesionId }) else { return }
            Avisos.sincronizar(clientes: self.clientes, compras: self.compras, sistemas: self.sistemas, yo: self.usuarioActual, miembros: self.miembros)
        }
    }

    /// Manda solo los campos que cambiaron. Lo nuevo se crea; lo que ya existía se actualiza,
    /// y así un cliente que otro eliminó no reaparece a medias.
    private func escribir<T: GuardadoEnNube>(_ coleccion: String, _ x: T) {
        let datos = x.cambios.paraNube
        guard !esDemo, !datos.isEmpty, Self.idValido(x.id) else { return }
        let doc = empresa.collection(coleccion).document(x.id)
        if x.original == nil {
            doc.setData(datos, merge: true) { [weak self] e in self?.revisar(e) }
        } else {
            doc.updateData(datos) { [weak self] e in self?.revisar(e) }
        }
    }
    private func borrar(_ coleccion: String, _ id: String) {
        guard !esDemo, Self.idValido(id) else { return }
        empresa.collection(coleccion).document(id).delete { [weak self] e in self?.revisar(e) }
    }
    /// Firestore cierra la app si el id está vacío o trae "/".
    private static func idValido(_ id: String) -> Bool { !id.isEmpty && !id.contains("/") }

    nonisolated private func revisar(_ e: Error?) {
        guard let e = e as NSError? else { return }
        var texto = "No se pudo guardar: \(e.localizedDescription)"
        if e.domain == FirestoreErrorDomain {
            if e.code == FirestoreErrorCode.permissionDenied.rawValue { texto = "No tienes permiso para ese cambio. Pídeselo al Dueño." }
            if e.code == FirestoreErrorCode.notFound.rawValue { texto = Self.yaNoExiste }
        }
        let mensaje = texto
        Task { @MainActor [weak self] in if self?.sesionId != nil { self?.avisar(mensaje) } }
    }
    nonisolated private static let yaNoExiste = "Eso ya no existe: lo eliminaron desde otro teléfono."

    /// Espera a que termine de cerrarse la hoja; si no, iOS no muestra el mensaje.
    private func avisar(_ texto: String) {
        Task { [weak self] in
            try? await Task.sleep(for: .milliseconds(700))
            self?.problema = texto
        }
    }

    /// Pone el cambio en la lista de la pantalla, encima de lo último que llegó de la nube.
    /// Devuelve false si lo eliminaron mientras se editaba.
    private static func poner<T: GuardadoEnNube>(_ x: T, en lista: inout [T]) -> Bool {
        if let i = lista.firstIndex(where: { $0.id == x.id }) {
            lista[i] = lista[i].con(x.cambios)
            return true
        }
        guard x.original == nil else { return false }
        lista.append(x.con([:]))
        return true
    }

    // MARK: Consultas

    func cliente(_ id: String) -> Cliente? { clientes.first { $0.id == id } }
    func sistema(_ id: String) -> Sistema? { sistemas.first { $0.id == id } }
    func proveedor(_ id: String) -> Proveedor? { proveedores.first { $0.id == id } }
    func llamadasDe(_ id: String) -> [Llamada] { llamadas.filter { $0.clienteId == id }.sorted { $0.fecha > $1.fecha } }

    /// Clientes en venta que nadie tiene agendados: se perderían si no salieran en Hoy.
    func sinAgendar() -> [Cliente] {
        clientes.filter { $0.enSeguimiento && $0.proximaLlamada == nil }.sorted { $0.creadoEn > $1.creadoEn }
    }
    func proximas(_ ahora: Date = Date(), dias: Int = 7) -> [Cliente] {
        let hoy = Fechas.inicioDelDia(ahora)
        guard let manana = Fechas.calendario.date(byAdding: .day, value: 1, to: hoy),
              let fin = Fechas.calendario.date(byAdding: .day, value: dias, to: manana) else { return [] }
        return activos.filter { $0.proximaLlamada! >= manana && $0.proximaLlamada! < fin }.sorted { $0.proximaLlamada! < $1.proximaLlamada! }
    }
    func porInstalar() -> [Cliente] { clientes.filter { $0.estado == .VENDIDO }.sorted { $0.nombre < $1.nombre } }
    /// Otro cliente con el mismo teléfono.
    func duplicado(de c: Cliente) -> Cliente? {
        func diez(_ t: String) -> String { String(t.filter(\.isNumber).suffix(10)) }
        let suyos = Set([diez(c.telefono), diez(c.otroTelefono)].filter { $0.count == 10 })
        guard !suyos.isEmpty else { return nil }
        return clientes.first { $0.id != c.id && !suyos.isDisjoint(with: [diez($0.telefono), diez($0.otroTelefono)]) }
    }

    private var activos: [Cliente] {
        clientes.filter { $0.estado != .PERDIDO && $0.estado != .INSTALADO && $0.proximaLlamada != nil }
    }
    func atrasadas(_ ahora: Date = Date()) -> [Cliente] {
        activos.filter { $0.proximaLlamada! < Fechas.inicioDelDia(ahora) }.sorted { $0.proximaLlamada! < $1.proximaLlamada! }
    }
    func llamadasDeHoy(_ ahora: Date = Date()) -> [Cliente] {
        activos.filter { Fechas.calendario.isDate($0.proximaLlamada!, inSameDayAs: ahora) }.sorted { $0.proximaLlamada! < $1.proximaLlamada! }
    }
    func comprasPorVencer(_ hoy: Date = Date()) -> [Compra] {
        let limite = Fechas.calendario.date(byAdding: .day, value: 7, to: hoy) ?? hoy
        return compras.filter { ($0.estado == .POR_APROBAR || $0.estado == .APROBADA) && $0.fechaLimite <= limite }
    }
    func listaDeCompra() -> [GrupoProveedor] {
        ListaCompra.armar(compras: compras, sistemas: sistemas, proveedores: proveedores, clientes: clientes)
    }

    // MARK: Cambios (se guardan en Firestore; la escucha actualiza la pantalla)

    func registrarLlamada(_ clienteId: String, _ r: ResultadoLlamada, proxima: Date?, nota: String, ahora: Date = Date()) {
        guard var c = cliente(clienteId) else { avisar(Self.yaNoExiste); return }
        // Dos toques seguidos en Guardar son una sola llamada.
        if llamadas.contains(where: { $0.clienteId == clienteId && $0.resultado == r && $0.nota == nota && abs($0.fecha.timeIntervalSince(ahora)) < 3 }) { return }
        c.estado = Seguimiento.nuevoEstado(c.estado, r)
        c.ultimaLlamada = ahora
        c.proximaLlamada = proxima
        guardar(c)
        let l = Llamada(id: UUID().uuidString, clienteId: clienteId, fecha: ahora, resultado: r, nota: nota, hechaPor: usuarioActual.nombre)
        llamadas.append(l)
        guard !esDemo else { return }
        empresa.collection("llamadas").document(l.id).setData(mapa(l)) { [weak self] e in self?.revisar(e) }
    }

    func agregarCliente(_ c: Cliente) {
        var nuevo = c
        nuevo.creadoPor = usuarioActual.nombre
        if nuevo.asignadoA.isEmpty { nuevo.asignadoA = usuarioActual.nombre }
        guardar(nuevo)
    }

    func guardar(_ c: Cliente) {
        guard Self.poner(c, en: &clientes) else { avisar(Self.yaNoExiste); return }
        escribir("clientes", c)
        sincronizarAvisos()
    }
    func guardar(_ p: Proveedor) { escribir("proveedores", p) }
    func guardar(_ s: Sistema) { escribir("sistemas", s) }

    // MARK: Armar pedido

    var piezasPedidas: Int { pedido.values.reduce(0, +) }
    var totalPedido: Double { sistemas.reduce(0) { $0 + ($1.precio ?? 0) * Double(pedido[$1.id] ?? 0) } }
    func pedir(_ id: String, _ cantidad: Int) {
        if cantidad > 0 { pedido[id] = min(cantidad, 9999) } else { pedido[id] = nil }
    }
    /// Lo que se escogió pasa a compras para inventario. Devuelve cuántas líneas fueron.
    @discardableResult func pasarPedidoALista() -> Int {
        let limite = Fechas.calendario.date(byAdding: .day, value: 7, to: Fechas.inicioDelDia(Date())) ?? Date()
        let nuevas = sistemas.compactMap { s in pedido[s.id].map { Compra(id: UUID().uuidString, sistemaId: s.id, cantidad: $0, fechaLimite: limite, estado: .POR_APROBAR) } }
        agregarCompras(nuevas)
        pedido = [:]
        return nuevas.count
    }

    /// nil si el Dueño todavía no lo ha creado o no hay internet.
    func permisoIA() async -> PermisoIA? {
        guard !esDemo, let d = try? await empresa.collection("config").document("ia").getDocument(), let clave = d.get("clave") as? String, !clave.isEmpty else { return nil }
        return PermisoIA(clave: clave, modelo: d.get("modelo") as? String ?? "")
    }
    /// Crea la clave una sola vez; después sirve para todos los teléfonos del equipo.
    func crearPermisoIA() async -> PermisoIA? {
        guard !esDemo else { return nil }
        if let ya = await permisoIA() { return ya }
        let doc = empresa.collection("config").document("ia"), clave = UUID().uuidString.lowercased()
        // Revisa en la nube antes de escribir, para no cambiar una clave que ya está registrada.
        let puesta = try? await db.runTransaction { t, fallo in
            do {
                let ya = try t.getDocument(doc).get("clave") as? String ?? ""
                if ya.isEmpty { t.setData(["clave": clave], forDocument: doc, merge: true) }
                return ya.isEmpty ? clave : ya
            } catch { fallo?.pointee = error as NSError; return nil }
        }
        return (puesta as? String).map { PermisoIA(clave: $0, modelo: "") }
    }

    /// Los catálogos que vienen con la app y todavía no se han cargado.
    var catalogosPorCargar: [CatalogoIncluido] {
        guard esDueno, esDemo || cargadas.contains("sistemas") else { return [] }
        return CatalogoIncluido.allCases.filter { c in !sistemas.contains { $0.id == c.muestra.id || ($0.codigo == c.muestra.codigo && !$0.foto.isEmpty) } }
    }
    func cargar(_ c: CatalogoIncluido) -> Int? {
        guard let u = Bundle.main.url(forResource: c.archivo, withExtension: "json"), let d = try? Data(contentsOf: u) else { return nil }
        return importar(d)
    }
    /// Cuántos productos quedaron cargados; nil (con aviso) si el archivo no sirve.
    func importar(_ datos: Data) -> Int? {
        guard esDueno else { return nil }
        guard let r = Importador.leer(datos, proveedores: proveedores, sistemas: sistemas) else { avisar("Ese archivo no es un catálogo de la app."); return nil }
        if let p = r.proveedor { guardar(p); if esDemo { proveedores.append(p) } }
        for s in r.sistemas {
            guardar(s)
            if esDemo { if let i = sistemas.firstIndex(where: { $0.id == s.id }) { sistemas[i] = s } else { sistemas.append(s) } }
        }
        return r.sistemas.count
    }
    func guardar(_ m: Miembro) {
        guard !esDemo else { return }
        let actual = miembros.first { $0.id == m.id }
        if m.original == nil {
            // Escribirlo encima le cambiaría el rol o le devolvería el acceso sin querer.
            if let actual {
                avisar(actual.activo ? "\(actual.nombre) ya está en el equipo con ese correo."
                       : "\(actual.nombre) ya está en la lista, sin acceso. Dáselo otra vez con el botón de los tres puntos.")
                return
            }
            if !cargadas.contains("miembros") { avisar("El equipo todavía se está cargando. Inténtalo otra vez en un momento."); return }
            guard Miembro.correoValido(m.id) else { avisar("Ese correo no está bien escrito. Revísalo y agrégalo otra vez."); return }
        }
        if let actual, m.cambios["nombre"] != nil, actual.nombre != m.nombre, !cargadas.contains("clientes") {
            avisar("Los clientes todavía se están cargando. Inténtalo otra vez en un momento."); return
        }
        escribir("miembros", m)
        // Los clientes guardan el nombre del encargado: si cambia de nombre, siguen siendo suyos.
        if let actual, !actual.nombre.isEmpty, m.cambios["nombre"] != nil, actual.nombre != m.nombre,
           !miembros.contains(where: { $0.id != m.id && $0.nombre == actual.nombre }) {
            for var c in clientes where c.asignadoA == actual.nombre { c.asignadoA = m.nombre; guardar(c) }
        }
    }

    func eliminarCliente(_ id: String) {
        llamadas.filter { $0.clienteId == id }.forEach { borrar("llamadas", $0.id) }
        llamadas.removeAll { $0.clienteId == id }
        clientes.removeAll { $0.id == id }
        borrar("clientes", id)
        sincronizarAvisos()
    }
    /// Clientes con recordatorio de filtros, primero al que le toca antes.
    func conFiltros() -> [Cliente] {
        clientes.filter(\.llevaFiltros).sorted { ($0.proximoCambioFiltros ?? .distantPast, $0.nombre) < ($1.proximoCambioFiltros ?? .distantPast, $1.nombre) }
    }
    func filtrosCambiados(_ id: String, fecha: Date = Date()) {
        guard var c = cliente(id) else { return }
        c.ultimoCambioFiltros = Fechas.inicioDelDia(fecha)
        guardar(c)
    }
    func marcarInstalado(_ id: String, sistema: String, fecha: Date, filtrosCadaMeses: Int = 0) {
        guard var c = cliente(id) else { return }
        c.filtrosCadaMeses = filtrosCadaMeses
        c.ultimoCambioFiltros = nil
        c.estado = .INSTALADO; c.sistemaInstalado = sistema; c.fechaInstalacion = fecha; c.proximaLlamada = nil
        guardar(c)
    }
    private static let yaAprobada = "El Dueño ya aprobó esa compra. Solo el Dueño puede cambiarla."
    func eliminarCompra(_ id: String) {
        guard esDueno || compras.first(where: { $0.id == id })?.estado == .POR_APROBAR else { avisar(Self.yaAprobada); return }
        compras.removeAll { $0.id == id }
        borrar("compras", id)
        sincronizarAvisos()
    }
    /// Cambia el estado solo si la compra sigue como se veía en la pantalla.
    private func cambiarCompra(_ id: String, desde: EstadoCompra, _ cambio: (inout Compra) -> Void) {
        guard var k = compras.first(where: { $0.id == id }), k.estado == desde else { return }
        cambio(&k)
        guardar(k)
    }
    func regresarALista(_ id: String) {
        cambiarCompra(id, desde: .COMPRADA) { $0.estado = .APROBADA; $0.compradaEn = nil }
    }
    func guardar(_ k: Compra) {
        // La aprobaron mientras alguien del equipo la editaba: no se cambia lo aprobado.
        if !esDueno, k.estado == .POR_APROBAR, k.original != nil,
           let actual = compras.first(where: { $0.id == k.id }), actual.estado != .POR_APROBAR { avisar(Self.yaAprobada); return }
        guard Self.poner(k, en: &compras) else { avisar(Self.yaNoExiste); return }
        escribir("compras", k)
        sincronizarAvisos()
    }

    func agregarCompras(_ nuevas: [Compra]) {
        let yo = usuarioActual
        for var k in nuevas {
            k.agregadaPor = yo.nombre
            k.estado = yo.rol == .DUENO ? .APROBADA : .POR_APROBAR
            k.aprobadaPor = yo.rol == .DUENO ? yo.nombre : nil
            guardar(k)
        }
    }
    func aprobarCompra(_ id: String) {
        let yo = usuarioActual.nombre
        cambiarCompra(id, desde: .POR_APROBAR) { $0.estado = .APROBADA; $0.aprobadaPor = yo }
    }
    func marcarComprado(_ ids: [String]) {
        for id in ids { cambiarCompra(id, desde: .APROBADA) { $0.estado = .COMPRADA; $0.compradaEn = Date() } }
    }
    func marcarRecibido(_ id: String) {
        cambiarCompra(id, desde: .COMPRADA) { $0.estado = .RECIBIDA; $0.recibidaEn = Date(); $0.cantidadRecibida = $0.cantidad }
    }

    // MARK: Conversión a Firestore (las demás están en Modelos.swift)

    private func mapa(_ l: Llamada) -> [String: Any] {
        ["clienteId": l.clienteId, "fecha": Fechas.texto(l.fecha), "resultado": l.resultado.rawValue, "nota": l.nota, "hechaPor": l.hechaPor]
    }
    nonisolated private static func llamada(_ id: String, _ d: [String: Any]) -> Llamada? {
        guard let r = ResultadoLlamada(rawValue: d["resultado"] as? String ?? "") else { return nil }
        return Llamada(id: id, clienteId: d["clienteId"] as? String ?? "", fecha: Fechas.leer(d["fecha"] as? String) ?? Date(),
                       resultado: r, nota: d["nota"] as? String ?? "", hechaPor: d["hechaPor"] as? String ?? "")
    }
    nonisolated private static func compra(_ id: String, _ d: [String: Any]) -> Compra? {
        guard EstadoCompra(rawValue: d["estado"] as? String ?? "") != nil else { return nil }
        return Compra(id: id, datos: d)
    }
}

#if DEBUG
extension Repositorio {
    /// Datos inventados para revisar las pantallas en el simulador, sin tocar la nube.
    func cargarDemo(vacio: Bool = false) {
        esDemo = true
        sesionId = "demo"
        if vacio { miembros = [Miembro(id: "demo", nombre: "Dueño Demo", correo: "demo@ejemplo.com", rol: .DUENO)]; return }
        let hoy = Fechas.inicioDelDia(Date())
        func d(_ dias: Int, _ h: Int) -> Date { Seguimiento.a(Fechas.calendario.date(byAdding: .day, value: dias, to: hoy)!, hora: h) }
        miembros = [Miembro(id: "demo", nombre: "Dueño Demo", correo: "demo@ejemplo.com", rol: .DUENO), Miembro(id: "b", nombre: "Ana Demo", correo: "ana@ejemplo.com", rol: .EQUIPO)]
        clientes = [
            Cliente(id: "1", nombre: "Roberto Salinas", telefono: "(832) 555-0187", direccion: "12345 Oak Hill Dr", ciudad: "Tomball, TX 77375", origen: "Referido", referidoPor: "Ana", sistemaInteres: "Ósmosis inversa", estado: .CONSULTANDO, asignadoA: "Dueño Demo", proximaLlamada: d(0, 18), notas: "Lo consulta con su esposa."),
            Cliente(id: "2", nombre: "María de León", telefono: "(281) 555-0111", ciudad: "Cypress", estado: .COTIZADO, asignadoA: "Ana Demo", proximaLlamada: d(-2, 10)),
            Cliente(id: "3", nombre: "José Ruiz", telefono: "(713) 555-0122", ciudad: "Spring", asignadoA: "Dueño Demo"),
            Cliente(id: "4", nombre: "Carmen Ortiz", telefono: "(346) 555-0133", ciudad: "Katy", estado: .POR_LLAMAR, asignadoA: "Dueño Demo", proximaLlamada: d(2, 10)),
            Cliente(id: "6", nombre: "Guadalupe Hernández de la Garza", telefono: "(832) 555-0166", ciudad: "The Woodlands, TX 77389", estado: .POR_LLAMAR, asignadoA: "Dueño Demo", proximaLlamada: d(0, 20)),
            Cliente(id: "5", nombre: "Luis Peña", telefono: "(832) 555-0144", ciudad: "Humble", sistemaInteres: "Suavizador", estado: .VENDIDO, asignadoA: "Dueño Demo"),
        ]
        llamadas = [Llamada(id: "l", clienteId: "1", fecha: d(-2, 11), resultado: .LO_VA_A_CONSULTAR, nota: "Le gustó el precio.", hechaPor: "Dueño Demo")]
        proveedores = [Proveedor(id: "p", nombre: "Proveedor Demo"), Proveedor(id: "q", nombre: "Segundo Proveedor de Agua")]
        sistemas = [Sistema(id: "a", nombre: "Suavizador 1.5 cu ft", proveedorId: "p", codigo: "SUA-15", costo: "$595.54"), Sistema(id: "b", nombre: "Ósmosis inversa IntelliClear RO600 sin tanque", proveedorId: "q", codigo: "RO-600", costo: "$209.00")]
        clientes += [
            Cliente(id: "7", nombre: "Elena Castro", telefono: "(832) 555-0177", ciudad: "Cypress", estado: .INSTALADO, asignadoA: "Dueño Demo", sistemaInstalado: "Ósmosis inversa", fechaInstalacion: d(-190, 0), filtrosCadaMeses: 6),
            Cliente(id: "8", nombre: "Tomás Vega", telefono: "(281) 555-0188", ciudad: "Katy", estado: .INSTALADO, asignadoA: "Ana Demo", sistemaInstalado: "Ósmosis inversa", fechaInstalacion: d(-160, 0), filtrosCadaMeses: 6),
            Cliente(id: "9", nombre: "Rosa Medina", telefono: "(713) 555-0199", ciudad: "Spring", estado: .INSTALADO, asignadoA: "Dueño Demo", sistemaInstalado: "Suavizador", fechaInstalacion: d(-30, 0)),
        ]
        proveedores += [Proveedor(id: "am", nombre: "Amazon", tienda: "AMAZON"), Proveedor(id: "sh", nombre: "SupplyHouse", tienda: "SUPPLYHOUSE")]
        sistemas += [Sistema(id: "x1", nombre: "Producto de prueba Amazon", proveedorId: "am", costo: "$12.00", categoria: "Conexiones y accesorios", enlace: "https://www.amazon.com/dp/B000000001"),
                     Sistema(id: "x2", nombre: "Producto sin enlace", proveedorId: "am", categoria: "Conexiones y accesorios"),
                     Sistema(id: "x3", nombre: "Conexión de prueba 1/2", proveedorId: "sh", codigo: "PRUEBA-1", costo: "$3.50", categoria: "Conexiones y accesorios")]
        compras = [
            Compra(id: "k5", sistemaId: "x1", cantidad: 2, fechaLimite: d(5, 0), estado: .APROBADA, agregadaPor: "Dueño Demo"),
            Compra(id: "k6", sistemaId: "x2", cantidad: 1, fechaLimite: d(5, 0), estado: .APROBADA, agregadaPor: "Dueño Demo"),
            Compra(id: "k7", sistemaId: "x3", cantidad: 4, fechaLimite: d(6, 0), estado: .APROBADA, agregadaPor: "Dueño Demo"),
            Compra(id: "k1", sistemaId: "a", cantidad: 1, clienteId: "5", fechaLimite: d(2, 0), estado: .APROBADA, agregadaPor: "Dueño Demo"),
            Compra(id: "k2", sistemaId: "b", cantidad: 3, fechaLimite: d(6, 0), estado: .APROBADA, agregadaPor: "Dueño Demo"),
            Compra(id: "k3", sistemaId: "b", cantidad: 1, clienteId: "1", fechaLimite: d(4, 0), estado: .POR_APROBAR, agregadaPor: "Ana Demo"),
            Compra(id: "k4", sistemaId: "a", cantidad: 2, fechaLimite: d(1, 0), estado: .COMPRADA, agregadaPor: "Dueño Demo", compradaEn: d(-1, 0)),
        ]
    }
}
#endif
