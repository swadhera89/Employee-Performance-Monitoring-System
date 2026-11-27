package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Assessment
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.TableView
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.TaskStatus
import com.example.data.model.UserRole
import com.example.domain.ExcelEngine
import com.example.domain.PdfReportGenerator
import com.example.domain.PerformanceCalculator
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.KpiSummaryCard
import com.example.ui.theme.NiBorder
import com.example.ui.theme.NiRedPrimary
import com.example.ui.theme.NiSuccessGreen
import com.example.ui.theme.NiTealAccent
import com.example.ui.viewmodel.MainDashboardData
import java.io.File

enum class ReportType(val title: String) {
    DAILY_EMPLOYEE("Daily Employee Report"),
    WEEKLY("Weekly Performance Report"),
    MONTHLY_EMPLOYEE("Monthly Employee Report"),
    DEPARTMENT("Department Performance Report"),
    SALES_ACHIEVEMENT("Sales Target vs Achievement"),
    PRODUCTION_ACHIEVEMENT("Production Target vs Achievement"),
    TASK_COMPLETION("Task Completion Report"),
    OVERDUE_TASKS("Overdue Task Report"),
    EMPLOYEE_RANKING("Employee Ranking Report"),
    COMPANY_OVERALL("Company Performance Report")
}

private data class GeneratedReportData(
    val title: String,
    val subtitle: String,
    val kpis: List<Pair<String, String>>,
    val headers: List<String>,
    val rows: List<List<String>>
)

