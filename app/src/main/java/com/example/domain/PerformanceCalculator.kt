package com.example.domain

import com.example.data.model.AppSettings
import com.example.data.model.DailyProgressEntry
import com.example.data.model.Employee
import com.example.data.model.ProductionTarget
import com.example.data.model.SalesTarget
import com.example.data.model.TargetStatus
import com.example.data.model.TaskStatus
import com.example.data.model.WorkTask
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.max
import kotlin.math.roundToInt

enum class PerformanceBand {
    ON_TRACK,   // Green
    ATTENTION,  // Orange
    CRITICAL    // Red
}

data class DepartmentPerformanceSummary(
    val departmentId: String,
    val departmentName: String,
    val employeeCount: Int,
    val salesTargetAmount: Double,
    val salesActualAmount: Double,
    val salesAchievementPct: Double,
    val productionTargetQty: Double,
    val productionAcceptedQty: Double,
    val productionRejectedQty: Double,
    val productionAchievementPct: Double,
    val totalTasks: Int,
    val completedTasks: Int,
    val overdueTasks: Int,
    val taskCompletionPct: Double,
    val overallScorePct: Double
)

data class EmployeePerformanceSummary(
    val employeeId: String,
    val employeeUid: String,
    val employeeName: String,
    val departmentId: String,
    val departmentName: String,
    val designation: String,
    val salesTargetAmount: Double,
    val salesActualAmount: Double,
    val salesAchievementPct: Double,
    val productionTargetQty: Double,
    val productionAcceptedQty: Double,
    val productionAchievementPct: Double,
    val totalTasks: Int,
    val completedTasks: Int,
    val pendingTasks: Int,
    val overdueTasks: Int,
    val taskCompletionPct: Double,
    val primaryScorePct: Double,
    val band: PerformanceBand,
    val behindSchedule: Boolean
)

data class MonthlyTrendPoint(
    val monthKey: String,     // yyyy-MM
    val monthLabel: String,   // Dec 26
    val salesPct: Double,
    val productionPct: Double,
    val taskPct: Double,
    val salesActual: Double,
    val productionAccepted: Double
)

data class CompanyDashboardMetrics(
    val totalEmployees: Int,
    val activeEmployees: Int,
    val totalTargetsCount: Int,
    val achievedTargetsCount: Int,
    val inProgressTargetsCount: Int,
    val pendingTargetsCount: Int,
    val overdueTargetsCount: Int,
    val totalTasksCount: Int,
    val completedTasksCount: Int,
    val pendingTasksCount: Int,
    val inProgressTasksCount: Int,
    val overdueTasksCount: Int,
    val totalSalesTargetAmount: Double,
    val totalSalesActualAmount: Double,
    val remainingSalesAmount: Double,
    val salesAchievementPct: Double,
    val totalProductionTargetQty: Double,
    val totalProductionActualQty: Double,
    val totalProductionAcceptedQty: Double,
    val totalProductionRejectedQty: Double,
    val productionAchievementPct: Double,
    val taskCompletionPct: Double,
    val weightedOverallScorePct: Double?
)

object PerformanceCalculator {

    private val indianLocale = Locale("en", "IN")
    private val currencyFormat = NumberFormat.getCurrencyInstance(indianLocale).apply {
        maximumFractionDigits = 0
    }
    private val numberFormat = NumberFormat.getNumberInstance(indianLocale).apply {
        maximumFractionDigits = 1
    }

    fun formatCurrency(amount: Double): String = currencyFormat.format(amount)

    fun formatNumber(value: Double): String = numberFormat.format(value)

    fun formatPercent(pct: Double): String = "${String.format(Locale.US, "%.1f", pct)}%"

    fun formatDate(millis: Long): String {
        if (millis <= 0L) return "-"
        return SimpleDateFormat("dd-MM-yyyy", Locale.US).format(Date(millis))
    }

