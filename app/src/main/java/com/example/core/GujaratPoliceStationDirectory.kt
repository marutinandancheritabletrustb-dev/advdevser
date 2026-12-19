package com.example.core

import java.util.Locale

/**
 * Police station unit classification for Gujarat State Police (33 districts + 4 Commissionerates).
 */
enum class PoliceStationUnit(val label: String, val shortLabel: String) {
    CITY("City / Commissionerate", "City"),
    RURAL("District / Taluka", "Rural/Taluka"),
    MAHILA("Mahila (Women)", "Mahila"),
    CYBER("Cyber Crime", "Cyber"),
    SPECIAL("GIDC / Coastal / Traffic", "Special")
}

data class GujaratPoliceStation(
    val name: String,
    val district: String,
    val unit: PoliceStationUnit,
    val zoneOrSubDivision: String = ""
) {
    val storageValue: String
        get() = if (name.contains(district, ignoreCase = true)) name else "$name, $district"
}

/**
 * Offline district-wise Gujarat Police Station directory covering all 33 administrative districts
 * (exact district spellings aligned with IndiaStatesPart1.kt) and all 4 Police Commissionerates:
 * Ahmedabad City, Surat City, Vadodara City, and Rajkot City.
 *
 * Includes major City, Taluka/Rural, GIDC/Marine, Mahila, and Cyber Crime stations.
 * Newly notified stations or rural outposts can always be entered manually in the picker.
 */
object GujaratPoliceStationDirectory {

    private val districtAliases: Map<String, String> = mapOf(
        "amdavad" to "Ahmedabad",
        "ahmedabad city" to "Ahmedabad",
        "ahmedabad rural" to "Ahmedabad",
        "baroda" to "Vadodara",
        "vadodara city" to "Vadodara",
        "vadodara rural" to "Vadodara",
        "surat city" to "Surat",
        "surat rural" to "Surat",
        "rajkot city" to "Rajkot",
        "rajkot rural" to "Rajkot",
        "modasa" to "Aravalli",
        "palanpur" to "Banaskantha",
        "deesa" to "Banaskantha",
        "ankleshwar" to "Bharuch",
        "ahwa" to "Dang",
        "saputara" to "Dang",
        "dangs" to "Dang",
        "dwarka" to "Devbhumi Dwarka",
        "khambhalia" to "Devbhumi Dwarka",
        "devbhoomi dwarka" to "Devbhumi Dwarka",
        "veraval" to "Gir Somnath",
        "somnath" to "Gir Somnath",
        "nadiad" to "Kheda",
        "bhuj" to "Kutch",
        "kachchh" to "Kutch",
        "gandhidham" to "Kutch",
        "mundra" to "Kutch",
        "lunawada" to "Mahisagar",
        "mahesana" to "Mehsana",
        "rajpipla" to "Narmada",
        "kevadia" to "Narmada",
        "ekta nagar" to "Narmada",
        "bilimora" to "Navsari",
        "godhra" to "Panchmahal",
        "panchmahals" to "Panchmahal",
        "himatnagar" to "Sabarkantha",
        "himmatnagar" to "Sabarkantha",
        "vyara" to "Tapi",
        "vapi" to "Valsad",
        "chhota udepur" to "Chhota Udaipur",
        "vidyanagar" to "Anand"
    )

    private fun city(district: String, zone: String, vararg names: String) =
        names.map { GujaratPoliceStation(it, district, PoliceStationUnit.CITY, zone) }

    private fun rural(district: String, zone: String, vararg names: String) =
        names.map { GujaratPoliceStation(it, district, PoliceStationUnit.RURAL, zone) }

    private fun mahila(district: String, vararg names: String) =
        names.map { GujaratPoliceStation(it, district, PoliceStationUnit.MAHILA, "Women Cell") }

    private fun cyber(district: String, vararg names: String) =
        names.map { GujaratPoliceStation(it, district, PoliceStationUnit.CYBER, "Cyber Cell") }

    private fun special(district: String, zone: String, vararg names: String) =
        names.map { GujaratPoliceStation(it, district, PoliceStationUnit.SPECIAL, zone) }

