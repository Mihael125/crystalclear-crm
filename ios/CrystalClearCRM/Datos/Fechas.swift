import Foundation

/// Fechas en el mismo formato de texto que usa la app de Android (java.time):
/// fecha y hora "2026-12-22T18:00" (a veces con segundos y fracción) y fecha "2026-12-22".
enum Fechas {
    static let calendario: Calendar = {
        var c = Calendar(identifier: .gregorian)
        c.locale = Locale(identifier: "es_MX")
        c.firstWeekday = 1
        c.timeZone = .autoupdatingCurrent   // si se viaja a otra zona, no se queda con la de antes
        return c
    }()

    // Se lee y se escribe con el calendario, no con DateFormatter: así sirve desde cualquier hilo
    // y una hora que no existe (2:30 a. m. del cambio de horario) no hace desaparecer la llamada.

    static func texto(_ d: Date) -> String { escribir(d, en: calendario) }
    static func textoDia(_ d: Date) -> String { escribirDia(d, en: calendario) }
    static func leer(_ s: String?) -> Date? { s.flatMap { interpretar($0, en: calendario) } }
    static func leerDia(_ s: String?) -> Date? { s.flatMap { interpretarDia($0, en: calendario) } }

    static func escribirDia(_ d: Date, en cal: Calendar) -> String {
        let c = cal.dateComponents([.year, .month, .day], from: d)
        return cifras(c.year, 4) + "-" + cifras(c.month, 2) + "-" + cifras(c.day, 2)
    }
    static func escribir(_ d: Date, en cal: Calendar) -> String {
        let c = cal.dateComponents([.hour, .minute, .second], from: d)
        return escribirDia(d, en: cal) + "T" + cifras(c.hour, 2) + ":" + cifras(c.minute, 2) + ":" + cifras(c.second, 2)
    }
    private static func cifras(_ n: Int?, _ largo: Int) -> String {
        let s = String(n ?? 0)
        return String(repeating: "0", count: max(0, largo - s.count)) + s
    }

    static func interpretarDia(_ s: String, en cal: Calendar) -> Date? {
        fecha(dia: String(s.prefix(10)), hora: 0, minuto: 0, segundo: 0, en: cal)
    }
    /// "2026-12-22T18:00", con o sin segundos, con o sin fracción.
    static func interpretar(_ s: String, en cal: Calendar) -> Date? {
        let partes = s.split(separator: "T", omittingEmptySubsequences: false).map(String.init)
        guard partes.count == 2 else { return nil }
        let conFraccion = partes[1].split(separator: ".", omittingEmptySubsequences: false).map(String.init)
        let reloj = conFraccion[0].split(separator: ":", omittingEmptySubsequences: false).map { Int(String($0)) ?? -1 }
        guard conFraccion.count <= 2, reloj.count == 2 || reloj.count == 3 else { return nil }
        let segundo = reloj.count == 3 ? reloj[2] : 0
        guard (0...23).contains(reloj[0]), (0...59).contains(reloj[1]), (0...59).contains(segundo),
              let d = fecha(dia: partes[0], hora: reloj[0], minuto: reloj[1], segundo: segundo, en: cal) else { return nil }
        guard conFraccion.count == 2 else { return d }
        guard let f = Double("0." + conFraccion[1]) else { return nil }
        return d.addingTimeInterval(f)
    }
    private static func fecha(dia: String, hora: Int, minuto: Int, segundo: Int, en cal: Calendar) -> Date? {
        let n = dia.split(separator: "-", omittingEmptySubsequences: false).map { Int(String($0)) ?? 0 }
        guard n.count == 3, n[0] > 0, (1...12).contains(n[1]), (1...31).contains(n[2]) else { return nil }
        guard let d = cal.date(from: DateComponents(year: n[0], month: n[1], day: n[2], hour: hora, minute: minuto, second: segundo)) else { return nil }
        // El 31 de febrero no es el 3 de marzo.
        return cal.component(.day, from: d) == n[2] ? d : nil
    }

    // ---------- Para mostrar ----------

    private static let es = Locale(identifier: "es_MX")

    static func hora(_ d: Date) -> String {
        let f = DateFormatter(); f.locale = Locale(identifier: "en_US"); f.dateFormat = "h:mm a"
        return f.string(from: d).lowercased().replacingOccurrences(of: "am", with: "a. m.").replacingOccurrences(of: "pm", with: "p. m.")
    }

    static func diaCorto(_ d: Date) -> String {
        let f = DateFormatter(); f.locale = es; f.dateFormat = "d MMM"
        return f.string(from: d).replacingOccurrences(of: ".", with: "")
    }

    static func diaLargo(_ d: Date) -> String {
        let f = DateFormatter(); f.locale = es; f.dateFormat = "EEEE d 'de' MMMM"
        return f.string(from: d).capitalizedPrimera
    }

    static func diaYHora(_ d: Date) -> String {
        let cal = calendario
        let dia: String
        if cal.isDateInToday(d) { dia = "Hoy" }
        else if cal.isDateInTomorrow(d) { dia = "Mañana" }
        else {
            let f = DateFormatter(); f.locale = es; f.dateFormat = "EEEE"
            dia = f.string(from: d).capitalizedPrimera + " " + diaCorto(d)
        }
        return "\(dia), \(hora(d))"
    }

    static func dinero(_ v: Double) -> String { v.formatted(.currency(code: "USD").locale(Locale(identifier: "en_US"))) }

    static func inicioDelDia(_ d: Date) -> Date { calendario.startOfDay(for: d) }

    static func dias(desde a: Date, hasta b: Date) -> Int {
        calendario.dateComponents([.day], from: inicioDelDia(a), to: inicioDelDia(b)).day ?? 0
    }
}

extension String {
    var capitalizedPrimera: String { prefix(1).uppercased() + dropFirst() }
}
