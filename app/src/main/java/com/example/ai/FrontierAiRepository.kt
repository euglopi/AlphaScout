package com.example.ai

import android.util.Log
import com.example.model.FundamentalAnalysisResult
import com.example.model.ScrapeBundle
import com.example.model.SentimentAnalysisResult
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout
import org.json.JSONObject

private const val TAG = "FrontierAiRepository"
private const val PRIMARY_MODEL = "gemini-4-hydrogen"
private const val FALLBACK_MODEL = "gemini-3.5-flash-lite"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded",
)

class FrontierAiRepository {

    private val sentimentSchema = Schema.obj(
        properties = mapOf(
            "excitementScore" to Schema.integer("Composite market excitement index 0-100 for early-stage inflection potential"),
            "sentimentLabel" to Schema.enumeration(
                values = listOf("Euphoric", "Bullish", "Cautiously Optimistic", "Mixed", "Skeptical", "Bearish"),
                description = "Overall sentiment classification"
            ),
            "retailVsResearchDivergence" to Schema.string("1-2 sentences comparing developer/scientific rigor vs retail social hype"),
            "newsScore" to Schema.integer("News article sentiment score 0-100"),
            "researchScore" to Schema.integer("Research paper momentum & technical credibility score 0-100"),
            "socialScore" to Schema.integer("Social discussion excitement score 0-100"),
            "newsTakeaway" to Schema.string("Concise synthesis of scraped news headlines"),
            "researchTakeaway" to Schema.string("Concise synthesis of arXiv research velocity and technical milestones"),
            "socialTakeaway" to Schema.string("Concise synthesis of Hacker News and Reddit sentiment"),
            "hypeVsSubstanceVerdict" to Schema.string("Explicit verdict separating narrative hype from verifiable engineering/commercial progress"),
            "preUnicornInflectionSignal" to Schema.string("Why this small-cap or pre-IPO player could re-rate before mainstream coverage"),
            "catalysts" to Schema.array(Schema.string(), "Up to 4 concrete near-term bullish catalysts"),
            "risks" to Schema.array(Schema.string(), "Up to 4 concrete execution, dilution, or hype risks")
        )
    )

    private val fundamentalSchema = Schema.obj(
        properties = mapOf(
            "unicornReadinessScore" to Schema.integer("0-100 early-stage fundamental conviction score"),
            "stageAssessment" to Schema.string("Assessment tailored to small-cap, micro-cap, newly public, or pre-IPO lifecycle"),
            "cashRunwayAndBurn" to Schema.string("Analysis of quarterly cash burn rate, runway adequacy, and financing timing"),
            "rdExpenditureVsPeers" to Schema.string("Evaluation of R&D spending intensity and capital efficiency relative to sector peers"),
            "ipAndScientificMoat" to Schema.string("Analysis of patent portfolio depth, trade secrets, and defensibility"),
            "dilutionAndCapStructure" to Schema.string("Assessment of equity dilution, warrant overhang, SPAC/convertibles, or pre-IPO cap table risk"),
            "commercialTraction" to Schema.string("Customer backlog, government/defense contracts, pharma milestones, or hyperscaler pilots"),
            "bullCase" to Schema.string("Upside asymmetric scenario if technical inflection hits"),
            "baseCase" to Schema.string("Expected 18-36 month base execution path"),
            "bearCase" to Schema.string("Downside scenario including cash crunch or tech commoditization"),
            "keyMilestonesToWatch" to Schema.array(Schema.string(), "Up to 4 specific fundamental milestones to track")
        )
    )

    private val sentimentSystemInstruction = content {
        text(
            "You are an institutional frontier-technology equity research analyst specializing in small-cap, " +
                "newly public, and pre-IPO companies in ultra-high-growth sectors (quantum computing, digital biology, " +
                "space infrastructure, photonic silicon, SMR clean energy, autonomous robotics). " +
                "Analyze the provided live scraped sources objectively. Distinguish genuine technical/scientific " +
                "momentum in research papers from retail social hype. Do not provide personalized financial advice."
        )
    }

