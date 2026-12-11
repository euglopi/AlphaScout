package com.example.ui

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.ai.FrontierAiRepository
import com.example.data.FrontierCatalog
import com.example.data.VaultRepository
import com.example.model.CompanyStage
import com.example.model.FrontierCompany
import com.example.model.FundamentalAnalysisResult
import com.example.model.GrowthSector
import com.example.model.SavedAnalysis
import com.example.model.ScrapeBundle
import com.example.model.SentimentAnalysisResult
import com.example.model.WatchlistItem
import com.example.network.LiveSourceScraper
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

private const val TAG = "AlphaScoutVM"

sealed interface VaultUiState<out T> {
    data object Loading : VaultUiState<Nothing>
    data class Success<T>(val data: T) : VaultUiState<T>
    data class Error(val message: String) : VaultUiState<Nothing>
}

sealed interface SentimentScanState {
    data object Idle : SentimentScanState
    data class Scraping(val query: String) : SentimentScanState
    data class Analyzing(
        val query: String,
        val scrapeBundle: ScrapeBundle,
        val streamedChars: Int
    ) : SentimentScanState
    data class Success(
        val scrapeBundle: ScrapeBundle,
        val result: SentimentAnalysisResult
    ) : SentimentScanState
    data class Error(val message: String) : SentimentScanState
}

sealed interface FundamentalAuditState {
    data object Idle : FundamentalAuditState
    data class Analyzing(val companyName: String, val streamedChars: Int) : FundamentalAuditState
    data class Success(val result: FundamentalAnalysisResult) : FundamentalAuditState
    data class Error(val message: String) : FundamentalAuditState
}

enum class ScreenerSort(val label: String) {
    COMPOSITE("Score"),
    RUNWAY("Runway"),
    IP_MOAT("IP Moat"),
    RD_VS_PEERS("R&D vs Peers")
}

data class ScreenerFilterState(
    val sector: GrowthSector? = null,
    val stage: CompanyStage? = null,
    val minRunwayMonths: Int = 12,
    val minIpMoatScore: Int = 50,
    val onlyOutspendingPeersRd: Boolean = false,
    val sortBy: ScreenerSort = ScreenerSort.COMPOSITE
)

