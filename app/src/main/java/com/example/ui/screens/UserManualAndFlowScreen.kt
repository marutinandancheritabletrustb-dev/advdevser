package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.AutoStories
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Route
import androidx.compose.material.icons.filled.Security
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.ui.theme.EscrowEmerald
import com.example.ui.theme.EscrowEmeraldBg
import com.example.ui.theme.GoldAccent
import com.example.ui.theme.InfoBlue
import com.example.ui.theme.InfoBlueBg
import com.example.ui.theme.NavyDark
import com.example.ui.theme.NavyElevated
import com.example.ui.theme.NavyPrimary
import com.example.ui.theme.VerifiedGreen
import com.example.ui.theme.VerifiedGreenBg
import com.example.ui.theme.WarningAmber
import com.example.ui.theme.WarningAmberBg

private enum class ManualTab(val en: String, val hi: String, val gu: String) {
    ROLES("User Manual", "यूज़र मैनुअल", "યુઝર મેન્યુઅલ"),
    APP_FLOW("App Flow", "ऐप फ्लो", "એપ ફ્લો"),
    PAYMENT_FLOW("Payment Flow", "पेमेंट फ्लो", "પેમેન્ટ ફ્લો"),
    NOTIFICATIONS("Notifications & Safety", "नोटिफिकेशन व सुरक्षा", "નોટિફિકેશન અને સુરક્ષા");

    fun label(lang: String): String = when (lang) {
        "HI" -> hi
        "GU" -> gu
        else -> en
    }
}

