package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Article
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Forum
import androidx.compose.material.icons.rounded.Science
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.model.FrontierCompany
import com.example.model.GrowthSector
import com.example.model.ScrapedSource
import com.example.model.SentimentAnalysisResult
import com.example.model.SourceChannel
import com.example.ui.SentimentScanState
import com.example.ui.components.ChannelScorePill
import com.example.ui.components.ExcitementGauge
import com.example.ui.theme.AmberTertiary
import com.example.ui.theme.CyanSecondary
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.RoseRisk

@Composable
fun SentimentLabScreen(
    companies: List<FrontierCompany>,
    initialQuery: String,
    initialCompanyName: String,
    initialTicker: String,
    initialSector: GrowthSector,
    sentimentState: SentimentScanState,
    onRunScan: (
        query: String,
        companyName: String,
        ticker: String,
        sector: GrowthSector,
        includeNews: Boolean,
        includeResearch: Boolean,
        includeSocial: Boolean
    ) -> Unit,
    onSaveReport: (SentimentAnalysisResult) -> Unit,
    modifier: Modifier = Modifier
) {
    var queryInput by remember(initialQuery) { mutableStateOf(initialQuery) }
    var companyNameInput by remember(initialCompanyName) { mutableStateOf(initialCompanyName) }
    var tickerInput by remember(initialTicker) { mutableStateOf(initialTicker) }
    var sectorInput by remember(initialSector) { mutableStateOf(initialSector) }

    var includeNews by remember { mutableStateOf(true) }
    var includeResearch by remember { mutableStateOf(true) }
    var includeSocial by remember { mutableStateOf(true) }
    var evidenceChannelFilter by remember { mutableStateOf<SourceChannel?>(null) }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Header
        item {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = "LIVE AI SENTIMENT & EXCITEMENT LAB",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.secondary
                )
                Text(
                    text = "Multi-Source Market Pulse",
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = "Scrapes live Google News RSS, arXiv research preprints, and Hacker News / Reddit threads to measure genuine excitement vs. noise.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        // Quick Picks
        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(companies.take(8), key = { it.id }) { company ->
                    AssistChip(
                        onClick = {
                            queryInput = company.searchQuery
                            companyNameInput = company.name
                            tickerInput = company.ticker
                            sectorInput = company.sector
                        },
                        label = {
                            Text(
                                text = "${company.ticker} · ${company.name}",
                                style = MaterialTheme.typography.labelMedium
                            )
                        }
                    )
                }
            }
        }

        // Query & Channel Controls
        item {
            Surface(
                shape = MaterialTheme.shapes.medium,
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    OutlinedTextField(
                        value = queryInput,
                        onValueChange = {
                            queryInput = it
                            if (companyNameInput == initialCompanyName && it != initialQuery) {
                                companyNameInput = it
                                tickerInput = "CUSTOM"
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("sentiment_query_input"),
                        label = { Text("Company, Ticker, or Tech Topic") },
                        placeholder = { Text("e.g., Rigetti Computing RGTI quantum") },
                        singleLine = true,
                        shape = MaterialTheme.shapes.small
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = tickerInput,
                            onValueChange = { tickerInput = it.uppercase().take(12) },
                            modifier = Modifier.weight(1f),
                            label = { Text("Ticker / Stage") },
                            singleLine = true,
                            shape = MaterialTheme.shapes.small
                        )
                        OutlinedTextField(
                            value = companyNameInput,
                            onValueChange = { companyNameInput = it },
                            modifier = Modifier.weight(1.8f),
                            label = { Text("Company Name") },
                            singleLine = true,
                            shape = MaterialTheme.shapes.small
                        )
                    }

                    Text(
                        text = "Live Scraping Channels",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        item {
                            FilterChip(
                                selected = includeNews,
                                onClick = { includeNews = !includeNews },
                                label = { Text("News Articles") },
                                leadingIcon = {
                                    Icon(Icons.Rounded.Article, null, Modifier.size(16.dp))
                                }
                            )
                        }
                        item {
                            FilterChip(
                                selected = includeResearch,
                                onClick = { includeResearch = !includeResearch },
                                label = { Text("arXiv Papers") },
                                leadingIcon = {
                                    Icon(Icons.Rounded.Science, null, Modifier.size(16.dp))
                                }
                            )
                        }
                        item {
                            FilterChip(
                                selected = includeSocial,
                                onClick = { includeSocial = !includeSocial },
                                label = { Text("HN & Reddit") },
                                leadingIcon = {
                                    Icon(Icons.Rounded.Forum, null, Modifier.size(16.dp))
                                }
                            )
                        }
                    }

                    Button(
                        onClick = {
                            onRunScan(
                                queryInput,
                                companyNameInput.ifBlank { queryInput },
                                tickerInput.ifBlank { "CUSTOM" },
                                sectorInput,
                                includeNews,
                                includeResearch,
                                includeSocial
                            )
                        },
                        enabled = sentimentState !is SentimentScanState.Scraping &&
                            sentimentState !is SentimentScanState.Analyzing,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .testTag("run_sentiment_scan_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AutoAwesome,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Scrape Live Sources & Analyze Sentiment",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }

        // Pipeline State Output
        when (sentimentState) {
            SentimentScanState.Idle -> {
                item {
                    Surface(
                        shape = MaterialTheme.shapes.medium,
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(20.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = "Ready to Scout Live Signals",
                                style = MaterialTheme.typography.titleMedium
                            )
                            Text(
                                text = "Select a frontier company above or enter any emerging small-cap or pre-IPO firm, then tap Scrape Live Sources & Analyze Sentiment.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            is SentimentScanState.Scraping -> {
                item {
                    Surface(
                        shape = MaterialTheme.shapes.medium,
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.5f))
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(20.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            CircularProgressIndicator(color = MaterialTheme.colorScheme.secondary)
                            Text(
                                text = "Scraping live feeds for \"${sentimentState.query}\"...",
                                style = MaterialTheme.typography.titleSmall
                            )
                            Text(
                                text = "Querying Google News RSS, arXiv Preprints, Hacker News & Reddit",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            is SentimentScanState.Analyzing -> {
                item {
                    Surface(
                        shape = MaterialTheme.shapes.medium,
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.5f))
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = "Scraped ${sentimentState.scrapeBundle.sources.size} live items — Synthesizing with Gemini...",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                            LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                            sentimentState.scrapeBundle.channelStatuses.forEach { status ->
                                Text(
                                    text = "• ${status.channel.displayLabel}: ${status.statusMessage}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            if (sentimentState.streamedChars > 0) {
                                Text(
                                    text = "Streaming structured intelligence (${sentimentState.streamedChars} chars)...",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.secondary
                                )
                            }
                        }
                    }
                }
            }

            is SentimentScanState.Error -> {
                item {
                    Surface(
                        shape = MaterialTheme.shapes.medium,
                        color = MaterialTheme.colorScheme.errorContainer,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.5f))
                    ) {
                        Row(
                            modifier = Modifier.padding(16.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Warning,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.error
                            )
                            Text(
                                text = sentimentState.message,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onErrorContainer
                            )
                        }
                    }
                }
            }

            is SentimentScanState.Success -> {
                val res = sentimentState.result
                val bundle = sentimentState.scrapeBundle

                // Excitement Gauge + Polarity Card
                item {
                    Surface(
                        shape = MaterialTheme.shapes.large,
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f))
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Text(
                                        text = "${res.companyName} (${res.ticker})",
                                        style = MaterialTheme.typography.titleLarge
                                    )
                                    Text(
                                        text = res.sentimentLabel.uppercase(),
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    Text(
                                        text = "${res.sourceCount} live items synthesized across News, Research & Social",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                ExcitementGauge(
                                    score = res.excitementScore,
                                    label = "Excitement"
                                )
                            }

                            // 3 Channel Scores
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                ChannelScorePill(
                                    label = "News",
                                    score = res.newsScore,
                                    accent = CyanSecondary,
                                    modifier = Modifier.weight(1f)
                                )
                                ChannelScorePill(
                                    label = "arXiv R&D",
                                    score = res.researchScore,
                                    accent = EmeraldPrimary,
                                    modifier = Modifier.weight(1f)
                                )
                                ChannelScorePill(
                                    label = "Social Buzz",
                                    score = res.socialScore,
                                    accent = AmberTertiary,
                                    modifier = Modifier.weight(1f)
                                )
                            }

                            FundamentalSectionCard(
                                title = "Hype vs. Substance Verdict",
                                body = res.hypeVsSubstanceVerdict,
                                accent = EmeraldPrimary
                            )
                            FundamentalSectionCard(
                                title = "Retail vs. Research Divergence",
                                body = res.retailVsResearchDivergence,
                                accent = CyanSecondary
                            )
                            FundamentalSectionCard(
                                title = "Pre-Unicorn Inflection Signal",
                                body = res.preUnicornInflectionSignal,
                                accent = AmberTertiary
                            )

                            // Channel takeaways
                            FundamentalSectionCard("News Narrative", res.newsTakeaway, CyanSecondary)
                            FundamentalSectionCard("Research Paper Velocity", res.researchTakeaway, EmeraldPrimary)
                            FundamentalSectionCard("Social Discussion Pulse", res.socialTakeaway, AmberTertiary)

                            // Catalysts & Risks
                            if (res.catalysts.isNotEmpty()) {
                                Surface(
                                    shape = MaterialTheme.shapes.medium,
                                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.25f),
                                    border = BorderStroke(1.dp, EmeraldPrimary.copy(alpha = 0.4f))
                                ) {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(12.dp),
                                        verticalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Text(
                                            text = "Bullish Catalysts",
                                            style = MaterialTheme.typography.titleSmall,
                                            color = EmeraldPrimary
                                        )
                                        res.catalysts.forEach { cat ->
                                            Text(
                                                text = "• $cat",
                                                style = MaterialTheme.typography.bodySmall
                                            )
                                        }
                                    }
                                }
                            }

                            if (res.risks.isNotEmpty()) {
                                Surface(
                                    shape = MaterialTheme.shapes.medium,
                                    color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.35f),
                                    border = BorderStroke(1.dp, RoseRisk.copy(alpha = 0.4f))
                                ) {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(12.dp),
                                        verticalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Text(
                                            text = "Execution & Hype Risks",
                                            style = MaterialTheme.typography.titleSmall,
                                            color = RoseRisk
                                        )
                                        res.risks.forEach { risk ->
                                            Text(
                                                text = "• $risk",
                                                style = MaterialTheme.typography.bodySmall
                                            )
                                        }
                                    }
                                }
                            }

                            Button(
                                onClick = { onSaveReport(res) },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("save_sentiment_report_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.BookmarkAdd,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Save Sentiment Report to Vault")
                            }
                        }
                    }
                }

                // Channel Feed Health Strip
                item {
                    Surface(
                        shape = MaterialTheme.shapes.medium,
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = "Live Scraped Feed Telemetry",
                                style = MaterialTheme.typography.titleSmall
                            )
                            bundle.channelStatuses.forEach { status ->
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = if (status.succeeded) Icons.Rounded.CheckCircle else Icons.Rounded.Warning,
                                        contentDescription = null,
                                        tint = if (status.succeeded) EmeraldPrimary else AmberTertiary,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        text = "${status.channel.displayLabel}: ${status.statusMessage}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }

                // Scraped Evidence List Header + Filter
                if (bundle.sources.isNotEmpty()) {
                    item {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                text = "Scraped Source Evidence (${bundle.sources.size})",
                                style = MaterialTheme.typography.titleMedium
                            )
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                item {
                                    FilterChip(
                                        selected = evidenceChannelFilter == null,
                                        onClick = { evidenceChannelFilter = null },
                                        label = { Text("All (${bundle.sources.size})") }
                                    )
                                }
                                items(SourceChannel.entries) { ch ->
                                    val count = bundle.sources.count { it.channel == ch }
                                    if (count > 0) {
                                        FilterChip(
                                            selected = evidenceChannelFilter == ch,
                                            onClick = {
                                                evidenceChannelFilter = if (evidenceChannelFilter == ch) null else ch
                                            },
                                            label = { Text("${ch.displayLabel} ($count)") }
                                        )
                                    }
                                }
                            }
                        }
                    }

                    val shownSources = bundle.sources.filter {
                        evidenceChannelFilter == null || it.channel == evidenceChannelFilter
                    }
                    items(shownSources, key = { it.id }) { source ->
                        ScrapedSourceCard(source = source)
                    }
                }
            }
        }
    }
}

@Composable
private fun ScrapedSourceCard(source: ScrapedSource) {
    val accent = when (source.channel) {
        SourceChannel.NEWS -> CyanSecondary
        SourceChannel.RESEARCH_PAPER -> EmeraldPrimary
        SourceChannel.SOCIAL -> AmberTertiary
    }
    Surface(
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "${source.channel.displayLabel.uppercase()} · ${source.publisherOrAuthor}",
                    style = MaterialTheme.typography.labelSmall,
                    color = accent,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    text = source.engagementLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Text(
                text = source.title,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface
            )
            if (source.snippet.isNotBlank() && source.snippet != source.title) {
                Text(
                    text = source.snippet,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 3
                )
            }
            Text(
                text = source.publishedAt,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.75f)
            )
        }
    }
}
