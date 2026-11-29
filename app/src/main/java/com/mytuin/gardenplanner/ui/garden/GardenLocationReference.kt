package com.mytuin.gardenplanner.ui.garden

import com.mytuin.gardenplanner.domain.vocabulary.Hemisphere
import java.time.Instant
import java.time.ZoneId
import java.time.ZoneOffset

/**
 * Curated offline-first geographic reference helpers for garden creation &
 * location editing so users get clear dropdown choices instead of guessing
 * ISO country codes, region terms, or IANA timezone formats.
 */
object GardenLocationReference {
    private val curRegionsByCountry: Map<String, List<String>> =
        mapOf(
            "AU" to
                listOf(
                    "Australian Capital Territory",
                    "New South Wales",
                    "Northern Territory",
                    "Queensland",
                    "South Australia",
                    "Tasmania",
                    "Victoria",
                    "Western Australia",
                ),
            "BE" to listOf("Brussels", "Flanders", "Wallonia"),
            "CA" to
                listOf(
                    "Alberta",
                    "British Columbia",
                    "Manitoba",
                    "New Brunswick",
                    "Newfoundland and Labrador",
                    "Northwest Territories",
                    "Nova Scotia",
                    "Nunavut",
                    "Ontario",
                    "Prince Edward Island",
                    "Quebec",
                    "Saskatchewan",
                    "Yukon",
                ),
            "DE" to
                listOf(
                    "Baden-Württemberg",
                    "Bavaria",
                    "Berlin",
                    "Brandenburg",
                    "Bremen",
                    "Hamburg",
                    "Hesse",
                    "Lower Saxony",
                    "Mecklenburg-Vorpommern",
                    "North Rhine-Westphalia",
                    "Rhineland-Palatinate",
                    "Saarland",
                    "Saxony",
                    "Saxony-Anhalt",
                    "Schleswig-Holstein",
                    "Thuringia",
                ),
            "ES" to
                listOf(
                    "Andalusia",
                    "Aragon",
                    "Asturias",
                    "Balearic Islands",
                    "Basque Country",
                    "Canary Islands",
                    "Cantabria",
                    "Castile and León",
                    "Castilla-La Mancha",
                    "Catalonia",
                    "Extremadura",
                    "Galicia",
                    "La Rioja",
                    "Madrid",
                    "Murcia",
                    "Navarre",
                    "Valencia",
                ),
            "FR" to
                listOf(
                    "Auvergne-Rhône-Alpes",
                    "Bourgogne-Franche-Comté",
                    "Brittany",
                    "Centre-Val de Loire",
                    "Corsica",
                    "Grand Est",
                    "Hauts-de-France",
                    "Île-de-France",
                    "Normandy",
                    "Nouvelle-Aquitaine",
                    "Occitanie",
                    "Pays de la Loire",
                    "Provence-Alpes-Côte d'Azur",
                ),
            "GB" to
                listOf(
                    "England - East Midlands",
                    "England - East of England",
                    "England - London",
                    "England - North East",
                    "England - North West",
                    "England - South East",
                    "England - South West",
                    "England - West Midlands",
                    "England - Yorkshire and the Humber",
                    "Northern Ireland",
                    "Scotland",
                    "Wales",
                ),
            "IE" to listOf("Connacht", "Leinster", "Munster", "Ulster"),
            "IN" to
                listOf(
                    "Andhra Pradesh",
                    "Assam",
                    "Bihar",
                    "Delhi",
                    "Gujarat",
                    "Haryana",
                    "Himachal Pradesh",
                    "Karnataka",
                    "Kerala",
                    "Madhya Pradesh",
                    "Maharashtra",
                    "Odisha",
                    "Punjab",
                    "Rajasthan",
                    "Tamil Nadu",
                    "Telangana",
                    "Uttar Pradesh",
                    "Uttarakhand",
                    "West Bengal",
                ),
            "IT" to
                listOf(
                    "Abruzzo",
                    "Basilicata",
                    "Calabria",
                    "Campania",
                    "Emilia-Romagna",
                    "Friuli-Venezia Giulia",
                    "Lazio",
                    "Liguria",
                    "Lombardy",
                    "Marche",
                    "Molise",
                    "Piedmont",
                    "Puglia",
                    "Sardinia",
                    "Sicily",
                    "Tuscany",
                    "Trentino-South Tyrol",
                    "Umbria",
                    "Veneto",
                ),
            "NL" to
                listOf(
                    "Drenthe",
                    "Flevoland",
                    "Friesland",
                    "Gelderland",
                    "Groningen",
                    "Limburg",
                    "North Brabant",
                    "North Holland",
                    "Overijssel",
                    "South Holland",
                    "Utrecht",
                    "Zeeland",
                ),
            "NZ" to
                listOf(
                    "Auckland",
                    "Bay of Plenty",
                    "Canterbury",
                    "Gisborne",
                    "Hawke's Bay",
                    "Manawatū-Whanganui",
                    "Marlborough",
                    "Nelson",
                    "Northland",
                    "Otago",
                    "Southland",
                    "Taranaki",
                    "Tasman",
                    "Waikato",
                    "Wellington",
                    "West Coast",
                ),
            "US" to
                listOf(
                    "Alabama",
                    "Alaska",
                    "Arizona",
                    "Arkansas",
                    "California",
                    "Colorado",
                    "Connecticut",
                    "Delaware",
                    "District of Columbia",
                    "Florida",
                    "Georgia",
                    "Hawaii",
                    "Idaho",
                    "Illinois",
                    "Indiana",
                    "Iowa",
                    "Kansas",
                    "Kentucky",
                    "Louisiana",
                    "Maine",
                    "Maryland",
                    "Massachusetts",
                    "Michigan",
                    "Minnesota",
                    "Mississippi",
                    "Missouri",
                    "Montana",
                    "Nebraska",
                    "Nevada",
                    "New Hampshire",
                    "New Jersey",
                    "New Mexico",
                    "New York",
                    "North Carolina",
                    "North Dakota",
                    "Ohio",
                    "Oklahoma",
                    "Oregon",
                    "Pennsylvania",
                    "Rhode Island",
                    "South Carolina",
                    "South Dakota",
                    "Tennessee",
                    "Texas",
                    "Utah",
                    "Vermont",
                    "Virginia",
                    "Washington",
                    "West Virginia",
                    "Wisconsin",
                    "Wyoming",
                ),
            "ZA" to
                listOf(
                    "Eastern Cape",
                    "Free State",
                    "Gauteng",
                    "KwaZulu-Natal",
                    "Limpopo",
                    "Mpumalanga",
                    "North West",
                    "Northern Cape",
                    "Western Cape",
                ),
        )

