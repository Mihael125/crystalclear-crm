import Foundation

/// Fechas en el mismo formato de texto que usa la app de Android (java.time):
/// fecha y hora "2026-12-22T18:00" (a veces con segundos y fracción) y fecha "2026-12-22".
enum Fechas {
    static let calendario: Calendar = {
        var c = Calendar(identifier: .gregorian)
        c.locale = Locale(identifier: "es_MX")
        c.firstWeekday = 1
        return c
    }()

    private static func formato(_ f: String) -> DateFormatter {
        let d = DateFormatter()
        d.calendar = Calendar(identifier: .gregorian)
        d.locale = Locale(identifier: "en_US_POSIX")
        d.timeZone = .current
        d.dateFormat = f
        return d
    }

    private static let fechaHoraEscritura = formato("yyyy-MM-dd'T'HH:mm:ss")
    private static let lecturas = [
        formato("yyyy-MM-dd'T'HH:mm:ss.SSSSSSSSS"), formato("yyyy-MM-dd'T'HH:mm:ss.SSSSSS"),
        formato("yyyy-MM-dd'T'HH:mm:ss.SSS"), formato("yyyy-MM-dd'T'HH:mm:ss"), formato("yyyy-MM-dd'T'HH:mm"),
    ]
    private static let soloFecha = formato("yyyy-MM-dd")

    static func texto(_ d: Date) -> String { fechaHoraEscritura.string(from: d) }
    static func textoDia(_ d: Date) -> String { soloFecha.string(from: d) }

    static func leer(_ s: String?) -> Date? {
        guard let s, !s.isEmpty else { return nil }
        for f in lecturas { if let d = f.date(from: s) { return d } }
        return nil
    }
    static func leerDia(_ s: String?) -> Date? {
        guard let s, !s.isEmpty else { return nil }
        return soloFecha.date(from: String(s.prefix(10)))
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