private data class GuideStep(
    val title: String,
    val subtitle: String,
    val badge: String
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun UserManualAndFlowScreen(
    initialLanguage: String = "EN",
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)
    var lang by remember(initialLanguage) { mutableStateOf(if (initialLanguage in listOf("EN", "HI", "GU")) initialLanguage else "EN") }
    var selectedTab by remember { mutableStateOf(ManualTab.ROLES) }

    val screenTitle = when (lang) {
        "HI" -> "यूज़र मैनुअल और ऐप गाइड"
        "GU" -> "યુઝર મેન્યુઅલ અને એપ ગાઈડ"
        else -> "User Manual & App Flow Guide"
    }
    val screenSubtitle = when (lang) {
        "HI" -> "Hire Advocate — पूरा वर्कफ़्लो और पेमेंट प्रक्रिया"
        "GU" -> "Hire Advocate — સંપૂર્ણ વર્કફ્લો અને પેમેન્ટ પ્રક્રિયા"
        else -> "Hire Advocate — Complete Workflow & Payment Guide"
    }

    Scaffold(
        contentWindowInsets = WindowInsets.safeDrawing,
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(screenTitle, style = MaterialTheme.typography.titleMedium, color = Color.White, fontWeight = FontWeight.Bold)
                        Text(screenSubtitle, style = MaterialTheme.typography.labelSmall, color = GoldAccent)
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("user_manual_back_btn")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = Color.White)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = NavyPrimary)
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .background(MaterialTheme.colorScheme.background)
        ) {
            // Instant Language Switcher Bar (EN / HI / GU)
            Surface(color = MaterialTheme.colorScheme.surface, tonalElevation = 2.dp, modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        listOf("EN" to "English", "HI" to "हिन्दी", "GU" to "ગુજરાતી").forEach { (code, label) ->
                            FilterChip(
                                selected = lang == code,
                                onClick = { lang = code },
                                label = { Text(label, fontWeight = FontWeight.SemiBold) },
                                modifier = Modifier.testTag("manual_lang_$code")
                            )
                        }
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        ManualTab.entries.forEach { tab ->
                            FilterChip(
                                selected = selectedTab == tab,
                                onClick = { selectedTab = tab },
                                label = { Text(tab.label(lang)) },
                                modifier = Modifier.testTag("manual_tab_${tab.name.lowercase()}")
                            )
                        }
                    }
                }
            }

            val itemsList = when (selectedTab) {
                ManualTab.ROLES -> roleManualSteps(lang)
                ManualTab.APP_FLOW -> appFlowSteps(lang)
                ManualTab.PAYMENT_FLOW -> paymentFlowSteps(lang)
                ManualTab.NOTIFICATIONS -> notificationsAndSafetySteps(lang)
            }

            val isFlowView = selectedTab == ManualTab.APP_FLOW || selectedTab == ManualTab.PAYMENT_FLOW

            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                contentPadding = PaddingValues(top = 12.dp, bottom = 28.dp)
            ) {
                item {
                    ManualHeroCard(lang = lang, tab = selectedTab)
                }

                itemsIndexed(itemsList) { index, step ->
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(14.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f))
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                verticalAlignment = Alignment.Top
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(34.dp)
                                        .clip(CircleShape)
                                        .background(NavyPrimary),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = "${index + 1}",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = GoldAccent,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = step.title,
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.weight(1f)
                                        )
                                        Surface(
                                            color = when (selectedTab) {
                                                ManualTab.PAYMENT_FLOW -> EscrowEmeraldBg
                                                ManualTab.NOTIFICATIONS -> WarningAmberBg
                                                else -> InfoBlueBg
                                            },
                                            shape = RoundedCornerShape(6.dp)
                                        ) {
                                            Text(
                                                text = step.badge,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = when (selectedTab) {
                                                    ManualTab.PAYMENT_FLOW -> EscrowEmerald
                                                    ManualTab.NOTIFICATIONS -> WarningAmber
                                                    else -> InfoBlue
                                                },
                                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                            )
                                        }
                                    }
                                    Text(
                                        text = step.subtitle,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }

                        if (isFlowView && index < itemsList.lastIndex) {
                            Icon(
                                imageVector = Icons.Filled.ArrowDownward,
                                contentDescription = null,
                                tint = GoldAccent,
                                modifier = Modifier
                                    .padding(top = 6.dp)
                                    .size(20.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ManualHeroCard(lang: String, tab: ManualTab) {
    val icon = when (tab) {
        ManualTab.ROLES -> Icons.Filled.Group
        ManualTab.APP_FLOW -> Icons.Filled.Route
        ManualTab.PAYMENT_FLOW -> Icons.Filled.AccountBalanceWallet
        ManualTab.NOTIFICATIONS -> Icons.Filled.NotificationsActive
    }
    val heading = when (tab) {
        ManualTab.ROLES -> when (lang) {
            "HI" -> "ऐप में 4 मुख्य भूमिकाएँ (Roles)"
            "GU" -> "એપમાં 4 મુખ્ય ભૂમિકાઓ (Roles)"
            else -> "4 User Roles in Hire Advocate"
        }
        ManualTab.APP_FLOW -> when (lang) {
            "HI" -> "शुरू से अंत तक पूरा ऐप वर्कफ़्लो"
            "GU" -> "શરૂથી અંત સુધી સંપૂર્ણ એપ વર્કફ્લો"
            else -> "End-to-End Application Flow"
        }
        ManualTab.PAYMENT_FLOW -> when (lang) {
            "HI" -> "दो-तरफ़ा एस्क्रो पेमेंट और रिफंड फ्लो"
            "GU" -> "ટુ-વે એસ્ક્રો પેમેન્ટ અને રિફંડ ફ્લો"
            else -> "Two-Way Escrow Payment & Refund Flow"
        }
        ManualTab.NOTIFICATIONS -> when (lang) {
            "HI" -> "रियल-टाइम नोटिफिकेशन, सुरक्षा और भारतीय कानून"
            "GU" -> "રિયલ-ટાઈમ નોટિફિકેશન, સુરક્ષા અને ભારતીય કાયદા"
            else -> "Real-Time Notifications, Security & Legal Rights"
        }
    }
    val desc = when (tab) {
        ManualTab.PAYMENT_FLOW -> when (lang) {
            "HI" -> "टेस्टिंग के दौरान ₹0 वास्तविक शुल्क के साथ Sandbox Escrow मोड चलता है। हर लेन-देन PIN सुरक्षा और SHA-256 हैश से सील होता है।"
            "GU" -> "ટેસ્ટિંગ દરમિયાન ₹0 વાસ્તવિક ચાર્જ સાથે Sandbox Escrow મોડ ચાલે છે. દરેક વ્યવહાર PIN સુરક્ષા અને SHA-256 હેશથી સીલ થાય છે."
            else -> "Currently runs in Sandbox Escrow Mode (₹0 real money charged) with Payment PIN protection, GST SAC 998211 breakdown, Credit Notes, and SHA-256 ledger hashing."
        }
        else -> when (lang) {
            "HI" -> "सरल भाषा में समझें कि क्लाइंट, एडवोकेट, एजेंट और सुपर एडमिन इस ऐप का उपयोग कैसे करते हैं।"
            "GU" -> "સરળ ભાષામાં સમજો કે ક્લાયન્ટ, એડવોકેટ, એજન્ટ અને સુપર એડમિન આ એપનો ઉપયોગ કેવી રીતે કરે છે."
            else -> "Simple step-by-step guide explaining how Clients, Advocates, Agents, and Super Admins use every feature safely."
        }
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = NavyPrimary),
        border = BorderStroke(1.dp, GoldAccent.copy(alpha = 0.55f))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(Brush.linearGradient(listOf(NavyElevated, NavyPrimary, NavyDark)))
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(icon, contentDescription = null, tint = GoldAccent)
                Spacer(modifier = Modifier.width(8.dp))
                Text(heading, style = MaterialTheme.typography.titleSmall, color = Color.White, fontWeight = FontWeight.Bold)
            }
            Text(desc, style = MaterialTheme.typography.bodySmall, color = Color.White.copy(alpha = 0.88f))
        }
    }
}

