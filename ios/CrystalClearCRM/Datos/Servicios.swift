import Foundation
import UIKit
import Speech
import AVFoundation
import UserNotifications
import FirebaseCore
import FirebaseAuth
import GoogleSignIn

// MARK: - Entrar con Google

enum LoginGoogle {
    /// Devuelve nil si salió bien, o el mensaje de error.
    @MainActor
    static func entrar() async -> String? {
        guard let clientID = FirebaseApp.app()?.options.clientID else { return "Falta GoogleService-Info.plist." }
        GIDSignIn.sharedInstance.configuration = GIDConfiguration(clientID: clientID)
        guard let raiz = UIApplication.shared.connectedScenes.compactMap({ ($0 as? UIWindowScene)?.keyWindow }).first?.rootViewController else {
            return "No se pudo abrir la ventana de Google."
        }
        do {
            let resultado = try await GIDSignIn.sharedInstance.signIn(withPresenting: raiz)
            guard let idToken = resultado.user.idToken?.tokenString else { return "Google no devolvió la cuenta." }
            let credencial = GoogleAuthProvider.credential(withIDToken: idToken, accessToken: resultado.user.accessToken.tokenString)
            _ = try await Auth.auth().signIn(with: credencial)
            return nil
        } catch {
            if (error as NSError).code == GIDSignInError.canceled.rawValue { return "Cancelaste el inicio de sesión." }
            return error.localizedDescription
        }
    }

    static func salir() {
        GIDSignIn.sharedInstance.signOut()
        try? Auth.auth().signOut()
    }
}

// MARK: - Avisos (notificaciones locales, salen aunque la app esté cerrada)

enum Avisos {
    /// `alResponder` corre cuando la persona contesta: antes del permiso, iOS no guarda ningún aviso.
    static func pedirPermiso(_ alResponder: (@MainActor @Sendable () -> Void)? = nil) {
        UNUserNotificationCenter.current().requestAuthorization(options: [.alert, .sound, .badge]) { _, _ in
            if let alResponder { Task { @MainActor in alResponder() } }
        }
    }

    /// Sube con cada cambio y al cerrar sesión, para que una sincronización vieja no vuelva a poner avisos.
    @MainActor private static var turno = 0

