package com.example.ui.screens

import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.TableChart
import androidx.compose.material.icons.filled.Warning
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.ExcelImportRecord
import com.example.domain.ExcelEngine
import com.example.domain.ExcelTargetField
import com.example.domain.ParsedSpreadsheet
import com.example.domain.PdfReportGenerator
import com.example.domain.PerformanceCalculator
import com.example.domain.ValidatedImportRow
import com.example.ui.components.EmptyStateCard
import com.example.ui.theme.NiBorder
import com.example.ui.theme.NiDangerContainer
import com.example.ui.theme.NiDangerRed
import com.example.ui.theme.NiRedPrimary
import com.example.ui.theme.NiSuccessContainer
import com.example.ui.theme.NiSuccessGreen
import com.example.ui.theme.NiTealAccent
import com.example.ui.theme.NiWarningContainer
import com.example.ui.theme.NiWarningOrange
import com.example.ui.viewmodel.MainDashboardData
import java.io.File

@Composable
fun ExcelImportScreen(
    data: MainDashboardData,
    isBusy: Boolean,
    onCommitImport: (String, List<ValidatedImportRow>, Boolean, (ExcelImportRecord) -> Unit) -> Unit,
    onShowMessage: (String) -> Unit,
    onNavigateBack: (() -> Unit)? = null
) {
    val context = LocalContext.current
    if (onNavigateBack != null) {
        BackHandler { onNavigateBack() }
    }

    var parsedSheet by remember { mutableStateOf<ParsedSpreadsheet?>(null) }
    var columnMapping by remember { mutableStateOf<Map<ExcelTargetField, Int>>(emptyMap()) }
    var overwriteDuplicates by remember { mutableStateOf(false) }
    var lastImportResult by remember { mutableStateOf<ExcelImportRecord?>(null) }

    val validatedRows = remember(
        parsedSheet,
        columnMapping,
        data.employees,
        data.salesTargets,
        data.productionTargets,
        data.tasks
    ) {
        val sheet = parsedSheet ?: return@remember emptyList()
        ExcelEngine.validateRows(
            rows = sheet.rows,
            mapping = columnMapping,
            employees = data.employees,
            existingSales = data.salesTargets,
            existingProduction = data.productionTargets,
            existingTasks = data.tasks
        )
    }

    val validCount = validatedRows.count { it.isValid && !it.isDuplicate }
    val duplicateCount = validatedRows.count { it.isValid && it.isDuplicate }
    val errorCount = validatedRows.count { !it.isValid }

    val filePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            val fileName = resolveFileName(context, uri)
            val result = ExcelEngine.parseSpreadsheet(context, uri, fileName)
            result.fold(
                onSuccess = { sheet ->
                    parsedSheet = sheet
                    columnMapping = ExcelEngine.autoMapColumns(sheet.headers)
                    lastImportResult = null
                    onShowMessage("Loaded ${sheet.rows.size} rows from $fileName")
                },
                onFailure = { err ->
                    onShowMessage(err.localizedMessage ?: "Failed to read Excel/CSV file")
                }
            )
        }
    }

    fun exportTemplate(templateType: String) {
        val (headers, rows) = ExcelEngine.buildTemplateRows(templateType)
        val outFile = File(context.cacheDir, "exports/NI_${templateType}_Template.xlsx")
        ExcelEngine.writeXlsxFile(outFile, "$templateType Template", headers, rows)
        PdfReportGenerator.shareFile(
            context = context,
            file = outFile,
            mimeType = "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
            chooserTitle = "Save or Share $templateType Excel Template"
        )
    }

    fun exportErrorReport(rows: List<ValidatedImportRow>) {
        val errorRows = rows.filter { !it.isValid || it.isDuplicate }.map { row ->
            listOf(
                row.rowNumber.toString(),
                row.employeeId,
                row.targetType,
                if (row.isDuplicate) "Duplicate target" else "Validation error",
                row.errors.joinToString("; ").ifBlank { "Duplicate target (${row.duplicateTargetId})" }
            )
        }
        val outFile = File(context.cacheDir, "exports/NI_Import_Errors.xlsx")
        ExcelEngine.writeXlsxFile(
            file = outFile,
            sheetTitle = "Import Errors",
            headers = listOf("Row #", "Employee ID", "Type", "Issue Category", "Details"),
            rows = errorRows
        )
        PdfReportGenerator.shareFile(
            context = context,
            file = outFile,
            mimeType = "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
            chooserTitle = "Export Import Validation Report"
        )
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, NiBorder)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.TableChart, contentDescription = null, tint = NiRedPrimary)
                        Spacer(Modifier.width(8.dp))
                        Text(
                            "Excel Target & Task Import Centre",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "Upload .xlsx or .csv sheets to bulk-assign Sales Targets, Production Targets, or Work Tasks. Every row is validated against Employee Master before database write.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(12.dp))
                    Text("Download Sample Templates (.xlsx)", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = { exportTemplate("SALES") },
                            modifier = Modifier.testTag("template_sales_btn")
                        ) {
                            Icon(Icons.Filled.Download, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text("Sales Template")
                        }
                        OutlinedButton(
                            onClick = { exportTemplate("PRODUCTION") },
                            modifier = Modifier.testTag("template_production_btn")
                        ) {
                            Icon(Icons.Filled.Download, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text("Production Template")
                        }
                        OutlinedButton(
                            onClick = { exportTemplate("TASK") },
                            modifier = Modifier.testTag("template_task_btn")
                        ) {
                            Icon(Icons.Filled.Download, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text("Task Template")
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                    Button(
                        onClick = {
                            filePicker.launch(
                                arrayOf(
                                    "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
                                    "application/vnd.ms-excel",
                                    "text/csv",
                                    "text/comma-separated-values",
                                    "*/*"
                                )
                            )
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .testTag("pick_excel_file_button"),
                        colors = ButtonDefaults.buttonColors(containerColor = NiRedPrimary)
                    ) {
                        Icon(Icons.Filled.CloudUpload, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("Select Excel (.xlsx) or CSV File", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        lastImportResult?.let { rec ->
            item {
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = NiSuccessContainer),
                    border = BorderStroke(1.dp, NiSuccessGreen.copy(alpha = 0.4f))
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Filled.CheckCircle, contentDescription = null, tint = NiSuccessGreen)
                            Spacer(Modifier.width(8.dp))
                            Text(
                                "Import Completed: ${rec.fileName}",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Spacer(Modifier.height(6.dp))
                        Text(
                            "Total: ${rec.totalRows}  |  Imported: ${rec.importedCount}  |  Updated: ${rec.updatedCount}  |  Skipped Dupes: ${rec.duplicateCount}  |  Failed: ${rec.failedCount}",
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
        }

        parsedSheet?.let { sheet ->
            item {
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, NiBorder)
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text(
                            "Column Mapping — ${sheet.fileName}",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            "Verify detected spreadsheet columns before importing ${sheet.rows.size} row(s).",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.height(10.dp))
                        val keyFields = listOf(
                            ExcelTargetField.EMPLOYEE_ID,
                            ExcelTargetField.TARGET_TYPE,
                            ExcelTargetField.TARGET_QUANTITY,
                            ExcelTargetField.TARGET_AMOUNT,
                            ExcelTargetField.START_DATE,
                            ExcelTargetField.END_DATE,
                            ExcelTargetField.PRODUCT_NAME,
                            ExcelTargetField.TASK_TITLE
                        )
                        keyFields.forEach { field ->
                            ColumnMappingRow(
                                field = field,
                                headers = sheet.headers,
                                selectedIndex = columnMapping[field],
                                onSelect = { idx ->
                                    val mutable = columnMapping.toMutableMap()
                                    if (idx == null) mutable.remove(field) else mutable[field] = idx
                                    columnMapping = mutable
                                }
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
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text("Validation Summary", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.height(10.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            SummaryBadge("New Valid: $validCount", NiSuccessContainer, NiSuccessGreen)
                            SummaryBadge("Duplicates: $duplicateCount", NiWarningContainer, NiWarningOrange)
                            SummaryBadge("Errors: $errorCount", NiDangerContainer, NiDangerRed)
                        }

                        if (duplicateCount > 0) {
                            Spacer(Modifier.height(12.dp))
                            Surface(
                                color = NiWarningContainer,
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Icon(Icons.Filled.Warning, contentDescription = null, tint = NiWarningOrange)
                                        Spacer(Modifier.width(8.dp))
                                        Text(
                                            "Overwrite $duplicateCount existing duplicate target(s)?",
                                            style = MaterialTheme.typography.bodySmall,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                    }
                                    Switch(
                                        checked = overwriteDuplicates,
                                        onCheckedChange = { overwriteDuplicates = it },
                                        modifier = Modifier.testTag("overwrite_duplicates_switch")
                                    )
                                }
                            }
                        }

                        Spacer(Modifier.height(12.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Button(
                                onClick = {
                                    onCommitImport(sheet.fileName, validatedRows, overwriteDuplicates) { rec ->
                                        lastImportResult = rec
                                    }
                                },
                                enabled = !isBusy && (validCount > 0 || (overwriteDuplicates && duplicateCount > 0)),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("commit_excel_import_btn"),
                                colors = ButtonDefaults.buttonColors(containerColor = NiTealAccent)
                            ) {
                                Text(if (isBusy) "Importing..." else "Import Valid Rows", fontWeight = FontWeight.Bold)
                            }
                            if (errorCount > 0 || duplicateCount > 0) {
                                OutlinedButton(onClick = { exportErrorReport(validatedRows) }) {
                                    Icon(Icons.Filled.Share, contentDescription = null)
                                    Spacer(Modifier.width(4.dp))
                                    Text("Error Report")
                                }
                            }
                        }
                    }
                }
            }

            items(validatedRows.take(50), key = { it.rowNumber }) { row ->
                val cardColor = when {
                    !row.isValid -> NiDangerContainer.copy(alpha = 0.4f)
                    row.isDuplicate -> NiWarningContainer.copy(alpha = 0.4f)
                    else -> MaterialTheme.colorScheme.surface
                }
                Card(
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(containerColor = cardColor),
                    border = BorderStroke(1.dp, NiBorder)
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                "Row ${row.rowNumber} • ${row.employeeId.ifBlank { "No ID" }} (${row.employeeName.ifBlank { "Unknown" }})",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                            FilterChip(
                                selected = row.isValid,
                                onClick = {},
                                label = { Text(row.targetType) }
                            )
                        }
                        Spacer(Modifier.height(4.dp))
                        val detail = when (row.targetType) {
                            "SALES" -> "Amount: ${PerformanceCalculator.formatCurrency(row.targetAmount)}  |  Qty: ${row.targetQuantity.toInt()}"
                            "PRODUCTION" -> "Product: ${row.productName}  |  Qty: ${row.targetQuantity.toInt()}  |  Shift: ${row.shift}"
                            else -> "Task: ${row.taskTitle}  |  Priority: ${row.priority}"
                        }
                        Text(detail, style = MaterialTheme.typography.bodySmall)
                        Text(
                            "Period: ${PerformanceCalculator.formatDate(row.startDateMillis)} → ${PerformanceCalculator.formatDate(row.endDateMillis)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (!row.isValid) {
                            Spacer(Modifier.height(6.dp))
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Filled.ErrorOutline, contentDescription = null, tint = NiDangerRed)
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    row.errors.joinToString(" • "),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = NiDangerRed,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        } else if (row.isDuplicate) {
                            Spacer(Modifier.height(4.dp))
                            Text(
                                "Duplicate target exists — ${if (overwriteDuplicates) "will overwrite" else "will skip"}",
                                style = MaterialTheme.typography.labelSmall,
                                color = NiWarningOrange,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
            }
        }

        if (data.excelImports.isNotEmpty()) {
            item {
                Text(
                    "Recent Import History (${data.excelImports.size})",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            }
            items(data.excelImports.take(10), key = { it.id }) { rec ->
                Card(
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, NiBorder)
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Text(rec.fileName, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.height(4.dp))
                        Text(
                            "Imported: ${rec.importedCount}  •  Updated: ${rec.updatedCount}  •  Skipped: ${rec.duplicateCount}  •  Failed: ${rec.failedCount}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        } else if (parsedSheet == null) {
            item {
                EmptyStateCard(
                    icon = Icons.Filled.TableChart,
                    title = "No Excel Sheet Selected",
                    subtitle = "Download a template above or pick an .xlsx / .csv target file to preview and validate rows."
                )
            }
        }
    }
}

@Composable
private fun ColumnMappingRow(
    field: ExcelTargetField,
    headers: List<String>,
    selectedIndex: Int?,
    onSelect: (Int?) -> Unit
) {
    var expanded by remember { mutableStateOf(false) }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = if (field.required) "${field.displayName} *" else field.displayName,
            style = MaterialTheme.typography.bodySmall,
            fontWeight = if (field.required) FontWeight.Bold else FontWeight.Medium,
            modifier = Modifier.weight(1f)
        )
        Box {
            OutlinedButton(onClick = { expanded = true }) {
                Text(
                    text = selectedIndex?.let { headers.getOrNull(it) } ?: "Not Mapped",
                    style = MaterialTheme.typography.labelSmall
                )
            }
            DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                DropdownMenuItem(
                    text = { Text("Not Mapped") },
                    onClick = {
                        onSelect(null)
                        expanded = false
                    }
                )
                headers.forEachIndexed { idx, header ->
                    DropdownMenuItem(
                        text = { Text("${idx + 1}. $header") },
                        onClick = {
                            onSelect(idx)
                            expanded = false
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun SummaryBadge(text: String, bg: Color, fg: Color) {
    Surface(color = bg, shape = RoundedCornerShape(8.dp)) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            color = fg,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
        )
    }
}

private fun resolveFileName(context: android.content.Context, uri: Uri): String {
    context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
        val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
        if (nameIdx >= 0 && cursor.moveToFirst()) {
            val name = cursor.getString(nameIdx)
            if (!name.isNullOrBlank()) return name
        }
    }
    return uri.lastPathSegment?.substringAfterLast('/') ?: "import_targets.xlsx"
}