private fun roleManualSteps(lang: String): List<GuideStep> = when (lang) {
    "HI" -> listOf(
        GuideStep(
            "क्लाइंट / यूज़र (Client / User)",
            "• अपने शहर/ज़िले के सत्यापित (Verified) वकीलों को खोजें और पसंदीदा (Favorite) में सेव करें।\n• कानूनी विषय चुनकर सीधी इन्क्वायरी (Enquiry) भेजें।\n• प्राइवेट चैट में बात करें और केस के PDF/इमेज दस्तावेज़ सुरक्षित रूप से साझा करें।\n• डिजिटल एग्रीमेंट पर साइन करें, माइलस्टोन के लिए Sandbox Escrow में पेमेंट लॉक करें और काम पूरा होने पर फंड रिलीज़ करें।",
            "Client"
        ),
        GuideStep(
            "एडवोकेट / वकील (Advocate)",
            "• अपनी स्टेट बार काउंसिल एनरोलमेंट संख्या और दस्तावेज़ों के साथ रजिस्टर करें (BCI Rule 36 के अनुसार)।\n• नई क्लाइंट इन्क्वायरी प्राप्त करें, चैट करें और फ्रीलांसिंग माइलस्टोन (काम के चरण व फीस) प्रस्तावित करें।\n• डिजिटल एग्रीमेंट तैयार कर साइन करें, काम डिलीवर करें और GST इनवॉइस / पेमेंट अनुरोध भेजें।\n• ज़रूरत पड़ने पर क्लाइंट को आंशिक या पूरा रिफंड (Credit Note सहित) जारी करें।",
            "Advocate"
        ),
        GuideStep(
            "अधिकृत एजेंट (Authorized Agent)",
            "• क्लाइंट की ओर से कानूनी मामले की इन्क्वायरी दर्ज करें और समन्वय करें।\n• केस की स्थिति, माइलस्टोन और इनवॉइस के सभी रियल-टाइम नोटिफिकेशन प्राप्त करें।",
            "Agent"
        ),
        GuideStep(
            "सुपर एडमिन (Super Admin)",
            "• नए वकीलों के बार काउंसिल दस्तावेज़ सत्यापित (Verify / Reject) करें।\n• पेमेंट विवाद (Escrow Dispute) की मध्यस्थता (Arbitration) कर रिफंड या रिलीज़ का निर्णय लें।\n• 3-ट्रैक शिकायत निवारण (Grievance Desk), BCI Rule 36 सेटिंग्स, ऑडिट लॉग और सभी एडमिन नोटिफिकेशन प्रबंधित करें।\n• गोपनीयता नियम (BSA धारा 132): एडमिन को क्लाइंट-वकील की निजी चैट या केस फाइल पढ़ने की अनुमति नहीं है।",
            "Admin"
        )
    )
    "GU" -> listOf(
        GuideStep(
            "ક્લાયન્ટ / યુઝર (Client / User)",
            "• તમારા શહેર/જિલ્લાના વેરિફાઈડ (Verified) વકીલોને શોધો અને ફેવરિટ (Favorite) માં સેવ કરો.\n• કાયદાકીય બાબત પસંદ કરીને સીધી ઈન્ક્વાયરી (Enquiry) મોકલો.\n• પ્રાઈવેટ ચેટમાં વાત કરો અને કેસના PDF/ફોટો ડોક્યુમેન્ટ સુરક્ષિત રીતે અપલોડ કરો.\n• ડિજિટલ એગ્રીમેન્ટ પર સહી કરો, માઈલસ્ટોન માટે Sandbox Escrow માં પેમેન્ટ લોક કરો અને કામ પૂરું થયે પેમેન્ટ રિલીઝ કરો.",
            "Client"
        ),
        GuideStep(
            "એડવોકેટ / વકીલ (Advocate)",
            "• સ્ટેટ બાર કાઉન્સિલ એનરોલમેન્ટ નંબર અને ડોક્યુમેન્ટ સાથે રજિસ્ટ્રેશન કરો (BCI Rule 36 મુજબ).\n• ક્લાયન્ટની નવી ઈન્ક્વાયરી મેળવો, ચેટ કરો અને કામના તબક્કા (Milestones) તથા ફી પ્રસ્તાવિત કરો.\n• ડિજિટલ એગ્રીમેન્ટ બનાવીને સહી કરો, કામની ડિલિવરી સબમિટ કરો અને GST ઇન્વોઇસ / પેમેન્ટ રિક્વેસ્ટ મોકલો.\n• જરૂર પડે ત્યારે ક્લાયન્ટને પૂર્ણ કે આંશિક રિફંડ (Credit Note સાથે) આપી શકો છો.",
            "Advocate"
        ),
        GuideStep(
            "અધિકૃત એજન્ટ (Authorized Agent)",
            "• ક્લાયન્ટ વતી કાયદાકીય ઈન્ક્વાયરી નોંધાવો અને કેસનું સંકલન કરો.\n• કેસ અપડેટ, માઈલસ્ટોન અને ઇન્વોઇસના તમામ રિયલ-ટાઈમ નોટિફિકેશન મેળવો.",
            "Agent"
        ),
        GuideStep(
            "સુપર એડમિન (Super Admin)",
            "• નવા વકીલોના બાર કાઉન્સિલ ડોક્યુમેન્ટની ચકાસણી (Verify / Reject) કરો.\n• પેમેન્ટ વિવાદ (Escrow Dispute) માં મધ્યસ્થી કરી રિફંડ કે રિલીઝનો નિર્ણય આપો.\n• 3-ટ્રેક ફરિયાદ નિવારણ (Grievance Desk), BCI Rule 36 કંટ્રોલ્સ, ઓડિટ લોગ અને એડમિન નોટિફિકેશન સંભાળો.\n• ગુપ્તતા નિયમ (BSA કલમ 132): એડમિન ક્લાયન્ટ-વકીલની પ્રાઈવેટ ચેટ કે કેસ ફાઈલો વાંચી શકતા નથી.",
            "Admin"
        )
    )
    else -> listOf(
        GuideStep(
            "Client / User",
            "• Discover verified Advocates near your city/district and save Favorites.\n• Submit a legal enquiry with matter details, court, and opposing party (for conflict checks).\n• Chat confidentially, upload PDF/Image/Doc case files, and dual-sign the Digital Engagement Agreement.\n• Fund milestones or invoices into Sandbox Escrow and release funds only after reviewing deliverables.",
            "Client"
        ),
        GuideStep(
            "Advocate",
            "• Register with State Bar Council enrollment particulars & upload verification docs (BCI Rule 36 compliant).\n• Respond to enquiries, propose structured Milestones with fees & revision caps, and sign the Digital Agreement.\n• Submit deliverables, raise GST (SAC 998211) payment demands, and issue full/partial refunds with Credit Notes when needed.",
            "Advocate"
        ),
        GuideStep(
            "Authorized Agent",
            "• Initiate and coordinate legal enquiries on behalf of a client while keeping full transparency.\n• Receive live notifications for matter updates, milestones, agreements, and fee invoices.",
            "Agent"
        ),
        GuideStep(
            "Super Admin",
            "• Verify or reject Advocate Bar Council credentials and monitor account safety.\n• Arbitrate escalated Escrow payment disputes and moderate the 3-track Grievance Redressal Desk.\n• Manage BCI Rule 36 feature flags, view immutable audit logs, and receive Admin Broadcast notifications.\n• Privilege rule (BSA s.132): Admin CANNOT read private client–advocate chats or case documents.",
            "Admin"
        )
    )
}

