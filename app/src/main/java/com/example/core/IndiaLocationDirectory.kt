package com.example.core

/**
 * Represents a single district (or major city headquarters) within an Indian State or UT.
 */
data class IndianDistrictSpec(
    val name: String,
    val pinCode: String,
    val latitude: Double,
    val longitude: Double,
    val isMajorCity: Boolean = false,
    val aliases: List<String> = emptyList()
)

/**
 * Represents an official Indian State (28) or Union Territory (8) with its districts/cities.
 */
data class IndianStateOrUt(
    val name: String,
    val code: String,
    val isUnionTerritory: Boolean,
    val capital: String,
    val latitude: Double,
    val longitude: Double,
    val districts: List<IndianDistrictSpec>
)

internal fun d(
    name: String,
    pin: String,
    lat: Double,
    lon: Double,
    major: Boolean = false,
    aliases: List<String> = emptyList()
) = IndianDistrictSpec(
    name = name,
    pinCode = pin,
    latitude = lat,
    longitude = lon,
    isMajorCity = major,
    aliases = aliases
)

/**
 * Complete directory of all 28 Indian States and 8 Union Territories (36 total)
 * with official districts, headquarters PIN codes, coordinates, and searchable city aliases.
 */
object IndiaLocationDirectory {

    val statesAndUts: List<IndianStateOrUt> by lazy {
        (indiaStatesPart1 + indiaStatesPart2 + indiaUnionTerritories)
            .sortedBy { it.name.lowercase() }
    }

    val statesOnly: List<IndianStateOrUt> by lazy {
        statesAndUts.filter { !it.isUnionTerritory }
    }

    val unionTerritoriesOnly: List<IndianStateOrUt> by lazy {
        statesAndUts.filter { it.isUnionTerritory }
    }

    val allStateNames: List<String> by lazy {
        statesAndUts.map { it.name }
    }

    val allLocations: List<IndianCityCoord> by lazy {
        statesAndUts.flatMap { state ->
            state.districts.map { dist ->
                IndianCityCoord(
                    city = dist.name,
                    district = dist.name,
                    state = state.name,
                    pinCode = dist.pinCode,
                    latitude = dist.latitude,
                    longitude = dist.longitude
                )
            }
        }
    }

    /**
     * Quick-access major Indian legal hubs preserving legacy coordinates where used.
     */
    val majorCities: List<IndianCityCoord> by lazy {
        listOf(
            IndianCityCoord("Surat", "Surat", "Gujarat", "395001", 21.1702, 72.8311),
            IndianCityCoord("Ahmedabad", "Ahmedabad", "Gujarat", "380001", 23.0225, 72.5714),
            IndianCityCoord("Vadodara", "Vadodara", "Gujarat", "390001", 22.3072, 73.1812),
            IndianCityCoord("Rajkot", "Rajkot", "Gujarat", "360001", 22.3039, 70.8022),
            IndianCityCoord("Gandhinagar", "Gandhinagar", "Gujarat", "382010", 23.2156, 72.6369),
            IndianCityCoord("Mumbai", "Mumbai", "Maharashtra", "400001", 18.9388, 72.8354),
            IndianCityCoord("Pune", "Pune", "Maharashtra", "411001", 18.5204, 73.8567),
            IndianCityCoord("New Delhi", "New Delhi", "Delhi", "110001", 28.6139, 77.2090),
            IndianCityCoord("Bengaluru", "Bengaluru Urban", "Karnataka", "560001", 12.9716, 77.5946),
            IndianCityCoord("Jaipur", "Jaipur", "Rajasthan", "302001", 26.9124, 75.7873),
            IndianCityCoord("Hyderabad", "Hyderabad", "Telangana", "500001", 17.3850, 78.4867),
            IndianCityCoord("Chennai", "Chennai", "Tamil Nadu", "600001", 13.0827, 80.2707),
            IndianCityCoord("Kolkata", "Kolkata", "West Bengal", "700001", 22.5726, 88.3639)
        )
    }