    private val preferredZonesByCountry: Map<String, List<String>> =
        mapOf(
            "AR" to listOf("America/Argentina/Buenos_Aires", "America/Argentina/Cordoba", "America/Argentina/Mendoza"),
            "AT" to listOf("Europe/Vienna"),
            "AU" to
                listOf(
                    "Australia/Sydney",
                    "Australia/Melbourne",
                    "Australia/Brisbane",
                    "Australia/Perth",
                    "Australia/Adelaide",
                    "Australia/Hobart",
                    "Australia/Darwin",
                ),
            "BE" to listOf("Europe/Brussels"),
            "BR" to listOf("America/Sao_Paulo", "America/Manaus", "America/Recife"),
            "CA" to
                listOf(
                    "America/Toronto",
                    "America/Vancouver",
                    "America/Edmonton",
                    "America/Winnipeg",
                    "America/Halifax",
                    "America/St_Johns",
                ),
            "CH" to listOf("Europe/Zurich"),
            "CL" to listOf("America/Santiago"),
            "CN" to listOf("Asia/Shanghai"),
            "DE" to listOf("Europe/Berlin"),
            "DK" to listOf("Europe/Copenhagen"),
            "ES" to listOf("Europe/Madrid", "Atlantic/Canary"),
            "FI" to listOf("Europe/Helsinki"),
            "FR" to listOf("Europe/Paris"),
            "GB" to listOf("Europe/London"),
            "GR" to listOf("Europe/Athens"),
            "IE" to listOf("Europe/Dublin"),
            "IN" to listOf("Asia/Kolkata"),
            "IT" to listOf("Europe/Rome"),
            "JP" to listOf("Asia/Tokyo"),
            "KR" to listOf("Asia/Seoul"),
            "MX" to listOf("America/Mexico_City", "America/Monterrey", "America/Tijuana"),
            "NL" to listOf("Europe/Amsterdam"),
            "NO" to listOf("Europe/Oslo"),
            "NZ" to listOf("Pacific/Auckland", "Pacific/Chatham"),
            "PL" to listOf("Europe/Warsaw"),
            "PT" to listOf("Europe/Lisbon", "Atlantic/Azores"),
            "SE" to listOf("Europe/Stockholm"),
            "SG" to listOf("Asia/Singapore"),
            "US" to
                listOf(
                    "America/New_York",
                    "America/Chicago",
                    "America/Denver",
                    "America/Phoenix",
                    "America/Los_Angeles",
                    "America/Anchorage",
                    "Pacific/Honolulu",
                ),
            "ZA" to listOf("Africa/Johannesburg"),
        )