    private val fundamentalSystemInstruction = content {
        text(
            "You are an institutional deep-tech venture and small-cap equity analyst. Unlike mega-cap P/E analysis, " +
                "evaluate early-stage companies by their cash burn rate & runway, R&D expenditure relative to sector peers, " +
                "intellectual property portfolio & patent moat, dilution/warrant overhang, and commercialization inflection milestones."
        )
    }

    private fun createStructuredModel(
        modelName: String,
        level: ThinkingLevel,
        schema: Schema,
        instruction: com.google.firebase.ai.type.Content
    ): GenerativeModel = Firebase.ai.generativeModel(
        modelName = modelName,
        generationConfig = generationConfig {
            responseMimeType = "application/json"
            responseSchema = schema
            maxOutputTokens = 4096
            thinkingConfig = thinkingConfig {
                thinkingLevel = level
            }
        },
        systemInstruction = instruction
    )

    private val primarySentimentModel by lazy {
        createStructuredModel(PRIMARY_MODEL, ThinkingLevel.LOW, sentimentSchema, sentimentSystemInstruction)
    }

    private val fallbackSentimentModel by lazy {
        createStructuredModel(FALLBACK_MODEL, ThinkingLevel.MINIMAL, sentimentSchema, sentimentSystemInstruction)
    }

    private val primaryFundamentalModel by lazy {
        createStructuredModel(PRIMARY_MODEL, ThinkingLevel.LOW, fundamentalSchema, fundamentalSystemInstruction)
    }