private fun appFlowSteps(lang: String): List<GuideStep> = when (lang) {
    "HI" -> listOf(
        GuideStep("1. भाषा चुनें और साइन-इन करें", "अंग्रेज़ी, हिन्दी या गुजराती चुनें। DPDP सहमति स्वीकार करें और Google से साइन-इन कर अपनी भूमिका (Client / Advocate / Agent) चुनें।", "Step 1"),
        GuideStep("2. सत्यापित वकील खोजें", "शहर/ज़िला (GPS या मैनुअल), कानून के क्षेत्र (Civil, Criminal, Family आदि) और उपलब्धता के अनुसार वकील देखें।", "Step 2"),
        GuideStep("3. कानूनी इन्क्वायरी भेजें", "मामले का विवरण और विरोधी पक्ष का नाम (Conflict Check हेतु) भरें। वकील और एडमिन को तुरंत नोटिफिकेशन मिलता है।", "Step 3"),
        GuideStep("4. निजी चैट और केस दस्तावेज़", "केवल क्लाइंट और वकील के बीच सुरक्षित 1-to-1 चैट करें और PDF/इमेज केस फाइल अपलोड करें।", "Step 4"),
        GuideStep("5. माइलस्टोन और डिजिटल एग्रीमेंट", "वकील काम के चरण (Milestones) व फीस तय करते हैं। दोनों पक्ष Payment PIN से डिजिटल एग्रीमेंट पर साइन करते हैं, जो SHA-256 हैश से सील होता है।", "Step 5"),
        GuideStep("6. एस्क्रो पेमेंट और डिलीवरी", "क्लाइंट Sandbox Escrow में राशि लॉक करते हैं -> वकील काम शुरू कर डिलीवरी भेजते हैं -> क्लाइंट रिव्यू (या रिवीजन अनुरोध) के बाद पेमेंट रिलीज़ करते हैं।", "Step 6"),
        GuideStep("7. कार्य पूर्ण और फीडबैक", "मामला पूर्ण होने पर क्लाइंट फीडबैक/रेटिंग दे सकते हैं और सभी इनवॉइस व रसीदें रिकॉर्ड में सुरक्षित रहती हैं।", "Step 7")
    )
    "GU" -> listOf(
        GuideStep("1. ભાષા પસંદ કરો અને સાઈન-ઈન કરો", "English, हिन्दी અથવા ગુજરાતી પસંદ કરો. DPDP સંમતિ આપી Google થી સાઈન-ઈન કરો અને તમારી ભૂમિકા (Client / Advocate / Agent) પસંદ કરો.", "Step 1"),
        GuideStep("2. વેરિફાઈડ વકીલ શોધો", "શહેર/જિલ્લો (GPS કે મેન્યુઅલ), પ્રેક્ટિસ એરિયા (Civil, Criminal, Family વગેરે) અને ઉપલબ્ધતા મુજબ વકીલ શોધો.", "Step 2"),
        GuideStep("3. કાયદાકીય ઈન્ક્વાયરી મોકલો", "કેસની વિગત અને સામેના પક્ષનું નામ (Conflict Check માટે) લખો. વકીલ અને એડમિનને તરત નોટિફિકેશન મળે છે.", "Step 3"),
        GuideStep("4. પ્રાઈવેટ ચેટ અને કેસ ડોક્યુમેન્ટ", "માત્ર ક્લાયન્ટ અને વકીલ વચ્ચે સુરક્ષિત 1-to-1 ચેટ કરો અને PDF/ફોટો કેસ ફાઈલો અપલોડ કરો.", "Step 4"),
        GuideStep("5. માઈલસ્ટોન અને ડિજિટલ એગ્રીમેન્ટ", "વકીલ કામના તબક્કા (Milestones) અને ફી નક્કી કરે છે. બંને પક્ષ PIN દ્વારા ડિજિટલ એગ્રીમેન્ટ પર સહી કરે છે (SHA-256 સીલ સાથે).", "Step 5"),
        GuideStep("6. એસ્ક્રો પેમેન્ટ અને કામની ડિલિવરી", "ક્લાયન્ટ Sandbox Escrow માં રકમ લોક કરે -> વકીલ કામ શરૂ કરી ડિલિવરી મોકલે -> ક્લાયન્ટ ચકાસણી (કે રિવિઝન) બાદ પેમેન્ટ રિલીઝ કરે.", "Step 6"),
        GuideStep("7. કેસ પૂર્ણ અને ફીડબેક", "કામ પૂરું થયા બાદ ક્લાયન્ટ ફીડબેક/રેટિંગ આપી શકે છે અને બધા ઇન્વોઇસ તથા ક્રેડિટ નોટ સુરક્ષિત રહે છે.", "Step 7")
    )
    else -> listOf(
        GuideStep("1. Language, Consent & Google Sign-In", "Pick English, Hindi, or Gujarati, review the DPDP Privacy Policy & BCI Rule 36 Disclaimer, sign in with Google, and complete Client, Advocate, or Agent registration.", "Step 1"),
        GuideStep("2. Discover Verified Advocates", "Search by city/district (GPS or manual), practice area, court, and availability. Save Favorites for quick access.", "Step 2"),
        GuideStep("3. Submit Legal Enquiry", "Describe your legal matter and conflict party. Instant notifications are sent to the chosen Advocate and Super Admin.", "Step 3"),
        GuideStep("4. Private Chat & Case Documents Vault", "Discuss confidentially inside the Matter Workspace and upload PDFs, images, or Word files (isolated strictly to matter participants).", "Step 4"),
        GuideStep("5. Milestones & Dual-Signed Digital Agreement", "Advocate proposes clear Milestones with fees & revision limits. Both Advocate and Client apply SHA-256 timestamped digital signatures.", "Step 5"),
        GuideStep("6. Escrow Funding, Work Delivery & Revisions", "Client funds Sandbox Escrow -> Advocate starts work & submits deliverables -> Client requests bounded revisions or approves & releases Escrow.", "Step 6"),
        GuideStep("7. Completion, Receipts & Feedback", "Once work is completed, all GST invoices/credit notes remain tamper-sealed and the Client can submit post-completion feedback.", "Step 7")
    )
}

