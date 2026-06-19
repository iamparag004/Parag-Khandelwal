package com.example

import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.*
import androidx.compose.animation.core.spring
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.ui.theme.*

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            MyApplicationTheme {
                Scaffold(
                    modifier = Modifier.fillMaxSize()
                ) { innerPadding ->
                    VoiceAIAssessorApp(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding)
                    )
                }
            }
        }
    }
}

// -------------------------------------------------------------
// DATA MODELS & STRUCTS
// -------------------------------------------------------------

data class Option(
    val score: Int?, // 1, 2, 3, 4, 5. Null for ND
    val scoreLabel: String,
    val text: String
)

data class Question(
    val id: String,
    val title: String,
    val description: String,
    val category: String,
    val options: List<Option>
)

data class SavedEvaluation(
    val id: String,
    val bankName: String,
    val auditorNotes: String,
    val scoreIndex: Float,
    val disclosedAverage: Float,
    val answers: Map<String, Option>,
    val timestamp: Long
)

data class MaturityMetrics(
    val maturityIndex: Float,
    val disclosedAverage: Float,
    val answeredCount: Int,
    val disclosedCount: Int,
    val ndCount: Int,
    val pillarMetrics: List<PillarMetric>
)

data class PillarMetric(
    val pillarName: String,
    val score: Int,
    val maxScore: Int,
    val percentage: Float
)

data class MaturityLevel(
    val tier: String,
    val title: String,
    val description: String,
    val color: Color
)

// -------------------------------------------------------------
// QUESTIONS REPOSITORY (Q1 - Q11 PRECISE COPY)
// -------------------------------------------------------------

val AssessmentQuestions = listOf(
    Question(
        id = "Q1",
        title = "Presence & Nature of Voice Assistant",
        description = "Does the bank have an AI-powered voice assistant or smart IVR?",
        category = "Core Capability & Scale",
        options = listOf(
            Option(1, "1", "No voice assistant or IVR of any kind"),
            Option(2, "2", "Basic IVR or call menu only, no AI"),
            Option(3, "3", "Branded voice assistant exists but limited capability"),
            Option(4, "4", "AI-powered voice assistant clearly active and widely available"),
            Option(5, "5", "Voice assistant is a primary service channel with proven scale"),
            Option(null, "ND", "No public evidence found")
        )
    ),
    Question(
        id = "Q2",
        title = "Speech Understanding & Dialogue NLU",
        description = "Can the system understand normal spoken language, or only fixed phrases and buttons?",
        category = "Core Capability & Scale",
        options = listOf(
            Option(1, "1", "Keypad only, no speech recognition"),
            Option(2, "2", "Fixed phrases only, \"say yes or no\" type"),
            Option(3, "3", "Understands common natural spoken requests"),
            Option(4, "4", "Handles varied phrasing, accents, and follow-up questions"),
            Option(5, "5", "Strong conversational AI, handles ambiguity and multi-turn context"),
            Option(null, "ND", "No public evidence found")
        )
    ),
    Question(
        id = "Q3",
        title = "Scope of Banking Tasks Handled",
        description = "What types of banking tasks can the voice assistant handle?",
        category = "Feature Range & Autonomy",
        options = listOf(
            Option(1, "1", "No meaningful tasks, only transfers to agent"),
            Option(2, "2", "1–3 simple tasks, e.g. balance or branch hours"),
            Option(3, "3", "Several routine tasks, e.g. payments, card status, account info"),
            Option(4, "4", "Broad set of banking tasks across multiple service types"),
            Option(5, "5", "Complex and multi-step journeys handled end-to-end"),
            Option(null, "ND", "No public evidence found")
        )
    ),
    Question(
        id = "Q4",
        title = "End-to-End Voice Transactions",
        description = "Can a customer complete a full transaction through voice without speaking to a human?",
        category = "Feature Range & Autonomy",
        options = listOf(
            Option(1, "1", "Can only provide information, no action completed"),
            Option(2, "2", "Starts tasks but cannot finish without human help"),
            Option(3, "3", "Completes limited low-risk actions, e.g. balance, PIN reset"),
            Option(4, "4", "Completes routine transactions fully through voice"),
            Option(5, "5", "Wide range of transactions completed end-to-end through voice"),
            Option(null, "ND", "No public evidence found")
        )
    ),
    Question(
        id = "Q5",
        title = "In-Channel Resolution / Containment Rate",
        description = "How often does the voice system resolve the issue without escalating to a live agent?",
        category = "Feature Range & Autonomy",
        options = listOf(
            Option(1, "1", "Very low, almost all calls go to agents"),
            Option(2, "2", "Low containment, below 25%"),
            Option(3, "3", "Moderate, 25% to 49% resolved by voice"),
            Option(4, "4", "Strong, 50% to 69% resolved without agent"),
            Option(5, "5", "Very high, 70% or above resolved through voice"),
            Option(null, "ND", "Containment rate not publicly disclosed")
        )
    ),
    Question(
        id = "Q6",
        title = "Handoff Context Preservation",
        description = "When escalating to an agent, does the voice system pass full context so the customer does not repeat?",
        category = "Handoff & Transition Quality",
        options = listOf(
            Option(1, "1", "No handoff support, customer starts over completely"),
            Option(2, "2", "Customer must repeat most details"),
            Option(3, "3", "Some context is passed, partial improvement"),
            Option(4, "4", "Most context including intent and account detail is transferred"),
            Option(5, "5", "Full context, transcript, and history transferred seamlessly"),
            Option(null, "ND", "No public evidence found")
        )
    ),
    Question(
        id = "Q7",
        title = "Interaction Personalization",
        description = "Does the voice assistant use customer account data or history to personalize the interaction?",
        category = "Personalization & Omnichannel",
        options = listOf(
            Option(1, "1", "No personalization, same response for every caller"),
            Option(2, "2", "Only uses customer name or account type"),
            Option(3, "3", "Basic account-based personalization, e.g. recent transactions"),
            Option(4, "4", "Strong context-aware personalization using history and behavior"),
            Option(5, "5", "Highly tailored using live context, behavior, and predictive signals"),
            Option(null, "ND", "No public evidence found")
        )
    ),
    Question(
        id = "Q8",
        title = "Proactive Outbound Guidance",
        description = "Does the bank use voice AI to proactively contact customers or guide them before they even ask?",
        category = "Personalization & Omnichannel",
        options = listOf(
            Option(1, "1", "No proactive behavior, system only responds to calls"),
            Option(2, "2", "Static reminders or pre-recorded alerts only"),
            Option(3, "3", "Basic proactive alerts, e.g. fraud or payment reminders"),
            Option(4, "4", "Contextual, behavior-based proactive guidance"),
            Option(5, "5", "Predictive and adaptive proactive support, driven by AI"),
            Option(null, "ND", "No public evidence found")
        )
    ),
    Question(
        id = "Q9",
        title = "Omnichannel Journey Continuation",
        description = "Is the voice assistant connected to mobile app, web, or chat so a customer can continue the journey?",
        category = "Personalization & Omnichannel",
        options = listOf(
            Option(1, "1", "Voice is fully isolated, no channel connection"),
            Option(2, "2", "Very limited links to other channels"),
            Option(3, "3", "Some integration with app or web"),
            Option(4, "4", "Journey continues across channels with context retained"),
            Option(5, "5", "Fully integrated omnichannel experience, no restarts needed"),
            Option(null, "ND", "No public evidence found")
        )
    ),
    Question(
        id = "Q10",
        title = "Fallback Escalation Smoothness",
        description = "When the voice assistant cannot handle a request, how smoothly does it transfer the customer?",
        category = "Handoff & Transition Quality",
        options = listOf(
            Option(1, "1", "Poor, customer gets disconnected or restarted"),
            Option(2, "2", "Escalation exists but with heavy friction"),
            Option(3, "3", "Escalation works, some context passed, moderate effort"),
            Option(4, "4", "Smooth escalation with most context passed"),
            Option(5, "5", "Seamless, intelligent escalation with full context and no repeat"),
            Option(null, "ND", "No public evidence found")
        )
    ),
    Question(
        id = "Q11",
        title = "Adoption & Usage Scale",
        description = "Is there public evidence that the voice assistant is being used at meaningful scale?",
        category = "Core Capability & Scale",
        options = listOf(
            Option(1, "1", "No evidence of real usage"),
            Option(2, "2", "Pilot or demo mention only"),
            Option(3, "3", "Limited public evidence, one press release or blog"),
            Option(4, "4", "Clear public evidence of material adoption"),
            Option(5, "5", "Strong operational proof with volumes, stats, or investor disclosures"),
            Option(null, "ND", "No public evidence found")
        )
    )
)

