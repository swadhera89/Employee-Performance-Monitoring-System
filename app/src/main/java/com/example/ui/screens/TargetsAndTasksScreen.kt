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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.EditCalendar
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.model.Employee
import com.example.data.model.ProductionTarget
import com.example.data.model.ReportingFrequency
import com.example.data.model.SalesTarget
import com.example.data.model.ShiftType
import com.example.data.model.TargetChangeRequest
import com.example.data.model.TaskPriority
import com.example.data.model.TaskStatus
import com.example.data.model.UserRole
import com.example.data.model.WorkTask
import com.example.domain.PerformanceCalculator
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.GlobalSearchField
import com.example.ui.components.StatusPill
import com.example.ui.components.StatusProgressBar
import com.example.ui.components.bandColor
import com.example.ui.theme.NiBorder
import com.example.ui.theme.NiDangerRed
import com.example.ui.theme.NiRedPrimary
import com.example.ui.theme.NiSuccessGreen
import com.example.ui.theme.NiTealAccent
import com.example.ui.viewmodel.MainDashboardData

@Composable
fun TargetsAndTasksScreen(
    data: MainDashboardData,
    initialTab: Int = 0,
    onCreateSalesTarget: (SalesTarget) -> Unit,
    onUpdateSalesTarget: (SalesTarget) -> Unit = {},
    onDeleteSalesTarget: (String) -> Unit = {},
    onCreateProductionTarget: (ProductionTarget) -> Unit,
    onUpdateProductionTarget: (ProductionTarget) -> Unit = {},
    onDeleteProductionTarget: (String) -> Unit = {},
    onCreateWorkTask: (WorkTask) -> Unit,
    onUpdateWorkTask: (WorkTask) -> Unit = {},
    onDeleteWorkTask: (String) -> Unit = {},
    onReviewTask: (WorkTask, Boolean, String) -> Unit,
    onSubmitChangeRequest: (TargetChangeRequest) -> Unit,
    onReviewChangeRequest: (TargetChangeRequest, Boolean, String) -> Unit,
    onOpenDailyProgress: () -> Unit,
    onOpenExcelImport: () -> Unit
) {
    val isAdminOrSup = data.account.roleEnum() != UserRole.EMPLOYEE
    var selectedTab by remember(initialTab) { mutableIntStateOf(initialTab) }
    var search by remember { mutableStateOf("") }
    var showCreateTypeMenu by remember { mutableStateOf(false) }
    var createSalesDialog by remember { mutableStateOf(false) }
    var createProdDialog by remember { mutableStateOf(false) }
    var createTaskDialog by remember { mutableStateOf(false) }
    var editingSalesTarget by remember { mutableStateOf<SalesTarget?>(null) }
    var editingProdTarget by remember { mutableStateOf<ProductionTarget?>(null) }
    var editingWorkTask by remember { mutableStateOf<WorkTask?>(null) }

    var changeReqTarget by remember { mutableStateOf<Triple<String, String, Pair<String, String>>?>(null) }
    var reviewingTask by remember { mutableStateOf<Pair<WorkTask, Boolean>?>(null) }
    var reviewingCr by remember { mutableStateOf<Pair<TargetChangeRequest, Boolean>?>(null) }

    val tabs = if (isAdminOrSup) {
        listOf("Sales", "Production", "Tasks", "Approvals")
    } else {
        listOf("Sales", "Production", "Tasks", "Change Requests")
    }

    Scaffold(
        floatingActionButton = {
            if (isAdminOrSup) {
                Box {
                    FloatingActionButton(
                        onClick = { showCreateTypeMenu = true },
                        containerColor = NiRedPrimary,
                        contentColor = Color.White,
                        modifier = Modifier.testTag("assign_target_fab")
                    ) {
                        Icon(Icons.Filled.Add, contentDescription = "Assign Target or Task")
                    }
                    DropdownMenu(expanded = showCreateTypeMenu, onDismissRequest = { showCreateTypeMenu = false }) {
                        DropdownMenuItem(text = { Text("Assign Sales Target") }, onClick = { createSalesDialog = true; showCreateTypeMenu = false })
                        DropdownMenuItem(text = { Text("Assign Production Target") }, onClick = { createProdDialog = true; showCreateTypeMenu = false })
                        DropdownMenuItem(text = { Text("Assign Task") }, onClick = { createTaskDialog = true; showCreateTypeMenu = false })
                        DropdownMenuItem(text = { Text("Bulk Excel Import") }, onClick = { onOpenExcelImport(); showCreateTypeMenu = false })
                    }
                }
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (isAdminOrSup) "Targets & Tasks" else "My Targets & Tasks",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold
                )
                if (isAdminOrSup) {
                    OutlinedButton(onClick = onOpenExcelImport) {
                        Icon(Icons.Filled.UploadFile, contentDescription = null, modifier = Modifier.padding(end = 4.dp))
                        Text("Excel")
                    }
                }
            }

            TabRow(selectedTabIndex = selectedTab.coerceIn(0, tabs.lastIndex)) {
                tabs.forEachIndexed { idx, title ->
                    Tab(
                        selected = selectedTab == idx,
                        onClick = { selectedTab = idx },
                        text = { Text(title, maxLines = 1) }
                    )
                }
            }

            Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)) {
                GlobalSearchField(
                    query = search,
                    onQueryChange = { search = it },
                    placeholder = "Search target ID, employee, product, task..."
                )
            }

            val q = search.trim().lowercase()
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                when (selectedTab) {
                    0 -> {
                        val list = data.salesTargets.filter {
                            q.isEmpty() || it.targetCode.lowercase().contains(q) || it.employeeName.lowercase().contains(q) || (it.productName ?: "").lowercase().contains(q)
                        }
                        if (list.isEmpty()) {
                            item { EmptyStateCard(Icons.Filled.Flag, "No Sales Targets", "No sales targets match your current filter.") }
                        } else {
                            items(list, key = { it.id.ifBlank { it.targetCode } }) { st ->
                                val pct = PerformanceCalculator.computeSalesAchievementPct(st.actualSalesAmount, st.targetSalesAmount, st.actualSalesQuantity, st.targetQuantity)
                                val effStatus = PerformanceCalculator.effectiveSalesStatus(st)
                                val color = bandColor(PerformanceCalculator.bandFor(pct, effStatus.name == "OVERDUE"))
                                Card(
                                    shape = RoundedCornerShape(16.dp),
                                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                    border = BorderStroke(1.dp, NiBorder),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(modifier = Modifier.padding(14.dp)) {
                                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                            Text("${st.targetCode} • ${st.employeeName}", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                                            StatusPill(effStatus.name)
                                        }
                                        Spacer(Modifier.height(4.dp))
                                        Text("${st.productName ?: "Sales Quota"} ${st.customerName?.let { "• $it" } ?: ""}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        Spacer(Modifier.height(8.dp))
                                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                            Text("Target: ${PerformanceCalculator.formatCurrency(st.targetSalesAmount)}", style = MaterialTheme.typography.bodySmall)
                                            Text("Achieved: ${PerformanceCalculator.formatCurrency(st.actualSalesAmount)} (${PerformanceCalculator.formatPercent(pct)})", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold, color = color)
                                        }
                                        Spacer(Modifier.height(6.dp))
                                        StatusProgressBar(pct, color)
                                        Spacer(Modifier.height(8.dp))
                                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                            Text("${PerformanceCalculator.formatDate(st.startDate)} -> ${PerformanceCalculator.formatDate(st.endDate)}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                            Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                                                if (isAdminOrSup) {
                                                    IconButton(onClick = { editingSalesTarget = st }) {
                                                        Icon(Icons.Filled.Edit, contentDescription = "Edit sales target & dates", tint = NiRedPrimary)
                                                    }
                                                    IconButton(onClick = { onDeleteSalesTarget(st.id) }) {
                                                        Icon(Icons.Filled.Delete, contentDescription = "Delete sales target", tint = NiDangerRed)
                                                    }
                                                } else {
                                                    TextButton(onClick = {
                                                        changeReqTarget = Triple("SALES", st.id, st.targetCode to PerformanceCalculator.formatCurrency(st.targetSalesAmount))
                                                    }) {
                                                        Icon(Icons.Filled.SwapHoriz, contentDescription = null, modifier = Modifier.padding(end = 4.dp))
                                                        Text("Request Change")
                                                    }
                                                }
                                                Button(onClick = onOpenDailyProgress, colors = ButtonDefaults.buttonColors(containerColor = NiTealAccent)) {
                                                    Icon(Icons.Filled.EditCalendar, contentDescription = null, modifier = Modifier.padding(end = 4.dp))
                                                    Text("Update")
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                    1 -> {
                        val list = data.productionTargets.filter {
                            q.isEmpty() || it.targetCode.lowercase().contains(q) || it.employeeName.lowercase().contains(q) || it.productName.lowercase().contains(q)
                        }
                        if (list.isEmpty()) {
                            item { EmptyStateCard(Icons.Filled.Flag, "No Production Targets", "No production targets match your filter.") }
                        } else {
                            items(list, key = { it.id.ifBlank { it.targetCode } }) { pt ->
                                val accepted = PerformanceCalculator.computeAcceptedProduction(pt.actualProductionQuantity, pt.rejectedQuantity)
                                val pct = PerformanceCalculator.computeProductionAchievementPct(accepted, pt.targetProductionQuantity)
                                val effStatus = PerformanceCalculator.effectiveProductionStatus(pt)
                                val color = bandColor(PerformanceCalculator.bandFor(pct, effStatus.name == "OVERDUE"))
                                Card(
                                    shape = RoundedCornerShape(16.dp),
                                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                    border = BorderStroke(1.dp, NiBorder),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(modifier = Modifier.padding(14.dp)) {
                                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                            Text("${pt.targetCode} • ${pt.productName}", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                                            StatusPill(effStatus.name)
                                        }
                                        Text("${pt.employeeName} (${pt.employeeId}) • ${pt.shift} Shift", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        Spacer(Modifier.height(8.dp))
                                        Text("Target: ${pt.targetProductionQuantity.toInt()} • Actual: ${pt.actualProductionQuantity.toInt()} • Rejected: ${pt.rejectedQuantity.toInt()} • Accepted: ${accepted.toInt()} (${PerformanceCalculator.formatPercent(pct)})", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold, color = color)
                                        Spacer(Modifier.height(6.dp))
                                        StatusProgressBar(pct, color)
                                        Spacer(Modifier.height(8.dp))
                                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                            Text("${PerformanceCalculator.formatDate(pt.startDate)} -> ${PerformanceCalculator.formatDate(pt.endDate)}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                            Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                                                if (isAdminOrSup) {
                                                    IconButton(onClick = { editingProdTarget = pt }) {
                                                        Icon(Icons.Filled.Edit, contentDescription = "Edit production target & dates", tint = NiRedPrimary)
                                                    }
                                                    IconButton(onClick = { onDeleteProductionTarget(pt.id) }) {
                                                        Icon(Icons.Filled.Delete, contentDescription = "Delete production target", tint = NiDangerRed)
                                                    }
                                                } else {
                                                    TextButton(onClick = {
                                                        changeReqTarget = Triple("PRODUCTION", pt.id, pt.targetCode to "${pt.targetProductionQuantity.toInt()} units")
                                                    }) { Text("Request Change") }
                                                }
                                                Button(onClick = onOpenDailyProgress, colors = ButtonDefaults.buttonColors(containerColor = NiTealAccent)) {
                                                    Text("Update")
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                    2 -> {
                        val list = data.tasks.filter {
                            q.isEmpty() || it.taskCode.lowercase().contains(q) || it.title.lowercase().contains(q) || it.assignedEmployeeName.lowercase().contains(q)
                        }
                        if (list.isEmpty()) {
                            item { EmptyStateCard(Icons.Filled.Flag, "No Tasks", "No tasks match your filter.") }
                        } else {
                            items(list, key = { it.id.ifBlank { it.taskCode } }) { t ->
                                val effStatus = PerformanceCalculator.effectiveTaskStatus(t)
                                val color = bandColor(PerformanceCalculator.bandFor(t.progressPercentage.toDouble(), effStatus == TaskStatus.OVERDUE))
                                Card(
                                    shape = RoundedCornerShape(16.dp),
                                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                    border = BorderStroke(1.dp, NiBorder),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(modifier = Modifier.padding(14.dp)) {
                                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                            Text("${t.taskCode} • ${t.title}", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                                            StatusPill(effStatus.name)
                                        }
                                        Text("${t.assignedEmployeeName} • Priority: ${t.priority} • Due: ${PerformanceCalculator.formatDate(t.deadline)}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        if (t.description.isNotBlank()) {
                                            Spacer(Modifier.height(4.dp))
                                            Text(t.description, style = MaterialTheme.typography.bodySmall)
                                        }
                                        Spacer(Modifier.height(8.dp))
                                        StatusProgressBar(t.progressPercentage.toDouble(), color)
                                        Spacer(Modifier.height(6.dp))
                                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                            Text("${t.progressPercentage}% • ${t.actualHours}/${t.estimatedHours} hrs", style = MaterialTheme.typography.labelSmall)
                                            Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                                                if (isAdminOrSup) {
                                                    IconButton(onClick = { editingWorkTask = t }) {
                                                        Icon(Icons.Filled.Edit, contentDescription = "Edit task & deadline", tint = NiRedPrimary)
                                                    }
                                                    IconButton(onClick = { onDeleteWorkTask(t.id) }) {
                                                        Icon(Icons.Filled.Delete, contentDescription = "Delete task", tint = NiDangerRed)
                                                    }
                                                } else if (effStatus != TaskStatus.COMPLETED) {
                                                    TextButton(onClick = {
                                                        changeReqTarget = Triple("TASK", t.id, t.taskCode to PerformanceCalculator.formatDate(t.deadline))
                                                    }) { Text("Request Change") }
                                                }
                                                if (effStatus != TaskStatus.COMPLETED) {
                                                    Button(onClick = onOpenDailyProgress, colors = ButtonDefaults.buttonColors(containerColor = NiTealAccent)) {
                                                        Text("Update")
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                    else -> {
                        if (isAdminOrSup) {
                            val pendingTasks = data.tasks.filter { it.status == TaskStatus.PENDING_APPROVAL.name }
                            val pendingCrs = data.changeRequests.filter { it.status == "PENDING" }
                            if (pendingTasks.isEmpty() && pendingCrs.isEmpty()) {
                                item { EmptyStateCard(Icons.Filled.Check, "No Pending Approvals", "All task submissions and target change requests are reviewed.") }
                            } else {
                                items(pendingTasks, key = { "pt_${it.id}" }) { t ->
                                    Card(
                                        shape = RoundedCornerShape(16.dp),
                                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                        border = BorderStroke(1.dp, NiBorder),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Column(modifier = Modifier.padding(14.dp)) {
                                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                                Text("Task Verification: ${t.taskCode}", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                                StatusPill("PENDING_APPROVAL")
                                            }
                                            Text("${t.title} — ${t.assignedEmployeeName}", style = MaterialTheme.typography.bodyMedium)
                                            if (!t.employeeRemarks.isNullOrBlank()) {
                                                Text("Staff Note: ${t.employeeRemarks}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                            }
                                            Spacer(Modifier.height(10.dp))
                                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                                Button(
                                                    onClick = { reviewingTask = t to true },
                                                    colors = ButtonDefaults.buttonColors(containerColor = NiSuccessGreen),
                                                    modifier = Modifier.weight(1f)
                                                ) {
                                                    Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.padding(end = 4.dp))
                                                    Text("Approve")
                                                }
                                                OutlinedButton(
                                                    onClick = { reviewingTask = t to false },
                                                    border = BorderStroke(1.dp, NiDangerRed),
                                                    colors = ButtonDefaults.outlinedButtonColors(contentColor = NiDangerRed),
                                                    modifier = Modifier.weight(1f)
                                                ) {
                                                    Icon(Icons.Filled.Close, contentDescription = null, modifier = Modifier.padding(end = 4.dp))
                                                    Text("Reject")
                                                }
                                            }
                                        }
                                    }
                                }
                                items(pendingCrs, key = { "cr_${it.id}" }) { cr ->
                                    Card(
                                        shape = RoundedCornerShape(16.dp),
                                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                        border = BorderStroke(1.dp, NiBorder),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Column(modifier = Modifier.padding(14.dp)) {
                                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                                Text("Change Request: ${cr.targetTitle}", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                                StatusPill(cr.status)
                                            }
                                            Text("${cr.employeeName} (${cr.employeeId}) • ${cr.requestedField}: ${cr.currentValue} -> ${cr.requestedValue}", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                                            Text("Reason: ${cr.reason}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                            Spacer(Modifier.height(10.dp))
                                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                                Button(
                                                    onClick = { reviewingCr = cr to true },
                                                    colors = ButtonDefaults.buttonColors(containerColor = NiSuccessGreen),
                                                    modifier = Modifier.weight(1f)
                                                ) { Text("Approve") }
                                                OutlinedButton(
                                                    onClick = { reviewingCr = cr to false },
                                                    border = BorderStroke(1.dp, NiDangerRed),
                                                    colors = ButtonDefaults.outlinedButtonColors(contentColor = NiDangerRed),
                                                    modifier = Modifier.weight(1f)
                                                ) { Text("Reject") }
                                            }
                                        }
                                    }
                                }
                            }
                        } else {
                            if (data.changeRequests.isEmpty()) {
                                item { EmptyStateCard(Icons.Filled.SwapHoriz, "No Change Requests", "Employees cannot directly edit assigned targets. Use 'Request Change' on any target or task.") }
                            } else {
                                items(data.changeRequests, key = { it.id }) { cr ->
                                    Card(
                                        shape = RoundedCornerShape(16.dp),
                                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                        border = BorderStroke(1.dp, NiBorder),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Column(modifier = Modifier.padding(14.dp)) {
                                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                                Text("${cr.targetTitle} (${cr.requestedField})", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                                StatusPill(cr.status)
                                            }
                                            Text("From ${cr.currentValue} -> ${cr.requestedValue}", style = MaterialTheme.typography.bodySmall)
                                            Text("Reason: ${cr.reason}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                            if (!cr.reviewerRemarks.isNullOrBlank()) {
                                                Text("Admin Note: ${cr.reviewerRemarks}", style = MaterialTheme.typography.bodySmall, color = NiRedPrimary)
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

    if (createSalesDialog || editingSalesTarget != null) {
        SalesTargetEditorDialog(
            initial = editingSalesTarget,
            employees = data.employees,
            onDismiss = {
                createSalesDialog = false
                editingSalesTarget = null
            },
            onSave = { target, isEdit ->
                if (isEdit) onUpdateSalesTarget(target) else onCreateSalesTarget(target)
                createSalesDialog = false
                editingSalesTarget = null
            }
        )
    }
    if (createProdDialog || editingProdTarget != null) {
        ProductionTargetEditorDialog(
            initial = editingProdTarget,
            employees = data.employees,
            onDismiss = {
                createProdDialog = false
                editingProdTarget = null
            },
            onSave = { target, isEdit ->
                if (isEdit) onUpdateProductionTarget(target) else onCreateProductionTarget(target)
                createProdDialog = false
                editingProdTarget = null
            }
        )
    }
    if (createTaskDialog || editingWorkTask != null) {
        WorkTaskEditorDialog(
            initial = editingWorkTask,
            employees = data.employees,
            onDismiss = {
                createTaskDialog = false
                editingWorkTask = null
            },
            onSave = { task, isEdit ->
                if (isEdit) onUpdateWorkTask(task) else onCreateWorkTask(task)
                createTaskDialog = false
                editingWorkTask = null
            }
        )
    }

    changeReqTarget?.let { (type, id, titleAndCurrent) ->
        RequestChangeDialog(
            targetType = type,
            targetId = id,
            targetTitle = titleAndCurrent.first,
            currentValue = titleAndCurrent.second,
            account = data.account,
            onDismiss = { changeReqTarget = null },
            onSubmit = { req ->
                onSubmitChangeRequest(req)
                changeReqTarget = null
            }
        )
    }

    reviewingTask?.let { (task, approved) ->
        ReviewRemarksDialog(
            title = if (approved) "Approve Task ${task.taskCode}" else "Reject Task ${task.taskCode}",
            onDismiss = { reviewingTask = null },
            onConfirm = { remarks ->
                onReviewTask(task, approved, remarks)
                reviewingTask = null
            }
        )
    }

    reviewingCr?.let { (cr, approved) ->
        ReviewRemarksDialog(
            title = if (approved) "Approve Change Request" else "Reject Change Request",
            onDismiss = { reviewingCr = null },
            onConfirm = { remarks ->
                onReviewChangeRequest(cr, approved, remarks)
                reviewingCr = null
            }
        )
    }
}

@Composable
private fun SalesTargetEditorDialog(
    initial: SalesTarget?,
    employees: List<Employee>,
    onDismiss: () -> Unit,
    onSave: (SalesTarget, Boolean) -> Unit
) {
    var selectedEmp by remember {
        mutableStateOf(
            employees.firstOrNull { it.employeeCode == initial?.employeeId || it.uid == initial?.employeeUid }
                ?: employees.firstOrNull()
        )
    }
    var showEmpMenu by remember { mutableStateOf(false) }
    var customer by remember { mutableStateOf(initial?.customerName ?: "") }
    var product by remember { mutableStateOf(initial?.productName ?: "Hydraulic Valves") }
    var targetAmt by remember { mutableStateOf(if (initial != null) initial.targetSalesAmount.toLong().toString() else "500000") }
    var targetQty by remember { mutableStateOf(if (initial != null) initial.targetQuantity.toLong().toString() else "100") }
    var freq by remember { mutableStateOf(initial?.frequencyEnum() ?: ReportingFrequency.MONTHLY) }
    val defaultStart = remember { PerformanceCalculator.todayIso() }
    val defaultEnd = remember { PerformanceCalculator.formatIsoDate(System.currentTimeMillis() + 30L * 86400000L) }
    var startDateIso by remember { mutableStateOf(initial?.let { PerformanceCalculator.formatIsoDate(it.startDate) } ?: defaultStart) }
    var endDateIso by remember { mutableStateOf(initial?.let { PerformanceCalculator.formatIsoDate(it.endDate) } ?: defaultEnd) }

    val parsedStart = PerformanceCalculator.parseIsoDateMillis(startDateIso, endOfDay = false)
    val parsedEnd = PerformanceCalculator.parseIsoDateMillis(endDateIso, endOfDay = true)
    val datesValid = parsedStart != null && parsedEnd != null && parsedEnd >= parsedStart

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "Assign Sales Target" else "Edit Sales Target & Dates") },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Box {
                    OutlinedButton(onClick = { showEmpMenu = true }, modifier = Modifier.fillMaxWidth()) {
                        Text(selectedEmp?.let { "${it.name} (${it.employeeCode})" } ?: (initial?.employeeName ?: "Select Employee"))
                    }
                    DropdownMenu(expanded = showEmpMenu, onDismissRequest = { showEmpMenu = false }) {
                        employees.forEach { e ->
                            DropdownMenuItem(text = { Text("${e.name} (${e.employeeCode})") }, onClick = { selectedEmp = e; showEmpMenu = false })
                        }
                    }
                }
                OutlinedTextField(value = product, onValueChange = { product = it }, label = { Text("Product Name (optional)") }, singleLine = true)
                OutlinedTextField(value = customer, onValueChange = { customer = it }, label = { Text("Customer Name (optional)") }, singleLine = true)
                OutlinedTextField(value = targetAmt, onValueChange = { targetAmt = it }, label = { Text("Target Sales Amount (₹)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true)
                OutlinedTextField(value = targetQty, onValueChange = { targetQty = it }, label = { Text("Target Quantity") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true)
                OutlinedTextField(value = startDateIso, onValueChange = { startDateIso = it }, label = { Text("Start Date (YYYY-MM-DD)") }, isError = parsedStart == null, singleLine = true)
                OutlinedTextField(value = endDateIso, onValueChange = { endDateIso = it }, label = { Text("End Date (YYYY-MM-DD)") }, isError = parsedEnd == null || !datesValid, singleLine = true)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    ReportingFrequency.entries.forEach { f ->
                        androidx.compose.material3.FilterChip(selected = freq == f, onClick = { freq = f }, label = { Text(f.label) })
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val emp = selectedEmp
                    val start = parsedStart ?: return@Button
                    val end = parsedEnd ?: return@Button
                    val target = if (initial != null) {
                        initial.copy(
                            employeeUid = emp?.uid ?: initial.employeeUid,
                            employeeId = emp?.employeeCode ?: initial.employeeId,
                            employeeName = emp?.name ?: initial.employeeName,
                            employeeEmail = emp?.email ?: initial.employeeEmail,
                            departmentId = emp?.departmentId ?: initial.departmentId,
                            departmentName = emp?.departmentName ?: initial.departmentName,
                            customerName = customer.ifBlank { null },
                            productName = product.ifBlank { null },
                            targetQuantity = targetQty.toDoubleOrNull() ?: 0.0,
                            targetSalesAmount = targetAmt.toDoubleOrNull() ?: 0.0,
                            startDate = start,
                            endDate = end,
                            reportingFrequency = freq.name
                        )
                    } else {
                        val newEmp = emp ?: return@Button
                        SalesTarget(
                            targetCode = "ST-${(1000..9999).random()}",
                            employeeUid = newEmp.uid,
                            employeeId = newEmp.employeeCode,
                            employeeName = newEmp.name,
                            employeeEmail = newEmp.email,
                            departmentId = newEmp.departmentId,
                            departmentName = newEmp.departmentName,
                            customerName = customer.ifBlank { null },
                            productName = product.ifBlank { null },
                            targetQuantity = targetQty.toDoubleOrNull() ?: 0.0,
                            targetSalesAmount = targetAmt.toDoubleOrNull() ?: 0.0,
                            startDate = start,
                            endDate = end,
                            reportingFrequency = freq.name
                        )
                    }
                    onSave(target, initial != null)
                },
                enabled = (initial != null || selectedEmp != null) && datesValid && ((targetAmt.toDoubleOrNull() ?: 0.0) > 0.0 || (targetQty.toDoubleOrNull() ?: 0.0) > 0.0)
            ) { Text(if (initial == null) "Assign" else "Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
private fun ProductionTargetEditorDialog(
    initial: ProductionTarget?,
    employees: List<Employee>,
    onDismiss: () -> Unit,
    onSave: (ProductionTarget, Boolean) -> Unit
) {
    var selectedEmp by remember {
        mutableStateOf(
            employees.firstOrNull { it.employeeCode == initial?.employeeId || it.uid == initial?.employeeUid }
                ?: employees.firstOrNull()
        )
    }
    var showEmpMenu by remember { mutableStateOf(false) }
    var productName by remember { mutableStateOf(initial?.productName ?: "Precision Flange M12") }
    var productCode by remember { mutableStateOf(initial?.productCode ?: "PF-M12") }
    var line by remember { mutableStateOf(initial?.productionLine ?: "Line A") }
    var targetQty by remember { mutableStateOf(if (initial != null) initial.targetProductionQuantity.toLong().toString() else "5000") }
    var shift by remember { mutableStateOf(initial?.shiftEnum() ?: ShiftType.DAY) }
    val defaultStart = remember { PerformanceCalculator.todayIso() }
    val defaultEnd = remember { PerformanceCalculator.formatIsoDate(System.currentTimeMillis() + 30L * 86400000L) }
    var startDateIso by remember { mutableStateOf(initial?.let { PerformanceCalculator.formatIsoDate(it.startDate) } ?: defaultStart) }
    var endDateIso by remember { mutableStateOf(initial?.let { PerformanceCalculator.formatIsoDate(it.endDate) } ?: defaultEnd) }

    val parsedStart = PerformanceCalculator.parseIsoDateMillis(startDateIso, endOfDay = false)
    val parsedEnd = PerformanceCalculator.parseIsoDateMillis(endDateIso, endOfDay = true)
    val datesValid = parsedStart != null && parsedEnd != null && parsedEnd >= parsedStart

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "Assign Production Target" else "Edit Production Target & Dates") },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Box {
                    OutlinedButton(onClick = { showEmpMenu = true }, modifier = Modifier.fillMaxWidth()) {
                        Text(selectedEmp?.let { "${it.name} (${it.employeeCode})" } ?: (initial?.employeeName ?: "Select Employee"))
                    }
                    DropdownMenu(expanded = showEmpMenu, onDismissRequest = { showEmpMenu = false }) {
                        employees.forEach { e ->
                            DropdownMenuItem(text = { Text("${e.name} (${e.employeeCode})") }, onClick = { selectedEmp = e; showEmpMenu = false })
                        }
                    }
                }
                OutlinedTextField(value = productName, onValueChange = { productName = it }, label = { Text("Product Name") }, singleLine = true)
                OutlinedTextField(value = productCode, onValueChange = { productCode = it }, label = { Text("Product Code") }, singleLine = true)
                OutlinedTextField(value = line, onValueChange = { line = it }, label = { Text("Production Line") }, singleLine = true)
                OutlinedTextField(value = targetQty, onValueChange = { targetQty = it }, label = { Text("Target Production Quantity") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true)
                OutlinedTextField(value = startDateIso, onValueChange = { startDateIso = it }, label = { Text("Start Date (YYYY-MM-DD)") }, isError = parsedStart == null, singleLine = true)
                OutlinedTextField(value = endDateIso, onValueChange = { endDateIso = it }, label = { Text("End Date (YYYY-MM-DD)") }, isError = parsedEnd == null || !datesValid, singleLine = true)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    ShiftType.entries.forEach { s ->
                        androidx.compose.material3.FilterChip(selected = shift == s, onClick = { shift = s }, label = { Text(s.name) })
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val emp = selectedEmp
                    val start = parsedStart ?: return@Button
                    val end = parsedEnd ?: return@Button
                    val target = if (initial != null) {
                        initial.copy(
                            employeeUid = emp?.uid ?: initial.employeeUid,
                            employeeId = emp?.employeeCode ?: initial.employeeId,
                            employeeName = emp?.name ?: initial.employeeName,
                            employeeEmail = emp?.email ?: initial.employeeEmail,
                            departmentId = emp?.departmentId ?: initial.departmentId,
                            departmentName = emp?.departmentName ?: initial.departmentName,
                            productName = productName.trim(),
                            productCode = productCode.trim(),
                            productionLine = line.ifBlank { null },
                            targetProductionQuantity = targetQty.toDoubleOrNull() ?: 0.0,
                            startDate = start,
                            endDate = end,
                            shift = shift.name
                        )
                    } else {
                        val newEmp = emp ?: return@Button
                        ProductionTarget(
                            targetCode = "PT-${(1000..9999).random()}",
                            employeeUid = newEmp.uid,
                            employeeId = newEmp.employeeCode,
                            employeeName = newEmp.name,
                            employeeEmail = newEmp.email,
                            departmentId = newEmp.departmentId,
                            departmentName = newEmp.departmentName,
                            productName = productName.trim(),
                            productCode = productCode.trim(),
                            productionLine = line.ifBlank { null },
                            targetProductionQuantity = targetQty.toDoubleOrNull() ?: 0.0,
                            startDate = start,
                            endDate = end,
                            shift = shift.name
                        )
                    }
                    onSave(target, initial != null)
                },
                enabled = (initial != null || selectedEmp != null) && datesValid && productName.isNotBlank() && (targetQty.toDoubleOrNull() ?: 0.0) > 0.0
            ) { Text(if (initial == null) "Assign" else "Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
private fun WorkTaskEditorDialog(
    initial: WorkTask?,
    employees: List<Employee>,
    onDismiss: () -> Unit,
    onSave: (WorkTask, Boolean) -> Unit
) {
    var selectedEmp by remember {
        mutableStateOf(
            employees.firstOrNull { it.employeeCode == initial?.assignedEmployeeId || it.uid == initial?.assignedEmployeeUid }
                ?: employees.firstOrNull()
        )
    }
    var showEmpMenu by remember { mutableStateOf(false) }
    var title by remember { mutableStateOf(initial?.title ?: "") }
    var desc by remember { mutableStateOf(initial?.description ?: "") }
    var estHours by remember { mutableStateOf(if (initial != null) initial.estimatedHours.toString() else "8") }
    val defaultStart = remember { PerformanceCalculator.todayIso() }
    val defaultDeadline = remember { PerformanceCalculator.formatIsoDate(System.currentTimeMillis() + 7L * 86400000L) }
    var startDateIso by remember { mutableStateOf(initial?.let { PerformanceCalculator.formatIsoDate(it.startDate) } ?: defaultStart) }
    var deadlineIso by remember { mutableStateOf(initial?.let { PerformanceCalculator.formatIsoDate(it.deadline) } ?: defaultDeadline) }
    var priority by remember { mutableStateOf(initial?.priorityEnum() ?: TaskPriority.MEDIUM) }

    val parsedStart = PerformanceCalculator.parseIsoDateMillis(startDateIso, endOfDay = false)
    val parsedDeadline = PerformanceCalculator.parseIsoDateMillis(deadlineIso, endOfDay = true)
    val datesValid = parsedStart != null && parsedDeadline != null && parsedDeadline >= parsedStart

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "Assign New Task" else "Edit Task & Deadline") },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Box {
                    OutlinedButton(onClick = { showEmpMenu = true }, modifier = Modifier.fillMaxWidth()) {
                        Text(selectedEmp?.let { "${it.name} (${it.employeeCode})" } ?: (initial?.assignedEmployeeName ?: "Select Employee"))
                    }
                    DropdownMenu(expanded = showEmpMenu, onDismissRequest = { showEmpMenu = false }) {
                        employees.forEach { e ->
                            DropdownMenuItem(text = { Text("${e.name} (${e.employeeCode})") }, onClick = { selectedEmp = e; showEmpMenu = false })
                        }
                    }
                }
                OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Task Title") }, singleLine = true)
                OutlinedTextField(value = desc, onValueChange = { desc = it }, label = { Text("Task Description") })
                OutlinedTextField(value = estHours, onValueChange = { estHours = it }, label = { Text("Estimated Hours") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true)
                OutlinedTextField(value = startDateIso, onValueChange = { startDateIso = it }, label = { Text("Start Date (YYYY-MM-DD)") }, isError = parsedStart == null, singleLine = true)
                OutlinedTextField(value = deadlineIso, onValueChange = { deadlineIso = it }, label = { Text("Deadline Date (YYYY-MM-DD)") }, isError = parsedDeadline == null || !datesValid, singleLine = true)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    TaskPriority.entries.forEach { p ->
                        androidx.compose.material3.FilterChip(selected = priority == p, onClick = { priority = p }, label = { Text(p.label) })
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val emp = selectedEmp
                    val start = parsedStart ?: return@Button
                    val deadline = parsedDeadline ?: return@Button
                    val task = if (initial != null) {
                        initial.copy(
                            title = title.trim(),
                            description = desc.trim(),
                            assignedEmployeeUid = emp?.uid ?: initial.assignedEmployeeUid,
                            assignedEmployeeId = emp?.employeeCode ?: initial.assignedEmployeeId,
                            assignedEmployeeName = emp?.name ?: initial.assignedEmployeeName,
                            assignedEmployeeEmail = emp?.email ?: initial.assignedEmployeeEmail,
                            departmentId = emp?.departmentId ?: initial.departmentId,
                            departmentName = emp?.departmentName ?: initial.departmentName,
                            priority = priority.name,
                            startDate = start,
                            deadline = deadline,
                            estimatedHours = estHours.toDoubleOrNull() ?: initial.estimatedHours
                        )
                    } else {
                        val newEmp = emp ?: return@Button
                        val now = System.currentTimeMillis()
                        WorkTask(
                            taskCode = "TSK-${(1000..9999).random()}",
                            title = title.trim(),
                            description = desc.trim(),
                            assignedEmployeeUid = newEmp.uid,
                            assignedEmployeeId = newEmp.employeeCode,
                            assignedEmployeeName = newEmp.name,
                            assignedEmployeeEmail = newEmp.email,
                            departmentId = newEmp.departmentId,
                            departmentName = newEmp.departmentName,
                            priority = priority.name,
                            assignedDate = now,
                            startDate = start,
                            deadline = deadline,
                            estimatedHours = estHours.toDoubleOrNull() ?: 8.0
                        )
                    }
                    onSave(task, initial != null)
                },
                enabled = (initial != null || selectedEmp != null) && datesValid && title.trim().length >= 2
            ) { Text(if (initial == null) "Assign Task" else "Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
private fun RequestChangeDialog(
    targetType: String,
    targetId: String,
    targetTitle: String,
    currentValue: String,
    account: com.example.data.model.UserAccount,
    onDismiss: () -> Unit,
    onSubmit: (TargetChangeRequest) -> Unit
) {
    var field by remember { mutableStateOf(if (targetType == "TASK") "Deadline" else "End Date") }
    var requestedVal by remember { mutableStateOf("") }
    var reason by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Request Target Modification") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Employees cannot edit assigned targets directly. Submit a request for admin approval.", style = MaterialTheme.typography.bodySmall)
                OutlinedTextField(value = field, onValueChange = { field = it }, label = { Text("Field (e.g. Target Amount, Deadline)") }, singleLine = true)
                OutlinedTextField(value = requestedVal, onValueChange = { requestedVal = it }, label = { Text("Requested New Value") }, singleLine = true)
                OutlinedTextField(value = reason, onValueChange = { reason = it }, label = { Text("Reason") })
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSubmit(
                        TargetChangeRequest(
                            targetType = targetType,
                            targetId = targetId,
                            targetTitle = targetTitle,
                            employeeUid = account.uid,
                            employeeId = account.employeeId.ifBlank { "STAFF" },
                            employeeName = account.displayName,
                            departmentId = account.departmentId.ifBlank { "sales" },
                            requestedField = field.trim(),
                            currentValue = currentValue,
                            requestedValue = requestedVal.trim(),
                            reason = reason.trim()
                        )
                    )
                },
                enabled = requestedVal.isNotBlank() && reason.trim().length >= 3
            ) { Text("Submit Request") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
private fun ReviewRemarksDialog(
    title: String,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    var remarks by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            OutlinedTextField(
                value = remarks,
                onValueChange = { remarks = it },
                label = { Text("Supervisor Remarks") },
                modifier = Modifier.fillMaxWidth()
            )
        },
        confirmButton = {
            Button(onClick = { onConfirm(remarks.ifBlank { "Reviewed" }) }) { Text("Confirm") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}