@Composable
fun ReportsScreen(
    data: MainDashboardData,
    onShowMessage: (String) -> Unit
) {
    val context = LocalContext.current
    val isEmployeeOnly = data.account.roleEnum() == UserRole.EMPLOYEE
    var selectedType by remember {
        mutableStateOf(if (isEmployeeOnly) ReportType.DAILY_EMPLOYEE else ReportType.COMPANY_OVERALL)
    }
    var selectedDeptFilter by remember { mutableStateOf("ALL") }
    var dateRangeDays by remember { mutableStateOf(30) }
    var showDeptDropdown by remember { mutableStateOf(false) }

    val availableReportTypes = remember(isEmployeeOnly) {
        if (isEmployeeOnly) {
            listOf(
                ReportType.DAILY_EMPLOYEE,
                ReportType.WEEKLY,
                ReportType.MONTHLY_EMPLOYEE,
                ReportType.SALES_ACHIEVEMENT,
                ReportType.PRODUCTION_ACHIEVEMENT,
                ReportType.TASK_COMPLETION,
                ReportType.OVERDUE_TASKS
            )
        } else {
            ReportType.entries
        }
    }

    val reportData = remember(data, selectedType, selectedDeptFilter, dateRangeDays) {
        buildReportData(data, selectedType, selectedDeptFilter, dateRangeDays)
    }

    fun exportExcel(share: Boolean = true) {
        val safeName = reportData.title.replace(Regex("[^A-Za-z0-9]+"), "_")
        val file = File(context.cacheDir, "exports/NI_${safeName}.xlsx")
        ExcelEngine.writeXlsxFile(file, selectedType.title, reportData.headers, reportData.rows)
        if (share) {
            PdfReportGenerator.shareFile(
                context = context,
                file = file,
                mimeType = "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
                chooserTitle = "Share ${reportData.title} (.xlsx)"
            )
        }
        onShowMessage("Excel generated: ${file.name}")
    }

    fun createPdfFile(): File {
        val safeName = reportData.title.replace(Regex("[^A-Za-z0-9]+"), "_")
        val file = File(context.cacheDir, "exports/NI_${safeName}.pdf")
        return PdfReportGenerator.generatePdf(
            file = file,
            reportTitle = reportData.title,
            subtitle = reportData.subtitle,
            summaryKpis = reportData.kpis,
            headers = reportData.headers,
            rows = reportData.rows
        )
    }

    fun exportPdf() {
        val file = createPdfFile()
        PdfReportGenerator.shareFile(
            context = context,
            file = file,
            mimeType = "application/pdf",
            chooserTitle = "Share ${reportData.title} (.pdf)"
        )
        onShowMessage("PDF generated: ${file.name}")
    }

    fun printReport() {
        val file = createPdfFile()
        PdfReportGenerator.printPdf(context, file, "NATIONAL INDUSTRIES - ${reportData.title}")
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Text("Reports & Export", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            Text(
                "Generate, preview, share (.xlsx / .pdf), and print live performance reports.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        item {
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                availableReportTypes.forEach { type ->
                    FilterChip(
                        selected = selectedType == type,
                        onClick = { selectedType = type },
                        label = { Text(type.title) },
                        modifier = Modifier.testTag("report_chip_${type.name.lowercase()}")
                    )
                }
            }
        }

        item {
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (data.account.roleEnum() == UserRole.SUPER_ADMIN) {
                    Box {
                        OutlinedButton(onClick = { showDeptDropdown = true }) {
                            val deptName = if (selectedDeptFilter == "ALL") "All Departments" else {
                                data.departments.firstOrNull { it.id == selectedDeptFilter }?.name ?: selectedDeptFilter
                            }
                            Text("Dept: $deptName")
                        }
                        DropdownMenu(expanded = showDeptDropdown, onDismissRequest = { showDeptDropdown = false }) {
                            DropdownMenuItem(
                                text = { Text("All Departments") },
                                onClick = { selectedDeptFilter = "ALL"; showDeptDropdown = false }
                            )
                            data.departments.forEach { dept ->
                                DropdownMenuItem(
                                    text = { Text(dept.name) },
                                    onClick = { selectedDeptFilter = dept.id; showDeptDropdown = false }
                                )
                            }
                        }
                    }
                }

                listOf(7 to "7 Days", 30 to "30 Days", 90 to "90 Days", 0 to "All Time").forEach { (days, label) ->
                    FilterChip(
                        selected = dateRangeDays == days,
                        onClick = { dateRangeDays = days },
                        label = { Text(label) }
                    )
                }
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = { exportExcel(share = true) },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("export_excel_btn"),
                    colors = ButtonDefaults.buttonColors(containerColor = NiTealAccent)
                ) {
                    Icon(Icons.Filled.TableView, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text("Excel")
                }
                Button(
                    onClick = { exportPdf() },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("export_pdf_btn"),
                    colors = ButtonDefaults.buttonColors(containerColor = NiRedPrimary)
                ) {
                    Icon(Icons.Filled.PictureAsPdf, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text("PDF")
                }
                OutlinedButton(
                    onClick = { printReport() },
                    modifier = Modifier.testTag("print_pdf_btn")
                ) {
                    Icon(Icons.Filled.Print, contentDescription = "Print Report")
                    Spacer(Modifier.width(4.dp))
                    Text("Print")
                }
            }
        }

        if (reportData.kpis.isNotEmpty()) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    reportData.kpis.take(3).forEachIndexed { idx, (label, value) ->
                        KpiSummaryCard(
                            title = label,
                            value = value,
                            icon = Icons.Filled.Assessment,
                            accentColor = when (idx) {
                                0 -> NiRedPrimary
                                1 -> NiTealAccent
                                else -> NiSuccessGreen
                            },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }

        item {
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, NiBorder)
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Text(reportData.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text(
                        "${reportData.subtitle} • ${reportData.rows.size} row(s)",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(10.dp))
                    Surface(color = NiRedPrimary, shape = RoundedCornerShape(8.dp)) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            reportData.headers.take(4).forEach { h ->
                                Text(
                                    text = h,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                }
            }
        }

        if (reportData.rows.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Filled.Assessment,
                    title = "No Records in Filter",
                    subtitle = "Switch filters or load DEMO DATA in Settings to preview full report tables."
                )
            }
        } else {
            items(reportData.rows.take(80)) { row ->
                Card(
                    shape = RoundedCornerShape(12.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, NiBorder)
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            row.take(4).forEachIndexed { idx, value ->
                                Text(
                                    text = value,
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = if (idx == 0) FontWeight.Bold else FontWeight.Normal,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                        if (row.size > 4) {
                            Spacer(Modifier.height(4.dp))
                            val extra = reportData.headers.drop(4).zip(row.drop(4))
                                .joinToString("  •  ") { (h, v) -> "$h: $v" }
                            Text(
                                text = extra,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun buildReportData(
    data: MainDashboardData,
    type: ReportType,
    deptFilter: String,
    dateRangeDays: Int
): GeneratedReportData {
    val cutoff = if (dateRangeDays > 0) System.currentTimeMillis() - dateRangeDays * 86400000L else 0L
    val cutoffIso = if (cutoff > 0L) PerformanceCalculator.formatDate(cutoff) else ""
    val emps = data.employees.filter { deptFilter == "ALL" || it.departmentId == deptFilter }
    val sales = data.salesTargets.filter { (deptFilter == "ALL" || it.departmentId == deptFilter) && (cutoff == 0L || it.endDate >= cutoff) }
    val prod = data.productionTargets.filter { (deptFilter == "ALL" || it.departmentId == deptFilter) && (cutoff == 0L || it.endDate >= cutoff) }
    val tasks = data.tasks.filter { (deptFilter == "ALL" || it.departmentId == deptFilter) && (cutoff == 0L || it.deadline >= cutoff) }
    val progress = data.dailyProgress.filter { deptFilter == "ALL" || it.departmentId == deptFilter }
    val deptSummaries = PerformanceCalculator.computeDepartmentSummaries(emps, sales, prod, tasks)
    val rankings = PerformanceCalculator.computeEmployeeRankings(emps, sales, prod, tasks, data.settings.behindScheduleThresholdPct.toDouble())
    val metrics = PerformanceCalculator.computeCompanyMetrics(emps, sales, prod, tasks, data.settings)
    val scopeLabel = if (data.dataScope.isDemo) "DEMO DATA" else "Company Live"
    val sub = "$scopeLabel • Range: ${if (dateRangeDays == 0) "All Time" else "Last $dateRangeDays Days"}"

    return when (type) {
        ReportType.DAILY_EMPLOYEE -> {
            val today = PerformanceCalculator.todayIso()
            val list = progress.filter { it.entryDate == today }.ifEmpty { progress.take(40) }
            GeneratedReportData(
                title = "Daily Employee Progress Report",
                subtitle = sub,
                kpis = listOf(
                    "Entries" to list.size.toString(),
                    "Daily Sales" to PerformanceCalculator.formatCurrency(list.sumOf { it.todaySalesAmount }),
                    "Accepted Units" to PerformanceCalculator.formatNumber(list.sumOf { it.todayAcceptedQty })
                ),
                headers = listOf("Date", "Employee", "Type", "Today Output", "Target", "Remarks"),
                rows = list.map { p ->
                    val output = when (p.recordType) {
                        "SALES" -> PerformanceCalculator.formatCurrency(p.todaySalesAmount)
                        "PRODUCTION" -> "${p.todayAcceptedQty.toInt()} acc / ${p.todayRejectedQty.toInt()} rej"
                        else -> "${p.taskProgressPct}% (${p.hoursSpent}h)"
                    }
                    listOf(p.entryDate, "${p.employeeName} (${p.employeeId})", p.recordType, output, p.targetTitle, p.remarks)
                }
            )
        }
        ReportType.WEEKLY -> {
            val weekProgress = progress.take(60)
            GeneratedReportData(
                title = "Weekly Performance Report",
                subtitle = sub,
                kpis = listOf(
                    "Sales %" to PerformanceCalculator.formatPercent(metrics.salesAchievementPct),
                    "Prod %" to PerformanceCalculator.formatPercent(metrics.productionAchievementPct),
                    "Tasks %" to PerformanceCalculator.formatPercent(metrics.taskCompletionPct)
                ),
                headers = listOf("Employee", "Department", "Entries", "Weekly Sales", "Accepted Prod", "Score"),
                rows = rankings.map { r ->
                    val empEntries = weekProgress.filter { it.employeeId == r.employeeId }
                    listOf(
                        "${r.employeeName} (${r.employeeId})",
                        r.departmentName,
                        empEntries.size.toString(),
                        PerformanceCalculator.formatCurrency(empEntries.sumOf { it.todaySalesAmount }.takeIf { it > 0 } ?: r.salesActualAmount),
                        PerformanceCalculator.formatNumber(empEntries.sumOf { it.todayAcceptedQty }.takeIf { it > 0 } ?: r.productionAcceptedQty),
                        PerformanceCalculator.formatPercent(r.primaryScorePct)
                    )
                }
            )
        }
        ReportType.MONTHLY_EMPLOYEE -> GeneratedReportData(
            title = "Monthly Employee Performance Report",
            subtitle = sub,
            kpis = listOf(
                "Employees" to rankings.size.toString(),
                "On Track" to rankings.count { !it.behindSchedule }.toString(),
                "Behind" to rankings.count { it.behindSchedule }.toString()
            ),
            headers = listOf("Employee", "Dept", "Sales %", "Prod %", "Task %", "Status"),
            rows = rankings.map { r ->
                listOf(
                    "${r.employeeName} (${r.employeeId})",
                    r.departmentName,
                    PerformanceCalculator.formatPercent(r.salesAchievementPct),
                    PerformanceCalculator.formatPercent(r.productionAchievementPct),
                    PerformanceCalculator.formatPercent(r.taskCompletionPct),
                    r.band.name
                )
            }
        )
        ReportType.DEPARTMENT -> GeneratedReportData(
            title = "Department Performance Report",
            subtitle = sub,
            kpis = listOf(
                "Departments" to deptSummaries.size.toString(),
                "Top Dept" to (deptSummaries.firstOrNull()?.departmentName ?: "-"),
                "Overdue Tasks" to deptSummaries.sumOf { it.overdueTasks }.toString()
            ),
            headers = listOf("Department", "Staff", "Sales %", "Prod %", "Tasks %", "Overall Score"),
            rows = deptSummaries.map { d ->
                listOf(
                    d.departmentName,
                    d.employeeCount.toString(),
                    PerformanceCalculator.formatPercent(d.salesAchievementPct),
                    PerformanceCalculator.formatPercent(d.productionAchievementPct),
                    PerformanceCalculator.formatPercent(d.taskCompletionPct),
                    PerformanceCalculator.formatPercent(d.overallScorePct)
                )
            }
        )
        ReportType.SALES_ACHIEVEMENT -> GeneratedReportData(
            title = "Sales Target vs Achievement Report",
            subtitle = sub,
            kpis = listOf(
                "Target" to PerformanceCalculator.formatCurrency(metrics.totalSalesTargetAmount),
                "Achieved" to PerformanceCalculator.formatCurrency(metrics.totalSalesActualAmount),
                "Sales %" to PerformanceCalculator.formatPercent(metrics.salesAchievementPct)
            ),
            headers = listOf("Code", "Employee", "Target", "Actual", "Achievement %", "Deadline"),
            rows = sales.map { s ->
                val pct = PerformanceCalculator.computeSalesAchievementPct(s.actualSalesAmount, s.targetSalesAmount, s.actualSalesQuantity, s.targetQuantity)
                listOf(
                    s.targetCode,
                    "${s.employeeName} (${s.employeeId})",
                    PerformanceCalculator.formatCurrency(s.targetSalesAmount),
                    PerformanceCalculator.formatCurrency(s.actualSalesAmount),
                    PerformanceCalculator.formatPercent(pct),
                    PerformanceCalculator.formatDate(s.endDate)
                )
            }
        )
        ReportType.PRODUCTION_ACHIEVEMENT -> GeneratedReportData(
            title = "Production Target vs Achievement Report",
            subtitle = sub,
            kpis = listOf(
                "Target Units" to PerformanceCalculator.formatNumber(metrics.totalProductionTargetQty),
                "Accepted" to PerformanceCalculator.formatNumber(metrics.totalProductionAcceptedQty),
                "Rejected" to PerformanceCalculator.formatNumber(metrics.totalProductionRejectedQty)
            ),
            headers = listOf("Product", "Employee", "Target", "Accepted", "Rejected", "Achievement %"),
            rows = prod.map { p ->
                val accepted = PerformanceCalculator.computeAcceptedProduction(p.actualProductionQuantity, p.rejectedQuantity)
                val pct = PerformanceCalculator.computeProductionAchievementPct(accepted, p.targetProductionQuantity)
                listOf(
                    p.productName,
                    "${p.employeeName} (${p.employeeId})",
                    p.targetProductionQuantity.toInt().toString(),
                    accepted.toInt().toString(),
                    p.rejectedQuantity.toInt().toString(),
                    PerformanceCalculator.formatPercent(pct)
                )
            }
        )
        ReportType.TASK_COMPLETION -> GeneratedReportData(
            title = "Task Completion Report",
            subtitle = sub,
            kpis = listOf(
                "Total Tasks" to metrics.totalTasksCount.toString(),
                "Completed" to metrics.completedTasksCount.toString(),
                "Completion %" to PerformanceCalculator.formatPercent(metrics.taskCompletionPct)
            ),
            headers = listOf("Code", "Task Title", "Assignee", "Progress", "Status", "Deadline"),
            rows = tasks.map { t ->
                val eff = PerformanceCalculator.effectiveTaskStatus(t)
                listOf(
                    t.taskCode,
                    t.title,
                    t.assignedEmployeeName,
                    "${t.progressPercentage}%",
                    eff.name,
                    PerformanceCalculator.formatDate(t.deadline)
                )
            }
        )
        ReportType.OVERDUE_TASKS -> {
            val overdue = tasks.filter { PerformanceCalculator.effectiveTaskStatus(it) == TaskStatus.OVERDUE }
            GeneratedReportData(
                title = "Overdue Tasks Report",
                subtitle = sub,
                kpis = listOf(
                    "Overdue Tasks" to overdue.size.toString(),
                    "High/Urgent" to overdue.count { it.priority in listOf("HIGH", "URGENT") }.toString(),
                    "Total Tasks" to tasks.size.toString()
                ),
                headers = listOf("Code", "Task Title", "Assignee", "Department", "Priority", "Deadline"),
                rows = overdue.map { t ->
                    listOf(
                        t.taskCode,
                        t.title,
                        "${t.assignedEmployeeName} (${t.assignedEmployeeId})",
                        t.departmentName,
                        t.priority,
                        PerformanceCalculator.formatDate(t.deadline)
                    )
                }
            )
        }
        ReportType.EMPLOYEE_RANKING -> GeneratedReportData(
            title = "Employee Ranking Report",
            subtitle = sub,
            kpis = listOf(
                "Top Performer" to (rankings.firstOrNull()?.employeeName ?: "-"),
                "Top Score" to PerformanceCalculator.formatPercent(rankings.firstOrNull()?.primaryScorePct ?: 0.0),
                "Ranked Staff" to rankings.size.toString()
            ),
            headers = listOf("Rank", "Employee", "Department", "Sales %", "Prod %", "Overall %"),
            rows = rankings.mapIndexed { idx, r ->
                listOf(
                    "#${idx + 1}",
                    "${r.employeeName} (${r.employeeId})",
                    r.departmentName,
                    PerformanceCalculator.formatPercent(r.salesAchievementPct),
                    PerformanceCalculator.formatPercent(r.productionAchievementPct),
                    PerformanceCalculator.formatPercent(r.primaryScorePct)
                )
            }
        )
        ReportType.COMPANY_OVERALL -> GeneratedReportData(
            title = "Company Overall Performance Report",
            subtitle = sub,
            kpis = listOf(
                "Active Staff" to "${metrics.activeEmployees}/${metrics.totalEmployees}",
                "Sales Achv" to PerformanceCalculator.formatPercent(metrics.salesAchievementPct),
                "Prod Achv" to PerformanceCalculator.formatPercent(metrics.productionAchievementPct)
            ),
            headers = listOf("Department", "Staff", "Sales Actual", "Accepted Units", "Tasks Done", "Score %"),
            rows = deptSummaries.map { d ->
                listOf(
                    d.departmentName,
                    d.employeeCount.toString(),
                    PerformanceCalculator.formatCurrency(d.salesActualAmount),
                    PerformanceCalculator.formatNumber(d.productionAcceptedQty),
                    "${d.completedTasks}/${d.totalTasks}",
                    PerformanceCalculator.formatPercent(d.overallScorePct)
                )
            }
        )
    }
}