    private val fallbackFundamentalModel by lazy {
        createStructuredModel(FALLBACK_MODEL, ThinkingLevel.MINIMAL, fundamentalSchema, fundamentalSystemInstruction)
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) return true
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { phrase -> phrase in message }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        primary: GenerativeModel,
        fallback: GenerativeModel,
        block: suspend (GenerativeModel) -> T
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primary) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) throw e
            Log.w(TAG, "Primary model hit transient error; falling back", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback) }
    }

    suspend fun analyzeSentiment(
        companyName: String,
        ticker: String,
        sector: String,
        scrapeBundle: ScrapeBundle,
        onStreamProgress: (Int) -> Unit = {}
    ): SentimentAnalysisResult {
        val sourcesDigest = if (scrapeBundle.sources.isEmpty()) {
            "No live external items were retrieved (feeds may be offline or returned 0 hits for this exact query). " +
                "Base analysis transparently on known sector dynamics for $companyName ($ticker) in $sector and note the sparse live signal."
        } else {
            scrapeBundle.sources.take(18).joinToString("\n") { src ->
                "- [${src.channel.displayLabel}] (${src.publisherOrAuthor}, ${src.publishedAt}, ${src.engagementLabel}): " +
                    "${src.title} — ${src.snippet}"
            }
        }

        val prompt = """
            Analyze market excitement and multi-source sentiment for:
            Company: $companyName ($ticker)
            Sector: $sector
            Search Query: ${scrapeBundle.query}
            Total Scraped Items: ${scrapeBundle.sources.size}

            Scraped Live Evidence:
            $sourcesDigest
        """.trimIndent()

        val jsonString = runWithFallback(primarySentimentModel, fallbackSentimentModel) { model ->
            val buffer = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    buffer.append(delta)
                    onStreamProgress(buffer.length)
                }
            }
            buffer.toString()
        }

        if (jsonString.isBlank()) {
            throw IllegalStateException("AI returned an empty sentiment response.")
        }

        val json = JSONObject(jsonString)
        val catalystsArr = json.optJSONArray("catalysts")
        val catalysts = buildList {
            if (catalystsArr != null) {
                for (i in 0 until catalystsArr.length().coerceAtMost(4)) {
                    val item = catalystsArr.optString(i).trim()
                    if (item.isNotBlank()) add(item)
                }
            }
        }
        val risksArr = json.optJSONArray("risks")
        val risks = buildList {
            if (risksArr != null) {
                for (i in 0 until risksArr.length().coerceAtMost(4)) {
                    val item = risksArr.optString(i).trim()
                    if (item.isNotBlank()) add(item)
                }
            }
        }

        return SentimentAnalysisResult(
            ticker = ticker.ifBlank { "CUSTOM" },
            companyName = companyName,
            sector = sector,
            excitementScore = json.optInt("excitementScore", 50).coerceIn(0, 100),
            sentimentLabel = json.optString("sentimentLabel", "Mixed"),
            retailVsResearchDivergence = json.optString("retailVsResearchDivergence"),
            newsScore = json.optInt("newsScore", 50).coerceIn(0, 100),
            researchScore = json.optInt("researchScore", 50).coerceIn(0, 100),
            socialScore = json.optInt("socialScore", 50).coerceIn(0, 100),
            newsTakeaway = json.optString("newsTakeaway"),
            researchTakeaway = json.optString("researchTakeaway"),
            socialTakeaway = json.optString("socialTakeaway"),
            hypeVsSubstanceVerdict = json.optString("hypeVsSubstanceVerdict"),
            preUnicornInflectionSignal = json.optString("preUnicornInflectionSignal"),
            catalysts = catalysts,
            risks = risks,
            sourceCount = scrapeBundle.sources.size
        )
    }

    suspend fun analyzeFundamentals(
        companyName: String,
        ticker: String,
        sector: String,
        stage: String,
        benchmarkContext: String,
        onStreamProgress: (Int) -> Unit = {}
    ): FundamentalAnalysisResult {
        val prompt = """
            Perform an early-stage small-cap / pre-IPO fundamental screening teardown for:
            Company: $companyName ($ticker)
            Emerging Sector: $sector
            Lifecycle Stage: $stage
            Peer & Operating Benchmark Context:
            $benchmarkContext

            Focus heavily on:
            1) Cash burn rate & estimated runway adequacy
            2) R&D expenditure & intensity relative to emerging sector peers
            3) Intellectual property portfolio depth & technical moat
            4) Capital structure / dilution / warrant overhang risks
            5) Commercialization & path to unicorn scale
        """.trimIndent()

        val jsonString = runWithFallback(primaryFundamentalModel, fallbackFundamentalModel) { model ->
            val buffer = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    buffer.append(delta)
                    onStreamProgress(buffer.length)
                }
            }
            buffer.toString()
        }

        if (jsonString.isBlank()) {
            throw IllegalStateException("AI returned an empty fundamental analysis response.")
        }

        val json = JSONObject(jsonString)
        val milestonesArr = json.optJSONArray("keyMilestonesToWatch")
        val milestones = buildList {
            if (milestonesArr != null) {
                for (i in 0 until milestonesArr.length().coerceAtMost(4)) {
                    val item = milestonesArr.optString(i).trim()
                    if (item.isNotBlank()) add(item)
                }
            }
        }

        return FundamentalAnalysisResult(
            ticker = ticker.ifBlank { "CUSTOM" },
            companyName = companyName,
            sector = sector,
            unicornReadinessScore = json.optInt("unicornReadinessScore", 50).coerceIn(0, 100),
            stageAssessment = json.optString("stageAssessment"),
            cashRunwayAndBurn = json.optString("cashRunwayAndBurn"),
            rdExpenditureVsPeers = json.optString("rdExpenditureVsPeers"),
            ipAndScientificMoat = json.optString("ipAndScientificMoat"),
            dilutionAndCapStructure = json.optString("dilutionAndCapStructure"),
            commercialTraction = json.optString("commercialTraction"),
            bullCase = json.optString("bullCase"),
            baseCase = json.optString("baseCase"),
            bearCase = json.optString("bearCase"),
            keyMilestonesToWatch = milestones
        )
    }
}