class AlphaScoutViewModel(
    private val vaultRepository: VaultRepository,
    private val currentUserId: String,
    private val scraper: LiveSourceScraper = LiveSourceScraper(),
    private val aiRepository: FrontierAiRepository = FrontierAiRepository()
) : ViewModel() {

    val allCompanies: List<FrontierCompany> = FrontierCatalog.curatedCompanies

    val watchlistState: StateFlow<VaultUiState<List<WatchlistItem>>> =
        vaultRepository.observeWatchlist(currentUserId)
            .map<List<WatchlistItem>, VaultUiState<List<WatchlistItem>>> { items ->
                VaultUiState.Success(items.sortedByDescending { it.convictionScore })
            }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                Log.w(TAG, "Error observing watchlist", rootError)
                emit(VaultUiState.Error(rootError.message ?: "Failed to load watchlist"))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000L),
                initialValue = VaultUiState.Loading
            )

    val analysesState: StateFlow<VaultUiState<List<SavedAnalysis>>> =
        vaultRepository.observeAnalyses(currentUserId)
            .map<List<SavedAnalysis>, VaultUiState<List<SavedAnalysis>>> { list ->
                VaultUiState.Success(list.sortedByDescending { it.createdAt?.seconds ?: 0L })
            }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                Log.w(TAG, "Error observing saved analyses", rootError)
                emit(VaultUiState.Error(rootError.message ?: "Failed to load saved analyses"))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000L),
                initialValue = VaultUiState.Loading
            )

    private val _screenerFilters = MutableStateFlow(ScreenerFilterState())
    val screenerFilters: StateFlow<ScreenerFilterState> = _screenerFilters.asStateFlow()

    val screenedCompanies: StateFlow<List<FrontierCompany>> = _screenerFilters
        .map { filter ->
            allCompanies
                .filter { company ->
                    (filter.sector == null || company.sector == filter.sector) &&
                        (filter.stage == null || company.stage == filter.stage) &&
                        company.cashRunwayMonths >= filter.minRunwayMonths &&
                        company.ipMoatScore >= filter.minIpMoatScore &&
                        (!filter.onlyOutspendingPeersRd || company.rdDeltaVsPeerPercent >= 0)
                }
                .let { filtered ->
                    when (filter.sortBy) {
                        ScreenerSort.COMPOSITE -> filtered.sortedByDescending { it.compositeScreeningScore }
                        ScreenerSort.RUNWAY -> filtered.sortedByDescending { it.cashRunwayMonths }
                        ScreenerSort.IP_MOAT -> filtered.sortedByDescending { it.ipMoatScore }
                        ScreenerSort.RD_VS_PEERS -> filtered.sortedByDescending { it.rdDeltaVsPeerPercent }
                    }
                }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = allCompanies.sortedByDescending { it.compositeScreeningScore }
        )

    private val _sentimentState = MutableStateFlow<SentimentScanState>(SentimentScanState.Idle)
    val sentimentState: StateFlow<SentimentScanState> = _sentimentState.asStateFlow()

    private val _fundamentalState = MutableStateFlow<FundamentalAuditState>(FundamentalAuditState.Idle)
    val fundamentalState: StateFlow<FundamentalAuditState> = _fundamentalState.asStateFlow()

    private val _sentimentQueryInput = MutableStateFlow("Rigetti Computing RGTI quantum")
    val sentimentQueryInput: StateFlow<String> = _sentimentQueryInput.asStateFlow()

    private val _sentimentTickerInput = MutableStateFlow("RGTI")
    val sentimentTickerInput: StateFlow<String> = _sentimentTickerInput.asStateFlow()

    private val _sentimentCompanyInput = MutableStateFlow("Rigetti Computing")
    val sentimentCompanyInput: StateFlow<String> = _sentimentCompanyInput.asStateFlow()

    private val _sentimentSectorInput = MutableStateFlow(GrowthSector.QUANTUM_COMPUTING)
    val sentimentSectorInput: StateFlow<GrowthSector> = _sentimentSectorInput.asStateFlow()

    private val _statusBanner = MutableStateFlow<String?>(null)
    val statusBanner: StateFlow<String?> = _statusBanner.asStateFlow()

    fun updateScreenerFilter(transform: (ScreenerFilterState) -> ScreenerFilterState) {
        _screenerFilters.value = transform(_screenerFilters.value)
    }

    fun resetScreenerFilters() {
        _screenerFilters.value = ScreenerFilterState()
    }

    fun selectCompanyForSentiment(company: FrontierCompany) {
        _sentimentQueryInput.value = company.searchQuery
        _sentimentTickerInput.value = company.ticker
        _sentimentCompanyInput.value = company.name
        _sentimentSectorInput.value = company.sector
    }

    fun setCustomSentimentInputs(
        query: String,
        ticker: String,
        companyName: String,
        sector: GrowthSector
    ) {
        _sentimentQueryInput.value = query
        _sentimentTickerInput.value = ticker
        _sentimentCompanyInput.value = companyName
        _sentimentSectorInput.value = sector
    }

    fun runSentimentScan(
        query: String,
        companyName: String,
        ticker: String,
        sector: GrowthSector,
        includeNews: Boolean,
        includeResearch: Boolean,
        includeSocial: Boolean
    ) {
        val cleanQuery = query.trim()
        if (cleanQuery.isBlank()) {
            _sentimentState.value = SentimentScanState.Error("Enter a company, ticker, or technology keyword to scan.")
            return
        }
        if (!includeNews && !includeResearch && !includeSocial) {
            _sentimentState.value = SentimentScanState.Error("Select at least one scraping channel (News, Research Papers, or Social).")
            return
        }

        _sentimentQueryInput.value = cleanQuery
        _sentimentCompanyInput.value = companyName.ifBlank { cleanQuery }
        _sentimentTickerInput.value = ticker.ifBlank { "CUSTOM" }
        _sentimentSectorInput.value = sector

        viewModelScope.launch {
            _sentimentState.value = SentimentScanState.Scraping(cleanQuery)
            try {
                val bundle = scraper.scrapeAllChannels(
                    query = cleanQuery,
                    includeNews = includeNews,
                    includeResearch = includeResearch,
                    includeSocial = includeSocial
                )
                _sentimentState.value = SentimentScanState.Analyzing(
                    query = cleanQuery,
                    scrapeBundle = bundle,
                    streamedChars = 0
                )
                val result = aiRepository.analyzeSentiment(
                    companyName = companyName.ifBlank { cleanQuery },
                    ticker = ticker.ifBlank { "CUSTOM" },
                    sector = sector.displayName,
                    scrapeBundle = bundle,
                    onStreamProgress = { chars ->
                        val current = _sentimentState.value
                        if (current is SentimentScanState.Analyzing) {
                            _sentimentState.value = current.copy(streamedChars = chars)
                        }
                    }
                )
                _sentimentState.value = SentimentScanState.Success(bundle, result)
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Sentiment analysis timed out", e)
                _sentimentState.value = SentimentScanState.Error(
                    "AI sentiment analysis timed out. Please retry with fewer channels or check connectivity."
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Sentiment scan failed", e)
                _sentimentState.value = SentimentScanState.Error(
                    e.localizedMessage ?: "Failed to complete AI sentiment analysis."
                )
            }
        }
    }

    fun runFundamentalAuditForCompany(company: FrontierCompany) {
        val peerGroup = allCompanies.filter { it.sector == company.sector }
        val avgRunway = if (peerGroup.isNotEmpty()) peerGroup.map { it.cashRunwayMonths }.average().toInt() else 24
        val avgPatents = if (peerGroup.isNotEmpty()) peerGroup.map { it.patentPortfolioCount }.average().toInt() else 100
        val contextSummary = """
            Valuation Tier: ${company.valuationTier}
            Quarterly Cash Burn: $${company.quarterlyBurnMillions}M/quarter
            Estimated Cash Runway: ${company.cashRunwayMonths} months (Sector Peer Avg: ${avgRunway} months)
            Annual R&D Spend: $${company.annualRdMillions}M (${company.rdOpExSharePercent}% of OpEx vs Sector Peer Median ${company.peerRdMedianSharePercent}%)
            IP Portfolio: ${company.patentPortfolioCount} granted/pending patents (Sector Peer Avg: $avgPatents; IP Moat Score: ${company.ipMoatScore}/100)
            Key Catalyst: ${company.keyCatalyst}
        """.trimIndent()

        runFundamentalAuditCustom(
            companyName = company.name,
            ticker = company.ticker,
            sector = company.sector,
            stage = company.stage,
            benchmarkContext = contextSummary
        )
    }

    fun runFundamentalAuditCustom(
        companyName: String,
        ticker: String,
        sector: GrowthSector,
        stage: CompanyStage,
        benchmarkContext: String = "Evaluate early-stage cash burn rate, IP portfolio moat, and R&D intensity relative to ${sector.displayName} peers."
    ) {
        val cleanName = companyName.trim()
        if (cleanName.isBlank()) {
            _fundamentalState.value = FundamentalAuditState.Error("Enter a company name to run fundamental analysis.")
            return
        }
        viewModelScope.launch {
            _fundamentalState.value = FundamentalAuditState.Analyzing(cleanName, 0)
            try {
                val result = aiRepository.analyzeFundamentals(
                    companyName = cleanName,
                    ticker = ticker.trim().ifBlank { "CUSTOM" },
                    sector = sector.displayName,
                    stage = stage.displayLabel,
                    benchmarkContext = benchmarkContext,
                    onStreamProgress = { chars ->
                        val cur = _fundamentalState.value
                        if (cur is FundamentalAuditState.Analyzing) {
                            _fundamentalState.value = cur.copy(streamedChars = chars)
                        }
                    }
                )
                _fundamentalState.value = FundamentalAuditState.Success(result)
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Fundamental analysis timed out", e)
                _fundamentalState.value = FundamentalAuditState.Error("Fundamental analysis timed out. Please try again.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Fundamental analysis failed", e)
                _fundamentalState.value = FundamentalAuditState.Error(
                    e.localizedMessage ?: "Failed to generate fundamental analysis."
                )
            }
        }
    }

    fun saveSentimentToVault(result: SentimentAnalysisResult) {
        viewModelScope.launch {
            val saveRes = vaultRepository.saveAnalysis(
                userId = currentUserId,
                ticker = result.ticker,
                companyName = result.companyName,
                sector = result.sector,
                analysisType = "SENTIMENT",
                excitementScore = result.excitementScore,
                fundamentalScore = 0,
                sentimentLabel = result.sentimentLabel,
                summary = "${result.hypeVsSubstanceVerdict} ${result.preUnicornInflectionSignal}".trim(),
                newsScore = result.newsScore,
                researchScore = result.researchScore,
                socialScore = result.socialScore,
                sourceCount = result.sourceCount,
                catalysts = result.catalysts,
                risks = result.risks
            )
            _statusBanner.value = if (saveRes.isSuccess) {
                "Saved ${result.ticker} sentiment report to Vault"
            } else {
                saveRes.exceptionOrNull()?.localizedMessage ?: "Could not save report"
            }
        }
    }

    fun saveFundamentalToVault(result: FundamentalAnalysisResult) {
        viewModelScope.launch {
            val saveRes = vaultRepository.saveAnalysis(
                userId = currentUserId,
                ticker = result.ticker,
                companyName = result.companyName,
                sector = result.sector,
                analysisType = "FUNDAMENTAL",
                excitementScore = 0,
                fundamentalScore = result.unicornReadinessScore,
                sentimentLabel = "Readiness ${result.unicornReadinessScore}/100",
                summary = "${result.cashRunwayAndBurn} ${result.rdExpenditureVsPeers} ${result.ipAndScientificMoat}".trim(),
                newsScore = 0,
                researchScore = 0,
                socialScore = 0,
                sourceCount = 0,
                catalysts = result.keyMilestonesToWatch,
                risks = listOf(result.dilutionAndCapStructure, result.bearCase).filter { it.isNotBlank() }
            )
            _statusBanner.value = if (saveRes.isSuccess) {
                "Saved ${result.ticker} fundamental report to Vault"
            } else {
                saveRes.exceptionOrNull()?.localizedMessage ?: "Could not save report"
            }
        }
    }

    fun upsertWatchlistItem(
        docId: String?,
        ticker: String,
        companyName: String,
        sector: GrowthSector,
        stage: CompanyStage,
        convictionScore: Int,
        latestExcitementScore: Int,
        latestSentimentLabel: String,
        thesisNote: String
    ) {
        viewModelScope.launch {
            val res = vaultRepository.upsertWatchlistItem(
                userId = currentUserId,
                docId = docId,
                ticker = ticker,
                companyName = companyName,
                sector = sector,
                stage = stage,
                convictionScore = convictionScore,
                latestExcitementScore = latestExcitementScore,
                latestSentimentLabel = latestSentimentLabel,
                thesisNote = thesisNote
            )
            _statusBanner.value = if (res.isSuccess) {
                if (docId == null) "Added $companyName to Vault" else "Updated $companyName thesis"
            } else {
                res.exceptionOrNull()?.localizedMessage ?: "Failed to save watchlist entry"
            }
        }
    }

    fun deleteWatchlistItem(docId: String) {
        viewModelScope.launch {
            val res = vaultRepository.deleteWatchlistItem(currentUserId, docId)
            if (res.isFailure) {
                _statusBanner.value = res.exceptionOrNull()?.localizedMessage ?: "Failed to remove item"
            }
        }
    }

    fun deleteSavedAnalysis(docId: String) {
        viewModelScope.launch {
            val res = vaultRepository.deleteAnalysis(currentUserId, docId)
            if (res.isFailure) {
                _statusBanner.value = res.exceptionOrNull()?.localizedMessage ?: "Failed to remove report"
            }
        }
    }

    fun clearStatusBanner() {
        _statusBanner.value = null
    }

    fun clearFundamentalState() {
        _fundamentalState.value = FundamentalAuditState.Idle
    }
}