    val allStations: List<GujaratPoliceStation> = buildList {
        // 1. Ahmedabad (Commissionerate + Rural)
        addAll(
            city(
                "Ahmedabad", "Ahmedabad City",
                "Navrangpura Police Station",
                "Ellisbridge Police Station",
                "Satellite Police Station",
                "Vastrapur Police Station",
                "Sola High Court Police Station",
                "Ghatlodia Police Station",
                "Naranpura Police Station",
                "Vadaj Police Station",
                "Sabarmati Police Station",
                "Ranip Police Station",
                "Chandkheda Police Station",
                "Shahibaug Police Station",
                "Madhupura Police Station",
                "Kalupur Police Station",
                "Dariapur Police Station",
                "Karanj Police Station",
                "Gaekwad Haveli Police Station",
                "Khadia Police Station",
                "Gomtipur Police Station",
                "Rakhial Police Station",
                "Bapunagar Police Station",
                "Amraiwadi Police Station",
                "Odhav Police Station",
                "Nikol Police Station",
                "Naroda Police Station",
                "Ramol Police Station",
                "Krishnanagar Police Station",
                "Meghaninagar Police Station",
                "Sardarnagar Police Station",
                "Maninagar Police Station",
                "Khokhra Police Station",
                "Isanpur Police Station",
                "Vatva Police Station",
                "Narol Police Station",
                "Danilimda Police Station",
                "Kagdapith Police Station",
                "Paldi Police Station",
                "Vasna Police Station",
                "Vejalpur Police Station",
                "Sarkhej Police Station",
                "Anandnagar Police Station",
                "Bopal Police Station",
                "Riverfront East Police Station",
                "Riverfront West Police Station",
                "DCB (Crime Branch) Ahmedabad",
                "EOW Ahmedabad City"
            )
        )
        addAll(
            rural(
                "Ahmedabad", "Ahmedabad Rural",
                "Sanand Police Station",
                "Dholka Town Police Station",
                "Dholka Rural Police Station",
                "Bavla Police Station",
                "Viramgam Town Police Station",
                "Viramgam Rural Police Station",
                "Dhandhuka Police Station",
                "Mandal Police Station",
                "Detroj Police Station",
                "Changodar Police Station",
                "Aslali Police Station",
                "Kanbha Police Station",
                "Vivekanandnagar Police Station",
                "Koth Police Station",
                "Dholera Police Station"
            )
        )
        addAll(special("Ahmedabad", "GIDC", "Vatva GIDC Police Station", "Sanand GIDC Police Station"))
        addAll(mahila("Ahmedabad", "Mahila Police Station (East)", "Mahila Police Station (West)", "Mahila Police Station (Rural)"))
        addAll(cyber("Ahmedabad", "Cyber Crime Police Station (City)", "Cyber Crime Police Station (Rural)"))

        // 2. Amreli
        addAll(
            rural(
                "Amreli", "Amreli District",
                "Amreli City Police Station",
                "Amreli Taluka Police Station",
                "Babra Police Station",
                "Bagasara Police Station",
                "Dhari Police Station",
                "Jafrabad Town Police Station",
                "Jafrabad Marine Police Station",
                "Khambha Police Station",
                "Kunkavav Police Station",
                "Lathi Police Station",
                "Lilia Police Station",
                "Rajula Police Station",
                "Savarkundla Town Police Station",
                "Savarkundla Rural Police Station",
                "Damnagar Police Station",
                "Chalala Police Station"
            )
        )
        addAll(mahila("Amreli", "Mahila Police Station Amreli"))
        addAll(cyber("Amreli", "Cyber Crime Police Station Amreli"))

        // 3. Anand
        addAll(
            rural(
                "Anand", "Anand District",
                "Anand Town Police Station",
                "Anand Rural Police Station",
                "Vidyanagar Police Station",
                "Anklav Police Station",
                "Borsad Town Police Station",
                "Borsad Rural Police Station",
                "Khambhat City Police Station",
                "Khambhat Rural Police Station",
                "Petlad Town Police Station",
                "Petlad Rural Police Station",
                "Sojitra Police Station",
                "Tarapur Police Station",
                "Umreth Police Station",
                "Vasad Police Station",
                "Bhalej Police Station"
            )
        )
        addAll(mahila("Anand", "Mahila Police Station Anand"))
        addAll(cyber("Anand", "Cyber Crime Police Station Anand"))

        // 4. Aravalli
        addAll(
            rural(
                "Aravalli", "Aravalli District",
                "Modasa Town Police Station",
                "Modasa Rural Police Station",
                "Bayad Police Station",
                "Bhiloda Police Station",
                "Dhansura Police Station",
                "Malpur Police Station",
                "Meghraj Police Station",
                "Shamlaji Police Station",
                "Ambaliyara Police Station"
            )
        )
        addAll(mahila("Aravalli", "Mahila Police Station Aravalli (Modasa)"))
        addAll(cyber("Aravalli", "Cyber Crime Police Station Aravalli"))

        // 5. Banaskantha
        addAll(
            rural(
                "Banaskantha", "Banaskantha District",
                "Palanpur City East Police Station",
                "Palanpur City West Police Station",
                "Palanpur Taluka Police Station",
                "Deesa North Police Station",
                "Deesa South Police Station",
                "Deesa Rural Police Station",
                "Ambaji Police Station",
                "Amirgadh Police Station",
                "Bhabhar Police Station",
                "Danta Police Station",
                "Dantiwada Police Station",
                "Dhanera Police Station",
                "Deodar Police Station",
                "Kankrej (Shihori) Police Station",
                "Lakhani Police Station",
                "Suigam Police Station",
                "Tharad Police Station",
                "Vadgam Police Station",
                "Vav Police Station",
                "Chhapi Police Station"
            )
        )
        addAll(mahila("Banaskantha", "Mahila Police Station Palanpur"))
        addAll(cyber("Banaskantha", "Cyber Crime Police Station Banaskantha"))

        // 6. Bharuch
        addAll(
            rural(
                "Bharuch", "Bharuch District",
                "Bharuch A-Division Police Station",
                "Bharuch B-Division Police Station",
                "Bharuch C-Division Police Station",
                "Bharuch Taluka Police Station",
                "Ankleshwar City Police Station",
                "Ankleshwar Rural Police Station",
                "Amod Police Station",
                "Dahej Police Station",
                "Hansot Police Station",
                "Jambusar Police Station",
                "Jhagadia Police Station",
                "Netrang Police Station",
                "Vagra Police Station",
                "Valia Police Station",
                "Palej Police Station"
            )
        )
        addAll(special("Bharuch", "GIDC/Marine", "Ankleshwar GIDC Police Station", "Dahej Marine Police Station", "Panoli Police Station"))
        addAll(mahila("Bharuch", "Mahila Police Station Bharuch"))
        addAll(cyber("Bharuch", "Cyber Crime Police Station Bharuch"))

        // 7. Bhavnagar
        addAll(
            rural(
                "Bhavnagar", "Bhavnagar District",
                "A-Division Police Station Bhavnagar",
                "B-Division Police Station Bhavnagar",
                "C-Division Police Station Bhavnagar",
                "D-Division (Bortalav) Police Station",
                "Nilambaug Police Station",
                "Ghogha Road Police Station",
                "Bharatnagar Police Station",
                "Gangajaliya Police Station",
                "Ghogha Police Station",
                "Gariyadhar Police Station",
                "Jesar Police Station",
                "Mahuva Town Police Station",
                "Palitana Town Police Station",
                "Palitana Rural Police Station",
                "Sihor Police Station",
                "Talaja Police Station",
                "Umrala Police Station",
                "Vallabhipur Police Station",
                "Alang Marine Police Station",
                "Vartej Police Station"
            )
        )
        addAll(mahila("Bhavnagar", "Mahila Police Station Bhavnagar"))
        addAll(cyber("Bhavnagar", "Cyber Crime Police Station Bhavnagar"))

        // 8. Botad
        addAll(
            rural(
                "Botad", "Botad District",
                "Botad Town Police Station",
                "Botad Rural Police Station",
                "Barvala Police Station",
                "Gadhada Police Station",
                "Ranpur Police Station",
                "Dhasa Police Station",
                "Paliyad Police Station"
            )
        )
        addAll(mahila("Botad", "Mahila Police Station Botad"))
        addAll(cyber("Botad", "Cyber Crime Police Station Botad"))

        // 9. Chhota Udaipur
        addAll(
            rural(
                "Chhota Udaipur", "Chhota Udaipur District",
                "Chhota Udaipur Police Station",
                "Bodeli Police Station",
                "Jetpur Pavi Police Station",
                "Kavant Police Station",
                "Naswadi Police Station",
                "Sankheda Police Station",
                "Rangpur Police Station"
            )
        )
        addAll(mahila("Chhota Udaipur", "Mahila Police Station Chhota Udaipur"))
        addAll(cyber("Chhota Udaipur", "Cyber Crime Police Station Chhota Udaipur"))

        // 10. Dahod
        addAll(
            rural(
                "Dahod", "Dahod District",
                "Dahod Town Police Station",
                "Dahod Rural Police Station",
                "Devgadh Baria Police Station",
                "Dhanpur Police Station",
                "Fatepura Police Station",
                "Garbada Police Station",
                "Jhalod Police Station",
                "Limkheda Police Station",
                "Sanjeli Police Station",
                "Singvad Police Station",
                "Limdi Police Station"
            )
        )
        addAll(mahila("Dahod", "Mahila Police Station Dahod"))
        addAll(cyber("Dahod", "Cyber Crime Police Station Dahod"))

        // 11. Dang
        addAll(
            rural(
                "Dang", "Dang District",
                "Ahwa Police Station",
                "Saputara Police Station",
                "Subir Police Station",
                "Waghai Police Station"
            )
        )
        addAll(mahila("Dang", "Mahila Police Station Ahwa"))
        addAll(cyber("Dang", "Cyber Crime Police Station Dang"))

        // 12. Devbhumi Dwarka
        addAll(
            rural(
                "Devbhumi Dwarka", "Devbhumi Dwarka District",
                "Khambhalia Police Station",
                "Dwarka Police Station",
                "Bhanvad Police Station",
                "Kalyanpur Police Station",
                "Mithapur Police Station",
                "Okha Marine Police Station",
                "Salaya Marine Police Station",
                "Vadinar Marine Police Station"
            )
        )
        addAll(mahila("Devbhumi Dwarka", "Mahila Police Station Khambhalia"))
        addAll(cyber("Devbhumi Dwarka", "Cyber Crime Police Station Devbhumi Dwarka"))

        // 13. Gandhinagar
        addAll(
            rural(
                "Gandhinagar", "Gandhinagar District",
                "Sector 7 Police Station",
                "Sector 21 Police Station",
                "Infocity Police Station",
                "Adalaj Police Station",
                "Chiloda Police Station",
                "Dabhoda Police Station",
                "Dehgam Police Station",
                "Kalol City Police Station",
                "Kalol Taluka Police Station",
                "Mansa Police Station",
                "Pethapur Police Station",
                "Rakhial (Dehgam) Police Station",
                "Santej Police Station"
            )
        )
        addAll(special("Gandhinagar", "State / Special", "CID Crime Gandhinagar", "GIFT City Police Station"))
        addAll(mahila("Gandhinagar", "Mahila Police Station Gandhinagar"))
        addAll(cyber("Gandhinagar", "Cyber Crime Police Station Gandhinagar", "State Cyber Crime Cell (CID)"))

        // 14. Gir Somnath
        addAll(
            rural(
                "Gir Somnath", "Gir Somnath District",
                "Veraval City Police Station",
                "Prabhas Patan (Somnath) Police Station",
                "Gir Gadhada Police Station",
                "Kodinar Police Station",
                "Sutrapada Police Station",
                "Talala Police Station",
                "Una Police Station",
                "Nawabandar Marine Police Station",
                "Veraval Marine Police Station"
            )
        )
        addAll(mahila("Gir Somnath", "Mahila Police Station Veraval"))
        addAll(cyber("Gir Somnath", "Cyber Crime Police Station Gir Somnath"))

        // 15. Jamnagar
        addAll(
            rural(
                "Jamnagar", "Jamnagar District",
                "City A-Division Police Station",
                "City B-Division Police Station",
                "City C-Division Police Station",
                "Panchkoshi A-Division Police Station",
                "Panchkoshi B-Division Police Station",
                "Dhrol Police Station",
                "Jamjodhpur Police Station",
                "Jodiya Police Station",
                "Kalavad Police Station",
                "Lalpur Police Station",
                "Meghpar (Padana) Police Station",
                "Sikka Police Station",
                "Bedi Marine Police Station"
            )
        )
        addAll(mahila("Jamnagar", "Mahila Police Station Jamnagar"))
        addAll(cyber("Jamnagar", "Cyber Crime Police Station Jamnagar"))

        // 16. Junagadh
        addAll(
            rural(
                "Junagadh", "Junagadh District",
                "Junagadh A-Division Police Station",
                "Junagadh B-Division Police Station",
                "Junagadh C-Division Police Station",
                "Junagadh Taluka Police Station",
                "Bhavnath Police Station",
                "Bhesan Police Station",
                "Keshod Police Station",
                "Malia Hatina Police Station",
                "Manavadar Police Station",
                "Mangrol Police Station",
                "Mendarda Police Station",
                "Vanthali Police Station",
                "Visavadar Police Station",
                "Bilkha Police Station"
            )
        )
        addAll(mahila("Junagadh", "Mahila Police Station Junagadh"))
        addAll(cyber("Junagadh", "Cyber Crime Police Station Junagadh"))

        // 17. Kheda
        addAll(
            rural(
                "Kheda", "Kheda District",
                "Nadiad Town Police Station",
                "Nadiad West Police Station",
                "Nadiad Rural Police Station",
                "Kheda Town Police Station",
                "Dakor Police Station",
                "Galteshwar (Sevaliya) Police Station",
                "Kapadvanj Town Police Station",
                "Kapadvanj Rural Police Station",
                "Kathlal Police Station",
                "Mahudha Police Station",
                "Matar Police Station",
                "Mehmedabad Police Station",
                "Thasra Police Station",
                "Vaso Police Station",
                "Chaklasi Police Station"
            )
        )
        addAll(mahila("Kheda", "Mahila Police Station Nadiad"))
        addAll(cyber("Kheda", "Cyber Crime Police Station Kheda"))

        // 18. Kutch (East & West Police Districts)
        addAll(
            rural(
                "Kutch", "Kutch West (Bhuj)",
                "Bhuj City A-Division Police Station",
                "Bhuj City B-Division Police Station",
                "Bhuj Taluka (Mankuva) Police Station",
                "Abdasa (Naliya) Police Station",
                "Lakhpat (Dayapar) Police Station",
                "Mandvi Police Station",
                "Mundra Police Station",
                "Nakhatrana Police Station",
                "Kothara Police Station",
                "Jakhau Marine Police Station",
                "Mundra Marine Police Station"
            )
        )
        addAll(
            rural(
                "Kutch", "Kutch East (Gandhidham)",
                "Gandhidham A-Division Police Station",
                "Gandhidham B-Division Police Station",
                "Adipur Police Station",
                "Anjar Police Station",
                "Bhachau Police Station",
                "Rapar Police Station",
                "Kandla Marine Police Station",
                "Samakhiyali Police Station",
                "Adesar Police Station"
            )
        )
        addAll(mahila("Kutch", "Mahila Police Station Bhuj (West)", "Mahila Police Station Gandhidham (East)"))
        addAll(cyber("Kutch", "Cyber Crime Police Station Bhuj", "Cyber Crime Police Station Gandhidham"))

        // 19. Mahisagar
        addAll(
            rural(
                "Mahisagar", "Mahisagar District",
                "Lunawada Police Station",
                "Balasinor Police Station",
                "Kadana Police Station",
                "Khanpur Police Station",
                "Santrampur Police Station",
                "Virpur Police Station",
                "Kothamba Police Station",
                "Bakor Police Station"
            )
        )
        addAll(mahila("Mahisagar", "Mahila Police Station Lunawada"))
        addAll(cyber("Mahisagar", "Cyber Crime Police Station Mahisagar"))

        // 20. Mehsana
        addAll(
            rural(
                "Mehsana", "Mehsana District",
                "Mehsana A-Division Police Station",
                "Mehsana B-Division Police Station",
                "Mehsana Taluka Police Station",
                "Becharaji Police Station",
                "Jotana Police Station",
                "Kadi Police Station",
                "Kheralu Police Station",
                "Satlasana Police Station",
                "Unjha Police Station",
                "Vadnagar Police Station",
                "Vijapur Police Station",
                "Visnagar City Police Station",
                "Visnagar Taluka Police Station",
                "Langhnaj Police Station"
            )
        )
        addAll(mahila("Mehsana", "Mahila Police Station Mehsana"))
        addAll(cyber("Mehsana", "Cyber Crime Police Station Mehsana"))

        // 21. Morbi
        addAll(
            rural(
                "Morbi", "Morbi District",
                "Morbi City A-Division Police Station",
                "Morbi City B-Division Police Station",
                "Morbi Taluka Police Station",
                "Halvad Police Station",
                "Maliya Miyana Police Station",
                "Tankara Police Station",
                "Wankaner City Police Station",
                "Wankaner Taluka Police Station",
                "Navlakhi Marine Police Station"
            )
        )
        addAll(mahila("Morbi", "Mahila Police Station Morbi"))
        addAll(cyber("Morbi", "Cyber Crime Police Station Morbi"))

        // 22. Narmada
        addAll(
            rural(
                "Narmada", "Narmada District",
                "Rajpipla Police Station",
                "Dediapada Police Station",
                "Garudeshwar Police Station",
                "Kevadia (Ekta Nagar) Police Station",
                "Nandod (Amli) Police Station",
                "Sagbara Police Station",
                "Tilakwada Police Station"
            )
        )
        addAll(mahila("Narmada", "Mahila Police Station Rajpipla"))
        addAll(cyber("Narmada", "Cyber Crime Police Station Narmada"))

        // 23. Navsari
        addAll(
            rural(
                "Navsari", "Navsari District",
                "Navsari Town Police Station",
                "Navsari Rural Police Station",
                "Vijalpore Police Station",
                "Bilimora Police Station",
                "Chikhli Police Station",
                "Gandevi Police Station",
                "Jalalpore Police Station",
                "Khergam Police Station",
                "Vansda Police Station",
                "Dholai Marine Police Station",
                "Maroli Police Station"
            )
        )
        addAll(mahila("Navsari", "Mahila Police Station Navsari"))
        addAll(cyber("Navsari", "Cyber Crime Police Station Navsari"))

        // 24. Panchmahal
        addAll(
            rural(
                "Panchmahal", "Panchmahal District",
                "Godhra Town A-Division Police Station",
                "Godhra Town B-Division Police Station",
                "Godhra Taluka Police Station",
                "Ghoghamba Police Station",
                "Halol Town Police Station",
                "Halol Rural Police Station",
                "Jambughoda Police Station",
                "Kalol Police Station",
                "Morva Hadaf Police Station",
                "Shehra Police Station",
                "Pavagadh Police Station"
            )
        )
        addAll(mahila("Panchmahal", "Mahila Police Station Godhra"))
        addAll(cyber("Panchmahal", "Cyber Crime Police Station Panchmahal"))

        // 25. Patan
        addAll(
            rural(
                "Patan", "Patan District",
                "Patan City A-Division Police Station",
                "Patan City B-Division Police Station",
                "Patan Taluka Police Station",
                "Chanasma Police Station",
                "Harij Police Station",
                "Radhanpur Police Station",
                "Sami Police Station",
                "Santalpur Police Station",
                "Saraswati (Vagdod) Police Station",
                "Siddhpur Police Station",
                "Shankheshwar Police Station",
                "Kakoshi Police Station"
            )
        )
        addAll(mahila("Patan", "Mahila Police Station Patan"))
        addAll(cyber("Patan", "Cyber Crime Police Station Patan"))

        // 26. Porbandar
        addAll(
            rural(
                "Porbandar", "Porbandar District",
                "Kamlabaug Police Station",
                "Kirtimandir Police Station",
                "Udyognagar Police Station",
                "Kutiyana Police Station",
                "Ranavav Police Station",
                "Madhavpur Police Station",
                "Bagvadar Police Station",
                "Navi Bandar Marine Police Station"
            )
        )
        addAll(mahila("Porbandar", "Mahila Police Station Porbandar"))
        addAll(cyber("Porbandar", "Cyber Crime Police Station Porbandar"))

        // 27. Rajkot (Commissionerate + Rural)
        addAll(
            city(
                "Rajkot", "Rajkot City",
                "A-Division Police Station",
                "B-Division Police Station",
                "Pradyumannagar Police Station",
                "Bhaktinagar Police Station",
                "Malaviyanagar Police Station",
                "Gandhigram Police Station",
                "Gandhigram-2 (University) Police Station",
                "Thorala Police Station",
                "Kuvadva Road Police Station",
                "Aji Dam Police Station",
                "Traffic Police Station Rajkot",
                "DCB (Crime Branch) Rajkot"
            )
        )
        addAll(
            rural(
                "Rajkot", "Rajkot Rural",
                "Gondal City Police Station",
                "Gondal Taluka Police Station",
                "Jetpur City Police Station",
                "Jetpur Taluka Police Station",
                "Dhoraji Police Station",
                "Jasdan Police Station",
                "Kotda Sangani Police Station",
                "Lodhika Police Station",
                "Metoda GIDC Police Station",
                "Paddhari Police Station",
                "Shapar Veraval Police Station",
                "Upleta Police Station",
                "Vinchhiya Police Station",
                "Atkot Police Station"
            )
        )
        addAll(mahila("Rajkot", "Mahila Police Station Rajkot City", "Mahila Police Station Rajkot Rural"))
        addAll(cyber("Rajkot", "Cyber Crime Police Station Rajkot City", "Cyber Crime Police Station Rajkot Rural"))

        // 28. Sabarkantha
        addAll(
            rural(
                "Sabarkantha", "Sabarkantha District",
                "Himatnagar A-Division Police Station",
                "Himatnagar B-Division Police Station",
                "Himatnagar Rural Police Station",
                "Idar Police Station",
                "Khedbrahma Police Station",
                "Poshina Police Station",
                "Prantij Police Station",
                "Talod Police Station",
                "Vadali Police Station",
                "Vijaynagar Police Station",
                "Gambhoi Police Station"
            )
        )
        addAll(mahila("Sabarkantha", "Mahila Police Station Himatnagar"))
        addAll(cyber("Sabarkantha", "Cyber Crime Police Station Sabarkantha"))

        // 29. Surat (Commissionerate + Rural)
        addAll(
            city(
                "Surat", "Surat City",
                "Athwalines Police Station",
                "Umra Police Station",
                "Vesu Police Station",
                "Althan Police Station",
                "Dumas Police Station",
                "Adajan Police Station",
                "Pal Police Station",
                "Rander Police Station",
                "Jahangirpura Police Station",
                "Ichhapore Police Station",
                "Hazira Police Station",
                "Chowk Bazaar Police Station",
                "Lal Gate Police Station",
                "Mahidharpura Police Station",
                "Salabatpura Police Station",
                "Katargam Police Station",
                "Singanpore Police Station",
                "Amroli Police Station",
                "Uttran Police Station",
                "Varachha Police Station",
                "Kapodra Police Station",
                "Sarthana Police Station",
                "Puna Police Station",
                "Limbayat Police Station",
                "Udhna Police Station",
                "Khatodara Police Station",
                "Pandesara Police Station",
                "Dindoli Police Station",
                "Bhestan Police Station",
                "Sachin Police Station",
                "Godadara Police Station",
                "DCB (Crime Branch) Surat",
                "EOW Surat City"
            )
        )
        addAll(
            rural(
                "Surat", "Surat Rural",
                "Bardoli Town Police Station",
                "Bardoli Rural Police Station",
                "Kamrej Police Station",
                "Olpad Police Station",
                "Mandvi Police Station",
                "Mangrol Police Station",
                "Mahuva Police Station",
                "Palsana Police Station",
                "Umarpada Police Station",
                "Kosamba Police Station",
                "Kim Police Station"
            )
        )
        addAll(special("Surat", "GIDC", "Sachin GIDC Police Station", "Kadodara GIDC Police Station"))
        addAll(mahila("Surat", "Mahila Police Station Surat City", "Mahila Police Station Bardoli (Rural)"))
        addAll(cyber("Surat", "Cyber Crime Police Station Surat City", "Cyber Crime Police Station Surat Rural"))

        // 30. Surendranagar
        addAll(
            rural(
                "Surendranagar", "Surendranagar District",
                "Surendranagar City A-Division Police Station",
                "Surendranagar City B-Division Police Station",
                "Wadhwan Police Station",
                "Chotila Police Station",
                "Chuda Police Station",
                "Dasada (Patdi) Police Station",
                "Dhrangadhra City Police Station",
                "Dhrangadhra Taluka Police Station",
                "Lakhtar Police Station",
                "Limbdi Police Station",
                "Muli Police Station",
                "Sayla Police Station",
                "Thangadh Police Station",
                "Zinzuwada Police Station"
            )
        )
        addAll(mahila("Surendranagar", "Mahila Police Station Surendranagar"))
        addAll(cyber("Surendranagar", "Cyber Crime Police Station Surendranagar"))

        // 31. Tapi
        addAll(
            rural(
                "Tapi", "Tapi District",
                "Vyara Police Station",
                "Songadh Police Station",
                "Valod Police Station",
                "Uchchhal Police Station",
                "Nizar Police Station",
                "Dolvan Police Station",
                "Kukarmunda Police Station",
                "Ukai Police Station"
            )
        )
        addAll(mahila("Tapi", "Mahila Police Station Vyara"))
        addAll(cyber("Tapi", "Cyber Crime Police Station Tapi"))

        // 32. Vadodara (Commissionerate + Rural)
        addAll(
            city(
                "Vadodara", "Vadodara City",
                "Sayajigunj Police Station",
                "Fatehgunj Police Station",
                "Raopura Police Station",
                "Karelibaug Police Station",
                "City Police Station Vadodara",
                "Navapura Police Station",
                "Wadi Police Station",
                "Panigate Police Station",
                "Bapod Police Station",
                "Harni Police Station",
                "Warasiya Police Station",
                "Gotri Police Station",
                "Gorwa Police Station",
                "J.P. Road Police Station",
                "Akota Police Station",
                "Sama Police Station",
                "Manjalpur Police Station",
                "Makarpura Police Station",
                "Laxmipura Police Station",
                "Chhani Police Station",
                "Jawaharnagar Police Station",
                "Nandesari Police Station",
                "DCB (Crime Branch) Vadodara"
            )
        )
        addAll(
            rural(
                "Vadodara", "Vadodara Rural",
                "Dabhoi Police Station",
                "Desar Police Station",
                "Karjan Police Station",
                "Padra Police Station",
                "Savli Police Station",
                "Shinor Police Station",
                "Vaghodia Police Station",
                "Varnama Police Station",
                "Miyagam Karjan Police Station"
            )
        )
        addAll(mahila("Vadodara", "Mahila Police Station Vadodara City", "Mahila Police Station Vadodara Rural"))
        addAll(cyber("Vadodara", "Cyber Crime Police Station Vadodara City", "Cyber Crime Police Station Vadodara Rural"))

        // 33. Valsad
        addAll(
            rural(
                "Valsad", "Valsad District",
                "Valsad City Police Station",
                "Valsad Rural Police Station",
                "Dungri Police Station",
                "Vapi Town Police Station",
                "Vapi GIDC Police Station",
                "Pardi Police Station",
                "Umbergaon Police Station",
                "Bhilad Police Station",
                "Dharampur Police Station",
                "Kaprada Police Station",
                "Nana Pondha Police Station",
                "Dungra Police Station"
            )
        )
        addAll(special("Valsad", "GIDC/Marine", "Umbergaon Marine Police Station", "Sarigam Police Station"))
        addAll(mahila("Valsad", "Mahila Police Station Valsad"))
        addAll(cyber("Valsad", "Cyber Crime Police Station Valsad"))
    }.distinctBy { "${it.district.lowercase(Locale.ENGLISH)}|${it.name.lowercase(Locale.ENGLISH)}" }

