package com.example.ui.screens

import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import android.util.Base64
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.History
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.model.DailyProgressEntry
import com.example.data.model.ProductionTarget
import com.example.data.model.SalesTarget
import com.example.data.model.TaskAttachment
import com.example.data.model.TaskStatus
import com.example.data.model.WorkTask
import com.example.domain.PerformanceCalculator
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.StatusPill
import com.example.ui.theme.NiBorder
import com.example.ui.theme.NiRedPrimary
import com.example.ui.theme.NiSuccessGreen
import com.example.ui.theme.NiTealAccent
import com.example.ui.viewmodel.MainDashboardData
import java.io.ByteArrayOutputStream
import kotlin.math.roundToInt

@Composable
fun DailyProgressScreen(
    data: MainDashboardData,
    onSubmitSales: (SalesTarget, Double, Double, String?, String, String?, TaskAttachment?) -> Unit,
    onSubmitProduction: (ProductionTarget, Double, Double, String, String?, TaskAttachment?) -> Unit,
    onSubmitTask: (WorkTask, Int, Double, String, Boolean, String?, TaskAttachment?) -> Unit,
    onEditEntry: (DailyProgressEntry, Double, Double, Double, Int, String) -> Unit
) {
    val context = LocalContext.current
    var recordType by remember { mutableStateOf("SALES") } // SALES, PRODUCTION, TASK

    var selectedSales by remember(data.salesTargets) { mutableStateOf(data.salesTargets.firstOrNull()) }
    var selectedProd by remember(data.productionTargets) { mutableStateOf(data.productionTargets.firstOrNull()) }
    var selectedTask by remember(data.tasks) {
        mutableStateOf(data.tasks.firstOrNull { it.status != TaskStatus.COMPLETED.name })
    }
    var showTargetMenu by remember { mutableStateOf(false) }

    // Form fields
    var salesAmount by remember { mutableStateOf("") }
    var salesQty by remember { mutableStateOf("") }
    var customerName by remember { mutableStateOf("") }

    var prodQty by remember { mutableStateOf("") }
    var rejectedQty by remember { mutableStateOf("0") }

    var taskSlider by remember(selectedTask) { mutableFloatStateOf((selectedTask?.progressPercentage ?: 0).toFloat()) }
    var taskHours by remember { mutableStateOf("2.0") }
    var submitForApproval by remember { mutableStateOf(false) }

    var remarks by remember { mutableStateOf("") }
    var attachedLabel by remember { mutableStateOf<String?>(null) }
    var attachedBase64 by remember { mutableStateOf<String?>(null) }
    var attachedMime by remember { mutableStateOf("image/jpeg") }

    var editingEntry by remember { mutableStateOf<DailyProgressEntry?>(null) }

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) {
            val encoded = encodeCompressedThumbnail(context, uri)
            attachedLabel = uri.lastPathSegment ?: "supporting_photo.jpg"
            attachedBase64 = encoded
            attachedMime = "image/jpeg"
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Column {
                Text("Daily Progress Update", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                Text("Date: ${PerformanceCalculator.todayIso()} • Timestamped & audit-safe", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }

        // Type selector
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("SALES" to "Sales", "PRODUCTION" to "Production", "TASK" to "Task").forEach { (key, label) ->
                    FilterChip(
                        selected = recordType == key,
                        onClick = { recordType = key },
                        label = { Text(label) }
                    )
                }
            }
        }

        // Entry Card
        item {
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, NiBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    // Target dropdown
                    Box {
                        OutlinedButton(onClick = { showTargetMenu = true }, modifier = Modifier.fillMaxWidth()) {
                            val title = when (recordType) {
                                "SALES" -> selectedSales?.let { "${it.targetCode} • ${it.productName ?: "Sales"} (${it.employeeName})" } ?: "No Sales Targets"
                                "PRODUCTION" -> selectedProd?.let { "${it.targetCode} • ${it.productName} (${it.employeeName})" } ?: "No Production Targets"
                                else -> selectedTask?.let { "${it.taskCode} • ${it.title}" } ?: "No Open Tasks"
                            }
                            Text(title, maxLines = 1)
                        }
                        DropdownMenu(expanded = showTargetMenu, onDismissRequest = { showTargetMenu = false }) {
                            when (recordType) {
                                "SALES" -> data.salesTargets.forEach { st ->
                                    DropdownMenuItem(text = { Text("${st.targetCode} - ${st.employeeName}") }, onClick = { selectedSales = st; showTargetMenu = false })
                                }
                                "PRODUCTION" -> data.productionTargets.forEach { pt ->
                                    DropdownMenuItem(text = { Text("${pt.targetCode} - ${pt.productName}") }, onClick = { selectedProd = pt; showTargetMenu = false })
                                }
                                else -> data.tasks.filter { it.status != TaskStatus.COMPLETED.name }.forEach { t ->
                                    DropdownMenuItem(text = { Text("${t.taskCode} - ${t.title}") }, onClick = {
                                        selectedTask = t
                                        taskSlider = t.progressPercentage.toFloat()
                                        showTargetMenu = false
                                    })
                                }
                            }
                        }
                    }

                    when (recordType) {
                        "SALES" -> {
                            val st = selectedSales
                            if (st != null) {
                                val remaining = PerformanceCalculator.computeRemaining(st.targetSalesAmount, st.actualSalesAmount)
                                Surface(color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f), shape = RoundedCornerShape(10.dp), modifier = Modifier.fillMaxWidth()) {
                                    Text(
                                        "Target: ${PerformanceCalculator.formatCurrency(st.targetSalesAmount)} | Cumulative: ${PerformanceCalculator.formatCurrency(st.actualSalesAmount)} | Remaining: ${PerformanceCalculator.formatCurrency(remaining)}",
                                        style = MaterialTheme.typography.bodySmall,
                                        modifier = Modifier.padding(10.dp)
                                    )
                                }
                                OutlinedTextField(
                                    value = salesAmount,
                                    onValueChange = { salesAmount = it },
                                    label = { Text("Today's Sales Amount (₹)") },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    modifier = Modifier.fillMaxWidth().testTag("daily_sales_amount_input"),
                                    singleLine = true
                                )
                                OutlinedTextField(
                                    value = salesQty,
                                    onValueChange = { salesQty = it },
                                    label = { Text("Today's Sales Quantity") },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    modifier = Modifier.fillMaxWidth(),
                                    singleLine = true
                                )
                                OutlinedTextField(
                                    value = customerName,
                                    onValueChange = { customerName = it },
                                    label = { Text("Customer Details (optional)") },
                                    modifier = Modifier.fillMaxWidth(),
                                    singleLine = true
                                )
                            }
                        }
                        "PRODUCTION" -> {
                            val pt = selectedProd
                            if (pt != null) {
                                val remaining = PerformanceCalculator.computeRemaining(pt.targetProductionQuantity, pt.acceptedQuantity)
                                Surface(color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f), shape = RoundedCornerShape(10.dp), modifier = Modifier.fillMaxWidth()) {
                                    Text(
                                        "Target: ${pt.targetProductionQuantity.toInt()} | Accepted: ${pt.acceptedQuantity.toInt()} | Remaining: ${remaining.toInt()}",
                                        style = MaterialTheme.typography.bodySmall,
                                        modifier = Modifier.padding(10.dp)
                                    )
                                }
                                OutlinedTextField(
                                    value = prodQty,
                                    onValueChange = { prodQty = it },
                                    label = { Text("Today's Produced Quantity") },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    modifier = Modifier.fillMaxWidth().testTag("daily_prod_qty_input"),
                                    singleLine = true
                                )
                                OutlinedTextField(
                                    value = rejectedQty,
                                    onValueChange = { rejectedQty = it },
                                    label = { Text("Today's Rejected Quantity") },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    modifier = Modifier.fillMaxWidth(),
                                    singleLine = true
                                )
                                val pVal = prodQty.toDoubleOrNull() ?: 0.0
                                val rVal = rejectedQty.toDoubleOrNull() ?: 0.0
                                val accVal = PerformanceCalculator.computeAcceptedProduction(pVal, rVal)
                                Text(
                                    "Auto-Calculated Accepted Quantity: ${accVal.toInt()} units",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = NiTealAccent
                                )
                            }
                        }
                        else -> {
                            val t = selectedTask
                            if (t != null) {
                                Text("Progress: ${taskSlider.roundToInt()}%", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                Slider(
                                    value = taskSlider,
                                    onValueChange = { taskSlider = it },
                                    valueRange = 0f..100f
                                )
                                OutlinedTextField(
                                    value = taskHours,
                                    onValueChange = { taskHours = it },
                                    label = { Text("Hours Spent Today") },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    modifier = Modifier.fillMaxWidth(),
                                    singleLine = true
                                )
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Checkbox(checked = submitForApproval, onCheckedChange = { submitForApproval = it })
                                    Text("Submit completed task for Supervisor Verification", style = MaterialTheme.typography.bodySmall)
                                }
                            }
                        }
                    }

                    OutlinedTextField(
                        value = remarks,
                        onValueChange = { remarks = it },
                        label = { Text("Work Description / Remarks") },
                        modifier = Modifier.fillMaxWidth().testTag("daily_remarks_input")
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedButton(
                            onClick = {
                                photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                            }
                        ) {
                            Icon(Icons.Filled.AttachFile, contentDescription = null, modifier = Modifier.padding(end = 4.dp))
                            Text(attachedLabel ?: "Attach Photo Evidence")
                        }
                    }

                    Button(
                        onClick = {
                            val targetId = when (recordType) {
                                "SALES" -> selectedSales?.id ?: ""
                                "PRODUCTION" -> selectedProd?.id ?: ""
                                else -> selectedTask?.id ?: ""
                            }
                            val deptId = when (recordType) {
                                "SALES" -> selectedSales?.departmentId ?: data.account.departmentId
                                "PRODUCTION" -> selectedProd?.departmentId ?: data.account.departmentId
                                else -> selectedTask?.departmentId ?: data.account.departmentId
                            }
                            val attachment = if (attachedLabel != null && targetId.isNotBlank()) {
                                TaskAttachment(
                                    taskId = targetId,
                                    employeeUid = data.account.uid,
                                    employeeId = data.account.employeeId.ifBlank { "STAFF" },
                                    departmentId = deptId.ifBlank { "sales" },
                                    fileName = attachedLabel!!,
                                    mimeType = attachedMime,
                                    sizeBytes = (attachedBase64?.length ?: 0).toLong(),
                                    thumbnailBase64 = attachedBase64,
                                    notes = remarks,
                                    demoData = data.dataScope.isDemo
                                )
                            } else null

                            when (recordType) {
                                "SALES" -> {
                                    val st = selectedSales ?: return@Button
                                    onSubmitSales(
                                        st,
                                        salesAmount.toDoubleOrNull() ?: 0.0,
                                        salesQty.toDoubleOrNull() ?: 0.0,
                                        customerName.ifBlank { null },
                                        remarks.ifBlank { "Daily sales update" },
                                        attachedLabel,
                                        attachment
                                    )
                                    salesAmount = ""
                                    salesQty = ""
                                    remarks = ""
                                    attachedLabel = null
                                    attachedBase64 = null
                                }
                                "PRODUCTION" -> {
                                    val pt = selectedProd ?: return@Button
                                    onSubmitProduction(
                                        pt,
                                        prodQty.toDoubleOrNull() ?: 0.0,
                                        rejectedQty.toDoubleOrNull() ?: 0.0,
                                        remarks.ifBlank { "Daily production update" },
                                        attachedLabel,
                                        attachment
                                    )
                                    prodQty = ""
                                    rejectedQty = "0"
                                    remarks = ""
                                    attachedLabel = null
                                    attachedBase64 = null
                                }
                                else -> {
                                    val t = selectedTask ?: return@Button
                                    onSubmitTask(
                                        t,
                                        taskSlider.roundToInt(),
                                        taskHours.toDoubleOrNull() ?: 0.0,
                                        remarks.ifBlank { "Task progress updated" },
                                        submitForApproval,
                                        attachedLabel,
                                        attachment
                                    )
                                    remarks = ""
                                    attachedLabel = null
                                    attachedBase64 = null
                                }
                            }
                        },
                        enabled = when (recordType) {
                            "SALES" -> selectedSales != null && ((salesAmount.toDoubleOrNull() ?: 0.0) > 0.0 || (salesQty.toDoubleOrNull() ?: 0.0) > 0.0)
                            "PRODUCTION" -> selectedProd != null && (prodQty.toDoubleOrNull() ?: 0.0) > 0.0
                            else -> selectedTask != null
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = NiRedPrimary),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .testTag("submit_daily_progress_button")
                    ) {
                        Icon(Icons.Filled.CheckCircle, contentDescription = null, modifier = Modifier.padding(end = 6.dp))
                        Text("Submit Daily Progress", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        // Historical Daily Progress Logs (Immutable history + Audit-logged Edit)
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.History, contentDescription = null, tint = NiRedPrimary)
                Spacer(Modifier.width(8.dp))
                Text("Submitted Daily Logs (${data.dailyProgress.size})", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            }
        }

        if (data.dailyProgress.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Filled.History,
                    title = "No daily logs yet",
                    subtitle = "Submit today's sales, production, or task update above."
                )
            }
        } else {
            items(data.dailyProgress.take(40), key = { it.id }) { entry ->
                Card(
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, NiBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("${entry.entryDate} • ${entry.targetTitle}", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                Text("${entry.employeeName} (${entry.employeeId})", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                StatusPill(entry.recordType)
                                IconButton(onClick = { editingEntry = entry }) {
                                    Icon(Icons.Filled.Edit, contentDescription = "Edit log with audit", tint = NiRedPrimary)
                                }
                            }
                        }
                        Spacer(Modifier.height(4.dp))
                        val detail = when (entry.recordType) {
                            "SALES" -> "Today: ${PerformanceCalculator.formatCurrency(entry.todaySalesAmount)} (${entry.todaySalesQuantity.toInt()} qty)"
                            "PRODUCTION" -> "Produced: ${entry.todayProductionQty.toInt()} • Rejected: ${entry.todayRejectedQty.toInt()} • Accepted: ${entry.todayAcceptedQty.toInt()}"
                            else -> "Progress: ${entry.taskProgressPct}% • Hours: ${entry.hoursSpent}"
                        }
                        Text(detail, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, color = NiTealAccent)
                        if (entry.remarks.isNotBlank()) {
                            Text(entry.remarks, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        if (entry.editCount > 0) {
                            Text("Edited ${entry.editCount}x (Audit Logged)", style = MaterialTheme.typography.labelSmall, color = Color(0xFFD97706))
                        }
                    }
                }
            }
        }
    }

    editingEntry?.let { entry ->
        EditProgressAuditDialog(
            entry = entry,
            onDismiss = { editingEntry = null },
            onSave = { sAmt, pQty, rQty, tPct, rem ->
                onEditEntry(entry, sAmt, pQty, rQty, tPct, rem)
                editingEntry = null
            }
        )
    }
}