    /// Deja programado en este teléfono exactamente lo que dicen los datos del equipo:
    /// si alguien movió, registró o cerró una llamada desde otro teléfono, el aviso viejo se quita.
    @MainActor
    static func sincronizar(clientes: [Cliente], compras: [Compra], sistemas: [Sistema], yo: Miembro, miembros: [Miembro], ahora: Date = Date()) {
        struct Pendiente { let id: String; let fecha: Date; let titulo: String; let cuerpo: String; let clienteId: String? }
        var lista: [Pendiente] = []
        let otros = Set(miembros.filter { $0.activo && $0.id != yo.id }.map(\.nombre)).subtracting([yo.nombre])
        for c in clientes where c.estado != .PERDIDO && c.estado != .INSTALADO && !otros.contains(c.asignadoA) {
            guard let llamada = c.proximaLlamada, llamada > ahora else { continue }
            let antes = llamada.addingTimeInterval(TimeInterval(-60 * SugerenciaLlamada.minutosAvisoAntes))
            lista.append(Pendiente(id: "llamada-\(c.id)", fecha: antes > ahora ? antes : llamada, titulo: "Toca llamar a \(c.nombre)",
                                   cuerpo: antes > ahora ? "En 15 minutos. Toca para abrir su ficha." : "Es ahora. Toca para abrir su ficha.", clienteId: c.id))
        }
        // Cambio de filtros: una semana antes, a las 9; si ya falta menos, el mero día.
        for c in clientes where c.llevaFiltros && !otros.contains(c.asignadoA) {
            guard let toca = c.proximoCambioFiltros, let antes = Fechas.calendario.date(byAdding: .day, value: -Filtros.diasAviso, to: toca) else { continue }
            let primero = Seguimiento.a(antes, hora: 9), ultimo = Seguimiento.a(toca, hora: 9)
            guard let cuando = [primero, ultimo].first(where: { $0 > ahora }) else { continue }
            lista.append(Pendiente(id: "filtro-\(c.id)", fecha: cuando, titulo: "Cambio de filtros: \(c.nombre)",
                                   cuerpo: "Le toca el \(Fechas.diaCorto(toca)). Toca para abrir su ficha.", clienteId: c.id))
        }
        if yo.rol == .DUENO {
            // Un día antes de que venza una compra, a las 9.
            let porDia = Dictionary(grouping: compras.filter { $0.estado == .APROBADA || $0.estado == .POR_APROBAR }) { Fechas.textoDia($0.fechaLimite) }
            for (dia, k) in porDia {
                guard let vispera = Fechas.calendario.date(byAdding: .day, value: -1, to: k[0].fechaLimite) else { continue }
                let aviso = Seguimiento.a(vispera, hora: 9)
                guard aviso > ahora else { continue }
                let nombres = k.prefix(3).map { x in "\(x.cantidad) × \(sistemas.first { $0.id == x.sistemaId }?.nombre ?? "sistema")" }.joined(separator: ", ")
                lista.append(Pendiente(id: "compra-\(dia)", fecha: aviso, titulo: k.count == 1 ? "Mañana vence una compra" : "Mañana vencen \(k.count) compras", cuerpo: nombres, clienteId: nil))
            }
        }
        // iOS guarda máximo 64 avisos: van los más próximos.
        let proximos = Array(lista.sorted { $0.fecha < $1.fecha }.prefix(60))
        turno += 1
        let mio = turno
        let centro = UNUserNotificationCenter.current()
        // Si la llamada ya se registró o se movió desde otro teléfono, el aviso que ya salió tampoco sirve.
        let pronto = ahora.addingTimeInterval(TimeInterval(60 * SugerenciaLlamada.minutosAvisoAntes))
        let resueltas = clientes.filter { c in
            guard c.estado != .PERDIDO, c.estado != .INSTALADO, let p = c.proximaLlamada else { return true }
            return p > pronto
        }.map { "llamada-\($0.id)" } + clientes.filter { !$0.tocanFiltros(ahora) }.map { "filtro-\($0.id)" }
        centro.removeDeliveredNotifications(withIdentifiers: resueltas)
        centro.getPendingNotificationRequests { viejos in
            let ids = viejos.map(\.identifier)
            Task { @MainActor in
                guard mio == turno else { return }
                let centro = UNUserNotificationCenter.current()
                let vigentes = Set(proximos.map(\.id))
                centro.removePendingNotificationRequests(withIdentifiers: ids.filter { !vigentes.contains($0) })
                for p in proximos {
                    let contenido = UNMutableNotificationContent()
                    contenido.title = p.titulo
                    contenido.body = p.cuerpo
                    contenido.sound = .default
                    if let id = p.clienteId { contenido.userInfo = ["clienteId": id] }
                    let cuando = Fechas.calendario.dateComponents([.year, .month, .day, .hour, .minute, .second], from: p.fecha)
                    let pedido = UNNotificationRequest(identifier: p.id, content: contenido, trigger: UNCalendarNotificationTrigger(dateMatching: cuando, repeats: false))
                    centro.add(pedido, withCompletionHandler: nil)
                }
            }
        }
    }

    @MainActor
    static func quitarTodos() {
        turno += 1
        UNUserNotificationCenter.current().removeAllPendingNotificationRequests()
        UNUserNotificationCenter.current().removeAllDeliveredNotifications()
    }
}

// MARK: - Dictado por voz (reconocimiento de Apple, en español de EE. UU.)

@MainActor
final class Dictado: ObservableObject {
    @Published var escuchando = false
    @Published var parcial = ""
    @Published var problema: String?
    private let reconocedor = SFSpeechRecognizer(locale: Locale(identifier: "es-US"))
    /// Uno nuevo cada vez: si se conectan o quitan audífonos, el anterior se queda con un formato que ya no sirve y cierra la app.
    private var motor: AVAudioEngine?
    private var pedido: SFSpeechAudioBufferRecognitionRequest?
    private var tarea: SFSpeechRecognitionTask?
    private var alTerminar: ((String) -> Void)?
    private var pidiendoPermiso = false
    private var terminando = false
    /// Cada dictado tiene su número: lo que llegue tarde de uno anterior se ignora.
    private var turno = 0
    private var observadores: [NSObjectProtocol] = []

