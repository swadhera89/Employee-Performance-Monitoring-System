package com.example.ui.screens

import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Sort
import androidx.compose.material.icons.filled.Business
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import com.example.data.model.AccountStatus
import com.example.data.model.Department
import com.example.data.model.Employee
import com.example.data.model.EmployeeCategories
import com.example.data.model.ExcelImportRecord
import com.example.data.model.UserRole
import com.example.domain.ExcelEngine
import com.example.domain.PerformanceCalculator
import com.example.domain.ValidatedEmployeeCsvRow
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.GlobalSearchField
import com.example.ui.components.StatusPill
import com.example.ui.theme.NiBorder
import com.example.ui.theme.NiDangerRed
import com.example.ui.theme.NiRedPrimary
import com.example.ui.theme.NiSuccessGreen
import com.example.ui.theme.NiTealAccent
import com.example.ui.theme.NiWarningOrange
import com.example.ui.viewmodel.MainDashboardData

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EmployeesScreen(
    data: MainDashboardData,
    onSaveEmployee: (Employee, Boolean) -> Unit,
    onDeleteEmployee: (String) -> Unit,
    onCreateDepartment: (String, String, String) -> Unit,
    onUpdateDepartment: (Department) -> Unit = {},
    onDeleteDepartment: (String) -> Unit = {},
    onCommitEmployeeCsvImport: (String, List<ValidatedEmployeeCsvRow>, Boolean, (ExcelImportRecord) -> Unit) -> Unit = { _, _, _, _ -> },
    onShowMessage: (String) -> Unit = {}
) {
    val isSuperAdmin = data.account.roleEnum() == UserRole.SUPER_ADMIN
    var searchQuery by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf("ALL") }
    var selectedDeptId by remember { mutableStateOf("ALL") }
    var sortBy by remember { mutableStateOf("CODE") } // CODE, NAME, DEPT
    var showSortMenu by remember { mutableStateOf(false) }

    var editingEmployee by remember { mutableStateOf<Employee?>(null) }
    var showAddDialog by remember { mutableStateOf(false) }
    var showCsvImportDialog by remember { mutableStateOf(false) }
    var showDeptDialog by remember { mutableStateOf(false) }
    var showManageDeptsDialog by remember { mutableStateOf(false) }
    var editingDepartment by remember { mutableStateOf<Department?>(null) }
    var inspectingEmployee by remember { mutableStateOf<Employee?>(null) }

    val customCategories = remember(data.employees) {
        (EmployeeCategories.defaultCategories + data.employees.map { it.category })
            .filter { it.isNotBlank() }
            .distinct()
    }

    val displayed = remember(data.employees, searchQuery, selectedCategory, selectedDeptId, sortBy) {
        val q = searchQuery.trim().lowercase()
        val filtered = data.employees.filter { emp ->
            (selectedCategory == "ALL" || emp.category == selectedCategory) &&
                (selectedDeptId == "ALL" || emp.departmentId == selectedDeptId) &&
                (q.isEmpty() || emp.name.lowercase().contains(q) || emp.employeeCode.lowercase().contains(q) || emp.designation.lowercase().contains(q) || emp.email.lowercase().contains(q))
        }
        when (sortBy) {
            "NAME" -> filtered.sortedBy { it.name }
            "DEPT" -> filtered.sortedBy { it.departmentName }
            else -> filtered.sortedBy { it.employeeCode }
        }
    }

    Scaffold(
        floatingActionButton = {
            if (isSuperAdmin) {
                FloatingActionButton(
                    onClick = { showAddDialog = true },
                    containerColor = NiRedPrimary,
                    contentColor = Color.White,
                    modifier = Modifier.testTag("add_employee_fab")
                ) {
                    Icon(Icons.Filled.PersonAdd, contentDescription = "Add Employee")
                }
            }
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text("Employee Directory", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                        Text("${displayed.size} staff records", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                        if (isSuperAdmin) {
                            OutlinedButton(
                                onClick = { showCsvImportDialog = true },
                                modifier = Modifier.testTag("import_employees_csv_button"),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                            ) {
                                Icon(Icons.Filled.CloudUpload, contentDescription = null, modifier = Modifier.padding(end = 4.dp))
                                Text("CSV")
                            }
                            OutlinedButton(
                                onClick = { showManageDeptsDialog = true },
                                modifier = Modifier.testTag("manage_depts_button"),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                            ) {
                                Icon(Icons.Filled.Business, contentDescription = null, modifier = Modifier.padding(end = 4.dp))
                                Text("Depts (${data.departments.size})")
                            }
                        }
                        Box {
                            IconButton(onClick = { showSortMenu = true }) {
                                Icon(Icons.AutoMirrored.Filled.Sort, contentDescription = "Sort employees")
                            }
                            DropdownMenu(expanded = showSortMenu, onDismissRequest = { showSortMenu = false }) {
                                DropdownMenuItem(text = { Text("Sort by Employee ID") }, onClick = { sortBy = "CODE"; showSortMenu = false })
                                DropdownMenuItem(text = { Text("Sort by Name") }, onClick = { sortBy = "NAME"; showSortMenu = false })
                                DropdownMenuItem(text = { Text("Sort by Department") }, onClick = { sortBy = "DEPT"; showSortMenu = false })
                            }
                        }
                    }
                }
            }

            item {
                GlobalSearchField(
                    query = searchQuery,
                    onQueryChange = { searchQuery = it },
                    placeholder = "Search employee ID, name, designation, email..."
                )
            }

            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = selectedCategory == "ALL",
                        onClick = { selectedCategory = "ALL" },
                        label = { Text("All Categories") }
                    )
                    customCategories.forEach { cat ->
                        FilterChip(
                            selected = selectedCategory == cat,
                            onClick = { selectedCategory = cat },
                            label = { Text(cat) }
                        )
                    }
                }
            }

            if (displayed.isEmpty()) {
                item {
                    EmptyStateCard(
                        icon = Icons.Filled.PersonAdd,
                        title = "No matching employees",
                        subtitle = "Add employees or adjust search/category filters."
                    )
                }
            } else {
                items(displayed, key = { it.id.ifBlank { it.employeeCode } }) { emp ->
                    Card(
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, NiBorder),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { inspectingEmployee = emp }
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("${emp.name} • ${emp.employeeCode}", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                    Text("${emp.designation} (${emp.departmentName})", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                StatusPill(emp.accountStatus)
                            }
                            Spacer(Modifier.height(6.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "${emp.category} • Role: ${emp.roleEnum().label}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = NiTealAccent
                                )
                                if (isSuperAdmin) {
                                    Row {
                                        IconButton(onClick = { editingEmployee = emp }) {
                                            Icon(Icons.Filled.Edit, contentDescription = "Edit employee", tint = NiRedPrimary)
                                        }
                                        IconButton(onClick = { onDeleteEmployee(emp.id) }) {
                                            Icon(Icons.Filled.Delete, contentDescription = "Delete employee", tint = NiDangerRed)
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

    if (showAddDialog || editingEmployee != null) {
        EmployeeEditorDialog(
            initial = editingEmployee,
            departments = data.departments,
            categories = customCategories,
            onDismiss = {
                showAddDialog = false
                editingEmployee = null
            },
            onSave = { emp ->
                onSaveEmployee(emp, editingEmployee != null)
                showAddDialog = false
                editingEmployee = null
            }
        )
    }

    if (showCsvImportDialog) {
        EmployeeCsvImportDialog(
            data = data,
            onDismiss = { showCsvImportDialog = false },
            onCommitImport = { fileName, rows, overwrite ->
                onCommitEmployeeCsvImport(fileName, rows, overwrite) {
                    showCsvImportDialog = false
                }
            },
            onShowMessage = onShowMessage
        )
    }

    if (showManageDeptsDialog) {
        AlertDialog(
            onDismissRequest = { showManageDeptsDialog = false },
            title = { Text("Manage Departments") },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (data.departments.isEmpty()) {
                        Text("No departments found yet.", style = MaterialTheme.typography.bodySmall)
                    } else {
                        data.departments.forEach { dept ->
                            Card(
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.dp, NiBorder),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text("${dept.name} (${dept.code})", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                        Text("Head: ${dept.headName.ifBlank { "-" }} • ${if (dept.active) "Active" else "Inactive"}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    Row {
                                        IconButton(onClick = { editingDepartment = dept }) {
                                            Icon(Icons.Filled.Edit, contentDescription = "Edit department", tint = NiRedPrimary)
                                        }
                                        IconButton(onClick = { onDeleteDepartment(dept.id) }) {
                                            Icon(Icons.Filled.Delete, contentDescription = "Delete department", tint = NiDangerRed)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    showManageDeptsDialog = false
                    showDeptDialog = true
                }) { Text("Add Dept") }
            },
            dismissButton = {
                TextButton(onClick = { showManageDeptsDialog = false }) { Text("Close") }
            }
        )
    }

    if (showDeptDialog || editingDepartment != null) {
        DepartmentEditorDialog(
            initial = editingDepartment,
            onDismiss = {
                showDeptDialog = false
                editingDepartment = null
            },
            onCreate = { code, name, head ->
                onCreateDepartment(code, name, head)
                showDeptDialog = false
            },
            onUpdate = { updated ->
                onUpdateDepartment(updated)
                editingDepartment = null
            }
        )
    }

    inspectingEmployee?.let { emp ->
        ModalBottomSheet(onDismissRequest = { inspectingEmployee = null }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text("${emp.name} (${emp.employeeCode})", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                StatusPill(emp.role)
                ProfileDetailLine("Department", emp.departmentName)
                ProfileDetailLine("Designation", emp.designation)
                ProfileDetailLine("Category", emp.category)
                ProfileDetailLine("Email / Login ID", emp.email)
                ProfileDetailLine("Mobile", emp.mobileNumber.ifBlank { "Not provided" })
                ProfileDetailLine("Reporting Manager", emp.reportingManagerName.ifBlank { "HQ" })
                ProfileDetailLine("Date of Joining", emp.dateOfJoining.ifBlank { "-" })
                ProfileDetailLine("Account Status", emp.accountStatus)
                Spacer(Modifier.height(16.dp))
            }
        }
    }
}

@Composable
private fun ProfileDetailLine(label: String, value: String) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun EmployeeEditorDialog(
    initial: Employee?,
    departments: List<Department>,
    categories: List<String>,
    onDismiss: () -> Unit,
    onSave: (Employee) -> Unit
) {
    var code by remember { mutableStateOf(initial?.employeeCode ?: "NI${(100..999).random()}") }
    var name by remember { mutableStateOf(initial?.name ?: "") }
    var email by remember { mutableStateOf(initial?.email ?: "") }
    var mobile by remember { mutableStateOf(initial?.mobileNumber ?: "") }
    var designation by remember { mutableStateOf(initial?.designation ?: "") }
    var managerName by remember { mutableStateOf(initial?.reportingManagerName ?: "Vikram Mehta") }
    var doj by remember { mutableStateOf(initial?.dateOfJoining ?: PerformanceCalculator.todayIso()) }

    val fallbackDepts = remember(departments) {
        departments.ifEmpty {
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
    }
    var selectedDept by remember {
        mutableStateOf(fallbackDepts.firstOrNull { it.id == initial?.departmentId } ?: fallbackDepts.first())
    }
    var selectedCategory by remember { mutableStateOf(initial?.category ?: categories.first()) }
    var selectedRole by remember { mutableStateOf(initial?.roleEnum() ?: UserRole.EMPLOYEE) }
    var selectedStatus by remember { mutableStateOf(initial?.statusEnum() ?: AccountStatus.ACTIVE) }

    var showDeptMenu by remember { mutableStateOf(false) }
    var showCatMenu by remember { mutableStateOf(false) }
    var showRoleMenu by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "Create Employee Account" else "Edit Employee") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(value = code, onValueChange = { code = it }, label = { Text("Employee ID") }, enabled = initial == null, singleLine = true)
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Full Name") }, singleLine = true)
                OutlinedTextField(value = email, onValueChange = { email = it }, label = { Text("Google Email / Login ID") }, singleLine = true)
                OutlinedTextField(value = mobile, onValueChange = { mobile = it }, label = { Text("Mobile Number") }, singleLine = true)
                OutlinedTextField(value = designation, onValueChange = { designation = it }, label = { Text("Designation") }, singleLine = true)
                OutlinedTextField(value = managerName, onValueChange = { managerName = it }, label = { Text("Reporting Manager") }, singleLine = true)
                OutlinedTextField(value = doj, onValueChange = { doj = it }, label = { Text("Date of Joining (YYYY-MM-DD)") }, singleLine = true)

                Box {
                    OutlinedButton(onClick = { showDeptMenu = true }, modifier = Modifier.fillMaxWidth()) {
                        Text("Department: ${selectedDept.name}")
                    }
                    DropdownMenu(expanded = showDeptMenu, onDismissRequest = { showDeptMenu = false }) {
                        fallbackDepts.forEach { d ->
                            DropdownMenuItem(text = { Text(d.name) }, onClick = { selectedDept = d; showDeptMenu = false })
                        }
                    }
                }

                Box {
                    OutlinedButton(onClick = { showCatMenu = true }, modifier = Modifier.fillMaxWidth()) {
                        Text("Category: $selectedCategory")
                    }
                    DropdownMenu(expanded = showCatMenu, onDismissRequest = { showCatMenu = false }) {
                        categories.forEach { c ->
                            DropdownMenuItem(text = { Text(c) }, onClick = { selectedCategory = c; showCatMenu = false })
                        }
                    }
                }

                Box {
                    OutlinedButton(onClick = { showRoleMenu = true }, modifier = Modifier.fillMaxWidth()) {
                        Text("Role: ${selectedRole.label}")
                    }
                    DropdownMenu(expanded = showRoleMenu, onDismissRequest = { showRoleMenu = false }) {
                        UserRole.entries.forEach { r ->
                            DropdownMenuItem(text = { Text(r.label) }, onClick = { selectedRole = r; showRoleMenu = false })
                        }
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    AccountStatus.entries.forEach { st ->
                        FilterChip(
                            selected = selectedStatus == st,
                            onClick = { selectedStatus = st },
                            label = { Text(st.label) }
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val emp = Employee(
                        id = initial?.id ?: "",
                        employeeCode = code.trim(),
                        uid = initial?.uid ?: "",
                        name = name.trim(),
                        mobileNumber = mobile.trim(),
                        email = email.trim(),
                        departmentId = selectedDept.id.ifBlank { selectedDept.code.lowercase() },
                        departmentName = selectedDept.name,
                        designation = designation.trim().ifBlank { "Staff" },
                        category = selectedCategory,
                        reportingManagerId = initial?.reportingManagerId ?: "",
                        reportingManagerName = managerName.trim(),
                        dateOfJoining = doj.trim(),
                        loginId = email.trim(),
                        role = selectedRole.name,
                        accountStatus = selectedStatus.name
                    )
                    onSave(emp)
                },
                enabled = code.isNotBlank() && name.isNotBlank() && email.contains("@")
            ) {
                Text("Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
private fun DepartmentEditorDialog(
    initial: Department?,
    onDismiss: () -> Unit,
    onCreate: (String, String, String) -> Unit,
    onUpdate: (Department) -> Unit
) {
    var code by remember { mutableStateOf(initial?.code ?: "") }
    var name by remember { mutableStateOf(initial?.name ?: "") }
    var head by remember { mutableStateOf(initial?.headName ?: "") }
    var active by remember { mutableStateOf(initial?.active ?: true) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "Create Department" else "Edit Department") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = code, onValueChange = { code = it }, label = { Text("Department Code (e.g. ENG)") }, singleLine = true)
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Department Name") }, singleLine = true)
                OutlinedTextField(value = head, onValueChange = { head = it }, label = { Text("Reporting Head Name") }, singleLine = true)
                if (initial != null) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(selected = active, onClick = { active = true }, label = { Text("Active") })
                        FilterChip(selected = !active, onClick = { active = false }, label = { Text("Inactive") })
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (initial == null) {
                        onCreate(code, name, head)
                    } else {
                        onUpdate(
                            initial.copy(
                                code = code.trim().uppercase(),
                                name = name.trim(),
                                headName = head.trim(),
                                active = active
                            )
                        )
                    }
                },
                enabled = code.isNotBlank() && name.trim().length >= 2
            ) { Text(if (initial == null) "Create" else "Save") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
private fun EmployeeCsvImportDialog(
    data: MainDashboardData,
    onDismiss: () -> Unit,
    onCommitImport: (String, List<ValidatedEmployeeCsvRow>, Boolean) -> Unit,
    onShowMessage: (String) -> Unit
) {
    val context = LocalContext.current
    var selectedFileName by remember { mutableStateOf("") }
    var validatedRows by remember { mutableStateOf<List<ValidatedEmployeeCsvRow>>(emptyList()) }
    var overwriteDuplicates by remember { mutableStateOf(true) }
    var parseError by remember { mutableStateOf<String?>(null) }

    val csvPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        var resolvedName = "employees.csv"
        context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
            val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
            if (cursor.moveToFirst() && idx >= 0) {
                resolvedName = cursor.getString(idx) ?: resolvedName
            }
        }
        selectedFileName = resolvedName
        ExcelEngine.parseEmployeeCsv(
            context = context,
            uri = uri,
            fileName = resolvedName,
            departments = data.departments,
            existingEmployees = data.employees,
            demoData = data.dataScope.isDemo
        ).fold(
            onSuccess = { rows ->
                validatedRows = rows
                parseError = null
            },
            onFailure = { err ->
                validatedRows = emptyList()
                parseError = err.message ?: "Unable to parse CSV file"
            }
        )
    }

    val templateSaver = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/csv")
    ) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        try {
            context.contentResolver.openOutputStream(uri)?.use { out ->
                out.write(ExcelEngine.buildEmployeeCsvTemplate().toByteArray(Charsets.UTF_8))
            }
            onShowMessage("Employee CSV template saved")
        } catch (e: Exception) {
            onShowMessage(e.message ?: "Failed to save CSV template")
        }
    }

    val newCount = validatedRows.count { it.isValid && !it.isDuplicate }
    val updateCount = validatedRows.count { it.isValid && it.isDuplicate && overwriteDuplicates }
    val skippedCount = validatedRows.count { it.isValid && it.isDuplicate && !overwriteDuplicates }
    val errorCount = validatedRows.count { !it.isValid }
    val actionableCount = newCount + updateCount

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Bulk Import Employees (CSV)") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    "Upload a .csv with Employee Code, Name, Email (plus optional Mobile, Department, Designation, Category, Manager, Date of Joining, Role, Status).",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = { templateSaver.launch("ni_employees_master_template.csv") },
                        modifier = Modifier.weight(1f),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp)
                    ) {
                        Icon(Icons.Filled.Download, contentDescription = null, modifier = Modifier.padding(end = 4.dp))
                        Text("Template", maxLines = 1)
                    }
                    Button(
                        onClick = {
                            csvPicker.launch(arrayOf("text/csv", "text/comma-separated-values", "application/csv", "*/*"))
                        },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("pick_employee_csv_button"),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp)
                    ) {
                        Icon(Icons.Filled.CloudUpload, contentDescription = null, modifier = Modifier.padding(end = 4.dp))
                        Text("Select CSV", maxLines = 1)
                    }
                }

                if (selectedFileName.isNotBlank()) {
                    Text(
                        "File: $selectedFileName",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        "Update matching Employee ID or Email",
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.weight(1f)
                    )
                    Switch(
                        checked = overwriteDuplicates,
                        onCheckedChange = { overwriteDuplicates = it }
                    )
                }

                parseError?.let { err ->
                    Text(err, style = MaterialTheme.typography.bodySmall, color = NiDangerRed)
                }

                if (validatedRows.isNotEmpty()) {
                    Text(
                        "New: $newCount • Updates: $updateCount • Skipped: $skippedCount • Errors: $errorCount",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = NiTealAccent
                    )
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 220.dp)
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        validatedRows.forEach { row ->
                            val statusColor = when {
                                !row.isValid -> NiDangerRed
                                row.isDuplicate && !overwriteDuplicates -> NiWarningOrange
                                else -> NiSuccessGreen
                            }
                            val statusLabel = when {
                                !row.isValid -> "ERROR"
                                row.isDuplicate && overwriteDuplicates -> "UPDATE"
                                row.isDuplicate -> "SKIP"
                                else -> "NEW"
                            }
                            Card(
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(1.dp, NiBorder),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                            ) {
                                Column(modifier = Modifier.padding(8.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(
                                            "Row ${row.rowNumber}: ${row.employee.employeeCode} • ${row.employee.name}",
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.weight(1f)
                                        )
                                        Text(
                                            statusLabel,
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = statusColor
                                        )
                                    }
                                    Text(
                                        "${row.employee.email} • ${row.employee.departmentName} • ${row.employee.role}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    if (!row.isValid) {
                                        Text(
                                            row.errors.joinToString("; "),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = NiDangerRed
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onCommitImport(selectedFileName, validatedRows, overwriteDuplicates) },
                enabled = actionableCount > 0,
                modifier = Modifier.testTag("commit_employee_csv_button")
            ) {
                Text(if (actionableCount > 0) "Import ($actionableCount)" else "Import")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
