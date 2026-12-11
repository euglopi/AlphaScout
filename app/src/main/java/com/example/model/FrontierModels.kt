package com.example.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class GrowthSector(
    val displayName: String,
    val shortLabel: String,
    val thesisHook: String,
    val growthHorizon: String,
    val keySignal: String
) {
    QUANTUM_COMPUTING(
        displayName = "Quantum Computing",
        shortLabel = "Quantum",
        thesisHook = "Fault-tolerant qubits, trapped-ion processors, and post-quantum security.",
        growthHorizon = "2026-2031 Inflection",
        keySignal = "Logical qubit error rates & DARPA/DOE contracts"
    ),
    DIGITAL_BIOLOGY(
        displayName = "Digital Biology & SynBio",
        shortLabel = "Digital Bio",
        thesisHook = "Generative AI protein folding, programmable cells, and automated wet labs.",
        growthHorizon = "2026-2029 Inflection",
        keySignal = "IND clinical milestones & pharma co-dev deals"
    ),
    SPACE_INFRA(
        displayName = "Space & Orbital Infra",
        shortLabel = "Space Infra",
        thesisHook = "Dedicated micro-launchers, lunar logistics, and direct-to-cell orbital mesh.",
        growthHorizon = "2026-2030 Inflection",
        keySignal = "Launch cadence & NASA/Space Force backlog"
    ),
    PHOTONIC_CHIPS(
        displayName = "Photonic & Edge AI Chips",
        shortLabel = "Photonics",
        thesisHook = "Optical interconnects breaking memory walls and ultra-low-power edge silicon.",
        growthHorizon = "2026-2028 Inflection",
        keySignal = "Hyperscaler qualification & foundry tape-outs"
    ),
    CLEAN_ENERGY(
        displayName = "Next-Gen Clean Energy",
        shortLabel = "Next Energy",
        thesisHook = "Small modular nuclear reactors, solid-state cells, and grid-scale storage.",
        growthHorizon = "2027-2032 Inflection",
        keySignal = "NRC licensing & AI data center PPAs"
    ),
    AUTONOMOUS_ROBOTICS(
        displayName = "Autonomous Robotics",
        shortLabel = "Robotics",
        thesisHook = "Embodied foundation models, warehouse automation, and last-mile micro-bots.",
        growthHorizon = "2026-2030 Inflection",
        keySignal = "Fleet unit economics & enterprise deployments"
    );

    companion object {
        fun fromRaw(raw: String?): GrowthSector =
            entries.firstOrNull {
                it.name.equals(raw, ignoreCase = true) ||
                    it.displayName.equals(raw, ignoreCase = true)
            } ?: QUANTUM_COMPUTING
    }
}

enum class CompanyStage(
    val displayLabel: String
) {
    MICRO_CAP("Micro Cap"),
    SMALL_CAP("Small Cap"),
    NEWLY_PUBLIC("Newly Public"),
    PRE_IPO("Pre-IPO Pipeline");

    companion object {
        fun fromRaw(raw: String?): CompanyStage =
            entries.firstOrNull {
                it.name.equals(raw, ignoreCase = true) ||
                    it.displayLabel.equals(raw, ignoreCase = true)
            } ?: SMALL_CAP
    }
}

data class FrontierCompany(
    val id: String,
    val ticker: String,
    val name: String,
    val sector: GrowthSector,
    val stage: CompanyStage,
    val valuationTier: String,
    val tagline: String,
    val keyCatalyst: String,
    val searchQuery: String,
    val quarterlyBurnMillions: Double,
    val cashRunwayMonths: Int,
    val annualRdMillions: Double,
    val rdOpExSharePercent: Int,
    val peerRdMedianSharePercent: Int,
    val patentPortfolioCount: Int,
    val ipMoatScore: Int
) {
    val rdDeltaVsPeerPercent: Int
        get() = rdOpExSharePercent - peerRdMedianSharePercent

    val compositeScreeningScore: Int
        get() {
            val runwayScore = (cashRunwayMonths.coerceIn(6, 42) - 6) * 100 / 36
            val rdAdvantage = ((rdOpExSharePercent - peerRdMedianSharePercent + 20).coerceIn(0, 40)) * 100 / 40
            return ((runwayScore * 0.35) + (ipMoatScore * 0.40) + (rdAdvantage * 0.25)).toInt().coerceIn(0, 100)
        }
}

enum class SourceChannel(val displayLabel: String) {
    NEWS("News Articles"),
    RESEARCH_PAPER("Research Papers"),
    SOCIAL("Social Discussions")
}

data class ScrapedSource(
    val id: String,
    val channel: SourceChannel,
    val title: String,
    val publisherOrAuthor: String,
    val publishedAt: String,
    val snippet: String,
    val url: String,
    val engagementLabel: String
)

data class ChannelFetchStatus(
    val channel: SourceChannel,
    val fetchedCount: Int,
    val statusMessage: String,
    val succeeded: Boolean
)

data class ScrapeBundle(
    val query: String,
    val sources: List<ScrapedSource>,
    val channelStatuses: List<ChannelFetchStatus>,
    val scrapedAtEpochMs: Long
)

data class SentimentAnalysisResult(
    val ticker: String,
    val companyName: String,
    val sector: String,
    val excitementScore: Int,
    val sentimentLabel: String,
    val retailVsResearchDivergence: String,
    val newsScore: Int,
    val researchScore: Int,
    val socialScore: Int,
    val newsTakeaway: String,
    val researchTakeaway: String,
    val socialTakeaway: String,
    val hypeVsSubstanceVerdict: String,
    val preUnicornInflectionSignal: String,
    val catalysts: List<String>,
    val risks: List<String>,
    val sourceCount: Int
)

data class FundamentalAnalysisResult(
    val ticker: String,
    val companyName: String,
    val sector: String,
    val unicornReadinessScore: Int,
    val stageAssessment: String,
    val cashRunwayAndBurn: String,
    val rdExpenditureVsPeers: String,
    val ipAndScientificMoat: String,
    val dilutionAndCapStructure: String,
    val commercialTraction: String,
    val bullCase: String,
    val baseCase: String,
    val bearCase: String,
    val keyMilestonesToWatch: List<String>
)

@Keep
@IgnoreExtraProperties
data class WatchlistItem(
    @DocumentId val id: String = "",
    val userId: String = "",
    val ticker: String = "",
    val companyName: String = "",
    val sector: String = GrowthSector.QUANTUM_COMPUTING.name,
    val stage: String = CompanyStage.SMALL_CAP.name,
    val convictionScore: Long = 70L,
    val latestExcitementScore: Long = 0L,
    val latestSentimentLabel: String = "Unscanned",
    val thesisNote: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class SavedAnalysis(
    @DocumentId val id: String = "",
    val userId: String = "",
    val ticker: String = "",
    val companyName: String = "",
    val sector: String = GrowthSector.QUANTUM_COMPUTING.name,
    val analysisType: String = "SENTIMENT",
    val excitementScore: Long = 0L,
    val fundamentalScore: Long = 0L,
    val sentimentLabel: String = "",
    val summary: String = "",
    val newsScore: Long = 0L,
    val researchScore: Long = 0L,
    val socialScore: Long = 0L,
    val sourceCount: Long = 0L,
    val catalysts: List<String> = emptyList(),
    val risks: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)