// -------------------------------------------------------------
// VIEW MODEL FOR LOCAL IN-MEMORY STATE & COMPILATION SAFETY
// -------------------------------------------------------------

class AssessmentViewModel : ViewModel() {
    var bankName by mutableStateOf("")
    var auditorNotes by mutableStateOf("")
    val selectedAnswers = mutableStateMapOf<String, Option>()
    
    // Collapsed/Expanded status list
    val expandedQuestions = mutableStateMapOf<String, Boolean>().apply {
        put("Q1", true) // Expand Q1 initially
    }
    
    var showResults by mutableStateOf(false)
    val evaluationHistory = mutableStateListOf<SavedEvaluation>()

    fun toggleExpanded(questionId: String) {
        val current = expandedQuestions[questionId] ?: false
        expandedQuestions[questionId] = !current
    }

    fun selectAnswer(questionId: String, option: Option) {
        selectedAnswers[questionId] = option
        expandedQuestions[questionId] = false
        
        // Auto expand next unanswered question
        val currentIndex = AssessmentQuestions.indexOfFirst { it.id == questionId }
        if (currentIndex in 0 until AssessmentQuestions.size - 1) {
            val nextId = AssessmentQuestions[currentIndex + 1].id
            if (!selectedAnswers.containsKey(nextId)) {
                expandedQuestions[nextId] = true
            }
        }
    }

    fun autofillHighMaturity() {
        bankName = "Apex Capital Bank"
        auditorNotes = "Audited via public investor deck updates, ESG report, and voice application walkthroughs."
        selectedAnswers.clear()
        selectedAnswers["Q1"] = AssessmentQuestions[0].options[4] // 5
        selectedAnswers["Q2"] = AssessmentQuestions[1].options[4] // 5
        selectedAnswers["Q3"] = AssessmentQuestions[2].options[3] // 4
        selectedAnswers["Q4"] = AssessmentQuestions[3].options[3] // 4
        selectedAnswers["Q5"] = AssessmentQuestions[4].options[3] // 4
        selectedAnswers["Q6"] = AssessmentQuestions[5].options[4] // 5 (Seamless Context)
        selectedAnswers["Q7"] = AssessmentQuestions[6].options[4] // 5 (Highly tailored)
        selectedAnswers["Q8"] = AssessmentQuestions[7].options[3] // 4 (Contextual)
        selectedAnswers["Q9"] = AssessmentQuestions[8].options[4] // 5 (Fully integrated)
        selectedAnswers["Q10"] = AssessmentQuestions[9].options[4] // 5 (Intelligent fallback)
        selectedAnswers["Q11"] = AssessmentQuestions[10].options[4] // 5 (Million+ logs scale)
        showResults = true
    }

    fun autofillBasicMaturity() {
        bankName = "Heritage Legacy Savings"
        auditorNotes = "Legacy touchtone keypad IVR with no active natural language understanding."
        selectedAnswers.clear()
        selectedAnswers["Q1"] = AssessmentQuestions[0].options[1] // 2
        selectedAnswers["Q2"] = AssessmentQuestions[1].options[0] // 1
        selectedAnswers["Q3"] = AssessmentQuestions[2].options[1] // 2
        selectedAnswers["Q4"] = AssessmentQuestions[3].options[0] // 1
        selectedAnswers["Q5"] = AssessmentQuestions[4].options[0] // 1
        selectedAnswers["Q6"] = AssessmentQuestions[5].options[0] // 1
        selectedAnswers["Q7"] = AssessmentQuestions[6].options[0] // 1
        selectedAnswers["Q8"] = AssessmentQuestions[7].options[0] // 1
        selectedAnswers["Q9"] = AssessmentQuestions[8].options[0] // 1
        selectedAnswers["Q10"] = AssessmentQuestions[9].options[0] // 1
        selectedAnswers["Q11"] = AssessmentQuestions[10].options[0] // 1
        showResults = true
    }

