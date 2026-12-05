import Foundation

/// Time zones by any city in the IANA database ("reykjavik", "ho chi minh") and by country name
/// in English or Russian ("japan", "япония"). Parity with Android `NebulaWorldZones`.
public enum NebulaWorldZones {
    private static let countries: [(String, String)] = [
        ("RU", "Europe/Moscow"), ("UA", "Europe/Kyiv"), ("BY", "Europe/Minsk"), ("KZ", "Asia/Almaty"),
        ("UZ", "Asia/Tashkent"), ("KG", "Asia/Bishkek"), ("TJ", "Asia/Dushanbe"), ("TM", "Asia/Ashgabat"),
        ("GE", "Asia/Tbilisi"), ("AM", "Asia/Yerevan"), ("AZ", "Asia/Baku"), ("MD", "Europe/Chisinau"),
        ("LV", "Europe/Riga"), ("LT", "Europe/Vilnius"), ("EE", "Europe/Tallinn"), ("FI", "Europe/Helsinki"),
        ("SE", "Europe/Stockholm"), ("NO", "Europe/Oslo"), ("DK", "Europe/Copenhagen"), ("IS", "Atlantic/Reykjavik"),
        ("GB", "Europe/London"), ("IE", "Europe/Dublin"), ("FR", "Europe/Paris"), ("DE", "Europe/Berlin"),
        ("NL", "Europe/Amsterdam"), ("BE", "Europe/Brussels"), ("LU", "Europe/Luxembourg"), ("CH", "Europe/Zurich"),
        ("AT", "Europe/Vienna"), ("IT", "Europe/Rome"), ("ES", "Europe/Madrid"), ("PT", "Europe/Lisbon"),
        ("PL", "Europe/Warsaw"), ("CZ", "Europe/Prague"), ("SK", "Europe/Bratislava"), ("HU", "Europe/Budapest"),
        ("RO", "Europe/Bucharest"), ("BG", "Europe/Sofia"), ("GR", "Europe/Athens"), ("RS", "Europe/Belgrade"),
        ("HR", "Europe/Zagreb"), ("SI", "Europe/Ljubljana"), ("BA", "Europe/Sarajevo"), ("ME", "Europe/Podgorica"),
        ("MK", "Europe/Skopje"), ("AL", "Europe/Tirane"), ("CY", "Asia/Nicosia"), ("MT", "Europe/Malta"),
        ("TR", "Europe/Istanbul"), ("IL", "Asia/Jerusalem"), ("AE", "Asia/Dubai"), ("SA", "Asia/Riyadh"),
        ("QA", "Asia/Qatar"), ("KW", "Asia/Kuwait"), ("BH", "Asia/Bahrain"), ("OM", "Asia/Muscat"),
        ("IR", "Asia/Tehran"), ("IQ", "Asia/Baghdad"), ("JO", "Asia/Amman"), ("LB", "Asia/Beirut"),
        ("SY", "Asia/Damascus"), ("EG", "Africa/Cairo"), ("MA", "Africa/Casablanca"), ("TN", "Africa/Tunis"),
        ("DZ", "Africa/Algiers"), ("NG", "Africa/Lagos"), ("KE", "Africa/Nairobi"), ("ET", "Africa/Addis_Ababa"),
        ("ZA", "Africa/Johannesburg"), ("IN", "Asia/Kolkata"), ("PK", "Asia/Karachi"), ("BD", "Asia/Dhaka"),
        ("LK", "Asia/Colombo"), ("NP", "Asia/Kathmandu"), ("AF", "Asia/Kabul"), ("MN", "Asia/Ulaanbaatar"),
        ("CN", "Asia/Shanghai"), ("HK", "Asia/Hong_Kong"), ("TW", "Asia/Taipei"), ("JP", "Asia/Tokyo"),
        ("KR", "Asia/Seoul"), ("TH", "Asia/Bangkok"), ("VN", "Asia/Ho_Chi_Minh"), ("KH", "Asia/Phnom_Penh"),
        ("LA", "Asia/Vientiane"), ("MM", "Asia/Yangon"), ("MY", "Asia/Kuala_Lumpur"), ("SG", "Asia/Singapore"),
        ("ID", "Asia/Jakarta"), ("PH", "Asia/Manila"), ("AU", "Australia/Sydney"), ("NZ", "Pacific/Auckland"),
        ("US", "America/New_York"), ("CA", "America/Toronto"), ("MX", "America/Mexico_City"), ("CU", "America/Havana"),
        ("BR", "America/Sao_Paulo"), ("AR", "America/Argentina/Buenos_Aires"), ("CL", "America/Santiago"),
        ("CO", "America/Bogota"), ("PE", "America/Lima"), ("VE", "America/Caracas"), ("EC", "America/Guayaquil"),
        ("UY", "America/Montevideo"), ("PY", "America/Asuncion"), ("BO", "America/La_Paz")
    ]

    private static let aliases: [(String, String)] = [
        ("usa", "US"), ("сша", "US"), ("америка", "US"), ("uae", "AE"), ("оаэ", "AE"), ("эмираты", "AE"),
        ("britain", "GB"), ("england", "GB"), ("англия", "GB"), ("великобритания", "GB"),
        ("holland", "NL"), ("голландия", "NL"), ("корея", "KR"), ("south korea", "KR"),
        ("czechia", "CZ"), ("чехия", "CZ"), ("белоруссия", "BY"), ("киргизия", "KG"), ("молдова", "MD")
    ]

    private static let names: [String: String] = {
        var map: [String: String] = [:]
        for id in TimeZone.knownTimeZoneIdentifiers {
            guard !id.hasPrefix("Etc/"), !id.hasPrefix("SystemV/"), let slash = id.lastIndex(of: "/") else { continue }
            let city = id[id.index(after: slash)...].replacingOccurrences(of: "_", with: " ").lowercased()
            if city.count >= 3 && map[city] == nil { map[city] = id }
        }
        var byCode: [String: String] = [:]
        let locales = [Locale(identifier: "en"), Locale(identifier: "ru")]
        for (code, zone) in countries {
            byCode[code] = zone
            for locale in locales {
                if let shown = locale.localizedString(forRegionCode: code), !shown.isEmpty, shown != code {
                    map[shown.lowercased().replacingOccurrences(of: "ё", with: "е")] = zone
                }
            }
        }
        for (alias, code) in aliases {
            if let zone = byCode[code] { map[alias] = zone }
        }
        return map
    }()

    /// The IANA zone ID for a city or country name, or nil.
    public static func find(_ name: String) -> String? {
        let trimmed = name.trimmingCharacters(in: .whitespacesAndNewlines)
        guard trimmed.count >= 2, trimmed.count <= 40 else { return nil }
        let normalized = trimmed.lowercased().replacingOccurrences(of: "ё", with: "е")
        return names[normalized]
    }
}
