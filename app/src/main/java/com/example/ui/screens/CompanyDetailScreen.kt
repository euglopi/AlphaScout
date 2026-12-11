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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BookmarkAdded
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Science
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.model.FrontierCompany
import com.example.model.FundamentalAnalysisResult
import com.example.model.WatchlistItem
import com.example.ui.FundamentalAuditState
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
fun CompanyDetailScreen(
    company: FrontierCompany,
    existingWatchlistItem: WatchlistItem?,
    fundamentalState: FundamentalAuditState,
    onBack: () -> Unit,
    onRunFundamentalAudit: () -> Unit,
    onSaveFundamentalReport: (FundamentalAnalysisResult) -> Unit,
    onOpenSentimentScan: () -> Unit,
    onSaveThesisToVault: (conviction: Int, note: String) -> Unit,
    modifier: Modifier = Modifier
) {
    var conviction by remember(existingWatchlistItem?.id) {
        mutableIntStateOf(existingWatchlistItem?.convictionScore?.toInt() ?: 75)
    }
    var thesisNote by remember(existingWatchlistItem?.id) {
        mutableStateOf(
            existingWatchlistItem?.thesisNote?.ifBlank { company.keyCatalyst } ?: company.keyCatalyst
        )
    }

    Column(modifier = modifier.fillMaxSize()) {
        TopAppBar(
            title = {
                Text(
                    text = "${company.ticker} · ${company.name}",
                    style = MaterialTheme.typography.titleMedium
                )
            },
            navigationIcon = {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier.testTag("detail_back_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "Back"
                    )
                }
            },
            colors = TopAppBarDefaults.topAppBarColors(
                containerColor = MaterialTheme.colorScheme.background
            )
        )

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Identity & Snapshot Card
            item {
                Surface(
                    shape = MaterialTheme.shapes.large,
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            TickerStageBadge(ticker = company.ticker, stage = company.stage)
                            SectorChipBadge(sector = company.sector)
                        }
                        Text(
                            text = company.name,
                            style = MaterialTheme.typography.headlineMedium
                        )
                        Text(
                            text = company.valuationTier,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.secondary
                        )
                        Text(
                            text = company.tagline,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            MetricPill("Burn/Qtr", "$${company.quarterlyBurnMillions}M", Modifier.weight(1f))
                            MetricPill("Runway", "${company.cashRunwayMonths} mo", Modifier.weight(1f))
                            MetricPill("R&D/Yr", "$${company.annualRdMillions.toInt()}M", Modifier.weight(1f))
                            MetricPill("Patents", "${company.patentPortfolioCount}", Modifier.weight(1f))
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
                                onClick = onOpenSentimentScan,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("detail_sentiment_button")
                            ) {
                                Icon(Icons.Rounded.AutoAwesome, null, Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Live Sentiment", style = MaterialTheme.typography.labelLarge)
                            }
                            OutlinedButton(
                                onClick = onRunFundamentalAudit,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("detail_fundamental_button")
                            ) {
                                Icon(Icons.Rounded.Science, null, Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("AI Fundamentals", style = MaterialTheme.typography.labelLarge)
                            }
                        }
                    }
                }
            }

            // AI Fundamental Teardown Inline Section
            if (fundamentalState !is FundamentalAuditState.Idle) {
                item {
                    Surface(
                        shape = MaterialTheme.shapes.large,
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.45f))
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            when (fundamentalState) {
                                FundamentalAuditState.Idle -> Unit
                                is FundamentalAuditState.Analyzing -> {
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        CircularProgressIndicator(modifier = Modifier.size(24.dp))
                                        Text(
                                            text = "Running Gemini Burn, IP & Peer R&D audit...",
                                            style = MaterialTheme.typography.bodyMedium
                                        )
                                    }
                                }
                                is FundamentalAuditState.Error -> {
                                    Text(
                                        text = fundamentalState.message,
                                        color = MaterialTheme.colorScheme.error,
                                        style = MaterialTheme.typography.bodySmall
                                    )
                                }
                                is FundamentalAuditState.Success -> {
                                    val res = fundamentalState.result
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = "AI Fundamental Readiness",
                                                style = MaterialTheme.typography.titleMedium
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
                                            modifier = Modifier.size(118.dp)
                                        )
                                    }
                                    FundamentalSectionCard("Cash Runway & Burn", res.cashRunwayAndBurn, EmeraldPrimary)
                                    FundamentalSectionCard("R&D Spend vs Peers", res.rdExpenditureVsPeers, CyanSecondary)
                                    FundamentalSectionCard("IP Portfolio & Moat", res.ipAndScientificMoat, EmeraldPrimary)
                                    FundamentalSectionCard("Dilution & Cap Structure", res.dilutionAndCapStructure, AmberTertiary)
                                    FundamentalSectionCard("Commercial Traction", res.commercialTraction, CyanSecondary)
                                    FundamentalSectionCard("Bull / Base / Bear", "Bull: ${res.bullCase}\n\nBase: ${res.baseCase}\n\nBear: ${res.bearCase}", RoseRisk)

                                    OutlinedButton(
                                        onClick = { onSaveFundamentalReport(res) },
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Icon(Icons.Rounded.BookmarkAdded, null, Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("Save Fundamental Report to Vault")
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Personal Conviction & Thesis Note Editor (Firestore)
            item {
                Surface(
                    shape = MaterialTheme.shapes.large,
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(
                            text = if (existingWatchlistItem != null) {
                                "Your Vault Thesis (Synced)"
                            } else {
                                "Track in Your Cloud Vault"
                            },
                            style = MaterialTheme.typography.titleMedium
                        )

                        Column {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "Conviction Score",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = "$conviction / 100",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                            Slider(
                                value = conviction.toFloat(),
                                onValueChange = { conviction = it.toInt() },
                                valueRange = 10f..100f
                            )
                        }

                        OutlinedTextField(
                            value = thesisNote,
                            onValueChange = { thesisNote = it.take(1000) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("detail_thesis_note_input"),
                            label = { Text("Investment Thesis & Catalyst Notes") },
                            minLines = 3,
                            maxLines = 5,
                            shape = MaterialTheme.shapes.small
                        )

                        Button(
                            onClick = { onSaveThesisToVault(conviction, thesisNote) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("detail_save_vault_button")
                        ) {
                            Icon(Icons.Rounded.Save, null, Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = if (existingWatchlistItem != null) "Update Thesis in Vault" else "Save Pick to Vault",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }

            item { Spacer(modifier = Modifier.height(16.dp)) }
        }
    }
}
