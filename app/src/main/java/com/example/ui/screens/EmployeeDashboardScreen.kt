package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddTask
import androidx.compose.material.icons.filled.AssignmentTurnedIn
import androidx.compose.material.icons.filled.EditCalendar
import androidx.compose.material.icons.filled.Factory
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.PendingActions
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Science
import androidx.compose.material.icons.filled.TrendingUp
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import com.example.data.model.TaskStatus
import com.example.domain.AppLanguage
import com.example.domain.AppStrings
import com.example.domain.PerformanceBand
import com.example.domain.PerformanceCalculator
import com.example.ui.components.CircularProgressRing
import com.example.ui.components.DemoDataBanner
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.KpiSummaryCard
import com.example.ui.components.NotificationBellButton
import com.example.ui.components.StatusPill
import com.example.ui.components.StatusProgressBar
import com.example.ui.components.bandColor
import com.example.ui.theme.NiBorder
import com.example.ui.theme.NiDangerRed
import com.example.ui.theme.NiRedDark
import com.example.ui.theme.NiRedPrimary
import com.example.ui.theme.NiSuccessGreen
import com.example.ui.theme.NiTealAccent
import com.example.ui.theme.NiWarningOrange
import com.example.ui.viewmodel.DataScope
import com.example.ui.viewmodel.MainDashboardData
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun EmployeeDashboardScreen(
    data: MainDashboardData,
    onOpenDailyProgress: () -> Unit,
    onOpenTargets: () -> Unit,
    onOpenTasks: () -> Unit,
    onOpenNotifications: () -> Unit,
    onToggleScope: (DataScope) -> Unit,
    onSeedPersonalDemo: () -> Unit
) {
    val account = data.account
    val labels = AppStrings.forLanguage(AppLanguage.fromCode(account.preferredLanguage))
    val todayFormatted = SimpleDateFormat("EEE, dd MMM yyyy", Locale.US).format(Date())

    val metrics = data.metrics
    val mySales = data.salesTargets
    val myProd = data.productionTargets
    val myTasks = data.tasks

    val upcomingDeadlines = myTasks
        .filter { PerformanceCalculator.effectiveTaskStatus(it) != TaskStatus.COMPLETED }
        .sortedBy { it.deadline }
        .take(4)

    val activeScores = buildList {
        if (mySales.isNotEmpty()) add(metrics.salesAchievementPct)
        if (myProd.isNotEmpty()) add(metrics.productionAchievementPct)
        if (myTasks.isNotEmpty()) add(metrics.taskCompletionPct)
    }
    val monthlyScore = if (activeScores.isEmpty()) 0.0 else activeScores.average()
    val overallBand = PerformanceCalculator.bandFor(
        achievementPct = monthlyScore,
        hasOverdue = metrics.overdueTasksCount > 0 || metrics.overdueTargetsCount > 0,
        thresholdAttention = data.settings.behindScheduleThresholdPct.toDouble()
    )

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            DemoDataBanner(scope = data.dataScope, onToggleScope = onToggleScope)
        }

        // Top Branded Employee Header Card
        item {
            Card(
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(containerColor = Color.Transparent),
                modifier = Modifier.fillMaxWidth()
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.linearGradient(listOf(NiRedDark, NiRedPrimary, Color(0xFFE11D48)))
                        )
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
                                        text = labels.orgName,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color(0xFFFEE2E2),
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = todayFormatted,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = Color.White.copy(alpha = 0.88f)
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
                        Text(
                            text = "${labels.welcomeBack}, ${account.displayName}",
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                        Spacer(Modifier.height(4.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Surface(color = Color.White.copy(alpha = 0.18f), shape = RoundedCornerShape(8.dp)) {
                                Text(
                                    text = "ID: ${account.employeeId.ifBlank { "STAFF" }}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                            Surface(color = Color.White.copy(alpha = 0.24f), shape = RoundedCornerShape(8.dp)) {
                                Text(
                                    text = account.departmentName.ifBlank { "Operations" },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                        }

                        Spacer(Modifier.height(16.dp))
                        Button(
                            onClick = onOpenDailyProgress,
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = Color.White,
                                contentColor = NiRedPrimary
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(52.dp)
                                .testTag("update_daily_progress_cta")
                        ) {
                            Icon(Icons.Filled.EditCalendar, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = labels.updateDailyProgress,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }

        // Data Scope Quick Switcher + Demo Seeder if empty
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                DataScope.entries.forEach { scopeOption ->
                    FilterChip(
                        selected = data.dataScope == scopeOption,
                        onClick = { onToggleScope(scopeOption) },
                        label = { Text(scopeOption.label) }
                    )
                }
                Spacer(Modifier.weight(1f))
                if (mySales.isEmpty() && myProd.isEmpty() && myTasks.isEmpty()) {
                    OutlinedButton(onClick = onSeedPersonalDemo) {
                        Icon(Icons.Filled.Science, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Load Demo")
                    }
                }
            }
        }

        // 4 Major Performance Cards
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    KpiSummaryCard(
                        title = "Assigned Targets",
                        value = metrics.totalTargetsCount.toString(),
                        subtitle = "Sales & Production",
                        icon = Icons.Filled.Flag,
                        accentColor = NiRedPrimary,
                        modifier = Modifier.weight(1f),
                        onClick = onOpenTargets
                    )
                    KpiSummaryCard(
                        title = "Completed Targets",
                        value = metrics.achievedTargetsCount.toString(),
                        subtitle = "${metrics.completedTasksCount} tasks done",
                        icon = Icons.Filled.AssignmentTurnedIn,
                        accentColor = NiSuccessGreen,
                        modifier = Modifier.weight(1f),
                        onClick = onOpenTargets
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    KpiSummaryCard(
                        title = "Pending Tasks",
                        value = (metrics.pendingTasksCount + metrics.inProgressTasksCount).toString(),
                        subtitle = "Active queue",
                        icon = Icons.Filled.PendingActions,
                        accentColor = NiWarningOrange,
                        modifier = Modifier.weight(1f),
                        onClick = onOpenTasks
                    )
                    KpiSummaryCard(
                        title = "Overdue Tasks",
                        value = metrics.overdueTasksCount.toString(),
                        subtitle = if (metrics.overdueTasksCount > 0) "Needs attention" else "On schedule",
                        icon = Icons.Filled.Warning,
                        accentColor = if (metrics.overdueTasksCount > 0) NiDangerRed else NiTealAccent,
                        modifier = Modifier.weight(1f),
                        onClick = onOpenTasks
                    )
                }
            }
        }

        // Graphical Performance Summary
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
                        Text(
                            text = "Performance Summary",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        StatusPill(
                            status = when (overallBand) {
                                PerformanceBand.ON_TRACK -> "ON TRACK"
                                PerformanceBand.ATTENTION -> "ATTENTION"
                                PerformanceBand.CRITICAL -> "BEHIND"
                            }
                        )
                    }
                    Spacer(Modifier.height(14.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceEvenly
                    ) {
                        CircularProgressRing(
                            percent = metrics.salesAchievementPct,
                            label = "Sales",
                            color = bandColor(PerformanceCalculator.bandFor(metrics.salesAchievementPct))
                        )
                        CircularProgressRing(
                            percent = metrics.productionAchievementPct,
                            label = "Production",
                            color = bandColor(PerformanceCalculator.bandFor(metrics.productionAchievementPct))
                        )
                        CircularProgressRing(
                            percent = metrics.taskCompletionPct,
                            label = "Tasks",
                            color = bandColor(PerformanceCalculator.bandFor(metrics.taskCompletionPct, metrics.overdueTasksCount > 0))
                        )
                    }

                    Spacer(Modifier.height(16.dp))
                    if (mySales.isNotEmpty()) {
                        val sBand = bandColor(PerformanceCalculator.bandFor(metrics.salesAchievementPct))
                        TargetProgressRow(
                            title = "Monthly Sales Target",
                            targetText = PerformanceCalculator.formatCurrency(metrics.totalSalesTargetAmount),
                            achievedText = PerformanceCalculator.formatCurrency(metrics.totalSalesActualAmount),
                            remainingText = PerformanceCalculator.formatCurrency(metrics.remainingSalesAmount),
                            percent = metrics.salesAchievementPct,
                            color = sBand
                        )
                        Spacer(Modifier.height(12.dp))
                    }
                    if (myProd.isNotEmpty()) {
                        val pBand = bandColor(PerformanceCalculator.bandFor(metrics.productionAchievementPct))
                        TargetProgressRow(
                            title = "Production Accepted Output",
                            targetText = "${PerformanceCalculator.formatNumber(metrics.totalProductionTargetQty)} units",
                            achievedText = "${PerformanceCalculator.formatNumber(metrics.totalProductionAcceptedQty)} accepted",
                            remainingText = "${PerformanceCalculator.formatNumber(PerformanceCalculator.computeRemaining(metrics.totalProductionTargetQty, metrics.totalProductionAcceptedQty))} left",
                            percent = metrics.productionAchievementPct,
                            color = pBand
                        )
                    }
                    if (mySales.isEmpty() && myProd.isEmpty() && myTasks.isEmpty()) {
                        EmptyStateCard(
                            icon = Icons.Filled.TrendingUp,
                            title = "No targets assigned yet",
                            subtitle = "Your administrator will assign targets, or tap 'Load Demo' above to explore sample records."
                        )
                    }
                }
            }
        }

        // Upcoming Deadlines
        item {
            Text(
                text = "Upcoming Deadlines & Pending Work",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
        }
        if (upcomingDeadlines.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Filled.AddTask,
                    title = "No pending deadlines",
                    subtitle = "All assigned tasks are up to date."
                )
            }
        } else {
            items(upcomingDeadlines, key = { it.id }) { task ->
                val eff = PerformanceCalculator.effectiveTaskStatus(task)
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
                            Text(
                                text = "${task.taskCode} • ${task.title}",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.weight(1f)
                            )
                            StatusPill(eff.name)
                        }
                        Spacer(Modifier.height(6.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Filled.Schedule, contentDescription = null, modifier = Modifier.size(14.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                                Spacer(Modifier.width(4.dp))
                                Text(
                                    text = "Due: ${PerformanceCalculator.formatDate(task.deadline)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (eff == TaskStatus.OVERDUE) NiDangerRed else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Text(
                                text = "${task.progressPercentage}%",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Spacer(Modifier.height(6.dp))
                        StatusProgressBar(
                            percent = task.progressPercentage.toDouble(),
                            color = if (eff == TaskStatus.OVERDUE) NiDangerRed else NiTealAccent
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun TargetProgressRow(
    title: String,
    targetText: String,
    achievedText: String,
    remainingText: String,
    percent: Double,
    color: Color
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            Text(
                PerformanceCalculator.formatPercent(percent),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = color
            )
        }
        Spacer(Modifier.height(6.dp))
        StatusProgressBar(percent = percent, color = color)
        Spacer(Modifier.height(6.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text("Target: $targetText", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text("Done: $achievedText", style = MaterialTheme.typography.bodySmall, color = color, fontWeight = FontWeight.SemiBold)
            Text("Left: $remainingText", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