    private val southernCountries: Set<String> =
        setOf(
            "AO",
            "AR",
            "AU",
            "BO",
            "BW",
            "CL",
            "FJ",
            "LS",
            "MG",
            "MU",
            "MW",
            "MZ",
            "NA",
            "NZ",
            "PE",
            "PG",
            "PY",
            "RE",
            "RW",
            "SB",
            "SZ",
            "TO",
            "TZ",
            "UY",
            "VU",
            "WS",
            "ZA",
            "ZM",
            "ZW",
        )

    private val equatorialCountries: Set<String> =
        setOf(
            "BN",
            "CG",
            "CD",
            "CO",
            "EC",
            "GA",
            "GH",
            "ID",
            "KE",
            "MY",
            "MV",
            "NG",
            "PA",
            "SG",
            "SL",
            "SR",
            "TH",
            "UG",
            "VE",
        )

    private val excludedZonePrefixes: Set<String> =
        setOf("Etc/", "SystemV/", "US/", "Canada/", "Brazil/", "Mexico/", "Chile/", "Australia/")

    fun regionsForCountry(countryCode: String?): List<String> {
        val normalized = countryCode?.trim()?.uppercase().orEmpty()
        return curRegionsByCountry[normalized].orEmpty()
    }

    fun defaultTimezoneForCountry(countryCode: String?): String? {
        val normalized = countryCode?.trim()?.uppercase().orEmpty()
        return preferredZonesByCountry[normalized]?.firstOrNull()
    }

    fun hemisphereForCountry(countryCode: String?): Hemisphere {
        val normalized = countryCode?.trim()?.uppercase().orEmpty()
        if (normalized.length != 2) return Hemisphere.UNKNOWN
        return when (normalized) {
            in southernCountries -> Hemisphere.SOUTHERN
            in equatorialCountries -> Hemisphere.EQUATORIAL
            else -> Hemisphere.NORTHERN
        }
    }

    fun timezoneOptions(countryCode: String?): List<String> {
        val preferred = preferredZonesByCountry[countryCode?.trim()?.uppercase().orEmpty()].orEmpty()
        val systemDefault = runCatching { ZoneId.systemDefault().id }.getOrNull()
        val allZones =
            ZoneId
                .getAvailableZoneIds()
                .asSequence()
                .filter { id -> id.contains('/') && excludedZonePrefixes.none { prefix -> id.startsWith(prefix) } }
                .sorted()
                .toList()
        val ordered = LinkedHashSet<String>(allZones.size + preferred.size + 1)
        preferred.forEach { if (it in allZones || runCatching { ZoneId.of(it) }.isSuccess) ordered += it }
        if (systemDefault != null && systemDefault.contains('/')) {
            ordered += systemDefault
        }
        ordered += allZones
        return ordered.toList()
    }

    fun formatTimezoneOption(zoneId: String): String {
        val offset =
            runCatching {
                val zone = ZoneId.of(zoneId)
                val off = zone.rules.getOffset(Instant.now())
                if (off == ZoneOffset.UTC) "UTC+00:00" else "UTC$off"
            }.getOrNull()
        return if (offset != null) "$zoneId ($offset)" else zoneId
    }
}
