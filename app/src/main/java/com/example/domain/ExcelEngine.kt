package com.example.domain

import android.content.Context
import android.net.Uri
import android.util.Xml
import com.example.data.model.Department
import com.example.data.model.Employee
import com.example.data.model.EmployeeCategories
import com.example.data.model.ProductionTarget
import com.example.data.model.SalesTarget
import com.example.data.model.WorkTask
import org.xmlpull.v1.XmlPullParser
import java.io.BufferedReader
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.InputStream
import java.io.InputStreamReader
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

data class ParsedSpreadsheet(
    val fileName: String,
    val headers: List<String>,
    val rows: List<List<String>>
)

enum class ExcelTargetField(val displayName: String, val required: Boolean) {
    EMPLOYEE_ID("Employee ID", true),
    EMPLOYEE_NAME("Employee Name", false),
    DEPARTMENT("Department", false),
    TARGET_TYPE("Target Type", true),
    TARGET_QUANTITY("Target Quantity", false),
    TARGET_AMOUNT("Target Amount", false),
    START_DATE("Start Date", true),
    END_DATE("End Date", true),
    PRODUCT_NAME("Product Name", false),
    PRODUCT_CODE("Product Code", false),
    CUSTOMER_NAME("Customer Name", false),
    TASK_TITLE("Task Title", false),
    PRIORITY("Priority", false),
    SHIFT("Shift", false)
}

data class ValidatedImportRow(
    val rowNumber: Int,
    val employeeId: String,
    val employeeName: String,
    val departmentName: String,
    val targetType: String, // SALES, PRODUCTION, TASK
    val targetQuantity: Double,
    val targetAmount: Double,
    val startDateMillis: Long,
    val endDateMillis: Long,
    val productName: String,
    val productCode: String,
    val customerName: String,
    val taskTitle: String,
    val priority: String,
    val shift: String,
    val errors: List<String>,
    val duplicateTargetId: String? = null,
    val resolvedEmployee: Employee? = null
) {
    val isValid: Boolean get() = errors.isEmpty()
    val isDuplicate: Boolean get() = duplicateTargetId != null
}

data class ValidatedEmployeeCsvRow(
    val rowNumber: Int,
    val employee: Employee,
    val existingDocumentId: String? = null,
    val existingUid: String = "",
    val errors: List<String> = emptyList()
) {
    val isValid: Boolean get() = errors.isEmpty()
    val isDuplicate: Boolean get() = existingDocumentId != null
}

object ExcelEngine {

    private val dateFormats = listOf(
        SimpleDateFormat("dd-MM-yyyy", Locale.US).apply { isLenient = false },
        SimpleDateFormat("yyyy-MM-dd", Locale.US).apply { isLenient = false },
        SimpleDateFormat("dd/MM/yyyy", Locale.US).apply { isLenient = false },
        SimpleDateFormat("MM/dd/yyyy", Locale.US).apply { isLenient = false }
    )