private fun paymentFlowSteps(lang: String): List<GuideStep> = when (lang) {
    "HI" -> listOf(
        GuideStep("चरण 1: पेमेंट मांग / इनवॉइस (Advocate -> Client)", "वकील किसी केस या माइलस्टोन के लिए GST (SAC 998211 — 0% या 18%) सहित इनवॉइस बनाते हैं। क्लाइंट को तुरंत 'Payment Requested' नोटिफिकेशन मिलता है।", "PENDING"),
        GuideStep("चरण 2: एस्क्रो वॉल्ट फंडिंग (Client -> Vault)", "क्लाइंट Payment PIN सत्यापित कर Sandbox UPI / Card / NetBanking से राशि Escrow में लॉक करते हैं (टेस्टिंग में ₹0 वास्तविक कटौती)। वकील व एडमिन को तुरंत नोटिफिकेशन मिलता है।", "ESCROW FUNDED"),
        GuideStep("चरण 3: कार्य डिलीवरी व रिवीजन", "फंड लॉक होने के बाद वकील काम पूरा कर डिलीवर करते हैं। क्लाइंट को नोटिफिकेशन मिलता है; ज़रूरत हो तो तय सीमा में रिवीजन मांग सकते हैं।", "DELIVERED"),
        GuideStep("चरण 4: अप्रूवल व फंड रिलीज़ (Vault -> Advocate)", "काम से संतुष्ट होने पर क्लाइंट या एजेंट Payment PIN से 'Approve & Release' करते हैं। नेट रिलीज़्ड राशि वकील के वॉलेट में आती है और SHA-256 हैश सील होता है।", "RELEASED"),
        GuideStep("चरण 5: 3-दिन की सुरक्षा क्लियरिंग अवधि (72 घंटे)", "फ्रीलांसिंग वेबसाइट की तरह, रिलीज़ हुई राशि 3 दिन (72 घंटे) के 'Pending Clearing' होल्ड में रहती है ताकि कोई विवाद न हो। लाइव काउंटडाउन पूरा होते ही राशि 'Available to Withdraw' में आ जाती है। (सैंडबॉक्स टेस्टिंग में सुपर एडमिन इसे तुरंत अनलॉक कर सकते हैं।)", "3-DAY CLEAR"),
        GuideStep("चरण 6: बैंक खाता (IFSC) या UPI में विड्रॉल (₹0 कमीशन)", "वकील 'Wallet -> Bank & UPI' में अपना बैंक खाता (IFSC सहित) या UPI ID जोड़कर न्यूनतम ₹500 की निकासी (Payment PIN से) अनुरोध कर सकते हैं। प्लेटफॉर्म कमीशन ₹0 है (BCI Rule 36 सुरक्षित)। सुपर एडमिन Sandbox UTR नंबर से सेटल करते हैं और वकील को रसीद व नोटिफिकेशन मिलता है।", "WITHDRAW UTR"),
        GuideStep("चरण 7: वकील द्वारा रिफंड (Advocate -> Client)", "यदि काम रद्द हो या आंशिक शुल्क लौटाना हो, तो वकील सीधे 'Issue Refund' कर सकते हैं। ऑटोमैटिक Credit Note (CN-*) बनता है और क्लाइंट को नोटिफिकेशन मिलता है।", "REFUNDED"),
        GuideStep("चरण 8: विवाद और सुपर एडमिन मध्यस्थता (Arbitration)", "मतभेद होने पर क्लाइंट 'Flag Dispute / Request Refund' कर सकते हैं। फंड फ्रीज़ हो जाता है और सुपर एडमिन जांच के बाद Release, Partial Refund या Full Refund तय करते हैं — दोनों पक्षों को नोटिफिकेशन मिलता है।", "ARBITRATION")
    )
    "GU" -> listOf(
        GuideStep("તબક્કો 1: પેમેન્ટ ડિમાન્ડ / ઇન્વોઇસ (Advocate -> Client)", "વકીલ કોઈપણ કેસ કે માઈલસ્ટોન માટે GST (SAC 998211 — 0% કે 18%) સાથે ઇન્વોઇસ બનાવે છે. ક્લાયન્ટને તરત 'Payment Requested' નોટિફિકેશન મળે છે.", "PENDING"),
        GuideStep("તબક્કો 2: એસ્ક્રો વોલ્ટ ફંડિંગ (Client -> Vault)", "ક્લાયન્ટ Payment PIN નાખીને Sandbox UPI / Card / NetBanking દ્વારા રકમ Escrow માં લોક કરે છે (ટેસ્ટિંગમાં ₹0 વાસ્તવિક ચાર્જ). વકીલ અને એડમિનને તરત નોટિફિકેશન મળે છે.", "ESCROW FUNDED"),
        GuideStep("તબક્કો 3: કામની ડિલિવરી અને રિવિઝન", "રકમ લોક થયા બાદ વકીલ કામ પૂરું કરીને સબમિટ કરે છે. ક્લાયન્ટને નોટિફિકેશન મળે છે; જરૂર હોય તો નક્કી મર્યાદામાં રિવિઝન માંગી શકે છે.", "DELIVERED"),
        GuideStep("તબક્કો 4: મંજૂરી અને ફંડ રિલીઝ (Vault -> Advocate)", "કામથી સંતુષ્ટ થયા બાદ ક્લાયન્ટ કે એજન્ટ Payment PIN દ્વારા 'Approve & Release' કરે છે. Net Released રકમ વકીલના વોલેટમાં આવે છે અને SHA-256 લેજર સીલ થાય છે.", "RELEASED"),
        GuideStep("તબક્કો 5: 3 દિવસનો સુરક્ષા ક્લિયરિંગ સમય (72 કલાક)", "ફ્રીલાન્સિંગ વેબસાઈટ મુજબ, રિલીઝ થયેલી રકમ 3 દિવસ (72 કલાક) માટે 'Pending Clearing' માં રહે છે જેથી વિવાદ સુરક્ષા રહે. લાઈવ કાઉન્ટડાઉન પૂરું થતાં રકમ 'Available to Withdraw' માં અનલોક થાય છે. (Sandbox ટેસ્ટિંગમાં સુપર એડમિન તેને તરત અનલોક કરી શકે છે.)", "3-DAY CLEAR"),
        GuideStep("તબક્કો 6: બેંક એકાઉન્ટ (IFSC) કે UPI માં વિડ્રોઅલ (₹0 કમિશન)", "વકીલ 'Wallet -> Bank & UPI' માં પોતાનું બેંક ખાતું (IFSC સાથે) કે UPI ID ઉમેરીને ઓછામાં ઓછા ₹500 (Payment PIN દ્વારા) વિડ્રો કરી શકે છે. પ્લેટફોર્મ કમિશન ₹0 છે (BCI Rule 36 સુરક્ષિત). સુપર એડમિન UTR નંબર સાથે સેટલ કરે એટલે વકીલને રસીદ અને નોટિફિકેશન મળે છે.", "WITHDRAW UTR"),
        GuideStep("તબક્કો 7: વકીલ તરફથી રિફંડ (Advocate -> Client)", "જો કામ રદ થાય કે આંશિક ફી પરત કરવી હોય, તો વકીલ સીધું 'Issue Refund' કરી શકે છે. Credit Note (CN-*) બને છે અને ક્લાયન્ટને નોટિફિકેશન મળે છે.", "REFUNDED"),
        GuideStep("તબક્કો 8: વિવાદ અને સુપર એડમિન મધ્યસ્થી (Arbitration)", "કોઈ મતભેદ હોય તો ક્લાયન્ટ 'Flag Dispute / Request Refund' કરી શકે છે. ફંડ ફ્રીઝ થાય છે અને સુપર એડમિન તપાસ બાદ Release, Partial કે Full Refund નો નિર્ણય આપે છે — બંનેને નોટિફિકેશન મળે છે.", "ARBITRATION")
    )
    else -> listOf(
        GuideStep("Stage 1: Payment Demand / GST Invoice (Advocate -> Client)", "Advocate creates an invoice (with optional 18% GST SAC 998211) or proposes a Milestone. The Client immediately receives a 'Payment Requested' notification.", "PENDING"),
        GuideStep("Stage 2: Escrow Vault Funding (Client -> Vault)", "Client enters their Payment Confirmation PIN and funds Sandbox Escrow (₹0 real money during testing). Both Advocate and Admin receive an instant 'Escrow Funded' notification.", "ESCROW FUNDED"),
        GuideStep("Stage 3: Work Execution, Delivery & Revisions", "Advocate completes the work and submits the deliverable. Client is notified to review, request a bounded revision, or approve.", "DELIVERED"),
        GuideStep("Stage 4: Approval & Escrow Release (Vault -> Advocate)", "Client or Agent enters Payment PIN and taps 'Approve & Release'. Net released funds credit to the Advocate's Wallet and the SHA-256 ledger hash is sealed.", "RELEASED"),
        GuideStep("Stage 5: 3-Day Security Clearing Hold (72 Hours)", "Just like freelancing platforms, Net Released Money enters a 3-day (72-hour) Clearing Hold with a live countdown for dispute safety before unlocking into 'Available to Withdraw'. (In Sandbox testing, Super Admin can unlock clearing early.)", "3-DAY CLEAR"),
        GuideStep("Stage 6: Withdraw to Bank (IFSC) or UPI (₹0 Commission)", "Advocate links an Indian Bank Account (IFSC) or UPI ID under 'Wallet -> Bank & UPI' and requests withdrawal (min ₹500, ₹0 BCI Rule 36 safe platform fee) with Payment PIN. Super Admin settles via Sandbox UTR and Advocate receives receipt & alert.", "WITHDRAW UTR"),
        GuideStep("Stage 7: Advocate-to-Client Refund (Credit Note)", "If a matter is cancelled or partial refund is owed, the Advocate can issue a Full or Partial Refund. A GST Credit Note (CN-*) is generated and Client & Admin are notified.", "REFUNDED"),
        GuideStep("Stage 8: Dispute Freeze & Super Admin Arbitration", "If Client flags a Dispute / Refund Request, funds stay frozen and Admin is notified. Super Admin arbitrates (Release, Partial Refund, or Full Refund) and both Client & Advocate are notified.", "ARBITRATION")
    )
}

