package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.FilterAlt
import androidx.compose.material.icons.rounded.Science
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.model.CompanyStage
import com.example.model.FrontierCompany
import com.example.model.FundamentalAnalysisResult
import com.example.model.GrowthSector
import com.example.ui.FundamentalAuditState
import com.example.ui.ScreenerFilterState
import com.example.ui.ScreenerSort
import com.example.ui.components.ExcitementGauge
import com.example.ui.components.PeerRdComparisonBar
import com.example.ui.components.SectorChipBadge
import com.example.ui.components.TickerStageBadge
import com.example.ui.theme.AmberTertiary
import com.example.ui.theme.CyanSecondary
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.RoseRisk

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ScreenerScreen(
    filters: ScreenerFilterState,
    screenedCompanies: List<FrontierCompany>,
    fundamentalState: FundamentalAuditState,
    onUpdateFilter: ((ScreenerFilterState) -> ScreenerFilterState) -> Unit,
    onResetFilters: () -> Unit,
    onRunFundamentalAudit: (FrontierCompany) -> Unit,
    onSaveFundamentalReport: (FundamentalAnalysisResult) -> Unit,
    onDismissFundamentalAudit: () -> Unit,
    onOpenCompanyDetail: (FrontierCompany) -> Unit,
    onOpenCustomScoutDialog: () -> Unit,
    modifier: Modifier = Modifier
) {
    var showAuditSheet by remember { mutableStateOf(false) }

    val peerAvgBurn = remember(screenedCompanies) {
        if (screenedCompanies.isEmpty()) 0.0 else screenedCompanies.map { it.quarterlyBurnMillions }.average()
    }
    val peerAvgRunway = remember(screenedCompanies) {
        if (screenedCompanies.isEmpty()) 0 else screenedCompanies.map { it.cashRunwayMonths }.average().toInt()
    }
    val peerAvgPatents = remember(screenedCompanies) {
        if (screenedCompanies.isEmpty()) 0 else screenedCompanies.map { it.patentPortfolioCount }.average().toInt()
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Screener Header
        item {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "EARLY-STAGE FUNDAMENTAL SCREENER",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.secondary
                        )
                        Text(
                            text = "Burn, IP & R&D Peer Benchmark",
                            style = MaterialTheme.typography.headlineSmall,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                    }
                    OutlinedButton(
                        onClick = onOpenCustomScoutDialog,
                        modifier = Modifier.testTag("screener_custom_company_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AutoAwesome,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Custom AI Audit", style = MaterialTheme.typography.labelMedium)
                    }
                }
                Text(
                    text = "Screens small-cap & pre-IPO contenders on cash runway, patent depth, and R&D spend vs. sector peer medians instead of legacy P/E ratios.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        // Interactive Screening Controls Card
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
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.FilterAlt,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "Screening Parameters",
                                style = MaterialTheme.typography.titleSmall
                            )
                        }
                        TextButton(onClick = onResetFilters) {
                            Text("Reset", style = MaterialTheme.typography.labelMedium)
                        }
                    }

                    // Sector chips
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        item {
                            FilterChip(
                                selected = filters.sector == null,
                                onClick = { onUpdateFilter { it.copy(sector = null) } },
                                label = { Text("All Sectors") }
                            )
                        }
                        items(GrowthSector.entries) { sector ->
                            FilterChip(
                                selected = filters.sector == sector,
                                onClick = {
                                    onUpdateFilter {
                                        it.copy(sector = if (it.sector == sector) null else sector)
                                    }
                                },
                                label = { Text(sector.shortLabel) }
                            )
                        }
                    }

                    // Stage & R&D outperformance toggle
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        item {
                            FilterChip(
                                selected = filters.onlyOutspendingPeersRd,
                                onClick = {
                                    onUpdateFilter { it.copy(onlyOutspendingPeersRd = !it.onlyOutspendingPeersRd) }
                                },
                                label = { Text("R&D > Peer Median") },
                                modifier = Modifier.testTag("filter_rd_above_peers")
                            )
                        }
                        items(CompanyStage.entries) { stage ->
                            FilterChip(
                                selected = filters.stage == stage,
                                onClick = {
                                    onUpdateFilter {
                                        it.copy(stage = if (it.stage == stage) null else stage)
                                    }
                                },
                                label = { Text(stage.displayLabel) }
                            )
                        }
                    }

                    // Cash Runway Slider
                    Column {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "Min Cash Runway",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = "${filters.minRunwayMonths}+ months",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        Slider(
                            value = filters.minRunwayMonths.toFloat(),
                            onValueChange = { value ->
                                onUpdateFilter { it.copy(minRunwayMonths = value.toInt()) }
                            },
                            valueRange = 12f..36f,
                            steps = 5,
                            modifier = Modifier.testTag("slider_min_runway")
                        )
                    }

                    // IP Moat Slider
                    Column {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "Min IP Portfolio Moat Score",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = "${filters.minIpMoatScore}+ / 100",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.secondary
                            )
                        }
                        Slider(
                            value = filters.minIpMoatScore.toFloat(),
                            onValueChange = { value ->
                                onUpdateFilter { it.copy(minIpMoatScore = value.toInt()) }
                            },
                            valueRange = 50f..90f,
                            steps = 7,
                            modifier = Modifier.testTag("slider_min_ip_moat")
                        )
                    }

                    // Sort pills
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Sort:",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(ScreenerSort.entries) { sort ->
                                FilterChip(
                                    selected = filters.sortBy == sort,
                                    onClick = { onUpdateFilter { it.copy(sortBy = sort) } },
                                    label = { Text(sort.label, style = MaterialTheme.typography.labelSmall) }
                                )
                            }
                        }
                    }
                }
            }
        }

        // Peer Group Averages Summary Strip
        item {
            Surface(
                shape = MaterialTheme.shapes.medium,
                color = MaterialTheme.colorScheme.surfaceContainer,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    PeerSummaryCell(
                        label = "Matches",
                        value = "${screenedCompanies.size}",
                        modifier = Modifier.weight(1f)
                    )
                    PeerSummaryCell(
                        label = "Avg Burn/Qtr",
                        value = "$${String.format("%.1f", peerAvgBurn)}M",
                        modifier = Modifier.weight(1f)
                    )
                    PeerSummaryCell(
                        label = "Avg Runway",
                        value = "${peerAvgRunway}m",
                        modifier = Modifier.weight(1f)
                    )
                    PeerSummaryCell(
                        label = "Avg Patents",
                        value = "$peerAvgPatents",
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        if (screenedCompanies.isEmpty()) {
            item {
                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "No companies pass all screening thresholds",
                            style = MaterialTheme.typography.titleMedium
                        )
                        Text(
                            text = "Relax cash runway or IP moat sliders, or run a Custom AI Fundamental Audit on any ticker.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Button(onClick = onResetFilters) {
                            Text("Reset Screening Filters")
                        }
                    }
                }
            }
        } else {
            items(screenedCompanies, key = { it.id }) { company ->
                ScreenerCompanyCard(
                    company = company,
                    onClick = { onOpenCompanyDetail(company) },
                    onRunAiAudit = {
                        showAuditSheet = true
                        onRunFundamentalAudit(company)
                    }
                )
            }
        }
    }

    if (showAuditSheet && fundamentalState !is FundamentalAuditState.Idle) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = {
                showAuditSheet = false
                onDismissFundamentalAudit()
            },
            sheetState = sheetState,
            containerColor = MaterialTheme.colorScheme.surface
        ) {
            FundamentalAuditSheetContent(
                state = fundamentalState,
                onSaveReport = onSaveFundamentalReport,
                onClose = {
                    showAuditSheet = false
                    onDismissFundamentalAudit()
                }
            )
        }
    }
}