    private val stateByNormalizedName: Map<String, IndianStateOrUt> by lazy {
        buildMap {
            statesAndUts.forEach { st ->
                put(normalize(st.name), st)
                put(normalize(st.code), st)
            }
            // Helpful aliases for common shorthand/legacy names
            findStateRaw("Delhi")?.let {
                put("nct of delhi", it)
                put("new delhi", it)
                put("delhi nct", it)
            }
            findStateRaw("Jammu and Kashmir")?.let {
                put("jammu & kashmir", it)
                put("j&k", it)
                put("jk", it)
            }
            findStateRaw("Andaman and Nicobar Islands")?.let {
                put("andaman & nicobar islands", it)
                put("andaman and nicobar", it)
                put("a&n islands", it)
            }
            findStateRaw("Dadra and Nagar Haveli and Daman and Diu")?.let {
                put("daman and diu", it)
                put("dadra and nagar haveli", it)
                put("dnhdd", it)
                put("dadra & nagar haveli and daman & diu", it)
            }
            findStateRaw("Odisha")?.let { put("orissa", it) }
            findStateRaw("Puducherry")?.let { put("pondicherry", it) }
            findStateRaw("Uttarakhand")?.let { put("uttaranchal", it) }
        }
    }

    private fun findStateRaw(name: String): IndianStateOrUt? =
        statesAndUts.firstOrNull { it.name.equals(name, ignoreCase = true) }

    fun normalize(value: String): String =
        value.trim().lowercase().replace(Regex("\\s+"), " ")

    fun findState(name: String): IndianStateOrUt? {
        if (name.isBlank()) return null
        return stateByNormalizedName[normalize(name)]
    }

    fun districtsForState(stateName: String): List<IndianCityCoord> {
        val state = findState(stateName) ?: return emptyList()
        return state.districts
            .sortedBy { it.name.lowercase() }
            .map { dist ->
                IndianCityCoord(
                    city = dist.name,
                    district = dist.name,
                    state = state.name,
                    pinCode = dist.pinCode,
                    latitude = dist.latitude,
                    longitude = dist.longitude
                )
            }
    }

    fun districtCountForState(stateName: String): Int =
        findState(stateName)?.districts?.size ?: 0

    fun totalDistrictCount(): Int =
        statesAndUts.sumOf { it.districts.size }

    fun isValidDistrictForState(stateName: String, districtOrCity: String): Boolean {
        val state = findState(stateName) ?: return false
        val target = normalize(districtOrCity)
        return state.districts.any { dist ->
            normalize(dist.name) == target || dist.aliases.any { normalize(it) == target }
        }
    }

    fun resolveLocation(cityOrDistrict: String, stateName: String): IndianCityCoord? {
        val cNorm = normalize(cityOrDistrict)
        val state = findState(stateName)

        if (state != null && cNorm.isNotEmpty()) {
            // 1. Exact district name or alias within the specified state
            val exactInState = state.districts.firstOrNull { dist ->
                normalize(dist.name) == cNorm || dist.aliases.any { normalize(it) == cNorm }
            }
            if (exactInState != null) {
                return IndianCityCoord(
                    city = exactInState.name,
                    district = exactInState.name,
                    state = state.name,
                    pinCode = exactInState.pinCode,
                    latitude = exactInState.latitude,
                    longitude = exactInState.longitude
                )
            }
            // 2. Partial match within the specified state
            val partialInState = state.districts.firstOrNull { dist ->
                normalize(dist.name).contains(cNorm) || cNorm.contains(normalize(dist.name))
            }
            if (partialInState != null) {
                return IndianCityCoord(
                    city = partialInState.name,
                    district = partialInState.name,
                    state = state.name,
                    pinCode = partialInState.pinCode,
                    latitude = partialInState.latitude,
                    longitude = partialInState.longitude
                )
            }
        }

        // 3. Exact match across major cities preset first (keeps legacy city names like Bengaluru, New Delhi)
        if (cNorm.isNotEmpty()) {
            val majorMatch = majorCities.firstOrNull {
                normalize(it.city) == cNorm || normalize(it.district) == cNorm
            }
            if (majorMatch != null) return majorMatch

            // 4. Exact district or alias match across all states/UTs
            for (st in statesAndUts) {
                val found = st.districts.firstOrNull { dist ->
                    normalize(dist.name) == cNorm || dist.aliases.any { normalize(it) == cNorm }
                }
                if (found != null) {
                    return IndianCityCoord(
                        city = found.name,
                        district = found.name,
                        state = st.name,
                        pinCode = found.pinCode,
                        latitude = found.latitude,
                        longitude = found.longitude
                    )
                }
            }
        }

        // 5. Fallback to state capital if state matched
        if (state != null) {
            val capitalDist = state.districts.firstOrNull {
                normalize(it.name) == normalize(state.capital) ||
                    it.aliases.any { alias -> normalize(alias) == normalize(state.capital) }
            }
            return IndianCityCoord(
                city = capitalDist?.name ?: state.capital,
                district = capitalDist?.name ?: state.capital,
                state = state.name,
                pinCode = capitalDist?.pinCode ?: state.districts.firstOrNull()?.pinCode.orEmpty(),
                latitude = capitalDist?.latitude ?: state.latitude,
                longitude = capitalDist?.longitude ?: state.longitude
            )
        }

        return null
    }

