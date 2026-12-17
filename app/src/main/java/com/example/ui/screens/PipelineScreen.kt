package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.*
import com.example.ui.UiState
import com.example.ui.components.NoBusinessBanner
import com.example.ui.components.StatusBadge
import com.example.ui.components.parseColorSafe
import com.example.ui.theme.BrandBluePrimary
import com.example.ui.theme.BrandEmerald
import com.example.ui.theme.MonoFontFamily

@Composable
fun PipelineScreen(
    activeBusiness: Business?,
    pipelinesState: UiState<List<Pipeline>>,
    leadsState: UiState<List<Lead>>,
    onMoveLeadStage: (Lead, String) -> Unit,
    onSavePipeline: (String?, String, List<String>, List<String>) -> Unit,
    onNavigate: (AppRoute) -> Unit
) {
    val pipelines = (pipelinesState as? UiState.Success)?.data.orEmpty()
    val leads = (leadsState as? UiState.Success)?.data.orEmpty()

    var selectedPipelineIndex by remember { mutableStateOf(0) }
    var showPipelineEditor by remember { mutableStateOf(false) }
    var creatingNewPipeline by remember { mutableStateOf(false) }

    val activePipeline = pipelines.getOrNull(selectedPipelineIndex) ?: pipelines.firstOrNull()
    val stages = activePipeline?.stages ?: DefaultPipelineStages.names
    val stageColors = activePipeline?.stageColors ?: DefaultPipelineStages.colors

    Column(modifier = Modifier.fillMaxSize().padding(16.dp)) {
        if (activeBusiness == null) {
            NoBusinessBanner("Create a business to use Pipeline", "Create Business") {
                onNavigate(AppRoute.BUSINESSES)
            }
            return
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text("Kanban Pipeline Builder", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                Text(
                    "${leads.size} leads • ₹${leads.sumOf { it.estimatedValue }.toLong()} pipeline value",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = { creatingNewPipeline = false; showPipelineEditor = true }) {
                    Icon(Icons.Filled.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Stages")
                }
                Button(onClick = { creatingNewPipeline = true; showPipelineEditor = true }) {
                    Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Pipeline")
                }
            }
        }

        if (pipelines.size > 1) {
            Spacer(Modifier.height(10.dp))
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                pipelines.forEachIndexed { idx, pipe ->
                    FilterChip(
                        selected = idx == selectedPipelineIndex,
                        onClick = { selectedPipelineIndex = idx },
                        label = { Text(pipe.name) }
                    )
                }
            }
        }

        Spacer(Modifier.height(12.dp))

        // Horizontal Kanban Stage Columns
        Row(
            modifier = Modifier
                .fillMaxSize()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            stages.forEachIndexed { stageIdx, stageName ->
                val stageColor = parseColorSafe(stageColors.getOrNull(stageIdx), BrandBluePrimary)
                val stageLeads = leads.filter { it.stageName.equals(stageName, ignoreCase = true) }
                val stageValue = stageLeads.sumOf { it.estimatedValue }.toLong()

                Card(
                    modifier = Modifier
                        .width(290.dp)
                        .fillMaxHeight(),
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
                ) {
                    Column(modifier = Modifier.fillMaxSize().padding(12.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(modifier = Modifier.size(10.dp).clip(CircleShape).background(stageColor))
                                Spacer(Modifier.width(8.dp))
                                Text(stageName, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            }
                            StatusBadge("${stageLeads.size} • ₹$stageValue", stageColor)
                        }
                        Spacer(Modifier.height(10.dp))

                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            if (stageLeads.isEmpty()) {
                                item {
                                    Text(
                                        "No leads in $stageName",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(8.dp)
                                    )
                                }
                            } else {
                                items(stageLeads, key = { it.id }) { lead ->
                                    Card(
                                        shape = RoundedCornerShape(14.dp),
                                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
                                    ) {
                                        Column(modifier = Modifier.padding(12.dp)) {
                                            Text(lead.name, fontWeight = FontWeight.SemiBold)
                                            Text("${lead.phone} • ${lead.source}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                            Spacer(Modifier.height(6.dp))
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Text(
                                                    "₹${lead.estimatedValue.toLong()}",
                                                    style = MaterialTheme.typography.labelLarge.copy(fontFamily = MonoFontFamily),
                                                    color = BrandEmerald,
                                                    fontWeight = FontWeight.Bold
                                                )
                                                Row {
                                                    if (stageIdx > 0) {
                                                        IconButton(onClick = { onMoveLeadStage(lead, stages[stageIdx - 1]) }) {
                                                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Move stage back")
                                                        }
                                                    }
                                                    if (stageIdx < stages.lastIndex) {
                                                        IconButton(onClick = { onMoveLeadStage(lead, stages[stageIdx + 1]) }) {
                                                            Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = "Advance stage")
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
            }
        }
    }

    if (showPipelineEditor) {
        var pipeName by remember {
            mutableStateOf(if (creatingNewPipeline) "Custom Pipeline" else activePipeline?.name ?: "Sales Pipeline")
        }
        var stagesCsv by remember {
            mutableStateOf(
                if (creatingNewPipeline) DefaultPipelineStages.names.joinToString(", ")
                else stages.joinToString(", ")
            )
        }
        AlertDialog(
            onDismissRequest = { showPipelineEditor = false },
            title = { Text(if (creatingNewPipeline) "Create New Pipeline" else "Edit Pipeline Stages") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(value = pipeName, onValueChange = { pipeName = it }, label = { Text("Pipeline Name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(
                        value = stagesCsv,
                        onValueChange = { stagesCsv = it },
                        label = { Text("Stages (comma-separated, max 15)") },
                        maxLines = 4,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(onClick = {
                    val list = stagesCsv.split(",").map { it.trim() }.filter { it.isNotEmpty() }.take(15)
                    val cols = list.mapIndexed { idx, _ -> DefaultPipelineStages.colors[idx % DefaultPipelineStages.colors.size] }
                    onSavePipeline(if (creatingNewPipeline) null else activePipeline?.id, pipeName, list, cols)
                    showPipelineEditor = false
                }, enabled = pipeName.isNotBlank() && stagesCsv.isNotBlank()) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { showPipelineEditor = false }) { Text("Cancel") } }
        )
    }
}