@Composable
private fun PeerSummaryCell(
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Text(
            text = value,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.secondary
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun ScreenerCompanyCard(
    company: FrontierCompany,
    onClick: () -> Unit,
    onRunAiAudit: () -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.medium)
            .clickable(onClick = onClick)
            .testTag("screener_card_${company.id}"),
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    TickerStageBadge(ticker = company.ticker, stage = company.stage)
                    SectorChipBadge(sector = company.sector)
                }
                Surface(
                    shape = MaterialTheme.shapes.small,
                    color = MaterialTheme.colorScheme.primaryContainer
                ) {
                    Text(
                        text = "FIT ${company.compositeScreeningScore}",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = company.name,
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = company.valuationTier,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                MetricPill(
                    label = "Burn/Qtr",
                    value = "$${company.quarterlyBurnMillions}M",
                    modifier = Modifier.weight(1f)
                )
                MetricPill(
                    label = "Runway",
                    value = "${company.cashRunwayMonths} mo",
                    modifier = Modifier.weight(1f)
                )
                MetricPill(
                    label = "R&D/Yr",
                    value = "$${company.annualRdMillions.toInt()}M",
                    modifier = Modifier.weight(1f)
                )
                MetricPill(
                    label = "Patents",
                    value = "${company.patentPortfolioCount} (${company.ipMoatScore})",
                    modifier = Modifier.weight(1f)
                )
            }

            PeerRdComparisonBar(
                companyRdPercent = company.rdOpExSharePercent,
                peerMedianPercent = company.peerRdMedianSharePercent
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    onClick = onRunAiAudit,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("ai_audit_${company.id}")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Science,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "AI Burn & IP Audit",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold
                    )
                }
                OutlinedButton(onClick = onClick) {
                    Text("Profile", style = MaterialTheme.typography.labelLarge)
                }
            }
        }
    }
}