    func alternar(_ alTerminar: @escaping (String) -> Void) {
        if escuchando { terminar() } else { empezar(alTerminar) }
    }

    private func empezar(_ alTerminar: @escaping (String) -> Void) {
        guard !pidiendoPermiso else { return }
        self.alTerminar = alTerminar
        problema = nil
        pidiendoPermiso = true
        turno += 1
        let mio = turno
        Task { [weak self] in
            var permitido = await Self.permisoDeVoz()
            if permitido { permitido = await Self.permisoDeMicrofono() }
            // Si mientras tanto se cerró la pantalla, el micrófono no se enciende.
            guard let self, mio == self.turno else { return }
            self.pidiendoPermiso = false
            if permitido { self.grabar(mio) } else { self.problema = Self.sinPermiso }
        }
    }

    private static let sinPermiso = "Falta el permiso. Actívalo en Ajustes → CrystalClear → Micrófono y Reconocimiento de voz."

    // iOS contesta en otro hilo: por eso van fuera del hilo principal.
    nonisolated private static func permisoDeVoz() async -> Bool {
        await withCheckedContinuation { c in
            SFSpeechRecognizer.requestAuthorization { c.resume(returning: $0 == .authorized) }
        }
    }
    nonisolated private static func permisoDeMicrofono() async -> Bool {
        await withCheckedContinuation { c in
            AVAudioApplication.requestRecordPermission { c.resume(returning: $0) }
        }
    }
    nonisolated private static func conectar(_ entrada: AVAudioInputNode, _ formato: AVAudioFormat, _ pedido: SFSpeechAudioBufferRecognitionRequest) {
        entrada.installTap(onBus: 0, bufferSize: 1024, format: formato) { buffer, _ in pedido.append(buffer) }
    }

    private func grabar(_ mio: Int) {
        guard let reconocedor, reconocedor.isAvailable else { problema = "El dictado no está disponible ahora. Revisa tu internet."; return }
        do {
            let sesion = AVAudioSession.sharedInstance()
            try sesion.setCategory(.record, mode: .measurement, options: .duckOthers)
            try sesion.setActive(true, options: .notifyOthersOnDeactivation)
            let motor = AVAudioEngine()
            let entrada = motor.inputNode
            let formato = entrada.outputFormat(forBus: 0)
            // Durante una llamada el micrófono viene con 0 canales, y grabar así cierra la app.
            guard formato.sampleRate > 0, formato.channelCount > 0 else {
                apagar()
                problema = "El micrófono está ocupado. Si estás en una llamada, termina y vuelve a intentar."
                return
            }
            let pedido = SFSpeechAudioBufferRecognitionRequest()
            pedido.shouldReportPartialResults = true
            self.motor = motor
            self.pedido = pedido
            Self.conectar(entrada, formato, pedido)
            motor.prepare()
            try motor.start()
            terminando = false
            parcial = ""
            escuchando = true
            tarea = reconocedor.recognitionTask(with: pedido) { [weak self] resultado, error in
                let texto = resultado?.bestTranscription.formattedString
                let fin = error != nil || (resultado?.isFinal ?? false)
                let fallo = error != nil
                Task { @MainActor [weak self] in self?.recibir(texto, fin: fin, fallo: fallo, mio) }
            }
            // Una llamada que entra o unos audífonos que se desconectan detienen el micrófono: se guarda lo dicho hasta ahí.
            for aviso in [AVAudioSession.interruptionNotification, Notification.Name.AVAudioEngineConfigurationChange] {
                let objeto: AnyObject? = aviso == Notification.Name.AVAudioEngineConfigurationChange ? motor : nil
                observadores.append(NotificationCenter.default.addObserver(forName: aviso, object: objeto, queue: .main) { [weak self] nota in
                    if (nota.userInfo?[AVAudioSessionInterruptionTypeKey] as? UInt) == AVAudioSession.InterruptionType.ended.rawValue { return }
                    Task { @MainActor [weak self] in
                        guard let self, self.turno == mio else { return }
                        if self.parcial.isEmpty { self.problema = "Se cortó el micrófono. Toca Dictar otra vez." }
                        self.detener()
                    }
                })
            }
        } catch {
            apagar()
            problema = "No se pudo usar el micrófono. Inténtalo otra vez."
        }
    }