@Composable
private fun EditProgressAuditDialog(
    entry: DailyProgressEntry,
    onDismiss: () -> Unit,
    onSave: (Double, Double, Double, Int, String) -> Unit
) {
    var salesAmt by remember { mutableStateOf(entry.todaySalesAmount.toString()) }
    var prodQty by remember { mutableStateOf(entry.todayProductionQty.toString()) }
    var rejQty by remember { mutableStateOf(entry.todayRejectedQty.toString()) }
    var taskPct by remember { mutableStateOf(entry.taskProgressPct.toString()) }
    var remarks by remember { mutableStateOf(entry.remarks) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Edit Progress (Audit Tracked)") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Previous values are preserved in Audit Logs.", style = MaterialTheme.typography.bodySmall)
                when (entry.recordType) {
                    "SALES" -> OutlinedTextField(value = salesAmt, onValueChange = { salesAmt = it }, label = { Text("Sales Amount") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
                    "PRODUCTION" -> {
                        OutlinedTextField(value = prodQty, onValueChange = { prodQty = it }, label = { Text("Produced Qty") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
                        OutlinedTextField(value = rejQty, onValueChange = { rejQty = it }, label = { Text("Rejected Qty") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
                    }
                    else -> OutlinedTextField(value = taskPct, onValueChange = { taskPct = it }, label = { Text("Task % (0-100)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
                }
                OutlinedTextField(value = remarks, onValueChange = { remarks = it }, label = { Text("Remarks") })
            }
        },
        confirmButton = {
            Button(onClick = {
                onSave(
                    salesAmt.toDoubleOrNull() ?: entry.todaySalesAmount,
                    prodQty.toDoubleOrNull() ?: entry.todayProductionQty,
                    rejQty.toDoubleOrNull() ?: entry.todayRejectedQty,
                    (taskPct.toIntOrNull() ?: entry.taskProgressPct).coerceIn(0, 100),
                    remarks
                )
            }) { Text("Save Edit") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

private fun encodeCompressedThumbnail(context: android.content.Context, uri: Uri): String? {
    return try {
        val bitmap = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val src = ImageDecoder.createSource(context.contentResolver, uri)
            ImageDecoder.decodeBitmap(src)
        } else {
            @Suppress("DEPRECATION")
            MediaStore.Images.Media.getBitmap(context.contentResolver, uri)
        }
        val maxDim = 360
        val scale = minOf(maxDim.toFloat() / bitmap.width, maxDim.toFloat() / bitmap.height, 1f)
        val scaled = Bitmap.createScaledBitmap(
            bitmap,
            (bitmap.width * scale).toInt().coerceAtLeast(1),
            (bitmap.height * scale).toInt().coerceAtLeast(1),
            true
        )
        val out = ByteArrayOutputStream()
        scaled.compress(Bitmap.CompressFormat.JPEG, 70, out)
        Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)
    } catch (_: Exception) {
        null
    }
}