    fun parseSpreadsheet(context: Context, uri: Uri, fileName: String): Result<ParsedSpreadsheet> {
        return try {
            val lower = fileName.lowercase(Locale.US)
            context.contentResolver.openInputStream(uri)?.use { stream ->
                if (lower.endsWith(".csv") || lower.endsWith(".tsv")) {
                    val rows = parseCsv(stream, if (lower.endsWith(".tsv")) '\t' else ',')
                    val headers = rows.firstOrNull().orEmpty()
                    val dataRows = if (rows.size > 1) rows.drop(1) else emptyList()
                    Result.success(ParsedSpreadsheet(fileName, headers, dataRows))
                } else if (lower.endsWith(".xlsx")) {
                    val rows = parseXlsx(stream)
                    val headers = rows.firstOrNull().orEmpty()
                    val dataRows = if (rows.size > 1) rows.drop(1) else emptyList()
                    Result.success(ParsedSpreadsheet(fileName, headers, dataRows))
                } else if (lower.endsWith(".xls")) {
                    // Check if it's actually CSV/XML disguised or binary OLE2
                    val bytes = stream.readBytes()
                    if (bytes.size >= 4 && bytes[0] == 0x50.toByte() && bytes[1] == 0x4B.toByte()) {
                        val rows = parseXlsx(bytes.inputStream())
                        val headers = rows.firstOrNull().orEmpty()
                        val dataRows = if (rows.size > 1) rows.drop(1) else emptyList()
                        Result.success(ParsedSpreadsheet(fileName, headers, dataRows))
                    } else {
                        Result.failure(IllegalArgumentException("Legacy binary .xls requires saving as .xlsx or .csv in Excel before upload."))
                    }
                } else {
                    Result.failure(IllegalArgumentException("Unsupported file format. Please select an .xlsx or .csv file."))
                }
            } ?: Result.failure(IllegalStateException("Could not open selected file"))
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun autoMapColumns(headers: List<String>): Map<ExcelTargetField, Int> {
        val map = mutableMapOf<ExcelTargetField, Int>()
        headers.forEachIndexed { idx, rawHeader ->
            val h = rawHeader.trim().lowercase(Locale.US)
            when {
                h.contains("employee id") || h == "emp id" || h == "id" || h == "code" -> map.putIfAbsent(ExcelTargetField.EMPLOYEE_ID, idx)
                h.contains("employee name") || h == "name" || h == "staff name" -> map.putIfAbsent(ExcelTargetField.EMPLOYEE_NAME, idx)
                h.contains("department") || h == "dept" -> map.putIfAbsent(ExcelTargetField.DEPARTMENT, idx)
                h.contains("target type") || h == "type" -> map.putIfAbsent(ExcelTargetField.TARGET_TYPE, idx)
                h.contains("quantity") || h == "qty" -> map.putIfAbsent(ExcelTargetField.TARGET_QUANTITY, idx)
                h.contains("amount") || h.contains("sales target") || h.contains("value") -> map.putIfAbsent(ExcelTargetField.TARGET_AMOUNT, idx)
                h.contains("start date") || h == "start" -> map.putIfAbsent(ExcelTargetField.START_DATE, idx)
                h.contains("end date") || h.contains("deadline") || h == "end" -> map.putIfAbsent(ExcelTargetField.END_DATE, idx)
                h.contains("product name") || h == "product" -> map.putIfAbsent(ExcelTargetField.PRODUCT_NAME, idx)
                h.contains("product code") || h == "sku" -> map.putIfAbsent(ExcelTargetField.PRODUCT_CODE, idx)
                h.contains("customer") || h == "client" -> map.putIfAbsent(ExcelTargetField.CUSTOMER_NAME, idx)
                h.contains("task title") || h == "task" || h == "title" -> map.putIfAbsent(ExcelTargetField.TASK_TITLE, idx)
                h.contains("priority") -> map.putIfAbsent(ExcelTargetField.PRIORITY, idx)
                h.contains("shift") -> map.putIfAbsent(ExcelTargetField.SHIFT, idx)
            }
        }
        return map
    }

    fun validateRows(
        rows: List<List<String>>,
        mapping: Map<ExcelTargetField, Int>,
        employees: List<Employee>,
        existingSales: List<SalesTarget>,
        existingProduction: List<ProductionTarget>,
        existingTasks: List<WorkTask>
    ): List<ValidatedImportRow> {
        return rows.mapIndexedNotNull { index, row ->
            if (row.all { it.isBlank() }) return@mapIndexedNotNull null
            fun cell(field: ExcelTargetField): String {
                val idx = mapping[field] ?: return ""
                return row.getOrNull(idx)?.trim() ?: ""
            }

            val errors = mutableListOf<String>()
            val empId = cell(ExcelTargetField.EMPLOYEE_ID)
            val emp = employees.firstOrNull { it.employeeCode.equals(empId, ignoreCase = true) }
            if (empId.isBlank()) {
                errors.add("Missing Employee ID")
            } else if (emp == null) {
                errors.add("Employee ID '$empId' not found in Employee Master")
            }

            val rawType = cell(ExcelTargetField.TARGET_TYPE).uppercase(Locale.US)
            val targetType = when {
                rawType.contains("SALE") -> "SALES"
                rawType.contains("PROD") -> "PRODUCTION"
                rawType.contains("TASK") -> "TASK"
                else -> {
                    errors.add("Invalid Target Type '${cell(ExcelTargetField.TARGET_TYPE)}' (use Sales, Production, or Task)")
                    "SALES"
                }
            }

            val qtyStr = cell(ExcelTargetField.TARGET_QUANTITY).replace(",", "")
            val amtStr = cell(ExcelTargetField.TARGET_AMOUNT).replace(",", "").replace("₹", "")
            val qty = qtyStr.toDoubleOrNull() ?: if (qtyStr.isBlank()) 0.0 else {
                errors.add("Invalid Target Quantity '$qtyStr'")
                0.0
            }
            val amt = amtStr.toDoubleOrNull() ?: if (amtStr.isBlank()) 0.0 else {
                errors.add("Invalid Target Amount '$amtStr'")
                0.0
            }
            if (qty < 0.0 || amt < 0.0) errors.add("Negative target values not allowed")
            if (targetType == "SALES" && qty <= 0.0 && amt <= 0.0) {
                errors.add("Sales target requires Target Amount or Quantity > 0")
            }
            if (targetType == "PRODUCTION" && qty <= 0.0) {
                errors.add("Production target requires Target Quantity > 0")
            }

            val startStr = cell(ExcelTargetField.START_DATE)
            val endStr = cell(ExcelTargetField.END_DATE)
            val startMillis = parseDateMillis(startStr) ?: run {
                errors.add("Invalid Start Date '$startStr' (use dd-MM-yyyy)")
                0L
            }
            val endMillis = parseDateMillis(endStr) ?: run {
                errors.add("Invalid End Date '$endStr' (use dd-MM-yyyy)")
                0L
            }
            if (startMillis > 0L && endMillis > 0L && endMillis < startMillis) {
                errors.add("End Date must be on or after Start Date")
            }

            val productName = cell(ExcelTargetField.PRODUCT_NAME).ifBlank { if (targetType == "PRODUCTION") "Industrial Unit" else "" }
            val productCode = cell(ExcelTargetField.PRODUCT_CODE).ifBlank { if (targetType == "PRODUCTION") "NI-PROD" else "" }
            val customerName = cell(ExcelTargetField.CUSTOMER_NAME)
            val taskTitle = cell(ExcelTargetField.TASK_TITLE).ifBlank { if (targetType == "TASK") "Assigned Operational Task" else "" }
            val priority = cell(ExcelTargetField.PRIORITY).uppercase(Locale.US).takeIf { it in listOf("LOW", "MEDIUM", "HIGH", "URGENT") } ?: "MEDIUM"
            val shift = cell(ExcelTargetField.SHIFT).uppercase(Locale.US).takeIf { it in listOf("DAY", "NIGHT", "GENERAL") } ?: "DAY"

            val duplicateId: String? = when (targetType) {
                "SALES" -> existingSales.firstOrNull {
                    it.employeeId.equals(empId, ignoreCase = true) &&
                        it.startDate == startMillis &&
                        it.endDate == endMillis
                }?.id
                "PRODUCTION" -> existingProduction.firstOrNull {
                    it.employeeId.equals(empId, ignoreCase = true) &&
                        it.startDate == startMillis &&
                        it.endDate == endMillis &&
                        it.productName.equals(productName, ignoreCase = true)
                }?.id
                else -> existingTasks.firstOrNull {
                    it.assignedEmployeeId.equals(empId, ignoreCase = true) &&
                        it.title.equals(taskTitle, ignoreCase = true) &&
                        it.deadline == endMillis
                }?.id
            }

            ValidatedImportRow(
                rowNumber = index + 2,
                employeeId = empId,
                employeeName = cell(ExcelTargetField.EMPLOYEE_NAME).ifBlank { emp?.name ?: "" },
                departmentName = cell(ExcelTargetField.DEPARTMENT).ifBlank { emp?.departmentName ?: "" },
                targetType = targetType,
                targetQuantity = qty,
                targetAmount = amt,
                startDateMillis = startMillis,
                endDateMillis = endMillis,
                productName = productName,
                productCode = productCode,
                customerName = customerName,
                taskTitle = taskTitle,
                priority = priority,
                shift = shift,
                errors = errors,
                duplicateTargetId = duplicateId,
                resolvedEmployee = emp
            )
        }
    }

    fun parseDateMillis(raw: String): Long? {
        val trimmed = raw.trim()
        if (trimmed.isBlank()) return null
        // Check Excel serial date number (e.g. 46357)
        trimmed.toDoubleOrNull()?.let { serial ->
            if (serial > 20000 && serial < 90000) {
                val cal = Calendar.getInstance().apply {
                    set(1899, Calendar.DECEMBER, 30, 0, 0, 0)
                    set(Calendar.MILLISECOND, 0)
                    add(Calendar.DAY_OF_YEAR, serial.toInt())
                }
                return cal.timeInMillis
            }
        }
        for (fmt in dateFormats) {
            try {
                val date = fmt.parse(trimmed)
                if (date != null) return date.time
            } catch (_: Exception) {
            }
        }
        return null
    }

    fun parseCsv(inputStream: InputStream, delimiter: Char = ','): List<List<String>> {
        val result = mutableListOf<List<String>>()
        BufferedReader(InputStreamReader(inputStream, Charsets.UTF_8)).use { reader ->
            var line: String?
            var isFirstLine = true
            while (reader.readLine().also { line = it } != null) {
                var l = line ?: continue
                if (isFirstLine) {
                    l = l.removePrefix("\uFEFF")
                    isFirstLine = false
                }
                if (l.isBlank()) continue
                val cells = mutableListOf<String>()
                val sb = StringBuilder()
                var inQuotes = false
                var i = 0
                while (i < l.length) {
                    val c = l[i]
                    when {
                        c == '"' -> {
                            if (inQuotes && i + 1 < l.length && l[i + 1] == '"') {
                                sb.append('"')
                                i++
                            } else {
                                inQuotes = !inQuotes
                            }
                        }
                        c == delimiter && !inQuotes -> {
                            cells.add(sb.toString().trim())
                            sb.clear()
                        }
                        else -> sb.append(c)
                    }
                    i++
                }
                cells.add(sb.toString().trim())
                result.add(cells)
            }
        }
        return result
    }

    fun parseXlsx(inputStream: InputStream): List<List<String>> {
        val entries = mutableMapOf<String, ByteArray>()
        ZipInputStream(inputStream).use { zis ->
            var entry: ZipEntry? = zis.nextEntry
            while (entry != null) {
                if (!entry.isDirectory) {
                    entries[entry.name] = zis.readBytes()
                }
                entry = zis.nextEntry
            }
        }
        val sharedStrings = entries["xl/sharedStrings.xml"]?.let { parseSharedStrings(it) } ?: emptyList()
        val sheetEntry = entries.entries.firstOrNull {
            it.key.startsWith("xl/worksheets/sheet") && it.key.endsWith(".xml")
        }?.value ?: throw IllegalArgumentException("No worksheet found inside .xlsx archive")
        return parseSheetXml(sheetEntry, sharedStrings)
    }

    private fun parseSharedStrings(xmlBytes: ByteArray): List<String> {
        val list = mutableListOf<String>()
        val parser = Xml.newPullParser()
        parser.setInput(xmlBytes.inputStream(), "UTF-8")
        var inSi = false
        var inT = false
        val current = StringBuilder()
        var event = parser.eventType
        while (event != XmlPullParser.END_DOCUMENT) {
            when (event) {
                XmlPullParser.START_TAG -> {
                    when (parser.name) {
                        "si" -> {
                            inSi = true
                            current.clear()
                        }
                        "t" -> if (inSi) inT = true
                    }
                }
                XmlPullParser.TEXT -> if (inSi && inT) current.append(parser.text)
                XmlPullParser.END_TAG -> {
                    when (parser.name) {
                        "t" -> inT = false
                        "si" -> {
                            inSi = false
                            list.add(current.toString())
                        }
                    }
                }
            }
            event = parser.next()
        }
        return list
    }

    private fun parseSheetXml(xmlBytes: ByteArray, sharedStrings: List<String>): List<List<String>> {
        val rows = mutableListOf<List<String>>()
        val parser = Xml.newPullParser()
        parser.setInput(xmlBytes.inputStream(), "UTF-8")
        var currentRow = mutableMapOf<Int, String>()
        var currentCellCol = 0
        var currentCellType = ""
        var inValue = false
        var inInlineText = false
        val valueBuilder = StringBuilder()

        var event = parser.eventType
        while (event != XmlPullParser.END_DOCUMENT) {
            when (event) {
                XmlPullParser.START_TAG -> {
                    when (parser.name) {
                        "row" -> currentRow = mutableMapOf()
                        "c" -> {
                            val ref = parser.getAttributeValue(null, "r") ?: ""
                            currentCellCol = columnIndexFromRef(ref).takeIf { it >= 0 } ?: currentRow.size
                            currentCellType = parser.getAttributeValue(null, "t") ?: ""
                            valueBuilder.clear()
                        }
                        "v" -> inValue = true
                        "t" -> inInlineText = true
                    }
                }
                XmlPullParser.TEXT -> {
                    if (inValue || inInlineText) valueBuilder.append(parser.text)
                }
                XmlPullParser.END_TAG -> {
                    when (parser.name) {
                        "v" -> inValue = false
                        "t" -> inInlineText = false
                        "c" -> {
                            val raw = valueBuilder.toString()
                            val resolved = when (currentCellType) {
                                "s" -> raw.toIntOrNull()?.let { sharedStrings.getOrNull(it) } ?: ""
                                "b" -> if (raw == "1") "TRUE" else "FALSE"
                                else -> raw
                            }
                            currentRow[currentCellCol] = resolved
                        }
                        "row" -> {
                            if (currentRow.isNotEmpty()) {
                                val maxCol = currentRow.keys.maxOrNull() ?: 0
                                val list = (0..maxCol).map { currentRow[it] ?: "" }
                                rows.add(list)
                            }
                        }
                    }
                }
            }
            event = parser.next()
        }
        return rows
    }

    private fun columnIndexFromRef(ref: String): Int {
        val letters = ref.takeWhile { it.isLetter() }.uppercase(Locale.US)
        if (letters.isEmpty()) return -1
        var index = 0
        for (ch in letters) {
            index = index * 26 + (ch - 'A' + 1)
        }
        return index - 1
    }

    private fun columnRef(colIndex: Int): String {
        var idx = colIndex + 1
        val sb = StringBuilder()
        while (idx > 0) {
            val rem = (idx - 1) % 26
            sb.append(('A'.code + rem).toChar())
            idx = (idx - 1) / 26
        }
        return sb.reverse().toString()
    }

    fun writeXlsxFile(file: File, sheetTitle: String, headers: List<String>, rows: List<List<String>>): File {
        val bytes = buildXlsxBytes(sheetTitle, listOf(headers) + rows)
        file.parentFile?.mkdirs()
        file.writeBytes(bytes)
        return file
    }

    fun buildTemplateRows(type: String): Pair<List<String>, List<List<String>>> {
        return when (type.uppercase(Locale.US)) {
            "SALES" -> listOf("Employee ID", "Employee Name", "Department", "Target Type", "Target Quantity", "Target Amount", "Start Date", "End Date", "Customer Name", "Product Name") to listOf(
                listOf("NI001", "Amit Kumar", "Sales", "Sales", "100", "500000", "01-12-2026", "31-12-2026", "Apex Motors", "Hydraulic Valves"),
                listOf("NI004", "Neha Verma", "Sales", "Sales", "80", "350000", "01-12-2026", "31-12-2026", "Bharat Steel", "Industrial Couplings")
            )
            "PRODUCTION" -> listOf("Employee ID", "Employee Name", "Department", "Target Type", "Target Quantity", "Target Amount", "Start Date", "End Date", "Product Name", "Product Code", "Shift") to listOf(
                listOf("NI002", "Rajesh Kumar", "Production", "Production", "10000", "0", "01-12-2026", "31-12-2026", "Precision Flange M12", "PF-M12", "DAY"),
                listOf("NI003", "Sunil Sharma", "Production", "Production", "8000", "0", "01-12-2026", "31-12-2026", "Steel Shaft 40mm", "SS-040", "NIGHT")
            )
            else -> listOf("Employee ID", "Employee Name", "Department", "Target Type", "Task Title", "Priority", "Start Date", "End Date") to listOf(
                listOf("NI005", "Suresh Patel", "Quality Control", "Task", "ISO Batch Tensile Inspection", "HIGH", "01-12-2026", "15-12-2026"),
                listOf("NI006", "Deepak Singh", "Maintenance", "Task", "CNC Press Preventive Calibration", "URGENT", "01-12-2026", "10-12-2026")
            )
        }
    }

    fun buildXlsxBytes(sheetName: String, allRows: List<List<String>>): ByteArray {
        val baos = ByteArrayOutputStream()
        ZipOutputStream(baos).use { zos ->
            fun addEntry(name: String, content: String) {
                zos.putNextEntry(ZipEntry(name))
                zos.write(content.toByteArray(Charsets.UTF_8))
                zos.closeEntry()
            }

            addEntry(
                "[Content_Types].xml",
                """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">
  <Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/>
  <Default Extension="xml" ContentType="application/xml"/>
  <Override PartName="/xl/workbook.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml"/>
  <Override PartName="/xl/worksheets/sheet1.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml"/>
  <Override PartName="/xl/styles.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.styles+xml"/>
</Types>"""
            )

            addEntry(
                "_rels/.rels",
                """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
  <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="xl/workbook.xml"/>
</Relationships>"""
            )

            val safeSheetName = escapeXml(sheetName.take(31).ifBlank { "Report" })
            addEntry(
                "xl/workbook.xml",
                """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<workbook xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships">
  <sheets>
    <sheet name="$safeSheetName" sheetId="1" r:id="rId1"/>
  </sheets>
</workbook>"""
            )

            addEntry(
                "xl/_rels/workbook.xml.rels",
                """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
  <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet" Target="worksheets/sheet1.xml"/>
  <Relationship Id="rId2" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/styles" Target="styles.xml"/>
</Relationships>"""
            )

            addEntry(
                "xl/styles.xml",
                """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<styleSheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main">
  <fonts count="2">
    <font><sz val="11"/><name val="Calibri"/></font>
    <font><b/><sz val="11"/><color rgb="FFFFFFFF"/><name val="Calibri"/></font>
  </fonts>
  <fills count="3">
    <fill><patternFill patternType="none"/></fill>
    <fill><patternFill patternType="gray125"/></fill>
    <fill><patternFill patternType="solid"><fgColor rgb="FFD0111A"/></patternFill></fill>
  </fills>
  <borders count="1"><border><left/><right/><top/><bottom/><diagonal/></border></borders>
  <cellStyleXfs count="1"><xf numFmtId="0" fontId="0" fillId="0" borderId="0"/></cellStyleXfs>
  <cellXfs count="2">
    <xf numFmtId="0" fontId="0" fillId="0" borderId="0" xfId="0"/>
    <xf numFmtId="0" fontId="1" fillId="2" borderId="0" xfId="0" applyFont="1" applyFill="1"/>
  </cellXfs>
</styleSheet>"""
            )

            val sheetXml = StringBuilder()
            sheetXml.append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
            sheetXml.append("""<worksheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main"><sheetData>""")
            allRows.forEachIndexed { rIdx, row ->
                val rowNum = rIdx + 1
                sheetXml.append("""<row r="$rowNum">""")
                row.forEachIndexed { cIdx, cellVal ->
                    val ref = "${columnRef(cIdx)}$rowNum"
                    val styleAttr = if (rIdx == 0) """ s="1"""" else ""
                    val num = cellVal.toDoubleOrNull()
                    if (rIdx > 0 && num != null && (!cellVal.startsWith("0") || cellVal == "0")) {
                        sheetXml.append("""<c r="$ref"$styleAttr><v>$cellVal</v></c>""")
                    } else {
                        sheetXml.append("""<c r="$ref" t="inlineStr"$styleAttr><is><t>${escapeXml(cellVal)}</t></is></c>""")
                    }
                }
                sheetXml.append("</row>")
            }
            sheetXml.append("</sheetData></worksheet>")
            addEntry("xl/worksheets/sheet1.xml", sheetXml.toString())
        }
        return baos.toByteArray()
    }

    fun parseEmployeeCsv(
        context: Context,
        uri: Uri,
        fileName: String,
        departments: List<Department>,
        existingEmployees: List<Employee>,
        demoData: Boolean
    ): Result<List<ValidatedEmployeeCsvRow>> {
        return try {
            val lower = fileName.lowercase(Locale.US)
            if (!lower.endsWith(".csv") && !lower.endsWith(".tsv") && !lower.endsWith(".txt")) {
                return Result.failure(IllegalArgumentException("Please select a .csv file."))
            }
            val matrix = context.contentResolver.openInputStream(uri)?.use { stream ->
                parseCsv(stream, if (lower.endsWith(".tsv")) '\t' else ',')
            } ?: return Result.failure(IllegalStateException("Could not open selected CSV file"))

            if (matrix.size < 2) {
                return Result.failure(IllegalArgumentException("CSV must contain a header row and at least one employee row."))
            }
            validateEmployeeCsvRows(
                headers = matrix.first(),
                rows = matrix.drop(1),
                departments = departments,
                existingEmployees = existingEmployees,
                demoData = demoData
            )
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun validateEmployeeCsvRows(
        headers: List<String>,
        rows: List<List<String>>,
        departments: List<Department>,
        existingEmployees: List<Employee>,
        demoData: Boolean
    ): Result<List<ValidatedEmployeeCsvRow>> {
        var codeIdx = -1
        var nameIdx = -1
        var emailIdx = -1
        var mobileIdx = -1
        var deptIdx = -1
        var desigIdx = -1
        var catIdx = -1
        var mgrIdx = -1
        var dojIdx = -1
        var roleIdx = -1
        var statusIdx = -1

        headers.forEachIndexed { idx, raw ->
            val h = raw.trim().lowercase(Locale.US).replace(Regex("[\\s_]+"), " ")
            when {
                codeIdx == -1 && (h in listOf("employee code", "employee id", "emp id", "emp code", "code", "id")) -> codeIdx = idx
                nameIdx == -1 && (h in listOf("name", "full name", "employee name", "staff name")) -> nameIdx = idx
                emailIdx == -1 && (h in listOf("email", "email address", "google email", "login id")) -> emailIdx = idx
                mobileIdx == -1 && (h in listOf("mobile", "mobile number", "phone", "phone number", "contact")) -> mobileIdx = idx
                deptIdx == -1 && (h in listOf("department", "department name", "dept", "department id")) -> deptIdx = idx
                desigIdx == -1 && (h in listOf("designation", "title", "job title")) -> desigIdx = idx
                catIdx == -1 && (h in listOf("category", "staff category")) -> catIdx = idx
                mgrIdx == -1 && (h in listOf("reporting manager", "reporting manager name", "manager", "supervisor")) -> mgrIdx = idx
                dojIdx == -1 && (h in listOf("date of joining", "joining date", "doj")) -> dojIdx = idx
                roleIdx == -1 && (h in listOf("role", "access role")) -> roleIdx = idx
                statusIdx == -1 && (h in listOf("status", "account status")) -> statusIdx = idx
            }
        }

        if (codeIdx == -1 || nameIdx == -1 || emailIdx == -1) {
            return Result.failure(
                IllegalArgumentException("CSV headers must include Employee Code, Name, and Email columns.")
            )
        }

        val fallbackDepts = departments.ifEmpty {
            listOf(
                Department(id = "sales", code = "SLS", name = "Sales"),
                Department(id = "production", code = "PRD", name = "Production"),
                Department(id = "quality", code = "QAC", name = "Quality Control"),
                Department(id = "maintenance", code = "MNT", name = "Maintenance"),
                Department(id = "warehouse", code = "WHS", name = "Warehouse"),
                Department(id = "dispatch", code = "DSP", name = "Dispatch"),
                Department(id = "admin", code = "ADM", name = "Administration")
            )
        }

        val seenCodes = mutableSetOf<String>()
        val seenEmails = mutableSetOf<String>()

        val validated = rows.mapIndexedNotNull { index, cols ->
            if (cols.all { it.isBlank() }) return@mapIndexedNotNull null
            fun cell(i: Int): String = if (i >= 0) cols.getOrNull(i)?.trim().orEmpty() else ""

            val errors = mutableListOf<String>()
            val code = cell(codeIdx)
            val name = cell(nameIdx)
            val email = cell(emailIdx)
            val mobile = cell(mobileIdx).take(30)
            val rawDept = cell(deptIdx)
            val designation = cell(desigIdx).ifBlank { "Staff Member" }.take(120)
            val rawCat = cell(catIdx)
            val category = (EmployeeCategories.defaultCategories.firstOrNull {
                it.equals(rawCat, ignoreCase = true)
            } ?: rawCat.ifBlank { "Other" }).take(80)
            val manager = cell(mgrIdx).ifBlank { "HQ" }.take(120)
            val rawDoj = cell(dojIdx)
            val doj = when {
                rawDoj.isBlank() -> PerformanceCalculator.todayIso()
                Regex("^\\d{4}-\\d{2}-\\d{2}$").matches(rawDoj) -> rawDoj
                else -> parseDateMillis(rawDoj)?.let { PerformanceCalculator.formatIsoDate(it) } ?: rawDoj.take(40)
            }

            val rawRole = cell(roleIdx).uppercase(Locale.US).replace(Regex("[\\s/\\-]+"), "_")
            val role = when (rawRole) {
                "SUPER_ADMIN", "SUPERADMIN", "ADMIN" -> "SUPER_ADMIN"
                "DEPARTMENT_ADMIN", "DEPT_ADMIN", "SUPERVISOR", "DEPARTMENT_SUPERVISOR" -> "DEPARTMENT_ADMIN"
                "", "EMPLOYEE", "STAFF", "EMPLOYEE_STAFF" -> "EMPLOYEE"
                else -> {
                    errors.add("Invalid Role '${cell(roleIdx)}'")
                    "EMPLOYEE"
                }
            }

            val rawStatus = cell(statusIdx).uppercase(Locale.US)
            val status = when (rawStatus) {
                "", "ACTIVE" -> "ACTIVE"
                "INACTIVE", "DISABLED" -> "INACTIVE"
                else -> {
                    errors.add("Invalid Status '${cell(statusIdx)}'")
                    "ACTIVE"
                }
            }

            if (code.length !in 2..40) errors.add("Employee Code must be 2-40 chars")
            if (name.length !in 2..120) errors.add("Name must be 2-120 chars")
            if (!email.contains("@") || email.length !in 3..200) errors.add("Valid Email required")

            val codeKey = code.lowercase(Locale.US)
            val emailKey = email.lowercase(Locale.US)
            if (codeKey.isNotEmpty() && !seenCodes.add(codeKey)) {
                errors.add("Duplicate Employee Code '$code' in CSV")
            }
            if (emailKey.isNotEmpty() && !seenEmails.add(emailKey)) {
                errors.add("Duplicate Email '$email' in CSV")
            }

            val deptMatch = if (rawDept.isBlank()) {
                Department(id = "admin", code = "ADM", name = "Administration")
            } else {
                fallbackDepts.firstOrNull {
                    it.id.equals(rawDept, ignoreCase = true) ||
                        it.code.equals(rawDept, ignoreCase = true) ||
                        it.name.equals(rawDept, ignoreCase = true)
                } ?: Department(
                    id = rawDept.lowercase(Locale.US).replace(Regex("[^a-z0-9_\\-]"), "_").trim('_').ifBlank { "general" }.take(64),
                    code = rawDept.take(8).uppercase(Locale.US),
                    name = rawDept.take(120)
                )
            }

            val existing = existingEmployees.firstOrNull {
                (codeKey.isNotEmpty() && it.employeeCode.trim().equals(code, ignoreCase = true)) ||
                    (emailKey.isNotEmpty() && it.email.trim().equals(email, ignoreCase = true))
            }

            ValidatedEmployeeCsvRow(
                rowNumber = index + 2,
                employee = Employee(
                    id = existing?.id ?: "",
                    employeeCode = code,
                    uid = existing?.uid ?: "",
                    name = name,
                    mobileNumber = mobile,
                    email = email,
                    departmentId = deptMatch.id,
                    departmentName = deptMatch.name,
                    designation = designation,
                    category = category,
                    reportingManagerId = existing?.reportingManagerId ?: "",
                    reportingManagerName = manager,
                    dateOfJoining = doj,
                    loginId = email,
                    role = role,
                    accountStatus = status,
                    demoData = demoData
                ),
                existingDocumentId = existing?.id?.takeIf { it.isNotBlank() },
                existingUid = existing?.uid ?: "",
                errors = errors
            )
        }

        return Result.success(validated)
    }

    fun buildEmployeeCsvTemplate(): String = listOf(
        "Employee Code,Name,Email,Mobile Number,Department,Designation,Category,Reporting Manager,Date of Joining,Role,Account Status",
        "NI201,Aarav Sharma,aarav.sharma@nationalindustries.in,+91 9876543210,Sales,Senior Sales Executive,Sales Staff,Vikram Mehta,2026-01-15,EMPLOYEE,ACTIVE",
        "NI202,Priya Nair,priya.nair@nationalindustries.in,+91 9811122233,Production,Production Supervisor,Production Staff,Vikram Mehta,2025-11-01,DEPARTMENT_ADMIN,ACTIVE"
    ).joinToString("\n")

    private fun escapeXml(input: String): String = input
        .replace("&", "&amp;")
        .replace("<", "&lt;")
        .replace(">", "&gt;")
        .replace("\"", "&quot;")
        .replace("'", "&apos;")
}
