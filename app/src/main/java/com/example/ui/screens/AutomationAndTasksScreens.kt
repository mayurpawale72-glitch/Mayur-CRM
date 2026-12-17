package com.example.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.*
import com.example.ui.UiState
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.ErrorBanner
import com.example.ui.components.NoBusinessBanner
import com.example.ui.components.StatusBadge
import com.example.ui.theme.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AutomationBuilderScreen(
    activeBusiness: Business?,
    workflowsState: UiState<List<AutomationWorkflow>>,
    logsState: UiState<List<AutomationLog>>,
    teamState: UiState<List<TeamMember>>,
    onSaveWorkflow: (String?, String, String, String?, Long, String, String?, Boolean) -> Unit,
    onToggleWorkflow: (String, Boolean) -> Unit,
    onNavigate: (AppRoute) -> Unit
) {
    val workflows = (workflowsState as? UiState.Success)?.data.orEmpty()
    val logs = (logsState as? UiState.Success)?.data.orEmpty()
    val team = (teamState as? UiState.Success)?.data.orEmpty()

    var showBuilderDialog by remember { mutableStateOf(false) }
    var editingWorkflow by remember { mutableStateOf<AutomationWorkflow?>(null) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (activeBusiness == null) {
            item { NoBusinessBanner("Create a business first", "Create Business") { onNavigate(AppRoute.BUSINESSES) } }
        } else {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Automation Builder", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                        Text(
                            "Trigger -> Condition (IF/ELSE) -> Delay -> Action CRM rules",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Button(
                        onClick = {
                            editingWorkflow = null
                            showBuilderDialog = true
                        },
                        modifier = Modifier.testTag("add_workflow_button")
                    ) {
                        Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Workflow")
                    }
                }
            }

            if (workflowsState is UiState.Loading) {
                item { CircularProgressIndicator() }
            } else if (workflowsState is UiState.Error) {
                item { ErrorBanner(workflowsState.message) }
            } else if (workflows.isEmpty()) {
                item {
                    EmptyStateCard(
                        icon = Icons.Filled.AccountTree,
                        title = "No Automation Workflows Yet",
                        description = "Automate lead follow-ups, WhatsApp welcome workflows, and employee assignments.",
                        actionLabel = "Create Workflow",
                        onAction = {
                            editingWorkflow = null
                            showBuilderDialog = true
                        }
                    )
                }
            } else {
                items(workflows, key = { it.id }) { wf ->
                    Card(
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(wf.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                    Text(
                                        "Executed ${wf.executionCount} times",
                                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily),
                                        color = BrandBluePrimary
                                    )
                                }
                                Switch(
                                    checked = wf.active,
                                    onCheckedChange = { onToggleWorkflow(wf.id, it) }
                                )
                            }
                            Spacer(Modifier.height(10.dp))
                            // Visual node summary row
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                StatusBadge("WHEN: ${wf.triggerType}", BrandBluePrimary)
                                Icon(Icons.Filled.ArrowForward, contentDescription = null, modifier = Modifier.size(14.dp))
                                StatusBadge("DO: ${wf.actionType}", BrandEmerald)
                            }
                            if (!wf.conditionExpr.isNullOrBlank()) {
                                Spacer(Modifier.height(6.dp))
                                Text(
                                    "Condition: ${wf.conditionExpr} • Delay: ${wf.delayMinutes}m",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.End
                            ) {
                                TextButton(onClick = {
                                    editingWorkflow = wf
                                    showBuilderDialog = true
                                }) {
                                    Text("Edit Rule")
                                }
                            }
                        }
                    }
                }
            }

            item {
                Spacer(Modifier.height(4.dp))
                Text("Execution & Error Logs", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            }

            if (logs.isEmpty()) {
                item {
                    Card(
                        shape = RoundedCornerShape(14.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                    ) {
                        Text(
                            "Execution logs will appear here when triggers fire (New Lead, Pipeline Stage Changed, New WhatsApp Message).",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(14.dp)
                        )
                    }
                }
            } else {
                items(logs.take(15), key = { it.id }) { log ->
                    Card(
                        shape = RoundedCornerShape(14.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(log.workflowName, fontWeight = FontWeight.SemiBold)
                                Text(
                                    "${log.triggerEvent.orEmpty()} -> ${log.actionExecuted.orEmpty()}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                if (!log.message.isNullOrBlank()) {
                                    Text(log.message, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                            StatusBadge(log.status, if (log.status == "SUCCESS") BrandEmerald else BrandRose)
                        }
                    }
                }
            }
        }
    }

    if (showBuilderDialog) {
        val triggers = listOf(
            "New Lead",
            "Pipeline Stage Changed",
            "New WhatsApp Message",
            "Facebook Lead Ad Received"
        )
        val actions = listOf(
            "Create Follow-up",
            "Send Notification",
            "Assign Employee",
            "Send WhatsApp Template"
        )
        var name by remember { mutableStateOf(editingWorkflow?.name ?: "") }
        var triggerType by remember { mutableStateOf(editingWorkflow?.triggerType ?: triggers.first()) }
        var conditionExpr by remember { mutableStateOf(editingWorkflow?.conditionExpr ?: "IF Priority == HIGH OR Source == WhatsApp") }
        var delayText by remember { mutableStateOf((editingWorkflow?.delayMinutes ?: 0L).toString()) }
        var actionType by remember { mutableStateOf(editingWorkflow?.actionType ?: actions.first()) }
        var actionConfig by remember { mutableStateOf(editingWorkflow?.actionConfig ?: team.firstOrNull()?.name.orEmpty()) }
        var active by remember { mutableStateOf(editingWorkflow?.active ?: true) }
        var trigExp by remember { mutableStateOf(false) }
        var actExp by remember { mutableStateOf(false) }

        AlertDialog(
            onDismissRequest = { showBuilderDialog = false },
            title = { Text(if (editingWorkflow == null) "Build Automation Workflow" else "Edit Workflow") },
            text = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 460.dp)
                        .verticalScroll(androidx.compose.foundation.rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it },
                        label = { Text("Workflow Name *") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("workflow_name_input")
                    )
                    ExposedDropdownMenuBox(expanded = trigExp, onExpandedChange = { trigExp = it }) {
                        OutlinedTextField(
                            value = triggerType,
                            onValueChange = {},
                            readOnly = true,
                            label = { Text("1. Trigger Event") },
                            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(trigExp) },
                            modifier = Modifier.menuAnchor(MenuAnchorType.PrimaryNotEditable).fillMaxWidth()
                        )
                        ExposedDropdownMenu(expanded = trigExp, onDismissRequest = { trigExp = false }) {
                            triggers.forEach { t ->
                                DropdownMenuItem(text = { Text(t) }, onClick = { triggerType = t; trigExp = false })
                            }
                        }
                    }
                    OutlinedTextField(
                        value = conditionExpr,
                        onValueChange = { conditionExpr = it },
                        label = { Text("2. Condition (IF / ELSE / AND / OR)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = delayText,
                        onValueChange = { delayText = it.filter { ch -> ch.isDigit() } },
                        label = { Text("3. Delay (Minutes)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    ExposedDropdownMenuBox(expanded = actExp, onExpandedChange = { actExp = it }) {
                        OutlinedTextField(
                            value = actionType,
                            onValueChange = {},
                            readOnly = true,
                            label = { Text("4. Action") },
                            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(actExp) },
                            modifier = Modifier.menuAnchor(MenuAnchorType.PrimaryNotEditable).fillMaxWidth()
                        )
                        ExposedDropdownMenu(expanded = actExp, onDismissRequest = { actExp = false }) {
                            actions.forEach { a ->
                                DropdownMenuItem(text = { Text(a) }, onClick = { actionType = a; actExp = false })
                            }
                        }
                    }
                    OutlinedTextField(
                        value = actionConfig,
                        onValueChange = { actionConfig = it },
                        label = { Text("Assignee / Template / Config") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                        Text("Workflow Active", style = MaterialTheme.typography.bodyMedium)
                        Switch(checked = active, onCheckedChange = { active = it })
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onSaveWorkflow(
                            editingWorkflow?.id,
                            name,
                            triggerType,
                            conditionExpr,
                            delayText.toLongOrNull() ?: 0L,
                            actionType,
                            actionConfig,
                            active
                        )
                        showBuilderDialog = false
                    },
                    enabled = name.isNotBlank(),
                    modifier = Modifier.testTag("save_workflow_button")
                ) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { showBuilderDialog = false }) { Text("Cancel") } }
        )
    }
}

