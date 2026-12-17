package com.example.core

import androidx.compose.runtime.staticCompositionLocalOf
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

data class IndianCityCoord(
    val city: String,
    val district: String,
    val state: String,
    val pinCode: String,
    val latitude: Double,
    val longitude: Double
)

object IndiaLegalDirectoryData {
    val practiceAreas = listOf(
        "Civil",
        "Criminal",
        "Family",
        "Property",
        "Corporate",
        "Tax",
        "Constitutional",
        "Labour & Service",
        "Consumer",
        "Arbitration"
    )

    val stateBarCouncils = listOf(
        "Bar Council of Gujarat",
        "Bar Council of Maharashtra & Goa",
        "Bar Council of Delhi",
        "Bar Council of Karnataka",
        "Bar Council of Tamil Nadu & Puducherry",
        "Bar Council of Rajasthan",
        "Bar Council of Uttar Pradesh",
        "Bar Council of West Bengal",
        "Bar Council of Telangana",
        "Bar Council of Punjab & Haryana"
    )

    val courts = listOf(
        "Supreme Court of India",
        "Gujarat High Court",
        "Surat District & Sessions Court",
        "Ahmedabad City Civil Court",
        "Vadodara District Court",
        "Rajkot District Court",
        "Bombay High Court",
        "Delhi High Court",
        "Family Court",
        "NCLT / Commercial Court",
        "Consumer Disputes Forum"
    )

    val languages = listOf(
        "English",
        "Gujarati",
        "Hindi",
        "Marathi",
        "Tamil",
        "Telugu",
        "Kannada",
        "Bengali",
        "Punjabi"
    )

