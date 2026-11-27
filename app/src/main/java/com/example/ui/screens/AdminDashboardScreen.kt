package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AssignmentTurnedIn
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.PendingActions
import androidx.compose.material.icons.filled.Science
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.TargetStatus
import com.example.data.model.TaskStatus
import com.example.domain.PerformanceCalculator
import com.example.ui.components.BarEntry
import com.example.ui.components.ChartSegment
import com.example.ui.components.DemoDataBanner
import com.example.ui.components.GlobalSearchField
import com.example.ui.components.InteractiveBarChart
import com.example.ui.components.InteractivePieDonutChart
import com.example.ui.components.InteractiveTrendLineChart
import com.example.ui.components.KpiSummaryCard
import com.example.ui.components.NotificationBellButton
import com.example.ui.components.StatusPill
import com.example.ui.components.StatusProgressBar
import com.example.ui.components.TrendSeriesPoint
import com.example.ui.components.bandColor
import com.example.ui.theme.NiBorder
import com.example.ui.theme.NiDangerRed
import com.example.ui.theme.NiInfoBlue
import com.example.ui.theme.NiRedDark
import com.example.ui.theme.NiRedPrimary
import com.example.ui.theme.NiSuccessGreen
import com.example.ui.theme.NiTealAccent
import com.example.ui.theme.NiWarningOrange
import com.example.ui.viewmodel.DashboardFilterState
import com.example.ui.viewmodel.DataScope
import com.example.ui.viewmodel.MainDashboardData

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AdminDashboardScreen(
    data: MainDashboardData,
    trendMonths: Int,
    onTrendMonthsChange: (Int) -> Unit,
    onUpdateFilters: ((DashboardFilterState) -> DashboardFilterState) -> Unit,
    onClearFilters: () -> Unit,
    onToggleScope: (DataScope) -> Unit,
    onSeedOrgDemo: () -> Unit,
    onOpenExcelImport: () -> Unit,
    onOpenApprovals: () -> Unit,
    onOpenNotifications: () -> Unit
) {
    val metrics = data.metrics
    var selectedSegmentKey by remember { mutableStateOf<String?>(null) }
    var selectedDeptKey by remember { mutableStateOf<String?>(null) }
    var drilldownTitle by remember { mutableStateOf<String?>(null) }
    var drilldownFilterDept by remember { mutableStateOf<String?>(null) }
    var drilldownStatus by remember { mutableStateOf<String?>(null) }

    var showDeptMenu by remember { mutableStateOf(false) }
    var showDateMenu by remember { mutableStateOf(false) }
    var showTypeMenu by remember { mutableStateOf(false) }

    val pendingApprovalsCount = data.tasks.count { it.status == TaskStatus.PENDING_APPROVAL.name } +
        data.changeRequests.count { it.status == "PENDING" }

    val behindEmployees = data.employeeRankings.filter { it.behindSchedule }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            DemoDataBanner(scope = data.dataScope, onToggleScope = onToggleScope)
        }

        // Management Banner Header
        item {
            Card(
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(containerColor = Color.Transparent)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Brush.linearGradient(listOf(NiRedDark, NiRedPrimary, Color(0xFFE11D48))))
                        .padding(18.dp)
                ) {
                    Column {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(
                                    modifier = Modifier
                                        .size(44.dp)
                                        .clip(CircleShape)
                                        .background(Color.White)
                                        .padding(3.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Image(
                                        painter = painterResource(id = R.drawable.ni_launcher_fg),
                                        contentDescription = "National Industries",
                                        modifier = Modifier
                                            .size(38.dp)
                                            .clip(CircleShape),
                                        contentScale = ContentScale.Fit
                                    )
                                }
                                Spacer(Modifier.width(10.dp))
                                Column {
                                    Text(
                                        "NATIONAL INDUSTRIES • BI",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color(0xFFFEE2E2),
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        "${data.account.displayName} (${data.account.roleEnum().label})",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = Color.White.copy(alpha = 0.90f)
                                    )
                                }
                            }
                            Surface(color = Color.White.copy(alpha = 0.18f), shape = CircleShape) {
                                NotificationBellButton(
                                    unreadCount = data.unreadNotificationCount,
                                    onClick = onOpenNotifications
                                )
                            }
                        }

                        Spacer(Modifier.height(14.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Button(
                                onClick = onOpenExcelImport,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = Color.White,
                                    contentColor = NiRedPrimary
                                ),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("admin_excel_import_button")
                            ) {
                                Icon(Icons.Filled.UploadFile, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Excel Import", maxLines = 1, fontWeight = FontWeight.Bold)
                            }
                            OutlinedButton(
                                onClick = onOpenApprovals,
                                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.65f)),
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("admin_approvals_button")
                            ) {
                                Text("Approvals ($pendingApprovalsCount)", maxLines = 1)
                            }
                        }
                    }
                }
            }
        }

        // Data Scope & Seed Demo Controls
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                DataScope.entries.forEach { sc ->
                    FilterChip(
                        selected = data.dataScope == sc,
                        onClick = { onToggleScope(sc) },
                        label = { Text(sc.label) }
                    )
                }
                Spacer(Modifier.weight(1f))
                OutlinedButton(
                    onClick = onSeedOrgDemo,
                    modifier = Modifier.testTag("seed_org_demo_button")
                ) {
                    Icon(Icons.Filled.Science, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Seed Demo Data")
                }
            }
        }

        // Global Search & Multi-Filters
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                GlobalSearchField(
                    query = data.filters.searchQuery,
                    onQueryChange = { q -> onUpdateFilters { it.copy(searchQuery = q) } }
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box {
                        FilterChip(
                            selected = data.filters.departmentId != "ALL",
                            onClick = { showDeptMenu = true },
                            leadingIcon = { Icon(Icons.Filled.FilterList, contentDescription = null, modifier = Modifier.size(16.dp)) },
                            label = {
                                val name = data.departments.firstOrNull { it.id == data.filters.departmentId }?.name ?: "All Depts"
                                Text(name)
                            }
                        )
                        DropdownMenu(expanded = showDeptMenu, onDismissRequest = { showDeptMenu = false }) {
                            DropdownMenuItem(text = { Text("All Departments") }, onClick = {
                                onUpdateFilters { it.copy(departmentId = "ALL") }
                                showDeptMenu = false
                            })
                            data.departments.forEach { d ->
                                DropdownMenuItem(text = { Text(d.name) }, onClick = {
                                    onUpdateFilters { it.copy(departmentId = d.id) }
                                    showDeptMenu = false
                                })
                            }
                        }
                    }

                    Box {
                        FilterChip(
                            selected = data.filters.targetType != "ALL",
                            onClick = { showTypeMenu = true },
                            label = { Text("Type: ${data.filters.targetType}") }
                        )
                        DropdownMenu(expanded = showTypeMenu, onDismissRequest = { showTypeMenu = false }) {
                            listOf("ALL", "SALES", "PRODUCTION", "TASK").forEach { t ->
                                DropdownMenuItem(text = { Text(t) }, onClick = {
                                    onUpdateFilters { it.copy(targetType = t) }
                                    showTypeMenu = false
                                })
                            }
                        }
                    }

                    Box {
                        FilterChip(
                            selected = data.filters.dateRangeDays > 0,
                            onClick = { showDateMenu = true },
                            label = {
                                val lbl = if (data.filters.dateRangeDays == 0) "All Dates" else "Last ${data.filters.dateRangeDays}d"
                                Text(lbl)
                            }
                        )
                        DropdownMenu(expanded = showDateMenu, onDismissRequest = { showDateMenu = false }) {
                            listOf(0 to "All Dates", 7 to "Last 7 Days", 30 to "Last 30 Days", 90 to "Last 90 Days").forEach { (days, lbl) ->
                                DropdownMenuItem(text = { Text(lbl) }, onClick = {
                                    onUpdateFilters { it.copy(dateRangeDays = days) }
                                    showDateMenu = false
                                })
                            }
                        }
                    }

                    if (data.filters != DashboardFilterState()) {
                        TextButton(onClick = onClearFilters) { Text("Reset Filters") }
                    }
                }
            }
        }

        // 6 Top KPI Cards
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    KpiSummaryCard("Total Employees", "${metrics.totalEmployees}", "${metrics.activeEmployees} active", Icons.Filled.Group, NiRedPrimary, Modifier.weight(1f))
                    KpiSummaryCard("Active Employees", "${metrics.activeEmployees}", "In current scope", Icons.Filled.Badge, NiTealAccent, Modifier.weight(1f))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    KpiSummaryCard("Assigned Targets", "${metrics.totalTargetsCount}", "${metrics.achievedTargetsCount} achieved", Icons.Filled.Flag, NiInfoBlue, Modifier.weight(1f))
                    KpiSummaryCard("Completed Tasks", "${metrics.completedTasksCount}", "of ${metrics.totalTasksCount} tasks", Icons.Filled.AssignmentTurnedIn, NiSuccessGreen, Modifier.weight(1f))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    KpiSummaryCard("Pending Tasks", "${metrics.pendingTasksCount + metrics.inProgressTasksCount}", "${metrics.inProgressTasksCount} in progress", Icons.Filled.PendingActions, NiWarningOrange, Modifier.weight(1f))
                    KpiSummaryCard("Overdue Tasks", "${metrics.overdueTasksCount}", "${metrics.overdueTargetsCount} overdue targets", Icons.Filled.Warning, NiDangerRed, Modifier.weight(1f))
                }
            }
        }

        // Sales, Production & Task Domain Score Cards (Never naively combined unless weighted score enabled)
        item {
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, NiBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Departmental Output Scorecards", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        if (metrics.weightedOverallScorePct != null) {
                            StatusPill("WEIGHTED ${PerformanceCalculator.formatPercent(metrics.weightedOverallScorePct)}")
                        }
                    }

                    Column {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Sales Achievement", style = MaterialTheme.typography.labelLarge)
                            Text(PerformanceCalculator.formatPercent(metrics.salesAchievementPct), fontWeight = FontWeight.Bold, color = NiRedPrimary)
                        }
                        Spacer(Modifier.height(4.dp))
                        StatusProgressBar(metrics.salesAchievementPct, NiRedPrimary)
                        Spacer(Modifier.height(4.dp))
                        Text(
                            "Target ${PerformanceCalculator.formatCurrency(metrics.totalSalesTargetAmount)} • Actual ${PerformanceCalculator.formatCurrency(metrics.totalSalesActualAmount)} • Remaining ${PerformanceCalculator.formatCurrency(metrics.remainingSalesAmount)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    Column {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Production Yield & Achievement", style = MaterialTheme.typography.labelLarge)
                            Text(PerformanceCalculator.formatPercent(metrics.productionAchievementPct), fontWeight = FontWeight.Bold, color = NiTealAccent)
                        }
                        Spacer(Modifier.height(4.dp))
                        StatusProgressBar(metrics.productionAchievementPct, NiTealAccent)
                        Spacer(Modifier.height(4.dp))
                        Text(
                            "Target ${metrics.totalProductionTargetQty.toInt()} • Actual ${metrics.totalProductionActualQty.toInt()} • Accepted ${metrics.totalProductionAcceptedQty.toInt()} • Rejected ${metrics.totalProductionRejectedQty.toInt()}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        // Report A: Overall Target Performance Donut Chart (Interactive tap -> drilldown)
        item {
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, NiBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text("Target Achievement Breakdown (Tap Slice)", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(12.dp))
                    val targetSegments = listOf(
                        ChartSegment("COMPLETED", "Achieved", metrics.achievedTargetsCount.toFloat(), NiSuccessGreen),
                        ChartSegment("IN_PROGRESS", "In Progress", metrics.inProgressTargetsCount.toFloat(), NiInfoBlue),
                        ChartSegment("PENDING", "Pending", metrics.pendingTargetsCount.toFloat(), NiWarningOrange),
                        ChartSegment("OVERDUE", "Overdue", metrics.overdueTargetsCount.toFloat(), NiDangerRed)
                    )
                    InteractivePieDonutChart(
                        segments = targetSegments,
                        isDonut = true,
                        centerTitle = "${metrics.totalTargetsCount}",
                        centerSubtitle = "Targets",
                        selectedKey = selectedSegmentKey,
                        onSegmentClick = { seg ->
                            selectedSegmentKey = seg.key
                            drilldownTitle = "${seg.label} Targets"
                            drilldownStatus = seg.key
                            drilldownFilterDept = null
                        }
                    )
                }
            }
        }

        // Report F: Task Status Pie Chart
        item {
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, NiBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text("Task Completion Distribution", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(12.dp))
                    val taskSegments = listOf(
                        ChartSegment("TASK_COMPLETED", "Completed", metrics.completedTasksCount.toFloat(), NiSuccessGreen),
                        ChartSegment("TASK_IN_PROGRESS", "In Progress", metrics.inProgressTasksCount.toFloat(), NiTealAccent),
                        ChartSegment("TASK_PENDING", "Pending", metrics.pendingTasksCount.toFloat(), NiWarningOrange),
                        ChartSegment("TASK_OVERDUE", "Overdue", metrics.overdueTasksCount.toFloat(), NiDangerRed)
                    )
                    InteractivePieDonutChart(
                        segments = taskSegments,
                        isDonut = false,
                        centerTitle = "",
                        centerSubtitle = "",
                        selectedKey = selectedSegmentKey,
                        onSegmentClick = { seg ->
                            selectedSegmentKey = seg.key
                            drilldownTitle = "${seg.label} Tasks"
                            drilldownStatus = seg.key
                            drilldownFilterDept = null
                        }
                    )
                }
            }
        }

        // Report B: Department-wise Performance Bar Chart (Tap bar -> drilldown)
        item {
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, NiBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text("Department-Wise Performance (Tap Bar)", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(12.dp))
                    val barEntries = data.departmentSummaries.map { d ->
                        BarEntry(
                            key = d.departmentId,
                            label = d.departmentName.take(6),
                            value = d.overallScorePct.toFloat(),
                            color = bandColor(PerformanceCalculator.bandFor(d.overallScorePct, d.overdueTasks > 0))
                        )
                    }
                    InteractiveBarChart(
                        entries = barEntries,
                        selectedKey = selectedDeptKey,
                        onBarClick = { entry ->
                            selectedDeptKey = entry.key
                            drilldownFilterDept = entry.key
                            drilldownStatus = null
                            drilldownTitle = data.departmentSummaries.firstOrNull { it.departmentId == entry.key }?.departmentName ?: entry.label
                        }
                    )
                }
            }
        }

        // Report G: Monthly Performance Trends (6 or 12 months)
        item {
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, NiBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Monthly Trends", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            FilterChip(selected = trendMonths == 6, onClick = { onTrendMonthsChange(6) }, label = { Text("6M") })
                            FilterChip(selected = trendMonths == 12, onClick = { onTrendMonthsChange(12) }, label = { Text("12M") })
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    InteractiveTrendLineChart(
                        points = data.monthlyTrends.map {
                            TrendSeriesPoint(
                                label = it.monthLabel,
                                salesPct = it.salesPct.toFloat(),
                                productionPct = it.productionPct.toFloat(),
                                taskPct = it.taskPct.toFloat()
                            )
                        }
                    )
                }
            }
        }

        // Behind Schedule Quick Alert List
        if (behindEmployees.isNotEmpty()) {
            item {
                Text(
                    text = "Employees Behind Expected Schedule (${behindEmployees.size})",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = NiDangerRed
                )
            }
            items(behindEmployees.take(5), key = { it.employeeId }) { emp ->
                Card(
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, NiDangerRed.copy(alpha = 0.3f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("${emp.employeeName} (${emp.employeeId})", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            Text("${emp.departmentName} • ${emp.overdueTasks} overdue tasks", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Text(
                            text = PerformanceCalculator.formatPercent(emp.primaryScorePct),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = bandColor(emp.band)
                        )
                    }
                }
            }
        }

        // Report C: Individual Employee Rankings
        item {
            Text(
                text = "Employee Performance Leaderboard (${data.employeeRankings.size})",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
        }
        items(data.employeeRankings, key = { it.employeeId }) { emp ->
            Card(
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, NiBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("${emp.employeeName} (${emp.employeeId})", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            Text("${emp.departmentName} • ${emp.designation}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Text(
                            text = PerformanceCalculator.formatPercent(emp.primaryScorePct),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = bandColor(emp.band)
                        )
                    }
                    Spacer(Modifier.height(6.dp))
                    StatusProgressBar(emp.primaryScorePct, bandColor(emp.band))
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "Tasks: ${emp.completedTasks}/${emp.totalTasks} done • Pending: ${emp.pendingTasks} • Overdue: ${emp.overdueTasks}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }

    // Chart Segment / Department Tap Drill-Down Sheet
    if (drilldownTitle != null) {
        ModalBottomSheet(onDismissRequest = { drilldownTitle = null }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 8.dp)
            ) {
                Text(drilldownTitle ?: "", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(10.dp))

                val matchingRankings = if (drilldownFilterDept != null) {
                    data.employeeRankings.filter { it.departmentId == drilldownFilterDept }
                } else {
                    emptyList()
                }
                val matchingTasks = if (drilldownStatus?.startsWith("TASK_") == true) {
                    val target = drilldownStatus!!.removePrefix("TASK_")
                    data.tasks.filter {
                        val eff = PerformanceCalculator.effectiveTaskStatus(it).name
                        if (target == "PENDING") eff in listOf("NOT_STARTED", "PENDING_APPROVAL", "ON_HOLD") else eff == target
                    }
                } else emptyList()

                val matchingSales = if (drilldownStatus in listOf("COMPLETED", "IN_PROGRESS", "PENDING", "OVERDUE")) {
                    data.salesTargets.filter {
                        val eff = PerformanceCalculator.effectiveSalesStatus(it).name
                        if (drilldownStatus == "PENDING") eff in listOf("NOT_STARTED", "PENDING_APPROVAL") else eff == drilldownStatus
                    }
                } else emptyList()

                val matchingProd = if (drilldownStatus in listOf("COMPLETED", "IN_PROGRESS", "PENDING", "OVERDUE")) {
                    data.productionTargets.filter {
                        val eff = PerformanceCalculator.effectiveProductionStatus(it).name
                        if (drilldownStatus == "PENDING") eff in listOf("NOT_STARTED", "PENDING_APPROVAL") else eff == drilldownStatus
                    }
                } else emptyList()

                LazyColumn(
                    modifier = Modifier.height(340.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(matchingRankings) { e ->
                        Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("${e.employeeName} (${e.employeeId})", fontWeight = FontWeight.SemiBold)
                            Text(PerformanceCalculator.formatPercent(e.primaryScorePct), fontWeight = FontWeight.Bold, color = bandColor(e.band))
                        }
                    }
                    items(matchingTasks) { t ->
                        Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("${t.taskCode}: ${t.title} (${t.assignedEmployeeName})", modifier = Modifier.weight(1f))
                            StatusPill(PerformanceCalculator.effectiveTaskStatus(t).name)
                        }
                    }
                    items(matchingSales) { s ->
                        Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Sales ${s.targetCode} • ${s.employeeName}", modifier = Modifier.weight(1f))
                            Text(PerformanceCalculator.formatPercent(PerformanceCalculator.computeSalesAchievementPct(s.actualSalesAmount, s.targetSalesAmount)), fontWeight = FontWeight.Bold)
                        }
                    }
                    items(matchingProd) { p ->
                        Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Prod ${p.targetCode} • ${p.employeeName}", modifier = Modifier.weight(1f))
                            Text(PerformanceCalculator.formatPercent(PerformanceCalculator.computeProductionAchievementPct(p.acceptedQuantity, p.targetProductionQuantity)), fontWeight = FontWeight.Bold)
                        }
                    }
                }
                Spacer(Modifier.height(16.dp))
            }
        }
    }
}