@Composable
fun TasksScreen(
    activeBusiness: Business?,
    tasksState: UiState<List<CrmTask>>,
    teamState: UiState<List<TeamMember>>,
    onSaveTask: (String?, String, String?, String?, String, String, String?) -> Unit,
    onToggleStatus: (String, String) -> Unit,
    onDeleteTask: (String) -> Unit,
    onNavigate: (AppRoute) -> Unit
) {
    val tasks = (tasksState as? UiState.Success)?.data.orEmpty()
    val team = (teamState as? UiState.Success)?.data.orEmpty()
    var filterStatus by remember { mutableStateOf("ALL") }
    var showForm by remember { mutableStateOf(false) }
    var editingTask by remember { mutableStateOf<CrmTask?>(null) }

    val filtered = tasks.filter { filterStatus == "ALL" || it.status == filterStatus }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (activeBusiness == null) {
            item { NoBusinessBanner("Create a business first", "Create Business") { onNavigate(AppRoute.BUSINESSES) } }
        } else {
            item {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Tasks & Follow-ups", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                        Text("${tasks.count { it.status != "COMPLETED" }} open reminders", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Button(
                        onClick = {
                            editingTask = null
                            showForm = true
                        },
                        modifier = Modifier.testTag("add_task_button")
                    ) {
                        Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Task")
                    }
                }
            }

            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("ALL", "PENDING", "IN_PROGRESS", "COMPLETED").forEach { st ->
                        FilterChip(
                            selected = filterStatus == st,
                            onClick = { filterStatus = st },
                            label = { Text(st.replace("_", " ")) }
                        )
                    }
                }
            }

            if (tasksState is UiState.Loading) {
                item { CircularProgressIndicator() }
            } else if (tasksState is UiState.Error) {
                item { ErrorBanner(tasksState.message) }
            } else if (filtered.isEmpty()) {
                item {
                    EmptyStateCard(
                        icon = Icons.Filled.TaskAlt,
                        title = "No Tasks in View",
                        description = "Schedule customer follow-ups, call reminders, or quotation tasks.",
                        actionLabel = "Add Follow-up Task",
                        onAction = {
                            editingTask = null
                            showForm = true
                        }
                    )
                }
            } else {
                items(filtered, key = { it.id }) { task ->
                    val isDone = task.status == "COMPLETED"
                    val prioColor = when (task.priority) {
                        "HIGH" -> BrandRose
                        "MEDIUM" -> BrandAmber
                        else -> BrandEmerald
                    }
                    Card(
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Checkbox(
                                checked = isDone,
                                onCheckedChange = { checked ->
                                    onToggleStatus(task.id, if (checked) "COMPLETED" else "PENDING")
                                }
                            )
                            Spacer(Modifier.width(6.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(task.title, fontWeight = FontWeight.Bold)
                                if (!task.description.isNullOrBlank()) {
                                    Text(task.description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                Spacer(Modifier.height(6.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                    StatusBadge(task.priority, prioColor)
                                    if (!task.dueDate.isNullOrBlank()) {
                                        Text("Due: ${task.dueDate}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    if (!task.assignedMemberName.isNullOrBlank()) {
                                        Text("• ${task.assignedMemberName}", style = MaterialTheme.typography.labelSmall, color = BrandBluePrimary)
                                    }
                                }
                            }
                            IconButton(onClick = {
                                editingTask = task
                                showForm = true
                            }) {
                                Icon(Icons.Filled.Edit, contentDescription = "Edit task")
                            }
                            IconButton(onClick = { onDeleteTask(task.id) }) {
                                Icon(Icons.Filled.Delete, contentDescription = "Delete task", tint = BrandRose)
                            }
                        }
                    }
                }
            }
        }
    }

    if (showForm) {
        var title by remember { mutableStateOf(editingTask?.title ?: "") }
        var description by remember { mutableStateOf(editingTask?.description ?: "") }
        var dueDate by remember { mutableStateOf(editingTask?.dueDate ?: "Tomorrow, 11:00 AM") }
        var priority by remember { mutableStateOf(editingTask?.priority ?: "HIGH") }
        var assignee by remember { mutableStateOf(editingTask?.assignedMemberName ?: team.firstOrNull()?.name.orEmpty()) }

        AlertDialog(
            onDismissRequest = { showForm = false },
            title = { Text(if (editingTask == null) "New Follow-up Task" else "Edit Task") },
            text = {
                Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Task Title *") }, singleLine = true, modifier = Modifier.fillMaxWidth().testTag("task_title_input"))
                    OutlinedTextField(value = description, onValueChange = { description = it }, label = { Text("Notes / Details") }, maxLines = 3, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = dueDate, onValueChange = { dueDate = it }, label = { Text("Due Date / Time") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = assignee, onValueChange = { assignee = it }, label = { Text("Assign To Employee") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("HIGH", "MEDIUM", "LOW").forEach { p ->
                            FilterChip(selected = priority == p, onClick = { priority = p }, label = { Text(p) })
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onSaveTask(
                            editingTask?.id,
                            title,
                            description,
                            dueDate,
                            priority,
                            editingTask?.status ?: "PENDING",
                            assignee
                        )
                        showForm = false
                    },
                    enabled = title.isNotBlank(),
                    modifier = Modifier.testTag("save_task_button")
                ) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { showForm = false }) { Text("Cancel") } }
        )
    }
}
