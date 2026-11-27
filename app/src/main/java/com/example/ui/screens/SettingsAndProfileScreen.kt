package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Science
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
import com.example.data.model.AppSettings
import com.example.data.model.UserRole
import com.example.domain.AppLanguage
import com.example.domain.AppStrings
import com.example.ui.components.DemoDataBanner
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.StatusPill
import com.example.ui.theme.NiBorder
import com.example.ui.theme.NiDangerRed
import com.example.ui.theme.NiRedPrimary
import com.example.ui.theme.NiTealAccent
import com.example.ui.viewmodel.DataScope
import com.example.ui.viewmodel.MainDashboardData
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun SettingsAndProfileScreen(
    data: MainDashboardData,
    isBusy: Boolean,
    onSetLanguage: (AppLanguage) -> Unit,
    onToggleScope: (DataScope) -> Unit,
    onSeedDemo: () -> Unit,
    onSaveSettings: (AppSettings) -> Unit,
    onOpenNotifications: () -> Unit,
    onSignOut: () -> Unit
) {
    val account = data.account
    val currentLang = AppLanguage.fromCode(account.preferredLanguage)
    val labels = AppStrings.forLanguage(currentLang)
    val isSuperAdmin = account.roleEnum() == UserRole.SUPER_ADMIN

    var weightedEnabled by remember(data.settings) { mutableStateOf(data.settings.weightedScoringEnabled) }
    var salesWeight by remember(data.settings) { mutableStateOf(data.settings.salesWeight.toString()) }
    var prodWeight by remember(data.settings) { mutableStateOf(data.settings.productionWeight.toString()) }
    var taskWeight by remember(data.settings) { mutableStateOf(data.settings.taskWeight.toString()) }
    var reminderHour by remember(data.settings) { mutableStateOf(data.settings.dailyReminderHour.toString()) }
    var reminderMinute by remember(data.settings) { mutableStateOf(data.settings.dailyReminderMinute.toString()) }
    var thresholdPct by remember(data.settings) { mutableStateOf(data.settings.behindScheduleThresholdPct.toString()) }
    var requireApproval by remember(data.settings) { mutableStateOf(data.settings.requireSupervisorApproval) }

    val initials = account.displayName.split(" ")
        .filter { it.isNotBlank() }
        .take(2)
        .joinToString("") { it.first().uppercase() }
        .ifBlank { "NI" }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            DemoDataBanner(scope = data.dataScope, onToggleScope = onToggleScope)
        }

        // User Profile Card
        item {
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, NiBorder)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(54.dp)
                                .background(NiRedPrimary, CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = initials,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = Color.White
                            )
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(account.displayName, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Text(
                                "${account.employeeId} • ${account.departmentName}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                account.email,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        StatusPill(account.role)
                    }
                    Spacer(Modifier.height(12.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedButton(
                            onClick = onOpenNotifications,
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Filled.Notifications, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text("Alerts (${data.unreadNotificationCount})")
                        }
                        OutlinedButton(
                            onClick = onSignOut,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("sign_out_button"),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = NiDangerRed)
                        ) {
                            Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text("Sign Out", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }

        // Language Selection
        item {
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, NiBorder)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.Language, contentDescription = null, tint = NiRedPrimary)
                        Spacer(Modifier.width(8.dp))
                        Text("App Language (${labels.appTitle})", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    }
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        AppLanguage.entries.forEach { lang ->
                            FilterChip(
                                selected = currentLang == lang,
                                onClick = { onSetLanguage(lang) },
                                label = { Text(lang.displayName) },
                                modifier = Modifier.testTag("lang_chip_${lang.code}")
                            )
                        }
                    }
                }
            }
        }

        // Demo Data vs Company Live Mode
        item {
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, NiBorder)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.Science, contentDescription = null, tint = NiTealAccent)
                        Spacer(Modifier.width(8.dp))
                        Text("Workspace Data Scope", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "Switch between live company Firestore records and isolated DEMO DATA workspace (13 sample staff + 30-day history).",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = data.dataScope == DataScope.COMPANY_LIVE,
                            onClick = { onToggleScope(DataScope.COMPANY_LIVE) },
                            label = { Text("Company Live") }
                        )
                        FilterChip(
                            selected = data.dataScope == DataScope.DEMO_DATA,
                            onClick = { onToggleScope(DataScope.DEMO_DATA) },
                            label = { Text("DEMO DATA") }
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                    Button(
                        onClick = onSeedDemo,
                        enabled = !isBusy,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("seed_demo_data_button"),
                        colors = ButtonDefaults.buttonColors(containerColor = NiTealAccent)
                    ) {
                        Icon(Icons.Filled.Science, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text(
                            if (isBusy) "Preparing DEMO DATA..." else "Load / Refresh DEMO DATA",
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }

        // Super Admin System Settings
        if (isSuperAdmin) {
            item {
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, NiBorder)
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Filled.AdminPanelSettings, contentDescription = null, tint = NiRedPrimary)
                            Spacer(Modifier.width(8.dp))
                            Text("Admin Performance & Notification Rules", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Enable Weighted Scoring", style = MaterialTheme.typography.bodyMedium)
                            Switch(checked = weightedEnabled, onCheckedChange = { weightedEnabled = it })
                        }
                        if (weightedEnabled) {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedTextField(
                                    value = salesWeight,
                                    onValueChange = { salesWeight = it },
                                    label = { Text("Sales %") },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    modifier = Modifier.weight(1f)
                                )
                                OutlinedTextField(
                                    value = prodWeight,
                                    onValueChange = { prodWeight = it },
                                    label = { Text("Prod %") },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    modifier = Modifier.weight(1f)
                                )
                                OutlinedTextField(
                                    value = taskWeight,
                                    onValueChange = { taskWeight = it },
                                    label = { Text("Task %") },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = reminderHour,
                                onValueChange = { reminderHour = it },
                                label = { Text("Reminder Hour (0-23)") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedTextField(
                                value = reminderMinute,
                                onValueChange = { reminderMinute = it },
                                label = { Text("Minute") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedTextField(
                                value = thresholdPct,
                                onValueChange = { thresholdPct = it },
                                label = { Text("Behind %") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                modifier = Modifier.weight(1f)
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Require Supervisor Task Approval", style = MaterialTheme.typography.bodyMedium)
                            Switch(checked = requireApproval, onCheckedChange = { requireApproval = it })
                        }
                        Button(
                            onClick = {
                                val sw = salesWeight.toIntOrNull() ?: 40
                                val pw = prodWeight.toIntOrNull() ?: 40
                                val tw = taskWeight.toIntOrNull() ?: 20
                                onSaveSettings(
                                    data.settings.copy(
                                        weightedScoringEnabled = weightedEnabled,
                                        salesWeight = sw,
                                        productionWeight = pw,
                                        taskWeight = tw,
                                        dailyReminderHour = (reminderHour.toIntOrNull() ?: 18).coerceIn(0, 23),
                                        dailyReminderMinute = (reminderMinute.toIntOrNull() ?: 0).coerceIn(0, 59),
                                        behindScheduleThresholdPct = (thresholdPct.toIntOrNull() ?: 65).coerceIn(10, 95),
                                        requireSupervisorApproval = requireApproval
                                    )
                                )
                            },
                            enabled = !isBusy,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("save_admin_settings_btn"),
                            colors = ButtonDefaults.buttonColors(containerColor = NiRedPrimary)
                        ) {
                            Text("Save Configuration", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }

        // Audit Logs
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.History, contentDescription = null, tint = NiRedPrimary)
                Spacer(Modifier.width(8.dp))
                Text("Audit Logs (${data.auditLogs.size})", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            }
        }

        if (data.auditLogs.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Filled.History,
                    title = "No Audit Entries Yet",
                    subtitle = "Progress edits, employee profile changes, and change request decisions appear here automatically."
                )
            }
        } else {
            items(data.auditLogs.take(30), key = { it.id }) { log ->
                val ts = log.createdAt?.toDate()?.let {
                    SimpleDateFormat("dd MMM, hh:mm a", Locale.US).format(it)
                } ?: ""
                Card(
                    shape = RoundedCornerShape(12.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, NiBorder)
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("${log.action} • ${log.entityType}", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                            Text(ts, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Spacer(Modifier.height(2.dp))
                        Text("By ${log.actorName} (${log.employeeId})", style = MaterialTheme.typography.bodySmall)
                        if (log.originalValue.isNotBlank() || log.updatedValue.isNotBlank()) {
                            Spacer(Modifier.height(4.dp))
                            Text(
                                "${log.originalValue.ifBlank { "-" }} → ${log.updatedValue}",
                                style = MaterialTheme.typography.labelSmall,
                                color = NiTealAccent
                            )
                        }
                    }
                }
            }
        }
    }
}