@Composable
fun FundamentalAuditSheetContent(
    state: FundamentalAuditState,
    onSaveReport: (FundamentalAnalysisResult) -> Unit,
    onClose: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "AI Fundamental Teardown",
                style = MaterialTheme.typography.titleLarge
            )
            IconButton(onClick = onClose) {
                Icon(imageVector = Icons.Rounded.Close, contentDescription = "Close")
            }
        }

        when (state) {
            FundamentalAuditState.Idle -> Unit
            is FundamentalAuditState.Analyzing -> {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 32.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                    Text(
                        text = "Auditing ${state.companyName}...",
                        style = MaterialTheme.typography.titleMedium
                    )
                    Text(
                        text = if (state.streamedChars > 0) {
                            "Streaming Gemini fundamental synthesis (${state.streamedChars} chars)"
                        } else {
                            "Benchmarking cash burn, IP portfolio & R&D vs. sector peers"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            is FundamentalAuditState.Error -> {
                Surface(
                    color = MaterialTheme.colorScheme.errorContainer,
                    shape = MaterialTheme.shapes.medium
                ) {
                    Text(
                        text = state.message,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.padding(16.dp)
                    )
                }
            }
            is FundamentalAuditState.Success -> {
                val res = state.result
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
                            text = res.sector,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.secondary
                        )
                        Text(
                            text = res.stageAssessment,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    ExcitementGauge(
                        score = res.unicornReadinessScore,
                        label = "Readiness",
                        modifier = Modifier.size(120.dp)
                    )
                }

                FundamentalSectionCard("Cash Burn & Runway", res.cashRunwayAndBurn, EmeraldPrimary)
                FundamentalSectionCard("R&D Expenditure vs Peers", res.rdExpenditureVsPeers, CyanSecondary)
                FundamentalSectionCard("IP Portfolio & Moat", res.ipAndScientificMoat, EmeraldPrimary)
                FundamentalSectionCard("Dilution & Cap Structure", res.dilutionAndCapStructure, AmberTertiary)
                FundamentalSectionCard("Commercial Traction", res.commercialTraction, CyanSecondary)
                FundamentalSectionCard("Bull / Base / Bear Cases", "Bull: ${res.bullCase}\n\nBase: ${res.baseCase}\n\nBear: ${res.bearCase}", RoseRisk)

                if (res.keyMilestonesToWatch.isNotEmpty()) {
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
                                text = "Key Milestones to Watch",
                                style = MaterialTheme.typography.titleSmall
                            )
                            res.keyMilestonesToWatch.forEach { milestone ->
                                Text(
                                    text = "• $milestone",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }

                Button(
                    onClick = { onSaveReport(res) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("save_fundamental_report_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.BookmarkAdd,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Save Fundamental Report to Vault")
                }
            }
        }
        Spacer(modifier = Modifier.height(24.dp))
    }
}

@Composable
fun FundamentalSectionCard(
    title: String,
    body: String,
    accent: androidx.compose.ui.graphics.Color
) {
    Surface(
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, accent.copy(alpha = 0.35f))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = accent
            )
            Text(
                text = body,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}