    fun todayIso(): String = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())

    fun formatIsoDate(millis: Long): String {
        if (millis <= 0L) return todayIso()
        return SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date(millis))
    }

    fun parseIsoDateMillis(iso: String, endOfDay: Boolean = false): Long? {
        val trimmed = iso.trim()
        if (trimmed.isEmpty()) return null
        return try {
            val fmt = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply { isLenient = false }
            val parsed = fmt.parse(trimmed) ?: return null
            val cal = Calendar.getInstance().apply {
                time = parsed
                if (endOfDay) {
                    set(Calendar.HOUR_OF_DAY, 23)
                    set(Calendar.MINUTE, 59)
                    set(Calendar.SECOND, 59)
                } else {
                    set(Calendar.HOUR_OF_DAY, 0)
                    set(Calendar.MINUTE, 0)
                    set(Calendar.SECOND, 0)
                }
                set(Calendar.MILLISECOND, 0)
            }
            cal.timeInMillis
        } catch (_: Exception) {
            null
        }
    }

    fun safePercent(actual: Double, target: Double): Double {
        if (target <= 0.0) return 0.0
        return (actual / target) * 100.0
    }

    fun computeSalesAchievementPct(actualSalesAmount: Double, targetSalesAmount: Double, actualQty: Double = 0.0, targetQty: Double = 0.0): Double {
        return when {
            targetSalesAmount > 0.0 -> (actualSalesAmount / targetSalesAmount) * 100.0
            targetQty > 0.0 -> (actualQty / targetQty) * 100.0
            else -> 0.0
        }
    }

    fun computeAcceptedProduction(actualQty: Double, rejectedQty: Double): Double {
        return max(0.0, actualQty - max(0.0, rejectedQty))
    }

    fun computeProductionAchievementPct(acceptedOrActualQty: Double, targetQty: Double): Double {
        return safePercent(acceptedOrActualQty, targetQty)
    }

    fun computeTaskCompletionPct(completedTasks: Int, totalTasks: Int): Double {
        if (totalTasks <= 0) return 0.0
        return (completedTasks.toDouble() / totalTasks.toDouble()) * 100.0
    }

    fun computeRemaining(assignedTarget: Double, actualAchievement: Double): Double {
        return max(0.0, assignedTarget - actualAchievement)
    }

    fun effectiveSalesStatus(target: SalesTarget, nowMillis: Long = System.currentTimeMillis()): TargetStatus {
        val stored = target.statusEnum()
        if (stored == TargetStatus.COMPLETED) return TargetStatus.COMPLETED
        val pct = computeSalesAchievementPct(target.actualSalesAmount, target.targetSalesAmount, target.actualSalesQuantity, target.targetQuantity)
        if (pct >= 100.0 && stored != TargetStatus.PENDING_APPROVAL) return TargetStatus.COMPLETED
        if (target.endDate > 0L && nowMillis > target.endDate && pct < 100.0) return TargetStatus.OVERDUE
        if (stored == TargetStatus.NOT_STARTED && (target.actualSalesAmount > 0.0 || target.actualSalesQuantity > 0.0)) {
            return TargetStatus.IN_PROGRESS
        }
        return stored
    }

    fun effectiveProductionStatus(target: ProductionTarget, nowMillis: Long = System.currentTimeMillis()): TargetStatus {
        val stored = target.statusEnum()
        if (stored == TargetStatus.COMPLETED) return TargetStatus.COMPLETED
        val accepted = computeAcceptedProduction(target.actualProductionQuantity, target.rejectedQuantity)
        val pct = computeProductionAchievementPct(accepted, target.targetProductionQuantity)
        if (pct >= 100.0 && stored != TargetStatus.PENDING_APPROVAL) return TargetStatus.COMPLETED
        if (target.endDate > 0L && nowMillis > target.endDate && pct < 100.0) return TargetStatus.OVERDUE
        if (stored == TargetStatus.NOT_STARTED && target.actualProductionQuantity > 0.0) {
            return TargetStatus.IN_PROGRESS
        }
        return stored
    }

    fun effectiveTaskStatus(task: WorkTask, nowMillis: Long = System.currentTimeMillis()): TaskStatus {
        val stored = task.statusEnum()
        if (stored == TaskStatus.COMPLETED || stored == TaskStatus.PENDING_APPROVAL || stored == TaskStatus.ON_HOLD || stored == TaskStatus.REJECTED) {
            return stored
        }
        if (task.deadline > 0L && nowMillis > task.deadline) {
            return TaskStatus.OVERDUE
        }
        return stored
    }

    fun bandFor(achievementPct: Double, hasOverdue: Boolean = false, thresholdAttention: Double = 65.0): PerformanceBand {
        return when {
            hasOverdue || achievementPct < 45.0 -> PerformanceBand.CRITICAL
            achievementPct < thresholdAttention -> PerformanceBand.ATTENTION
            else -> PerformanceBand.ON_TRACK
        }
    }

    fun computeWeightedScore(
        salesPct: Double?,
        productionPct: Double?,
        taskPct: Double?,
        settings: AppSettings
    ): Double? {
        if (!settings.weightedScoringEnabled) return null
        var weightSum = 0
        var weightedTotal = 0.0
        if (salesPct != null && settings.salesWeight > 0) {
            weightedTotal += salesPct * settings.salesWeight
            weightSum += settings.salesWeight
        }
        if (productionPct != null && settings.productionWeight > 0) {
            weightedTotal += productionPct * settings.productionWeight
            weightSum += settings.productionWeight
        }
        if (taskPct != null && settings.taskWeight > 0) {
            weightedTotal += taskPct * settings.taskWeight
            weightSum += settings.taskWeight
        }
        return if (weightSum > 0) weightedTotal / weightSum else null
    }

    fun computeCompanyMetrics(
        employees: List<Employee>,
        salesTargets: List<SalesTarget>,
        productionTargets: List<ProductionTarget>,
        tasks: List<WorkTask>,
        settings: AppSettings,
        nowMillis: Long = System.currentTimeMillis()
    ): CompanyDashboardMetrics {
        val salesStatuses = salesTargets.map { effectiveSalesStatus(it, nowMillis) }
        val prodStatuses = productionTargets.map { effectiveProductionStatus(it, nowMillis) }
        val allTargetStatuses = salesStatuses + prodStatuses

        val taskStatuses = tasks.map { effectiveTaskStatus(it, nowMillis) }

        val totalSalesTarget = salesTargets.sumOf { it.targetSalesAmount }
        val totalSalesActual = salesTargets.sumOf { it.actualSalesAmount }
        val salesPct = safePercent(totalSalesActual, totalSalesTarget)

        val totalProdTarget = productionTargets.sumOf { it.targetProductionQuantity }
        val totalProdActual = productionTargets.sumOf { it.actualProductionQuantity }
        val totalProdRejected = productionTargets.sumOf { it.rejectedQuantity }
        val totalProdAccepted = productionTargets.sumOf { computeAcceptedProduction(it.actualProductionQuantity, it.rejectedQuantity) }
        val prodPct = safePercent(totalProdAccepted, totalProdTarget)

        val completedTasks = taskStatuses.count { it == TaskStatus.COMPLETED }
        val overdueTasks = taskStatuses.count { it == TaskStatus.OVERDUE }
        val inProgressTasks = taskStatuses.count { it == TaskStatus.IN_PROGRESS }
        val pendingTasks = taskStatuses.count { it == TaskStatus.NOT_STARTED || it == TaskStatus.PENDING_APPROVAL || it == TaskStatus.ON_HOLD }
        val taskPct = computeTaskCompletionPct(completedTasks, tasks.size)

        val weighted = computeWeightedScore(
            salesPct = if (salesTargets.isNotEmpty()) salesPct else null,
            productionPct = if (productionTargets.isNotEmpty()) prodPct else null,
            taskPct = if (tasks.isNotEmpty()) taskPct else null,
            settings = settings
        )

        return CompanyDashboardMetrics(
            totalEmployees = employees.size,
            activeEmployees = employees.count { it.accountStatus == "ACTIVE" },
            totalTargetsCount = allTargetStatuses.size,
            achievedTargetsCount = allTargetStatuses.count { it == TargetStatus.COMPLETED },
            inProgressTargetsCount = allTargetStatuses.count { it == TargetStatus.IN_PROGRESS },
            pendingTargetsCount = allTargetStatuses.count { it == TargetStatus.NOT_STARTED || it == TargetStatus.PENDING_APPROVAL },
            overdueTargetsCount = allTargetStatuses.count { it == TargetStatus.OVERDUE },
            totalTasksCount = tasks.size,
            completedTasksCount = completedTasks,
            pendingTasksCount = pendingTasks,
            inProgressTasksCount = inProgressTasks,
            overdueTasksCount = overdueTasks,
            totalSalesTargetAmount = totalSalesTarget,
            totalSalesActualAmount = totalSalesActual,
            remainingSalesAmount = computeRemaining(totalSalesTarget, totalSalesActual),
            salesAchievementPct = salesPct,
            totalProductionTargetQty = totalProdTarget,
            totalProductionActualQty = totalProdActual,
            totalProductionAcceptedQty = totalProdAccepted,
            totalProductionRejectedQty = totalProdRejected,
            productionAchievementPct = prodPct,
            taskCompletionPct = taskPct,
            weightedOverallScorePct = weighted
        )
    }

    fun computeDepartmentSummaries(
        employees: List<Employee>,
        salesTargets: List<SalesTarget>,
        productionTargets: List<ProductionTarget>,
        tasks: List<WorkTask>,
        nowMillis: Long = System.currentTimeMillis()
    ): List<DepartmentPerformanceSummary> {
        val deptPairs = (employees.map { it.departmentId to it.departmentName } +
            salesTargets.map { it.departmentId to it.departmentName } +
            productionTargets.map { it.departmentId to it.departmentName } +
            tasks.map { it.departmentId to it.departmentName })
            .filter { it.first.isNotBlank() }
            .distinctBy { it.first }

        return deptPairs.map { (deptId, deptName) ->
            val deptEmployees = employees.filter { it.departmentId == deptId }
            val deptSales = salesTargets.filter { it.departmentId == deptId }
            val deptProd = productionTargets.filter { it.departmentId == deptId }
            val deptTasks = tasks.filter { it.departmentId == deptId }

            val salesTarget = deptSales.sumOf { it.targetSalesAmount }
            val salesActual = deptSales.sumOf { it.actualSalesAmount }
            val salesPct = safePercent(salesActual, salesTarget)

            val prodTarget = deptProd.sumOf { it.targetProductionQuantity }
            val prodAccepted = deptProd.sumOf { computeAcceptedProduction(it.actualProductionQuantity, it.rejectedQuantity) }
            val prodRejected = deptProd.sumOf { it.rejectedQuantity }
            val prodPct = safePercent(prodAccepted, prodTarget)

            val taskStatuses = deptTasks.map { effectiveTaskStatus(it, nowMillis) }
            val completedTasks = taskStatuses.count { it == TaskStatus.COMPLETED }
            val overdueTasks = taskStatuses.count { it == TaskStatus.OVERDUE }
            val taskPct = computeTaskCompletionPct(completedTasks, deptTasks.size)

            val activeDimensions = buildList {
                if (deptSales.isNotEmpty()) add(salesPct)
                if (deptProd.isNotEmpty()) add(prodPct)
                if (deptTasks.isNotEmpty()) add(taskPct)
            }
            val score = if (activeDimensions.isEmpty()) 0.0 else activeDimensions.average()

            DepartmentPerformanceSummary(
                departmentId = deptId,
                departmentName = deptName,
                employeeCount = deptEmployees.size,
                salesTargetAmount = salesTarget,
                salesActualAmount = salesActual,
                salesAchievementPct = salesPct,
                productionTargetQty = prodTarget,
                productionAcceptedQty = prodAccepted,
                productionRejectedQty = prodRejected,
                productionAchievementPct = prodPct,
                totalTasks = deptTasks.size,
                completedTasks = completedTasks,
                overdueTasks = overdueTasks,
                taskCompletionPct = taskPct,
                overallScorePct = score
            )
        }.sortedByDescending { it.overallScorePct }
    }

    fun computeEmployeeRankings(
        employees: List<Employee>,
        salesTargets: List<SalesTarget>,
        productionTargets: List<ProductionTarget>,
        tasks: List<WorkTask>,
        attentionThresholdPct: Double = 65.0,
        nowMillis: Long = System.currentTimeMillis()
    ): List<EmployeePerformanceSummary> {
        return employees.map { emp ->
            val empSales = salesTargets.filter { it.employeeId == emp.employeeCode || (emp.uid.isNotBlank() && it.employeeUid == emp.uid) }
            val empProd = productionTargets.filter { it.employeeId == emp.employeeCode || (emp.uid.isNotBlank() && it.employeeUid == emp.uid) }
            val empTasks = tasks.filter { it.assignedEmployeeId == emp.employeeCode || (emp.uid.isNotBlank() && it.assignedEmployeeUid == emp.uid) }

            val sTarget = empSales.sumOf { it.targetSalesAmount }
            val sActual = empSales.sumOf { it.actualSalesAmount }
            val sPct = safePercent(sActual, sTarget)

            val pTarget = empProd.sumOf { it.targetProductionQuantity }
            val pAccepted = empProd.sumOf { computeAcceptedProduction(it.actualProductionQuantity, it.rejectedQuantity) }
            val pPct = safePercent(pAccepted, pTarget)

            val tStatuses = empTasks.map { effectiveTaskStatus(it, nowMillis) }
            val tDone = tStatuses.count { it == TaskStatus.COMPLETED }
            val tOverdue = tStatuses.count { it == TaskStatus.OVERDUE }
            val tPending = tStatuses.count { it == TaskStatus.NOT_STARTED || it == TaskStatus.IN_PROGRESS || it == TaskStatus.PENDING_APPROVAL }
            val tPct = computeTaskCompletionPct(tDone, empTasks.size)

            val scores = buildList {
                if (empSales.isNotEmpty()) add(sPct)
                if (empProd.isNotEmpty()) add(pPct)
                if (empTasks.isNotEmpty()) add(tPct)
            }
            val primaryScore = if (scores.isEmpty()) 0.0 else scores.average()
            val hasOverdue = tOverdue > 0 ||
                empSales.any { effectiveSalesStatus(it, nowMillis) == TargetStatus.OVERDUE } ||
                empProd.any { effectiveProductionStatus(it, nowMillis) == TargetStatus.OVERDUE }
            val band = bandFor(primaryScore, hasOverdue, attentionThresholdPct)
            val behind = (scores.isNotEmpty() && primaryScore < attentionThresholdPct) || hasOverdue

            EmployeePerformanceSummary(
                employeeId = emp.employeeCode,
                employeeUid = emp.uid,
                employeeName = emp.name,
                departmentId = emp.departmentId,
                departmentName = emp.departmentName,
                designation = emp.designation,
                salesTargetAmount = sTarget,
                salesActualAmount = sActual,
                salesAchievementPct = sPct,
                productionTargetQty = pTarget,
                productionAcceptedQty = pAccepted,
                productionAchievementPct = pPct,
                totalTasks = empTasks.size,
                completedTasks = tDone,
                pendingTasks = tPending,
                overdueTasks = tOverdue,
                taskCompletionPct = tPct,
                primaryScorePct = primaryScore,
                band = band,
                behindSchedule = behind
            )
        }.sortedByDescending { it.primaryScorePct }
    }

    fun computeMonthlyTrends(
        dailyEntries: List<DailyProgressEntry>,
        salesTargets: List<SalesTarget>,
        productionTargets: List<ProductionTarget>,
        tasks: List<WorkTask>,
        monthsBack: Int = 6
    ): List<MonthlyTrendPoint> {
        val cal = Calendar.getInstance()
        val keyFmt = SimpleDateFormat("yyyy-MM", Locale.US)
        val labelFmt = SimpleDateFormat("MMM yy", Locale.US)
        val totalSalesTarget = salesTargets.sumOf { it.targetSalesAmount }.coerceAtLeast(1.0)
        val totalProdTarget = productionTargets.sumOf { it.targetProductionQuantity }.coerceAtLeast(1.0)

        val buckets = mutableListOf<Pair<String, String>>()
        for (i in (monthsBack - 1) downTo 0) {
            val c = cal.clone() as Calendar
            c.add(Calendar.MONTH, -i)
            buckets.add(keyFmt.format(c.time) to labelFmt.format(c.time))
        }

        return buckets.map { (monthKey, label) ->
            val monthEntries = dailyEntries.filter { it.entryDate.startsWith(monthKey) }
            val monthSales = monthEntries.sumOf { it.todaySalesAmount }
            val monthProd = monthEntries.sumOf { computeAcceptedProduction(it.todayProductionQty, it.todayRejectedQty) }
            val monthTaskAvg = monthEntries.filter { it.recordType == "TASK" }.map { it.taskProgressPct.toDouble() }.let {
                if (it.isEmpty()) 0.0 else it.average()
            }

            // If no daily entries exist for historical months yet, reflect current month snapshot on latest bucket
            val isCurrentMonth = monthKey == keyFmt.format(cal.time)
            val resolvedSales = if (monthSales > 0.0 || !isCurrentMonth) monthSales else salesTargets.sumOf { it.actualSalesAmount }
            val resolvedProd = if (monthProd > 0.0 || !isCurrentMonth) monthProd else productionTargets.sumOf { computeAcceptedProduction(it.actualProductionQuantity, it.rejectedQuantity) }
            val resolvedTaskPct = if (monthTaskAvg > 0.0 || !isCurrentMonth) monthTaskAvg else {
                val done = tasks.count { it.status == TaskStatus.COMPLETED.name }
                computeTaskCompletionPct(done, tasks.size)
            }

            MonthlyTrendPoint(
                monthKey = monthKey,
                monthLabel = label,
                salesPct = ((resolvedSales / totalSalesTarget) * 100.0).roundToInt().toDouble(),
                productionPct = ((resolvedProd / totalProdTarget) * 100.0).roundToInt().toDouble(),
                taskPct = resolvedTaskPct,
                salesActual = resolvedSales,
                productionAccepted = resolvedProd
            )
        }
    }
}