    val majorCities = listOf(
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

    fun calculateDistanceKm(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
        val earthRadiusKm = 6371.0
        val dLat = Math.toRadians(lat2 - lat1)
        val dLon = Math.toRadians(lon2 - lon1)
        val a = sin(dLat / 2).pow(2) +
            cos(Math.toRadians(lat1)) * cos(Math.toRadians(lat2)) *
            sin(dLon / 2).pow(2)
        val c = 2 * atan2(sqrt(a), sqrt(1 - a))
        return earthRadiusKm * c
    }

    fun resolveCityCoords(city: String, state: String): Pair<Double, Double> {
        val cNorm = city.trim().lowercase()
        val sNorm = state.trim().lowercase()
        val match = majorCities.firstOrNull { it.city.lowercase() == cNorm }
            ?: majorCities.firstOrNull { it.state.lowercase() == sNorm }
            ?: majorCities.first()
        return match.latitude to match.longitude
    }
}

data class AppStrings(
    val languageCode: String,
    val appTitle: String,
    val tagline: String,
    val chooseLanguageTitle: String,
    val chooseLanguageSubtitle: String,
    val continueText: String,
    val signInTitle: String,
    val signInSubtitle: String,
    val signInWithGoogle: String,
    val termsConsent: String,
    val selectRoleTitle: String,
    val selectRoleSubtitle: String,
    val roleClient: String,
    val roleClientDesc: String,
    val roleAdvocate: String,
    val roleAdvocateDesc: String,
    val roleAgent: String,
    val roleAgentDesc: String,
    val roleAdmin: String,
    val roleAdminDesc: String,
    val navHome: String,
    val navDiscover: String,
    val navMarket: String,
    val navMyWork: String,
    val navMessages: String,
    val navProfile: String,
    val navAdmin: String,
    val goodGreeting: String,
    val yourLocation: String,
    val useGps: String,
    val changeLocation: String,
    val searchPlaceholder: String,
    val exploreLegalServices: String,
    val nearbyAdvocates: String,
    val listView: String,
    val mapView: String,
    val submitEnquiry: String,
    val viewProfile: String,
    val paymentsAndInvoices: String,
    val settings: String,
    val signOut: String,
    val bciNoticeShort: String,
    val verificationBadgeDisclaimer: String,
    val allIndia: String,
    val withinKm: String
)

fun stringsForLanguage(code: String): AppStrings = when (code) {
    "GU" -> AppStrings(
        languageCode = "GU",
        appTitle = "હાયર એડવોકેટ",
        tagline = "ભારતનું વિશ્વસનીય કાનૂની સેવા મંચ",
        chooseLanguageTitle = "તમારી ભાષા પસંદ કરો",
        chooseLanguageSubtitle = "તમે સેટિંગ્સમાંથી ગમે ત્યારે ભાષા બદલી શકો છો.",
        continueText = "આગળ વધો",
        signInTitle = "સુરક્ષિત સાઇન-ઇન",
        signInSubtitle = "નજીકના નોંધાયેલા વકીલો શોધો, કાનૂની પૂછપરછ મોકલો અને કેસ અપડેટ્સ ટ્રેક કરો.",
        signInWithGoogle = "Google વડે સાઇન-ઇન કરો",
        termsConsent = "હું શરતો, ગોપનીયતા નીતિ અને DPDP સંમતિ સ્વીકારું છું.",
        selectRoleTitle = "તમારો એકાઉન્ટ પ્રકાર પસંદ કરો",
        selectRoleSubtitle = "તમે હાયર એડવોકેટનો ઉપયોગ કેવી રીતે કરશો તે પસંદ કરો.",
        roleClient = "ક્લાયન્ટ / વપરાશકર્તા",
        roleClientDesc = "નજીકના વકીલો શોધો, કાનૂની પૂછપરછ મોકલો અને અસાઇનમેન્ટ મેનેજ કરો.",
        roleAdvocate = "એડવોકેટ (વકીલ)",
        roleAdvocateDesc = "વ્યાવસાયિક પ્રોફાઇલ બનાવો, નોંધણી ચકાસો અને પૂછપરછ સંભાળો.",
        roleAgent = "અધિકૃત એજન્ટ",
        roleAgentDesc = "અધિકૃત ક્લાયન્ટની કાનૂની જરૂરિયાતો સબમિટ કરો અને સ્થિતિ ટ્રેક કરો.",
        roleAdmin = "સુપર એડમિન",
        roleAdminDesc = "વપરાશકર્તાઓ, વકીલ ચકાસણી, ચુકવણી સમસ્યાઓ અને ઓડિટ લોગ્સ મેનેજ કરો.",
        navHome = "હોમ",
        navDiscover = "શોધો",
        navMarket = "બજાર",
        navMyWork = "મારું કાર્ય",
        navMessages = "સંદેશાઓ",
        navProfile = "પ્રોફાઇલ",
        navAdmin = "એડમિન",
        goodGreeting = "નમસ્તે!",
        yourLocation = "તમારું સ્થાન",
        useGps = "GPS વાપરો",
        changeLocation = "બદલો",
        searchPlaceholder = "વકીલ, કોર્ટ, શહેર અથવા ક્ષેત્ર શોધો...",
        exploreLegalServices = "કાનૂની સેવા ક્ષેત્રો",
        nearbyAdvocates = "નજીકના નોંધાયેલા વકીલો",
        listView = "યાદી",
        mapView = "નકશો",
        submitEnquiry = "કાનૂની પૂછપરછ મોકલો",
        viewProfile = "પ્રોફાઇલ જુઓ",
        paymentsAndInvoices = "ચુકવણી અને બિલ",
        settings = "સેટિંગ્સ",
        signOut = "સાઇન-આઉટ",
        bciNoticeShort = "BCI નિયમ 36 અનુપાલન: કોઈ જાહેરાત, પેઇડ રેન્કિંગ અથવા કમિશન નથી.",
        verificationBadgeDisclaimer = "ચકાસાયેલ બેજ માત્ર નોંધણી વિગતોની તપાસ દર્શાવે છે; બાર કાઉન્સિલનું સમર્થન નથી.",
        allIndia = "સમગ્ર ભારત",
        withinKm = "કિમી અંદર"
    )

    "HI" -> AppStrings(
        languageCode = "HI",
        appTitle = "हायर एडवोकेट",
        tagline = "भारत का विश्वसनीय विधिक सेवा मंच",
        chooseLanguageTitle = "अपनी भाषा चुनें",
        chooseLanguageSubtitle = "आप सेटिंग्स से कभी भी भाषा बदल सकते हैं।",
        continueText = "आगे बढ़ें",
        signInTitle = "सुरक्षित साइन-इन",
        signInSubtitle = "नज़दीकी पंजीकृत अधिवक्ताओं को खोजें, विधिक पूछताछ भेजें और कार्य प्रगति ट्रैक करें।",
        signInWithGoogle = "Google से साइन-इन करें",
        termsConsent = "मैं सेवा की शर्तें, गोपनीयता नीति और DPDP सहमति स्वीकार करता/करती हूँ।",
        selectRoleTitle = "अपना खाता प्रकार चुनें",
        selectRoleSubtitle = "चुनें कि आप हायर एडवोकेट का उपयोग कैसे करना चाहते हैं।",
        roleClient = "क्लाइंट / उपयोगकर्ता",
        roleClientDesc = "नज़दीकी अधिवक्ता खोजें, विधिक अनुरोध भेजें और कार्य प्रबंधित करें।",
        roleAdvocate = "अधिवक्ता (एडवोकेट)",
        roleAdvocateDesc = "पेशेवर प्रोफ़ाइल बनाएं, नामांकन सत्यापित कराएं और पूछताछ संभालें।",
        roleAgent = "अधिकृत एजेंट",
        roleAgentDesc = "अधिकृत क्लाइंट अनुरोध सबमिट करें और स्थिति ट्रैक करें।",
        roleAdmin = "सुपर एडमिन",
        roleAdminDesc = "उपयोगकर्ता, सत्यापन, भुगतान समस्याएं और सुरक्षा ऑडिट लॉग प्रबंधित करें।",
        navHome = "होम",
        navDiscover = "खोजें",
        navMarket = "मार्केट",
        navMyWork = "मेरा कार्य",
        navMessages = "संदेश",
        navProfile = "प्रोफ़ाइल",
        navAdmin = "एडमिन",
        goodGreeting = "नमस्कार!",
        yourLocation = "आपका स्थान",
        useGps = "GPS उपयोग करें",
        changeLocation = "बदलें",
        searchPlaceholder = "अधिवक्ता, न्यायालय, शहर या क्षेत्र खोजें...",
        exploreLegalServices = "विधिक सेवा क्षेत्र",
        nearbyAdvocates = "नज़दीकी अधिवक्ता निर्देशिका",
        listView = "सूची",
        mapView = "मानचित्र",
        submitEnquiry = "विधिक पूछताछ भेजें",
        viewProfile = "प्रोफ़ाइल देखें",
        paymentsAndInvoices = "भुगतान और चालान",
        settings = "सेटिंग्स",
        signOut = "साइन-आउट",
        bciNoticeShort = "BCI नियम 36 अनुपालन: कोई विज्ञापन, पेड रैंकिंग या कमीशन नहीं।",
        verificationBadgeDisclaimer = "सत्यापन बैज केवल दस्तावेज़ जांच दर्शाता है, बार काउंसिल का समर्थन नहीं।",
        allIndia = "संपूर्ण भारत",
        withinKm = "किमी भीतर"
    )

    else -> AppStrings(
        languageCode = "EN",
        appTitle = "Hire Advocate",
        tagline = "India's Trusted Legal Services Directory & Workspace",
        chooseLanguageTitle = "Choose Your Language",
        chooseLanguageSubtitle = "You can switch between English, Gujarati, and Hindi anytime in Settings.",
        continueText = "Continue",
        signInTitle = "Secure Legal Access",
        signInSubtitle = "Discover nearby enrolled advocates, submit confidential legal enquiries, and track every engagement.",
        signInWithGoogle = "Sign in with Google",
        termsConsent = "I agree to the Terms of Service, Privacy Policy, and DPDP data consent.",
        selectRoleTitle = "Select Your Account Role",
        selectRoleSubtitle = "Choose how you will participate on Hire Advocate.",
        roleClient = "Client / User",
        roleClientDesc = "Find nearby advocates by GPS, submit legal enquiries, chat securely, and track matters.",
        roleAdvocate = "Advocate",
        roleAdvocateDesc = "Publish BCI-compliant professional particulars, verify enrollment, and manage enquiries.",
        roleAgent = "Authorized Agent",
        roleAgentDesc = "Submit authorized client enquiries and monitor progress under Bar Council compliance.",
        roleAdmin = "Super Admin Console",
        roleAdminDesc = "Manage users, verify advocates, resolve payment issues, and monitor security audit logs.",
        navHome = "Home",
        navDiscover = "Discover",
        navMarket = "Market",
        navMyWork = "My Work",
        navMessages = "Messages",
        navProfile = "Profile",
        navAdmin = "Admin",
        goodGreeting = "Good day,",
        yourLocation = "Your Location",
        useGps = "Use GPS",
        changeLocation = "Change",
        searchPlaceholder = "Search advocate, court, city, PIN or practice...",
        exploreLegalServices = "Explore Legal Services",
        nearbyAdvocates = "Nearby Advocates",
        listView = "List",
        mapView = "Map",
        submitEnquiry = "Submit Legal Enquiry",
        viewProfile = "View Profile",
        paymentsAndInvoices = "Payments & Invoices",
        settings = "Settings",
        signOut = "Sign Out",
        bciNoticeShort = "BCI Rule 36 Compliant: No paid rankings, solicitation, or referral commissions.",
        verificationBadgeDisclaimer = "Verification badge indicates submitted credentials were checked; it does not imply Bar Council endorsement.",
        allIndia = "All India",
        withinKm = "km"
    )
}

val LocalAppStrings = staticCompositionLocalOf { stringsForLanguage("EN") }
