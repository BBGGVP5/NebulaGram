import Foundation

/// "Any city or country" for inline time zones (Android `NebulaWorldZones`): every city of the
/// system IANA database ("reykjavik", "ho chi minh") and country names in English and Russian
/// ("japan", "япония"). Names come from the platform; a country spanning several zones
/// resolves to the zone of its capital or main business city.
public enum NebulaWorldZones {
    /// Region code and the zone people usually mean for that country.
    static let countries: [(String, String)] = [
        ("RU", "Europe/Moscow"), ("UA", "Europe/Kyiv"), ("BY", "Europe/Minsk"), ("KZ", "Asia/Almaty"), ("UZ", "Asia/Tashkent"),
        ("KG", "Asia/Bishkek"), ("TJ", "Asia/Dushanbe"), ("TM", "Asia/Ashgabat"), ("GE", "Asia/Tbilisi"), ("AM", "Asia/Yerevan"),
        ("AZ", "Asia/Baku"), ("MD", "Europe/Chisinau"), ("LV", "Europe/Riga"), ("LT", "Europe/Vilnius"), ("EE", "Europe/Tallinn"),
        ("FI", "Europe/Helsinki"), ("SE", "Europe/Stockholm"), ("NO", "Europe/Oslo"), ("DK", "Europe/Copenhagen"), ("IS", "Atlantic/Reykjavik"),
        ("GB", "Europe/London"), ("IE", "Europe/Dublin"), ("FR", "Europe/Paris"), ("DE", "Europe/Berlin"), ("NL", "Europe/Amsterdam"),
        ("BE", "Europe/Brussels"), ("LU", "Europe/Luxembourg"), ("CH", "Europe/Zurich"), ("AT", "Europe/Vienna"), ("IT", "Europe/Rome"),
        ("ES", "Europe/Madrid"), ("PT", "Europe/Lisbon"), ("PL", "Europe/Warsaw"), ("CZ", "Europe/Prague"), ("SK", "Europe/Bratislava"),
        ("HU", "Europe/Budapest"), ("RO", "Europe/Bucharest"), ("BG", "Europe/Sofia"), ("GR", "Europe/Athens"), ("RS", "Europe/Belgrade"),
        ("HR", "Europe/Zagreb"), ("SI", "Europe/Ljubljana"), ("BA", "Europe/Sarajevo"), ("ME", "Europe/Podgorica"), ("MK", "Europe/Skopje"),
        ("AL", "Europe/Tirane"), ("CY", "Asia/Nicosia"), ("MT", "Europe/Malta"), ("TR", "Europe/Istanbul"), ("IL", "Asia/Jerusalem"),
        ("AE", "Asia/Dubai"), ("SA", "Asia/Riyadh"), ("QA", "Asia/Qatar"), ("KW", "Asia/Kuwait"), ("BH", "Asia/Bahrain"),
        ("OM", "Asia/Muscat"), ("IR", "Asia/Tehran"), ("IQ", "Asia/Baghdad"), ("JO", "Asia/Amman"), ("LB", "Asia/Beirut"),
        ("SY", "Asia/Damascus"), ("EG", "Africa/Cairo"), ("MA", "Africa/Casablanca"), ("TN", "Africa/Tunis"), ("DZ", "Africa/Algiers"),
        ("NG", "Africa/Lagos"), ("KE", "Africa/Nairobi"), ("ET", "Africa/Addis_Ababa"), ("ZA", "Africa/Johannesburg"), ("IN", "Asia/Kolkata"),
        ("PK", "Asia/Karachi"), ("BD", "Asia/Dhaka"), ("LK", "Asia/Colombo"), ("NP", "Asia/Kathmandu"), ("AF", "Asia/Kabul"),
        ("MN", "Asia/Ulaanbaatar"), ("CN", "Asia/Shanghai"), ("HK", "Asia/Hong_Kong"), ("TW", "Asia/Taipei"), ("JP", "Asia/Tokyo"),
        ("KR", "Asia/Seoul"), ("TH", "Asia/Bangkok"), ("VN", "Asia/Ho_Chi_Minh"), ("KH", "Asia/Phnom_Penh"), ("LA", "Asia/Vientiane"),
        ("MM", "Asia/Yangon"), ("MY", "Asia/Kuala_Lumpur"), ("SG", "Asia/Singapore"), ("ID", "Asia/Jakarta"), ("PH", "Asia/Manila"),
        ("AU", "Australia/Sydney"), ("NZ", "Pacific/Auckland"), ("US", "America/New_York"), ("CA", "America/Toronto"), ("MX", "America/Mexico_City"),
        ("CU", "America/Havana"), ("BR", "America/Sao_Paulo"), ("AR", "America/Argentina/Buenos_Aires"), ("CL", "America/Santiago"), ("CO", "America/Bogota"),
        ("PE", "America/Lima"), ("VE", "America/Caracas"), ("EC", "America/Guayaquil"), ("UY", "America/Montevideo"), ("PY", "America/Asuncion"),
        ("BO", "America/La_Paz"),
    ]
    /// Everyday names the locale database spells differently.
    static let aliases: [String: String] = [
        "usa": "US", "сша": "US", "америка": "US", "uae": "AE", "оаэ": "AE", "эмираты": "AE", "britain": "GB", "england": "GB",
        "англия": "GB", "великобритания": "GB", "uk": "GB", "holland": "NL", "голландия": "NL", "корея": "KR", "south korea": "KR",
        "czechia": "CZ", "чехия": "CZ", "белоруссия": "BY", "киргизия": "KG", "молдова": "MD", "turkey": "TR", "турция": "TR",
    ]

    static func normalized(_ name: String) -> String {
        name.trimmingCharacters(in: .whitespaces).lowercased().replacingOccurrences(of: "ё", with: "е")
            .replacingOccurrences(of: #"\s+"#, with: " ", options: .regularExpression)
    }

    private static let names: [String: String] = {
        var map: [String: String] = [:]
        for id in TimeZone.knownTimeZoneIdentifiers {
            guard let slash = id.lastIndex(of: "/"), !id.hasPrefix("Etc/"), !id.hasPrefix("SystemV/") else { continue }
            let city = normalized(id[id.index(after: slash)...].replacingOccurrences(of: "_", with: " "))
            if city.count >= 3 && map[city] == nil { map[city] = id }
        }
        var byCode: [String: String] = [:]
        let languages = [Locale(identifier: "en_US"), Locale(identifier: "ru_RU")]
        for (code, zone) in countries {
            byCode[code] = zone
            for language in languages {
                if let shown = language.localizedString(forRegionCode: code), !shown.isEmpty, shown != code {
                    map[normalized(shown)] = zone
                }
            }
        }
        for (alias, code) in aliases { if let zone = byCode[code] { map[alias] = zone } }
        return map
    }()

    /// The zone identifier for a city or country name, or nil.
    public static func find(_ name: String) -> String? {
        let key = normalized(name)
        guard (2...40).contains(key.count) else { return nil }
        return names[key]
    }
}