    fun autofillMixedWithND() {
        bankName = "Metro Alliance Bank"
        auditorNotes = "Regional player with modern mobile integrations but undisclosed containment statistics."
        selectedAnswers.clear()
        selectedAnswers["Q1"] = AssessmentQuestions[0].options[3] // 4
        selectedAnswers["Q2"] = AssessmentQuestions[1].options[2] // 3
        selectedAnswers["Q3"] = AssessmentQuestions[2].options[2] // 3
        selectedAnswers["Q4"] = AssessmentQuestions[3].options[2] // 3
        selectedAnswers["Q5"] = AssessmentQuestions[4].options[5] // ND
        selectedAnswers["Q6"] = AssessmentQuestions[5].options[2] // 3
        selectedAnswers["Q7"] = AssessmentQuestions[6].options[5] // ND
        selectedAnswers["Q8"] = AssessmentQuestions[7].options[1] // 2
        selectedAnswers["Q9"] = AssessmentQuestions[8].options[2] // 3
        selectedAnswers["Q10"] = AssessmentQuestions[9].options[2] // 3
        selectedAnswers["Q11"] = AssessmentQuestions[10].options[5] // ND
        showResults = true
    }

    fun clearForm() {
        bankName = ""
        auditorNotes = ""
        selectedAnswers.clear()
        expandedQuestions.clear()
        expandedQuestions["Q1"] = true
        showResults = false
    }

    fun calculateMaturityMetrics(answers: Map<String, Option>): MaturityMetrics {
        var totalPoints = 0
        var totalPossible = 11 * 5 // 11 questions, max 5 points each
        var answeredCount = 0
        
        var numericSum = 0
        var numericCount = 0
        
        // Pillar scores map
        val pillarScores = mutableMapOf<String, Int>()
        val pillarTotals = mutableMapOf<String, Int>()
        
        for (q in AssessmentQuestions) {
            val ans = answers[q.id]
            val score = ans?.score ?: 0 // ND treated as 0
            
            totalPoints += score
            if (ans != null) {
                answeredCount++
                if (ans.score != null) {
                    numericSum += ans.score
                    numericCount++
                }
            }
            
            // Pillar scores mapping
            val currentPillarScore = pillarScores[q.category] ?: 0
            pillarScores[q.category] = currentPillarScore + score
            
            val currentPillarTotal = pillarTotals[q.category] ?: 0
            pillarTotals[q.category] = currentPillarTotal + 5
        }
        
        val maturityIndex = if (totalPossible > 0) (totalPoints.toFloat() / totalPossible.toFloat() * 100f) else 0f
        val disclosedAvg = if (numericCount > 0) (numericSum.toFloat() / numericCount.toFloat()) else 0f
        
        // Ensure all categories exist in output
        val pillarsOrdered = listOf(
            "Core Capability & Scale",
            "Feature Range & Autonomy",
            "Personalization & Omnichannel",
            "Handoff & Transition Quality"
        )
        
        val pillarResults = pillarsOrdered.map { pillarName ->
            val score = pillarScores[pillarName] ?: 0
            val maxScore = pillarTotals[pillarName] ?: 15
            val pct = if (maxScore > 0) (score.toFloat() / maxScore.toFloat() * 100f) else 0f
            PillarMetric(pillarName, score, maxScore, pct)
        }
        
        return MaturityMetrics(
            maturityIndex = maturityIndex,
            disclosedAverage = disclosedAvg,
            answeredCount = answeredCount,
            disclosedCount = numericCount,
            ndCount = answeredCount - numericCount,
            pillarMetrics = pillarResults
        )
    }

    fun saveToHistory() {
        if (bankName.isBlank()) return
        val metrics = calculateMaturityMetrics(selectedAnswers)
        val answersCopy = selectedAnswers.toMap()
        
        // Remove existing audit of same bank to avoid redundancy
        evaluationHistory.removeAll { it.bankName.equals(bankName, ignoreCase = true) }
        
        evaluationHistory.add(
            0,
            SavedEvaluation(
                id = System.currentTimeMillis().toString(),
                bankName = bankName,
                auditorNotes = auditorNotes,
                scoreIndex = metrics.maturityIndex,
                disclosedAverage = metrics.disclosedAverage,
                answers = answersCopy,
                timestamp = System.currentTimeMillis()
            )
        )
    }

    fun loadFromHistory(evaluation: SavedEvaluation) {
        bankName = evaluation.bankName
        auditorNotes = evaluation.auditorNotes
        selectedAnswers.clear()
        selectedAnswers.putAll(evaluation.answers)
        expandedQuestions.clear()
        expandedQuestions["Q1"] = true
        showResults = true
    }

    fun deleteFromHistory(evaluation: SavedEvaluation) {
        evaluationHistory.remove(evaluation)
    }
}

// -------------------------------------------------------------
// CLASSIFICATION LEVEL METRIC DEFINITION
// -------------------------------------------------------------

fun getMaturityLevel(score: Float): MaturityLevel {
    return when {
        score >= 82f -> MaturityLevel(
            "Tier 5",
            "Maturity Leader",
            "Full voice automation at proven scale. Operates with dynamic behavior analytics, cohesive context-aware proactive alerts, and frictionless omnichannel transitions.",
            Emerald500
        )
        score >= 62f -> MaturityLevel(
            "Tier 4",
            "Advanced Proactive",
            "NLU-capable voice portal supporting standard accounts transactions with healthy automated containment and high-quality teller context passing.",
            Cyan600
        )
        score >= 42f -> MaturityLevel(
            "Tier 3",
            "Conversational Automator",
            "Supports common routing, balances, or card status checks. Basic speech understanding exists alongside generic transfer logic.",
            Indigo600
        )
        score >= 22f -> MaturityLevel(
            "Tier 2",
            "Interactive Voice",
            "Legacy speak-routing system or structured keypad. Containment is low, and caller must restart credentials upon live agent transfers.",
            Amber500
        )
        else -> MaturityLevel(
            "Tier 1",
            "Traditional Static Routing",
            "No active AI assistant. Caller relies strictly on DTMF keypress menus, static pre-recorded prompts, or manual operator desks.",
            Rose500
        )
    }
}

// -------------------------------------------------------------
// PERSONALIZED MATURITY ROADMAP RECOMMENDATIONS
// -------------------------------------------------------------

