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
    static func pedirPermiso() {
        UNUserNotificationCenter.current().requestAuthorization(options: [.alert, .sound, .badge]) { _, _ in }
    }

    static func programarLlamada(clienteId: String, nombre: String, llamada: Date) {
        let aviso = llamada.addingTimeInterval(TimeInterval(-60 * SugerenciaLlamada.minutosAvisoAntes))
        guard aviso > Date() else { return }
        let contenido = UNMutableNotificationContent()
        contenido.title = "Toca llamar a \(nombre)"
        contenido.body = "En 15 minutos. Toca para abrir su ficha."
        contenido.sound = .default
        contenido.userInfo = ["clienteId": clienteId]
        let cuando = Fechas.calendario.dateComponents([.year, .month, .day, .hour, .minute], from: aviso)
        let disparador = UNCalendarNotificationTrigger(dateMatching: cuando, repeats: false)
        UNUserNotificationCenter.current().add(UNNotificationRequest(identifier: "llamada-\(clienteId)", content: contenido, trigger: disparador))
    }
}

// MARK: - Dictado por voz (reconocimiento de Apple, en español de EE. UU.)

@MainActor
final class Dictado: ObservableObject {
    @Published var escuchando = false
    @Published var parcial = ""
    private let reconocedor = SFSpeechRecognizer(locale: Locale(identifier: "es-US"))
    private let motor = AVAudioEngine()
    private var pedido: SFSpeechAudioBufferRecognitionRequest?
    private var tarea: SFSpeechRecognitionTask?
    private var alTerminar: ((String) -> Void)?

    func alternar(_ alTerminar: @escaping (String) -> Void) {
        if escuchando { detener() } else { empezar(alTerminar) }
    }

    private func empezar(_ alTerminar: @escaping (String) -> Void) {
        self.alTerminar = alTerminar
        SFSpeechRecognizer.requestAuthorization { estado in
            Task { @MainActor in
                guard estado == .authorized else { return }
                AVAudioApplication.requestRecordPermission { ok in
                    Task { @MainActor in if ok { self.grabar() } }
                }
            }
        }
    }

    private func grabar() {
        do {
            let sesion = AVAudioSession.sharedInstance()
            try sesion.setCategory(.record, mode: .measurement, options: .duckOthers)
            try sesion.setActive(true, options: .notifyOthersOnDeactivation)
            let pedido = SFSpeechAudioBufferRecognitionRequest()
            pedido.shouldReportPartialResults = true
            self.pedido = pedido
            let entrada = motor.inputNode
            entrada.removeTap(onBus: 0)
            entrada.installTap(onBus: 0, bufferSize: 1024, format: entrada.outputFormat(forBus: 0)) { buffer, _ in
                pedido.append(buffer)
            }
            motor.prepare()
            try motor.start()
            escuchando = true
            parcial = ""
            tarea = reconocedor?.recognitionTask(with: pedido) { resultado, error in
                Task { @MainActor in
                    if let resultado { self.parcial = resultado.bestTranscription.formattedString }
                    if error != nil || (resultado?.isFinal ?? false) { self.detener() }
                }
            }
        } catch {
            detener()
        }
    }

    func detener() {
        guard escuchando else { return }
        motor.stop()
        motor.inputNode.removeTap(onBus: 0)
        pedido?.endAudio()
        tarea?.cancel()
        escuchando = false
        let texto = parcial.trimmingCharacters(in: .whitespacesAndNewlines)
        if !texto.isEmpty { alTerminar?(texto) }
        parcial = ""
        try? AVAudioSession.sharedInstance().setActive(false)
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
        let reducida = UIGraphicsImageRenderer(size: tam).image { _ in imagen.draw(in: CGRect(origin: .zero, size: tam)) }
        let url = carpeta(nombreCarpeta).appendingPathComponent("\(nombre).jpg")
        guard let jpg = reducida.jpegData(compressionQuality: 0.85), (try? jpg.write(to: url)) != nil else { return nil }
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