    val districts: List<String> = allStations
        .map { it.district }
        .distinct()
        .sorted()

    val totalCount: Int get() = allStations.size

    fun matchDistrict(rawDistrict: String?): String? {
        val norm = rawDistrict?.trim()?.lowercase(Locale.ENGLISH).orEmpty()
        if (norm.isEmpty()) return null
        districts.firstOrNull { it.equals(norm, ignoreCase = true) }?.let { return it }
        districtAliases[norm]?.let { return it }
        districtAliases.entries.firstOrNull { (alias, _) -> norm.contains(alias) }?.value?.let { return it }
        return districts.firstOrNull { norm.contains(it.lowercase(Locale.ENGLISH)) }
    }

    fun stationsForDistrict(district: String): List<GujaratPoliceStation> {
        val matched = matchDistrict(district) ?: return emptyList()
        return allStations.filter { it.district.equals(matched, ignoreCase = true) }
    }

    fun search(
        query: String,
        district: String = "",
        unit: PoliceStationUnit? = null
    ): List<GujaratPoliceStation> {
        val q = query.trim().lowercase(Locale.ENGLISH)
        val matchedDist = if (district.isBlank()) null else matchDistrict(district) ?: district
        return allStations.filter { ps ->
            val okDistrict = matchedDist == null || ps.district.equals(matchedDist, ignoreCase = true)
            val okUnit = unit == null || ps.unit == unit
            val okQuery = q.isEmpty() ||
                ps.name.lowercase(Locale.ENGLISH).contains(q) ||
                ps.district.lowercase(Locale.ENGLISH).contains(q) ||
                ps.zoneOrSubDivision.lowercase(Locale.ENGLISH).contains(q) ||
                ps.unit.label.lowercase(Locale.ENGLISH).contains(q) ||
                districtAliases.entries.any { (alias, dist) ->
                    dist.equals(ps.district, ignoreCase = true) &&
                        (q == alias || (alias.length >= 4 && q.contains(alias) &&
                            q.split(" ").filter { it.isNotBlank() && it != alias }
                                .all { tok ->
                                    ps.name.lowercase(Locale.ENGLISH).contains(tok) ||
                                        ps.zoneOrSubDivision.lowercase(Locale.ENGLISH).contains(tok) ||
                                        ps.unit.label.lowercase(Locale.ENGLISH).contains(tok)
                                }))
                }
            okDistrict && okUnit && okQuery
        }
    }
}