fun getRecommendations(answers: Map<String, Option>): List<String> {
    val recs = mutableListOf<String>()
    
    val q1 = answers["Q1"]?.score ?: 0
    if (q1 < 4) {
        recs.add("**Conversational Assistant**: Upgrade old-school push-button menus with a smart conversational voice assistant that actively greets the caller.")
    }
    val q2 = answers["Q2"]?.score ?: 0
    if (q2 < 4) {
        recs.add("**Speech Recognition (NLU)**: Replace rigid phrase matching ('say yes or no') with a flexible Natural Language Processing core to recognize accents and varied phrasings.")
    }
    val q3 = answers["Q3"]?.score ?: 0
    if (q3 < 4) {
        recs.add("**Task Autonomy Expansion**: Integrate transactional APIs in-channel so users can perform routine checks like card limits, lock requests, and pin updates without waiting.")
    }
    val q4 = answers["Q4"]?.score ?: 0
    if (q4 < 4) {
        recs.add("**Safe Voice Transactions**: Build secure biometric / MFA voice passwords to let customers complete full sensitive financial routing without human supervisors.")
    }
    val q5 = answers["Q5"]?.score ?: 0
    if (q5 < 4) {
        recs.add("**In-Channel Containment**: Audit call logs to address recurring voice-intent drops, aiming for voice resolution targets above 50% without agent loop escalation.")
    }
    val q6 = answers["Q6"]?.score ?: 0
    if (q6 < 4) {
        recs.add("**Agent Handoff Sync**: Setup automatic Computer Telephony Integration (CTI) streams to bridge real-time user-speech transcripts directly to active human agents.")
    }
    val q7 = answers["Q7"]?.score ?: 0
    if (q7 < 4) {
        recs.add("**CRM Data Personalization**: Link customer profiles to the active call flow to offer immediate contextual support suggestions ('e.g., I noticed your card was locked...').")
    }
    val q8 = answers["Q8"]?.score ?: 0
    if (q8 < 4) {
        recs.add("**Proactive Alert Voice AI**: Go beyond static SMS batches to deploy real-time outbound alert calls for fraud detection or payment risks, backed by natural voice guidance.")
    }
    val q9 = answers["Q9"]?.score ?: 0
    if (q9 < 4) {
        recs.add("**Omnichannel Collaboration**: Connect voice channels to web self-care or mobile apps so users can confirm passwords visually inside app screens during voice calls.")
    }
    val q10 = answers["Q10"]?.score ?: 0
    if (q10 < 4) {
        recs.add("**Smarter Transfer Queues**: Establish warm, intent-based queues directly to correct departments rather than generalized manual triage desks.")
    }
    val q11 = answers["Q11"]?.score ?: 0
    if (q11 < 4) {
        recs.add("**Scale & Public Integrity**: Increase market credibility and investor value by disclosing annual volume and self-service metrics publicly.")
    }
    
    return recs
}

// -------------------------------------------------------------
// MARKDOWN GENERATOR FOR PROFESSIONAL EXPORT
// -------------------------------------------------------------

fun generateMarkdownReport(
    bankName: String,
    notes: String,
    metrics: MaturityMetrics,
    answers: Map<String, Option>
): String {
    val level = getMaturityLevel(metrics.maturityIndex)
    val sb = StringBuilder()
    sb.append("# BANK VOICE AI MATURITY SCORECARD\n")
    sb.append("=========================================\n\n")
    sb.append("### Target Bank: **$bankName**\n")
    if (notes.isNotBlank()) {
        sb.append("### Scope Notes:\n> $notes\n\n")
    }
    sb.append("## EXECUTIVE SUMMARY MATRIX\n")
    sb.append("-----------------------------------------\n")
    sb.append("- **Maturity Index Score**: **${"%.1f".format(metrics.maturityIndex)}%**\n")
    sb.append("- **Maturity Tier**: **${level.title} (${level.tier})**\n")
    sb.append("- **Pillar Description**: ${level.description}\n")
    sb.append("- **Disclosed Capability Average**: **${"%.2f".format(metrics.disclosedAverage)} / 5.0** (Based on positive evidence)\n")
    sb.append("- **Undisclosed / Missing Evidence Parameters (ND)**: **${metrics.ndCount}** out of 11 indicators\n\n")
    
    sb.append("## STANDARDISED PILLAR ANALYSIS\n")
    sb.append("-----------------------------------------\n")
    for (pm in metrics.pillarMetrics) {
        sb.append("- **${pm.pillarName}**: **${"%.1f".format(pm.percentage)}%** (${pm.score}/${pm.maxScore} pts)\n")
    }
    sb.append("\n")
    
    sb.append("## DETAILED AUDIT LOG VALUES\n")
    sb.append("-----------------------------------------\n")
    for (q in AssessmentQuestions) {
        val ans = answers[q.id]
        val lbl = ans?.scoreLabel ?: "Not Answered"
        val txt = ans?.text ?: "No evaluation recorded"
        sb.append("#### ${q.id}: ${q.title}\n")
        sb.append("> *${q.description}*\n")
        sb.append("- **Selected Option**: **[$lbl]** - $txt\n\n")
    }
    
    sb.append("## HIGH-IMPACT OPTIMIZATION ROADMAP\n")
    sb.append("-----------------------------------------\n")
    val recs = getRecommendations(answers)
    if (recs.isNotEmpty()) {
        for (rec in recs) {
            sb.append("- $rec\n")
        }
    } else {
        sb.append("- Excellent performance across all audited voice criteria. Continue normal analytics reporting feedback cycles.\n")
    }
    
    return sb.toString()
}