    private func recibir(_ texto: String?, fin: Bool, fallo: Bool, _ mio: Int) {
        guard mio == turno, escuchando else { return }
        if let texto, !texto.isEmpty { parcial = texto }
        guard fin else { return }
        if fallo && parcial.isEmpty && !terminando { problema = "No se escuchó nada. Inténtalo otra vez, más cerca del micrófono." }
        detener()
    }

    /// "Listo, terminar": apaga el micrófono y espera un momento las últimas palabras. Otro toque lo cierra ya.
    private func terminar() {
        guard !terminando else { detener(); return }
        terminando = true
        motor?.stop()
        motor?.inputNode.removeTap(onBus: 0)
        pedido?.endAudio()
        let mio = turno
        Task { [weak self] in
            try? await Task.sleep(for: .milliseconds(1500))
            guard let self, mio == self.turno else { return }
            self.detener()
        }
    }

    /// Cierra el dictado de inmediato y entrega lo que se haya entendido.
    func detener() {
        turno += 1
        pidiendoPermiso = false
        guard escuchando else { return }
        escuchando = false
        apagar()
        let texto = parcial.trimmingCharacters(in: .whitespacesAndNewlines)
        parcial = ""
        if !texto.isEmpty { alTerminar?(texto) }
        alTerminar = nil
    }

    private func apagar() {
        observadores.forEach { NotificationCenter.default.removeObserver($0) }
        observadores = []
        if let motor {
            if motor.isRunning { motor.stop() }
            motor.inputNode.removeTap(onBus: 0)
        }
        motor = nil
        pedido?.endAudio()
        pedido = nil
        tarea?.cancel()
        tarea = nil
        terminando = false
        try? AVAudioSession.sharedInstance().setActive(false, options: .notifyOthersOnDeactivation)
    }
}

func unirDictado(_ actual: String, _ nuevo: String) -> String {
    actual.trimmingCharacters(in: .whitespaces).isEmpty ? nuevo : actual.trimmingCharacters(in: .whitespaces) + " " + nuevo
}

// MARK: - Fotos guardadas en el teléfono (perfil y proyectos)

enum Fotos {
    static func carpeta(_ nombre: String) -> URL {
        let url = FileManager.default.urls(for: .documentDirectory, in: .userDomainMask)[0].appendingPathComponent(nombre, isDirectory: true)
        try? FileManager.default.createDirectory(at: url, withIntermediateDirectories: true)
        return url
    }

    /// Guarda la imagen reducida a 1600 px. Devuelve la ruta.
    static func guardar(_ datos: Data, carpeta nombreCarpeta: String, nombre: String) -> URL? {
        guard let imagen = UIImage(data: datos) else { return nil }
        let escala = min(1, 1600 / max(imagen.size.width, imagen.size.height))
        let tam = CGSize(width: imagen.size.width * escala, height: imagen.size.height * escala)
        // Sin esto la hace 3 veces más grande (la densidad de la pantalla).
        let formato = UIGraphicsImageRendererFormat()
        formato.scale = 1
        let reducida = UIGraphicsImageRenderer(size: tam, format: formato).image { _ in imagen.draw(in: CGRect(origin: .zero, size: tam)) }
        let url = carpeta(nombreCarpeta).appendingPathComponent("\(nombre).jpg")
        guard let jpg = reducida.jpegData(compressionQuality: 0.85), (try? jpg.write(to: url, options: .atomic)) != nil else { return nil }
        return url
    }

    static func perfil(_ id: String) -> URL? {
        let url = carpeta("perfil").appendingPathComponent("\(id).jpg")
        return FileManager.default.fileExists(atPath: url.path) ? url : nil
    }

    static func deProyecto(_ clienteId: String) -> [URL] {
        let dir = carpeta("fotos/\(clienteId)")
        let archivos = (try? FileManager.default.contentsOfDirectory(at: dir, includingPropertiesForKeys: [.creationDateKey])) ?? []
        return archivos.filter { $0.pathExtension == "jpg" }.sorted { $0.lastPathComponent < $1.lastPathComponent }
    }
}
