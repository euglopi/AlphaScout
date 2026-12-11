package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Science
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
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
import com.example.model.CompanyStage
import com.example.model.GrowthSector
import com.example.model.SavedAnalysis
import com.example.model.WatchlistItem
import com.example.ui.VaultUiState
import com.example.ui.components.SectorChipBadge
import com.example.ui.components.TickerStageBadge
import com.example.ui.theme.CyanSecondary
import com.example.ui.theme.EmeraldPrimary

@Composable
fun VaultScreen(
    userEmail: String?,
    watchlistState: VaultUiState<List<WatchlistItem>>,
    analysesState: VaultUiState<List<SavedAnalysis>>,
    onScanSentimentForPick: (WatchlistItem) -> Unit,
    onRunFundamentalForPick: (WatchlistItem) -> Unit,
    onDeleteWatchlistItem: (String) -> Unit,
    onDeleteSavedAnalysis: (String) -> Unit,
    onOpenCustomScoutDialog: () -> Unit,
    onSignOut: () -> Unit,
    modifier: Modifier = Modifier
) {
    var selectedTab by remember { mutableIntStateOf(0) }

    Column(modifier = modifier.fillMaxSize()) {
        // Account & Header Bar
        Surface(
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "CLOUD CONVICTION VAULT",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.secondary
                    )
                    Text(
                        text = userEmail ?: "Synced Research Portfolio",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = onOpenCustomScoutDialog,
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                        modifier = Modifier.testTag("vault_add_custom_button")
                    ) {
                        Icon(Icons.Rounded.Add, null, Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Add", style = MaterialTheme.typography.labelMedium)
                    }
                    IconButton(
                        onClick = onSignOut,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("sign_out_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.Logout,
                            contentDescription = "Sign out",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        TabRow(
            selectedTabIndex = selectedTab,
            containerColor = MaterialTheme.colorScheme.background
        ) {
            Tab(
                selected = selectedTab == 0,
                onClick = { selectedTab = 0 },
                text = { Text("Watchlist") }
            )
            Tab(
                selected = selectedTab == 1,
                onClick = { selectedTab = 1 },
                text = { Text("Saved AI Reports") }
            )
        }

        if (selectedTab == 0) {
            when (watchlistState) {
                VaultUiState.Loading -> {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator()
                    }
                }
                is VaultUiState.Error -> {
                    Box(Modifier.fillMaxSize().padding(20.dp), contentAlignment = Alignment.Center) {
                        Text(
                            text = watchlistState.message,
                            color = MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                }
                is VaultUiState.Success -> {
                    val items = watchlistState.data
                    if (items.isEmpty()) {
                        EmptyVaultView(
                            title = "Your Watchlist Vault is Empty",
                            subtitle = "Bookmark small-cap or pre-IPO contenders from Radar, or add any custom private/public ticker here.",
                            ctaText = "Add Custom Company",
                            onCtaClick = onOpenCustomScoutDialog
                        )
                    } else {
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            items(items, key = { it.id }) { item ->
                                WatchlistCard(
                                    item = item,
                                    onScanSentiment = { onScanSentimentForPick(item) },
                                    onRunFundamentals = { onRunFundamentalForPick(item) },
                                    onDelete = { onDeleteWatchlistItem(item.id) }
                                )
                            }
                        }
                    }
                }
            }
        } else {
            when (analysesState) {
                VaultUiState.Loading -> {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator()
                    }
                }
                is VaultUiState.Error -> {
                    Box(Modifier.fillMaxSize().padding(20.dp), contentAlignment = Alignment.Center) {
                        Text(
                            text = analysesState.message,
                            color = MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                }
                is VaultUiState.Success -> {
                    val reports = analysesState.data
                    if (reports.isEmpty()) {
                        EmptyVaultView(
                            title = "No Saved AI Reports Yet",
                            subtitle = "Run a live multi-source Sentiment scan or Fundamental Burn/IP audit and save it for side-by-side tracking.",
                            ctaText = "Scout Custom Ticker",
                            onCtaClick = onOpenCustomScoutDialog
                        )
                    } else {
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            items(reports, key = { it.id }) { report ->
                                SavedAnalysisCard(
                                    report = report,
                                    onDelete = { onDeleteSavedAnalysis(report.id) }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun EmptyVaultView(
    title: String,
    subtitle: String,
    ctaText: String,
    onCtaClick: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(28.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(
            imageVector = Icons.Rounded.BookmarkBorder,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.secondary,
            modifier = Modifier.size(48.dp)
        )
        Spacer(modifier = Modifier.height(12.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.height(16.dp))
        Button(onClick = onCtaClick) {
            Text(ctaText)
        }
    }
}

@Composable
private fun WatchlistCard(
    item: WatchlistItem,
    onScanSentiment: () -> Unit,
    onRunFundamentals: () -> Unit,
    onDelete: () -> Unit
) {
    val sector = GrowthSector.fromRaw(item.sector)
    val stage = CompanyStage.fromRaw(item.stage)

    Surface(
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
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
                    TickerStageBadge(ticker = item.ticker, stage = stage)
                    SectorChipBadge(sector = sector)
                }
                IconButton(
                    onClick = onDelete,
                    modifier = Modifier.minimumInteractiveComponentSize()
                ) {
                    Icon(
                        imageVector = Icons.Rounded.DeleteOutline,
                        contentDescription = "Remove from watchlist",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = item.companyName,
                    style = MaterialTheme.typography.titleLarge,
                    modifier = Modifier.weight(1f)
                )
                Surface(
                    shape = MaterialTheme.shapes.small,
                    color = MaterialTheme.colorScheme.primaryContainer
                ) {
                    Text(
                        text = "CONVICTION ${item.convictionScore}%",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }

            if (item.thesisNote.isNotBlank()) {
                Text(
                    text = item.thesisNote,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = onScanSentiment,
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Rounded.AutoAwesome, null, Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Sentiment", style = MaterialTheme.typography.labelMedium)
                }
                Button(
                    onClick = onRunFundamentals,
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Rounded.Science, null, Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Fundamentals", style = MaterialTheme.typography.labelMedium)
                }
            }
        }
    }
}

@Composable
private fun SavedAnalysisCard(
    report: SavedAnalysis,
    onDelete: () -> Unit
) {
    val isSentiment = report.analysisType == "SENTIMENT"
    val accent = if (isSentiment) EmeraldPrimary else CyanSecondary
    val scoreText = if (isSentiment) {
        "Excitement ${report.excitementScore}/100"
    } else {
        "Readiness ${report.fundamentalScore}/100"
    }

    Surface(
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, accent.copy(alpha = 0.4f))
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "${report.analysisType} · ${report.ticker} · ${report.sector}",
                        style = MaterialTheme.typography.labelSmall,
                        color = accent
                    )
                    Text(
                        text = report.companyName,
                        style = MaterialTheme.typography.titleMedium
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Surface(
                        shape = MaterialTheme.shapes.small,
                        color = accent.copy(alpha = 0.14f)
                    ) {
                        Text(
                            text = scoreText,
                            style = MaterialTheme.typography.labelSmall,
                            color = accent,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                    IconButton(
                        onClick = onDelete,
                        modifier = Modifier.minimumInteractiveComponentSize()
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteOutline,
                            contentDescription = "Delete report",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            if (report.sentimentLabel.isNotBlank()) {
                Text(
                    text = report.sentimentLabel,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.secondary
                )
            }

            Text(
                text = report.summary,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            if (isSentiment && report.sourceCount > 0) {
                Text(
                    text = "News ${report.newsScore} · Research ${report.researchScore} · Social ${report.socialScore} (${report.sourceCount} sources)",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
fun ScoutCustomCompanyDialog(
    onDismiss: () -> Unit,
    onSaveAndScanSentiment: (ticker: String, name: String, sector: GrowthSector, stage: CompanyStage, conviction: Int, note: String) -> Unit,
    onSaveAndRunFundamentals: (ticker: String, name: String, sector: GrowthSector, stage: CompanyStage, conviction: Int, note: String) -> Unit
) {
    var ticker by remember { mutableStateOf("") }
    var name by remember { mutableStateOf("") }
    var sector by remember { mutableStateOf(GrowthSector.QUANTUM_COMPUTING) }
    var stage by remember { mutableStateOf(CompanyStage.PRE_IPO) }
    var conviction by remember { mutableIntStateOf(75) }
    var note by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = "Scout Custom Emerging Company",
                style = MaterialTheme.typography.titleLarge
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Add any small-cap, newly public, or pre-IPO contender to save to your Vault and launch AI analysis.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it.take(100) },
                    label = { Text("Company Name *") },
                    placeholder = { Text("e.g., PsiQuantum or IonQ") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = ticker,
                    onValueChange = { ticker = it.uppercase().take(20) },
                    label = { Text("Ticker or PRE-IPO") },
                    placeholder = { Text("e.g., IONQ or PRE-IPO") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(GrowthSector.entries) { s ->
                        FilterChip(
                            selected = sector == s,
                            onClick = { sector = s },
                            label = { Text(s.shortLabel, style = MaterialTheme.typography.labelSmall) }
                        )
                    }
                }
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(CompanyStage.entries) { st ->
                        FilterChip(
                            selected = stage == st,
                            onClick = { stage = st },
                            label = { Text(st.displayLabel, style = MaterialTheme.typography.labelSmall) }
                        )
                    }
                }
                Column {
                    Text(
                        text = "Initial Conviction: $conviction%",
                        style = MaterialTheme.typography.labelSmall
                    )
                    Slider(
                        value = conviction.toFloat(),
                        onValueChange = { conviction = it.toInt() },
                        valueRange = 10f..100f
                    )
                }
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it.take(1000) },
                    label = { Text("Thesis Note (Optional)") },
                    maxLines = 3,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    enabled = name.isNotBlank(),
                    onClick = {
                        onSaveAndRunFundamentals(
                            ticker.ifBlank { if (stage == CompanyStage.PRE_IPO) "PRE-IPO" else "CUSTOM" },
                            name,
                            sector,
                            stage,
                            conviction,
                            note
                        )
                    }
                ) {
                    Text("Fundamentals", style = MaterialTheme.typography.labelMedium)
                }
                Button(
                    enabled = name.isNotBlank(),
                    onClick = {
                        onSaveAndScanSentiment(
                            ticker.ifBlank { if (stage == CompanyStage.PRE_IPO) "PRE-IPO" else "CUSTOM" },
                            name,
                            sector,
                            stage,
                            conviction,
                            note
                        )
                    }
                ) {
                    Text("Sentiment Scan", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}