// -------------------------------------------------------------
// CORE JEPACK COMPOSE UI ROUTER
// -------------------------------------------------------------

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun VoiceAIAssessorApp(
    modifier: Modifier = Modifier,
    viewModel: AssessmentViewModel = viewModel()
) {
    val context = LocalContext.current
    val clipboardManager = LocalClipboardManager.current
    val metrics = viewModel.calculateMaturityMetrics(viewModel.selectedAnswers)
    
    val scrollState = rememberScrollState()
    
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF050810))
            .drawBehind {
                // Mesh Gradient glowing radial gradients as in HTML classes
                // 1. Top-Left Indigo Gradient
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(Color(0xFF4F46E5).copy(alpha = 0.28f), Color.Transparent),
                        center = Offset(size.width * -0.05f, size.height * -0.05f),
                        radius = size.width * 0.9f
                    ),
                    radius = size.width * 0.9f,
                    center = Offset(size.width * -0.05f, size.height * -0.05f)
                )
                // 2. Bottom-Right Emerald Gradient
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(Color(0xFF047857).copy(alpha = 0.22f), Color.Transparent),
                        center = Offset(size.width * 1.05f, size.height * 1.05f),
                        radius = size.width * 1.1f
                    ),
                    radius = size.width * 1.1f,
                    center = Offset(size.width * 1.05f, size.height * 1.05f)
                )
            }
    ) {
        Column(
            modifier = modifier
                .fillMaxSize()
                .verticalScroll(scrollState)
        ) {
            // APP BAR & HEADER (RELATIVE Z-10 IN HTML, TRANSPARENT/FROSTED ACCENTS)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp, vertical = 24.dp)
            ) {
                Column {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column {
                            Text(
                                text = "MATURITY AUDIT",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFF818CF8), // indigo-300
                                letterSpacing = 2.sp
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = "Banking Voice AI",
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.SemiBold,
                                color = Color.White
                            )
                        }
                        
                        // Small floating indicator
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(40.dp)
                                .background(Color.White.copy(alpha = 0.05f), CircleShape)
                                .border(1.dp, Color.White.copy(alpha = 0.1f), CircleShape)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Call,
                                contentDescription = "Voice app logo icon",
                                tint = Color(0xFF818CF8),
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    Text(
                        text = "Smart IVR & Conversational Maturity Index",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = Color.White.copy(alpha = 0.9f)
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Measure a bank's telephony NLU, channel containment, agent context-handoffs, personalization, and operational scale under the standard 11-point maturity specification.",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(0xFF94A3B8), // slate-400
                        lineHeight = 16.sp
                    )

                    Spacer(modifier = Modifier.height(16.dp))

                    // Progress bar matching HTML design block exactly
                    val progressCount = viewModel.selectedAnswers.size
                    val progressPercent = progressCount.toFloat() / 11f
                    
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .background(Color.White.copy(alpha = 0.1f), CircleShape)
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxHeight()
                                .fillMaxWidth(fraction = if (progressPercent > 0f) progressPercent else 0.01f)
                                .background(Color(0xFF818CF8), CircleShape) // indigo-400 equivalent
                        )
                    }
                    
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Question $progressCount of 11",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color(0xFF94A3B8) // slate-400
                        )
                        Text(
                            text = "${(progressPercent * 100).toInt()}% Complete",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color(0xFF818CF8), // indigo-300
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
            
            Column(
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)
            ) {
                // STEP 1: GENERAL BANK CARD DATA ENTRY (FROSTED GLASS CARD STYLE)
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 20.dp)
                        .testTag("bank_info_card"),
                    shape = RoundedCornerShape(24.dp), // Rich rounded 3xl/24dp corners
                    colors = CardDefaults.cardColors(
                        containerColor = Color.White.copy(alpha = 0.05f) // 5% translucent white
                    ),
                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.12f)), // 12% translucent white border
                    elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
                ) {
                Column(modifier = Modifier.padding(18.dp)) {
                    Text(
                        text = "1. Bank Identification",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(bottom = 12.dp)
                    )
                    
                    OutlinedTextField(
                        value = viewModel.bankName,
                        onValueChange = { viewModel.bankName = it },
                        label = { Text("Bank Name (e.g. Citibank, Axis Bank)") },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Default.Home,
                                contentDescription = "Bank Icon",
                                tint = MaterialTheme.colorScheme.primary
                            )
                        },
                        trailingIcon = {
                            if (viewModel.bankName.isNotEmpty()) {
                                IconButton(onClick = { viewModel.bankName = "" }) {
                                    Icon(
                                        imageVector = Icons.Default.Clear,
                                        contentDescription = "Clear fields value"
                                    )
                                }
                            }
                        },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("bank_name_input")
                            .padding(bottom = 12.dp)
                    )
                    
                    OutlinedTextField(
                        value = viewModel.auditorNotes,
                        onValueChange = { viewModel.auditorNotes = it },
                        label = { Text("Audit Scope / Notes / References (Optional)") },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Default.Edit,
                                contentDescription = "Edit Notes Icon"
                            )
                        },
                        maxLines = 3,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("auditor_notes_input")
                    )
                    
                    // QUICK SIMULATOR DECK TRIGGER BUTTONS
                    Text(
                        text = "Quick Demo Templates (Prefill Answers):",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
                        modifier = Modifier.padding(top = 16.dp, bottom = 8.dp)
                    )
                    
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = { viewModel.autofillHighMaturity() },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = Cyan600
                            ),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(38.dp)
                                .testTag("prefill_high_btn")
                        ) {
                            Text(
                                "High AI Demo", 
                                fontSize = 11.sp, 
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        
                        Button(
                            onClick = { viewModel.autofillMixedWithND() },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = Indigo600
                            ),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(38.dp)
                                .testTag("prefill_mixed_btn")
                        ) {
                            Text(
                                "Mixed with ND", 
                                fontSize = 11.sp, 
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        Button(
                            onClick = { viewModel.autofillBasicMaturity() },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f)
                            ),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(38.dp)
                                .testTag("prefill_basic_btn")
                        ) {
                            Text(
                                "Legacy Menu", 
                                fontSize = 11.sp, 
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
            
            // ACCORDION FORM STATE HEADER PANEL
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 12.dp, start = 4.dp, end = 4.dp)
            ) {
                Column {
                    Text(
                        text = "2. Core Performance Parameters",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = "Select appropriate standard score 1-5 or ND",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.6f)
                    )
                }
                
                Box(
                    modifier = Modifier
                        .background(
                            color = if (viewModel.selectedAnswers.size == 11) Emerald500.copy(alpha = 0.15f) else MaterialTheme.colorScheme.primary.copy(alpha = 0.1f),
                            shape = RoundedCornerShape(12.dp)
                        )
                        .padding(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    Text(
                        text = "${viewModel.selectedAnswers.size} / 11 Done",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = if (viewModel.selectedAnswers.size == 11) Emerald500 else MaterialTheme.colorScheme.primary
                    )
                }
            }
            
            // 11 DETAILED INTERACTIVE CARDS WITH FROSTED GLASS DESIGNS
            AssessmentQuestions.forEach { question ->
                val isExpanded = viewModel.expandedQuestions[question.id] ?: false
                val selectedOption = viewModel.selectedAnswers[question.id]
                
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 5.dp)
                        .clickable { viewModel.toggleExpanded(question.id) }
                        .testTag("question_card_${question.id}"),
                    colors = CardDefaults.cardColors(
                        containerColor = if (isExpanded) {
                            Color.White.copy(alpha = 0.08f)
                        } else {
                            Color.White.copy(alpha = 0.04f)
                        }
                    ),
                    shape = RoundedCornerShape(20.dp),
                    border = BorderStroke(
                        width = 1.dp,
                        color = if (isExpanded) {
                            Color(0xFF818CF8).copy(alpha = 0.4f) // Glowing Indigo Border
                        } else if (selectedOption != null) {
                            Color(0xFF10B981).copy(alpha = 0.35f) // Completed Emerald Border
                        } else {
                            Color.White.copy(alpha = 0.08f) // Subtle Glass Border
                        }
                    ),
                    elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp)
                    ) {
                        // HEADER ROW OF INDIVIDUAL CARD
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            // ID Badge
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(36.dp)
                                    .background(
                                        color = if (selectedOption != null) Color(0xFF10B981).copy(alpha = 0.15f) else Color(0xFF818CF8).copy(alpha = 0.15f),
                                        shape = RoundedCornerShape(8.dp)
                                    )
                            ) {
                                Text(
                                    text = question.id,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 14.sp,
                                    color = if (selectedOption != null) Color(0xFF34D399) else Color(0xFF818CF8)
                                )
                            }
                            
                            Spacer(modifier = Modifier.width(12.dp))
                            
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = question.title,
                                    style = MaterialTheme.typography.bodyLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White
                                )
                                Text(
                                    text = question.category,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Medium,
                                    color = Color(0xFF94A3B8) // slate-400
                                )
                            }
                            
                            Icon(
                                imageVector = if (isExpanded) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                                contentDescription = if (isExpanded) "Collapse" else "Expand",
                                tint = Color.White.copy(alpha = 0.6f)
                            )
                        }
                        
                        // IF NOT EXPANDED AND AN ANSWER IS SELECTED, SUMMARY BADGE SHOWS
                        AnimatedVisibility(
                            visible = !isExpanded && selectedOption != null,
                            enter = fadeIn() + expandVertically(),
                            exit = fadeOut() + shrinkVertically()
                        ) {
                            Surface(
                                color = Color.White.copy(alpha = 0.02f),
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(0.5.dp, Color.White.copy(alpha = 0.05f)),
                                modifier = Modifier
                                    .padding(top = 10.dp)
                                    .fillMaxWidth()
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                                ) {
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier
                                            .size(24.dp)
                                            .background(
                                                color = if (selectedOption?.score != null) Color(0xFF10B981) else Color(0xFF64748B),
                                                shape = CircleShape
                                            )
                                    ) {
                                        Text(
                                            text = selectedOption?.scoreLabel ?: "ND",
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 11.sp,
                                            color = Color.White
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Text(
                                        text = selectedOption?.text ?: "",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = Color(0xFFCBD5E1), // slate-300
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Icon(
                                        imageVector = Icons.Default.CheckCircle,
                                        contentDescription = "Answer logged",
                                        tint = Color(0xFF10B981),
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                        }
                        
                        // EXPANDED RADIO CHOICE SELECTION PANEL
                        AnimatedVisibility(
                            visible = isExpanded,
                            enter = fadeIn() + expandVertically(),
                            exit = fadeOut() + shrinkVertically()
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 12.dp)
                            ) {
                                HorizontalDivider(
                                    color = Color.White.copy(alpha = 0.08f),
                                    modifier = Modifier.padding(bottom = 8.dp)
                                )
                                
                                Text(
                                    text = question.description,
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.Medium,
                                    color = Color(0xFF94A3B8), // slate-400
                                    modifier = Modifier.padding(bottom = 12.dp)
                                )
                                
                                question.options.forEach { option ->
                                    val isSelected = selectedOption == option
                                    
                                    Card(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(vertical = 4.dp)
                                            .clickable { viewModel.selectAnswer(question.id, option) },
                                        shape = RoundedCornerShape(16.dp),
                                        colors = CardDefaults.cardColors(
                                            containerColor = if (isSelected) Color(0xFF4F46E5).copy(alpha = 0.20f) else Color.White.copy(alpha = 0.04f)
                                        ),
                                        border = BorderStroke(
                                            width = 1.dp,
                                            color = if (isSelected) Color(0xFF818CF8).copy(alpha = 0.40f) else Color.White.copy(alpha = 0.05f)
                                        )
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 14.dp, vertical = 12.dp)
                                        ) {
                                            // Custom Radio Circle matching HTML specifications exactly
                                            Box(
                                                contentAlignment = Alignment.Center,
                                                modifier = Modifier
                                                    .size(20.dp)
                                                    .background(Color.Transparent, CircleShape)
                                                    .border(
                                                        width = 2.dp,
                                                        color = if (isSelected) Color(0xFF818CF8) else Color(0xFF475569),
                                                        shape = CircleShape
                                                    )
                                            ) {
                                                if (isSelected) {
                                                    Box(
                                                        modifier = Modifier
                                                            .size(8.dp)
                                                            .background(Color(0xFF818CF8), CircleShape)
                                                    )
                                                }
                                            }
                                            
                                            Spacer(modifier = Modifier.width(14.dp))
                                            
                                            // Badge index inside choice row
                                            Box(
                                                contentAlignment = Alignment.Center,
                                                modifier = Modifier
                                                    .size(24.dp)
                                                    .background(
                                                        color = if (isSelected) {
                                                            if (option.score != null) Color(0xFF10B981) else Color(0xFF64748B)
                                                        } else {
                                                            Color.White.copy(alpha = 0.1f)
                                                        },
                                                        shape = RoundedCornerShape(6.dp)
                                                    )
                                            ) {
                                                Text(
                                                    text = option.scoreLabel,
                                                    color = Color.White,
                                                    fontWeight = FontWeight.Bold,
                                                    fontSize = 11.sp
                                                )
                                            }
                                            
                                            Spacer(modifier = Modifier.width(12.dp))
                                            
                                            Text(
                                                text = option.text,
                                                style = MaterialTheme.typography.bodyMedium,
                                                fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                                                color = if (isSelected) Color.White else Color(0xFFCBD5E1),
                                                modifier = Modifier.weight(1f)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
            
            // ACTION TRIGGER: CALCULATE FULL ANALYSIS
            Button(
                onClick = {
                    if (viewModel.bankName.isBlank()) {
                        Toast.makeText(context, "Please enter the Bank Name to compute audit results.", Toast.LENGTH_LONG).show()
                    } else if (viewModel.selectedAnswers.size < 11) {
                        Toast.makeText(context, "Please evaluate all 11 core criteria before calculating.", Toast.LENGTH_LONG).show()
                    } else {
                        viewModel.showResults = true
                        viewModel.saveToHistory()
                        Toast.makeText(context, "Voice AI Scorecard calculated successfully!", Toast.LENGTH_SHORT).show()
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 16.dp)
                    .height(54.dp)
                    .testTag("calculate_score_button"),
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary
                )
            ) {
                Icon(
                    imageVector = Icons.Default.Star,
                    contentDescription = "Analysis calculation icon",
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = "Calculate Maturity Scorecard",
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold
                )
            }
            
            // IF THE SCORE IS TO BE PRESENTED EXTREMELY VISUALLY
            AnimatedVisibility(
                visible = viewModel.showResults && viewModel.bankName.isNotBlank(),
                enter = fadeIn() + expandVertically(),
                exit = fadeOut() + shrinkVertically()
            ) {
                val scoreLevel = getMaturityLevel(metrics.maturityIndex)
                
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 10.dp)
                ) {
                    
                    // CARD 3: MAIN SUMMARY RESULTS (GLORIOUS GLASS CARD STYLE)
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 16.dp)
                            .testTag("results_dashboard_card"),
                        shape = RoundedCornerShape(24.dp), // Rich rounded corners
                        colors = CardDefaults.cardColors(
                            containerColor = Color.White.copy(alpha = 0.05f) // 5% translucent white
                        ),
                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.12f)), // Translucent border
                        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
                    ) {
                        Column(
                            modifier = Modifier.padding(20.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = "AUDIT RESULTS SCORECARD",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = Cyan400,
                                modifier = Modifier.padding(bottom = 6.dp)
                            )
                            
                            Text(
                                text = viewModel.bankName,
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.ExtraBold,
                                color = Color.White,
                                textAlign = TextAlign.Center
                            )
                            
                            Spacer(modifier = Modifier.height(20.dp))
                            
                            // VISUAL SCORE CIRCLE
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(160.dp)
                                    .drawBehind {
                                        // Draw thick visual background score arc
                                        drawCircle(
                                            color = Color.White.copy(alpha = 0.08f),
                                            radius = size.minDimension / 2f
                                        )
                                    }
                             ) {
                                CircularProgressIndicator(
                                    progress = { metrics.maturityIndex / 100f },
                                    modifier = Modifier.fillMaxSize(),
                                    color = scoreLevel.color,
                                    strokeWidth = 12.dp,
                                    trackColor = Color.White.copy(alpha = 0.1f)
                                )
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text(
                                        text = "${"%.1f".format(metrics.maturityIndex)}%",
                                        style = MaterialTheme.typography.headlineLarge,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = Color.White
                                    )
                                    Text(
                                        text = "Maturity Index",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color.White.copy(alpha = 0.5f)
                                    )
                                }
                            }
                            
                            Spacer(modifier = Modifier.height(20.dp))
                            
                            // CLASSIFICATION TIER BADGE
                            Box(
                                modifier = Modifier
                                    .background(scoreLevel.color.copy(alpha = 0.15f), RoundedCornerShape(8.dp))
                                    .border(1.dp, scoreLevel.color.copy(alpha = 0.4f), RoundedCornerShape(8.dp))
                                    .padding(horizontal = 14.dp, vertical = 6.dp)
                            ) {
                                Text(
                                    text = "${scoreLevel.tier}: ${scoreLevel.title}",
                                    fontWeight = FontWeight.Bold,
                                    color = scoreLevel.color,
                                    style = MaterialTheme.typography.titleMedium
                                )
                            }
                            
                            Text(
                                text = scoreLevel.description,
                                style = MaterialTheme.typography.bodyMedium,
                                color = Color.White.copy(alpha = 0.8f),
                                textAlign = TextAlign.Center,
                                modifier = Modifier.padding(top = 12.dp, bottom = 8.dp),
                                lineHeight = 20.sp
                            )
                            
                            HorizontalDivider(
                                color = Color.White.copy(alpha = 0.1f),
                                modifier = Modifier.padding(vertical = 12.dp)
                            )
                            
                            // SUB DATA (DISCLOSED AVERAGE)
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column {
                                    Text(
                                        text = "Disclosed Capability Average",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = Color.White.copy(alpha = 0.5f)
                                    )
                                    Text(
                                        text = "${"%.2f".format(metrics.disclosedAverage)} / 5.0",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = Color.White
                                    )
                                }
                                
                                Box(
                                    modifier = Modifier
                                        .background(Color.White.copy(alpha = 0.05f), RoundedCornerShape(8.dp))
                                        .padding(horizontal = 10.dp, vertical = 4.dp)
                                ) {
                                    Text(
                                        text = "${metrics.ndCount} ND (No Evidence)",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Medium,
                                        color = Color.White.copy(alpha = 0.6f)
                                    )
                                }
                            }
                        }
                    }
                    
                    // CARD 4: STANDARDISED PILLAR BREAKDOWNS (FROSTED GLASS)
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 16.dp),
                        shape = RoundedCornerShape(24.dp), // Rich 3xl/24dp corners
                        colors = CardDefaults.cardColors(
                            containerColor = Color.White.copy(alpha = 0.05f)
                        ),
                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.12f))
                    ) {
                        Column(modifier = Modifier.padding(18.dp)) {
                            Text(
                                text = "Standard Pillar Analysis",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = Color.White,
                                modifier = Modifier.padding(bottom = 16.dp)
                            )
                            
                            metrics.pillarMetrics.forEach { pillar ->
                                Column(modifier = Modifier.padding(bottom = 14.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = pillar.pillarName,
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.SemiBold,
                                            color = Color.White
                                        )
                                        Text(
                                            text = "${"%.1f".format(pillar.percentage)}% (${pillar.score}/${pillar.maxScore} pts)",
                                            style = MaterialTheme.typography.bodySmall,
                                            fontWeight = FontWeight.Bold,
                                            color = if (pillar.percentage >= 80f) Emerald500 else if (pillar.percentage >= 45f) Cyan400 else Rose500
                                        )
                                    }
                                    
                                    Spacer(modifier = Modifier.height(6.dp))
                                    
                                    LinearProgressIndicator(
                                        progress = { pillar.percentage / 100f },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(8.dp)
                                            .clip(RoundedCornerShape(4.dp)),
                                        color = if (pillar.percentage >= 82f) Emerald500 else if (pillar.percentage >= 42f) Cyan400 else Rose500,
                                        trackColor = Color.White.copy(alpha = 0.1f)
                                    )
                                }
                            }
                        }
                    }
                    
                    // CARD 5: MATURITY OPTIMIZATION ROADMAP (FROSTED GLASS)
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 16.dp),
                        shape = RoundedCornerShape(24.dp), // Rich 3xl/24dp corners
                        colors = CardDefaults.cardColors(
                            containerColor = Color.White.copy(alpha = 0.05f)
                        ),
                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.12f))
                    ) {
                        Column(modifier = Modifier.padding(18.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(bottom = 12.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Info,
                                    contentDescription = "Roadmap Icon",
                                    tint = Color(0xFF38BDF8) // cyan-400
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "Impactful Optimization Roadmap",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White
                                )
                            }
                            
                            val recs = getRecommendations(viewModel.selectedAnswers)
                            if (recs.isNotEmpty()) {
                                recs.take(4).forEach { rec ->
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(vertical = 4.dp),
                                        verticalAlignment = Alignment.Top
                                    ) {
                                        Text(
                                            text = "•",
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 16.sp,
                                            color = Color(0xFF38BDF8), // cyan-400
                                            modifier = Modifier.padding(end = 8.dp)
                                        )
                                        
                                        val parts = rec.split(":")
                                        if (parts.size >= 2) {
                                            Column {
                                                Text(
                                                    text = parts[0].trim().replace("**", ""),
                                                    fontWeight = FontWeight.Bold,
                                                    style = MaterialTheme.typography.bodyMedium,
                                                    color = Color.White
                                                )
                                                Text(
                                                    text = parts.subList(1, parts.size).joinToString(":").trim(),
                                                    style = MaterialTheme.typography.bodyMedium,
                                                    color = Color(0xFF94A3B8) // slate-400
                                                )
                                            }
                                        } else {
                                            Text(
                                                text = rec,
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = Color(0xFFCBD5E1) // slate-300
                                            )
                                        }
                                    }
                                }
                            } else {
                                Row(
                                    modifier = Modifier.padding(vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.CheckCircle,
                                        contentDescription = "Ready logged Icon",
                                        tint = Emerald500
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = "Outstanding performance across all evaluated channels. No critical gaps found.",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = Color(0xFFCBD5E1)
                                    )
                                }
                            }
                        }
                    }
                    
                    // CARD 6: AUDIT REPORT EXPORT RAW PREVIEW (FROSTED GLASS)
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 16.dp),
                        shape = RoundedCornerShape(24.dp), // Rich 3xl/24dp corners
                        colors = CardDefaults.cardColors(
                            containerColor = Color.White.copy(alpha = 0.05f)
                        ),
                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.12f))
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Generated Plaintext Report",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = Color.White
                                )
                                
                                Button(
                                    onClick = {
                                        val report = generateMarkdownReport(
                                            viewModel.bankName,
                                            viewModel.auditorNotes,
                                            metrics,
                                            viewModel.selectedAnswers
                                        )
                                        clipboardManager.setText(AnnotatedString(report))
                                        Toast.makeText(context, "Markdown report copied successfully!", Toast.LENGTH_LONG).show()
                                    },
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = Color(0xFF4F46E5), // Indigo 600
                                        contentColor = Color.White
                                    ),
                                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .height(38.dp)
                                        .testTag("copy_report_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Share,
                                        contentDescription = "Clipboard action",
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Copy Report", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                            
                            Spacer(modifier = Modifier.height(10.dp))
                            
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(140.dp)
                                    .background(Color(0xFF0F172A).copy(alpha = 0.6f), RoundedCornerShape(12.dp))
                                    .border(
                                        BorderStroke(
                                            1.dp,
                                            Color.White.copy(alpha = 0.05f)
                                        ),
                                        RoundedCornerShape(12.dp)
                                    )
                                    .padding(10.dp)
                                    .horizontalScroll(rememberScrollState())
                                    .verticalScroll(rememberScrollState())
                            ) {
                                val reportText = generateMarkdownReport(
                                    viewModel.bankName,
                                    viewModel.auditorNotes,
                                    metrics,
                                    viewModel.selectedAnswers
                                )
                                Text(
                                    text = reportText,
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = 11.sp,
                                    color = Color(0xFFCBD5E1), // slate-300
                                    lineHeight = 16.sp
                                )
                            }
                        }
                    }
                    
                    // CARD ACTIONS Bottom Line
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 20.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            onClick = { viewModel.clearForm() },
                            modifier = Modifier
                                .weight(1f)
                                .height(46.dp)
                                .testTag("reset_eval_button"),
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.outlinedButtonColors(
                                contentColor = Color.White
                            ),
                            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.4f))
                        ) {
                            Icon(
                                imageVector = Icons.Default.Refresh,
                                contentDescription = "Refresh form data"
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Reset Audit", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
            
            // STEP 3: COMPARATIVE HISTORY (Offline Safe Drawer List)
            AnimatedVisibility(
                visible = viewModel.evaluationHistory.isNotEmpty(),
                enter = fadeIn() + expandVertically(),
                exit = fadeOut()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 10.dp)
                ) {
                    HorizontalDivider(
                        color = Color.White.copy(alpha = 0.1f),
                        modifier = Modifier.padding(vertical = 12.dp)
                    )
                    
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.List,
                            contentDescription = "History icon checklist",
                            tint = Color(0xFF818CF8)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Standard Evaluation Logs (${viewModel.evaluationHistory.size})",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                    }
                    
                    Text(
                        text = "Click any bank row below to reload its complete parameters & recommendations.",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(0xFF94A3B8), // slate-400
                        modifier = Modifier.padding(bottom = 12.dp)
                    )
                    
                    viewModel.evaluationHistory.forEach { saved ->
                        val historyLevel = getMaturityLevel(saved.scoreIndex)
                        
                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp)
                                .clickable { viewModel.loadFromHistory(saved) }
                                .testTag("history_item_${saved.id}"),
                            colors = CardDefaults.cardColors(
                                containerColor = Color.White.copy(alpha = 0.04f)
                            ),
                            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.08f)),
                            shape = RoundedCornerShape(16.dp),
                            elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = saved.bankName,
                                        style = MaterialTheme.typography.bodyLarge,
                                        fontWeight = FontWeight.Bold,
                                        color = Color.White
                                    )
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.padding(top = 2.dp)
                                    ) {
                                        Text(
                                            text = "Tier: ${historyLevel.tier}",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = historyLevel.color
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(
                                            text = "Avg: ${"%.2f".format(saved.disclosedAverage)}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = Color.White.copy(alpha = 0.5f)
                                        )
                                    }
                                }
                                
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .background(historyLevel.color.copy(alpha = 0.1f), RoundedCornerShape(6.dp))
                                            .padding(horizontal = 8.dp, vertical = 4.dp)
                                    ) {
                                        Text(
                                            text = "${"%.1f".format(saved.scoreIndex)}%",
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 13.sp,
                                            color = historyLevel.color
                                        )
                                    }
                                    
                                    IconButton(
                                        onClick = { viewModel.deleteFromHistory(saved) },
                                        modifier = Modifier
                                            .size(36.dp)
                                            .testTag("delete_history_${saved.id}")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Delete,
                                            contentDescription = "Remove history report",
                                            tint = Rose500.copy(alpha = 0.8f),
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
}

@Preview(showBackground = true)
@Composable
fun VoiceAIAssessorAppPreview() {
    MyApplicationTheme {
        VoiceAIAssessorApp()
    }
}