    fun resolveCoords(city: String, state: String): Pair<Double, Double> {
        val resolved = resolveLocation(city, state) ?: majorCities.first()
        return resolved.latitude to resolved.longitude
    }

    fun filterStates(query: String, onlyFilter: StateFilterMode = StateFilterMode.ALL): List<IndianStateOrUt> {
        val base = when (onlyFilter) {
            StateFilterMode.ALL -> statesAndUts
            StateFilterMode.STATES_ONLY -> statesOnly
            StateFilterMode.UTS_ONLY -> unionTerritoriesOnly
        }
        val q = normalize(query)
        if (q.isEmpty()) return base
        return base.filter { st ->
            normalize(st.name).contains(q) ||
                normalize(st.code).contains(q) ||
                normalize(st.capital).contains(q) ||
                st.districts.any { dist ->
                    normalize(dist.name).contains(q) ||
                        dist.aliases.any { normalize(it).contains(q) } ||
                        dist.pinCode.startsWith(q)
                }
        }
    }

    fun searchLocations(
        query: String,
        stateFilter: String? = null,
        limit: Int = 60
    ): List<IndianCityCoord> {
        val q = normalize(query)
        val scopedStates = if (!stateFilter.isNullOrBlank()) {
            listOfNotNull(findState(stateFilter))
        } else {
            statesAndUts
        }

        if (q.isEmpty()) {
            return if (!stateFilter.isNullOrBlank()) {
                districtsForState(stateFilter).take(limit)
            } else {
                majorCities.take(limit)
            }
        }

        val exactMatches = mutableListOf<IndianCityCoord>()
        val prefixMatches = mutableListOf<IndianCityCoord>()
        val containsMatches = mutableListOf<IndianCityCoord>()

        for (st in scopedStates) {
            val stNorm = normalize(st.name)
            val stMatches = stNorm.contains(q)
            for (dist in st.districts) {
                val dNorm = normalize(dist.name)
                val aliasMatch = dist.aliases.any { normalize(it).contains(q) }
                val aliasPrefix = dist.aliases.any { normalize(it).startsWith(q) }
                val pinMatch = dist.pinCode.contains(q)
                if (dNorm == q || dist.aliases.any { normalize(it) == q } || dist.pinCode == q) {
                    exactMatches.add(
                        IndianCityCoord(dist.name, dist.name, st.name, dist.pinCode, dist.latitude, dist.longitude)
                    )
                } else if (dNorm.startsWith(q) || aliasPrefix || dist.pinCode.startsWith(q)) {
                    prefixMatches.add(
                        IndianCityCoord(dist.name, dist.name, st.name, dist.pinCode, dist.latitude, dist.longitude)
                    )
                } else if (dNorm.contains(q) || aliasMatch || pinMatch || stMatches) {
                    containsMatches.add(
                        IndianCityCoord(dist.name, dist.name, st.name, dist.pinCode, dist.latitude, dist.longitude)
                    )
                }
            }
        }

        return (exactMatches + prefixMatches + containsMatches)
            .distinctBy { "${normalize(it.state)}|${normalize(it.city)}" }
            .take(limit)
    }

    fun nearestLocation(latitude: Double, longitude: Double): IndianCityCoord {
        return allLocations.minByOrNull { loc ->
            IndiaLegalDirectoryData.calculateDistanceKm(latitude, longitude, loc.latitude, loc.longitude)
        } ?: majorCities.first()
    }
}

enum class StateFilterMode(val label: String) {
    ALL("All (36)"),
    STATES_ONLY("States (28)"),
    UTS_ONLY("UTs (8)")
}