private fun notificationsAndSafetySteps(lang: String): List<GuideStep> = when (lang) {
    "HI" -> listOf(
        GuideStep("हर भूमिका के लिए रियल-टाइम नोटिफिकेशन", "ऊपर घंटी (Bell) आइकन पर अनपढ़े अलर्ट की संख्या दिखती है। पेमेंट मांग, एस्क्रो फंडिंग, रिलीज़, रिफंड, डिजिटल एग्रीमेंट, चैट, डॉक्यूमेंट, वेरिफिकेशन और शिकायत अपडेट — हर ज़रूरी बदलाव संबंधित यूज़र और एडमिन को तुरंत दिखता है।", "Live Alerts"),
        GuideStep("बायोमेट्रिक लॉक, पेमेंट PIN और स्क्रीनशॉट शील्ड", "Security Center में App Vault Lock (Fingerprint/PIN), Payment Confirmation PIN (PBKDF2 हैश्ड) और Screenshot Shield (FLAG_SECURE) चालू कर सकते हैं।", "Security"),
        GuideStep("भारतीय कानून और 3-ट्रैक शिकायत निवारण", "सेटिंग्स में 12 भारतीय कानूनी नीतियाँ (DPDP Act, BCI Rule 36, Refund, Deletion), Consent Manager और 3-ट्रैक Grievance Center (24-48 घंटे पावती SLA) उपलब्ध हैं।", "India Law")
    )
    "GU" -> listOf(
        GuideStep("દરેક યુઝર માટે રિયલ-ટાઈમ નોટિફિકેશન", "ઉપર બેલ (Bell) આઈકોન પર ન વાંચેલા એલર્ટની સંખ્યા દેખાય છે. પેમેન્ટ ડિમાન્ડ, એસ્ક્રો ફંડિંગ, રિલીઝ, રિફંડ, ડિજિટલ એગ્રીમેન્ટ, ચેટ, ડોક્યુમેન્ટ, વેરિફિકેશન અને ફરિયાદ અપડેટ — દરેક જરૂરી ફેરફાર સંબંધિત યુઝર અને એડમિનને તરત મળે છે.", "Live Alerts"),
        GuideStep("બાયોમેટ્રિક લોક, પેમેન્ટ PIN અને સ્ક્રીનશોટ શીલ્ડ", "Security Center માં App Vault Lock (ફિંગરપ્રિન્ટ/PIN), Payment Confirmation PIN અને Screenshot Shield (FLAG_SECURE) ચાલુ કરી શકો છો.", "Security"),
        GuideStep("ભારતીય કાયદા અને 3-ટ્રેક ફરિયાદ નિવારણ", "સેટિંગ્સમાં 12 ભારતીય કાયદાકીય નીતિઓ (DPDP Act, BCI Rule 36, Refund, Deletion), Consent Manager અને 3-ટ્રેક Grievance Center (24-48 કલાક SLA) ઉપલબ્ધ છે.", "India Law")
    )
    else -> listOf(
        GuideStep("Real-Time Notifications for Every Role", "Tap the Bell icon in the top bar (or Super Admin Console) to view live alerts with unread counts. Payment requests, Escrow funding, releases, refunds, disputes, Digital Agreements, messages, case docs, Bar verification, and grievance actions notify the exact related users.", "Live Alerts"),
        GuideStep("App Vault Lock, Payment PIN & Screenshot Shield", "Protect confidential matters in Security Center using Biometric/PIN App Vault Lock, salted PBKDF2 Payment Confirmation PIN, and FLAG_SECURE screenshot blocking.", "Security"),
        GuideStep("India Legal Compliance & 3-Track Grievance Desk", "Access all 12 India-law policies, DPDP Consent Manager, instant DPDP Account Deletion, and the 3-track Grievance Redressal Center (Client, Advocate, Data Privacy/Security) anytime from Settings.", "India Law")
    )
}
