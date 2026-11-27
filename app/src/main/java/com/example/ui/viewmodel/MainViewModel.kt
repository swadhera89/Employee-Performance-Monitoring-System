package com.example.ui.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.model.AppNotification
import com.example.data.model.AppSettings
import com.example.data.model.AuditLog
import com.example.data.model.DailyProgressEntry
import com.example.data.model.Department
import com.example.data.model.Designation
import com.example.data.model.Employee
import com.example.data.model.ExcelImportRecord
import com.example.data.model.ProductionTarget
import com.example.data.model.SalesTarget
import com.example.data.model.TargetChangeRequest
import com.example.data.model.TaskAttachment
import com.example.data.model.UserAccount
import com.example.data.model.UserRole
import com.example.data.model.WorkTask
import com.example.data.repository.AuthHelper
import com.example.data.repository.DemoDataSeeder
import com.example.data.repository.PerformanceRepository
import com.example.data.repository.unwrapFirestoreMessage
import com.example.domain.AppLanguage
import com.example.domain.CompanyDashboardMetrics
import com.example.domain.DepartmentPerformanceSummary
import com.example.domain.EmployeePerformanceSummary
import com.example.domain.MonthlyTrendPoint
import com.example.domain.PerformanceCalculator
import com.example.domain.ValidatedEmployeeCsvRow
import com.example.domain.ValidatedImportRow
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class DataScope(val label: String, val isDemo: Boolean) {
    COMPANY_LIVE("Company Live", false),
    DEMO_DATA("Demo Data", true)
}

data class DashboardFilterState(
    val searchQuery: String = "",
    val departmentId: String = "ALL",
    val employeeId: String = "ALL",
    val designation: String = "ALL",
    val targetType: String = "ALL", // ALL, SALES, PRODUCTION, TASK
    val taskStatus: String = "ALL",
    val reportingManagerId: String = "ALL",
    val dateRangeDays: Int = 0 // 0 = All, 7, 30, 90, 365
)

sealed interface ProfileBootState {
    data object Loading : ProfileBootState
    data class Ready(val account: UserAccount) : ProfileBootState
    data class Error(val message: String) : ProfileBootState
}

data class MainDashboardData(
    val account: UserAccount,
    val dataScope: DataScope,
    val filters: DashboardFilterState,
    val settings: AppSettings,
    val departments: List<Department>,
    val designations: List<Designation>,
    val employees: List<Employee>,
    val salesTargets: List<SalesTarget>,
    val productionTargets: List<ProductionTarget>,
    val tasks: List<WorkTask>,
    val dailyProgress: List<DailyProgressEntry>,
    val notifications: List<AppNotification>,
    val changeRequests: List<TargetChangeRequest>,
    val auditLogs: List<AuditLog>,
    val excelImports: List<ExcelImportRecord>,
    val metrics: CompanyDashboardMetrics,
    val departmentSummaries: List<DepartmentPerformanceSummary>,
    val employeeRankings: List<EmployeePerformanceSummary>,
    val monthlyTrends: List<MonthlyTrendPoint>,
    val unreadNotificationCount: Int
)

class MainViewModel(
    private val db: FirebaseFirestore,
    private val repository: PerformanceRepository,
    private val currentUserId: String
) : ViewModel() {

    private val _profileBoot = MutableStateFlow<ProfileBootState>(ProfileBootState.Loading)
    val profileBoot: StateFlow<ProfileBootState> = _profileBoot.asStateFlow()

    private val _dataScope = MutableStateFlow(DataScope.COMPANY_LIVE)
    val dataScope: StateFlow<DataScope> = _dataScope.asStateFlow()

    private val _filters = MutableStateFlow(DashboardFilterState())
    val filters: StateFlow<DashboardFilterState> = _filters.asStateFlow()

    private val _trendMonths = MutableStateFlow(6)
    val trendMonths: StateFlow<Int> = _trendMonths.asStateFlow()

    private val _snackbarMessage = MutableStateFlow<String?>(null)
    val snackbarMessage: StateFlow<String?> = _snackbarMessage.asStateFlow()

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    private val _languageOverride = MutableStateFlow<AppLanguage?>(null)

    init {
        bootstrapProfile()
    }

    fun bootstrapProfile() {
        viewModelScope.launch {
            _profileBoot.value = ProfileBootState.Loading
            val res = AuthHelper.ensureUserProfileProvisioned(db)
            res.fold(
                onSuccess = { account ->
                    _profileBoot.value = ProfileBootState.Ready(account)
                },
                onFailure = { error ->
                    _profileBoot.value = ProfileBootState.Error(
                        unwrapFirestoreMessage(error, "Unable to load user profile")
                    )
                }
            )
        }
    }

    private fun <T> safeStream(name: String, flow: Flow<T>, fallback: T): Flow<T> =
        flow.catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            Log.w(TAG, "Stream warning ($name): ${firestoreError?.message ?: error.message}")
            emit(fallback)
        }

    @OptIn(ExperimentalCoroutinesApi::class)
    private val liveUserFlow: Flow<UserAccount?> = repository.observeCurrentUserProfile(currentUserId)
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            emit(null)
        }

    @OptIn(ExperimentalCoroutinesApi::class)
    val dashboardState: StateFlow<MainDashboardData?> = combine(
        _profileBoot,
        liveUserFlow,
        _dataScope,
        _filters,
        _trendMonths
    ) { boot, liveAcc, scope, filter, months ->
        val baseAcc = liveAcc ?: (boot as? ProfileBootState.Ready)?.account
        Triple(baseAcc, scope, Pair(filter, months))
    }.flatMapLatest { (account, scope, filterAndMonths) ->
        if (account == null) {
            flowOf(null)
        } else {
            val role = account.roleEnum()
            val deptId = account.departmentId
            val (filter, months) = filterAndMonths

            val baseStreams = combine(
                safeStream("depts", repository.observeDepartments(), emptyList()),
                safeStream("desigs", repository.observeDesignations(), emptyList()),
                safeStream("settings", repository.observeAppSettings(), AppSettings()),
                safeStream("employees", repository.observeEmployees(role, currentUserId, deptId), emptyList()),
                safeStream("sales", repository.observeSalesTargets(role, currentUserId, deptId), emptyList())
            ) { depts, desigs, settings, emps, sales ->
                FiveTuple(depts, desigs, settings, emps, sales)
            }

            val opsStreams = combine(
                safeStream("prod", repository.observeProductionTargets(role, currentUserId, deptId), emptyList()),
                safeStream("tasks", repository.observeTasks(role, currentUserId, deptId), emptyList()),
                safeStream("progress", repository.observeDailyProgress(role, currentUserId, deptId), emptyList()),
                safeStream("notifs", repository.observeNotifications(role, currentUserId, deptId), emptyList()),
                safeStream("crs", repository.observeChangeRequests(role, currentUserId, deptId), emptyList())
            ) { prod, tasks, prog, notifs, crs ->
                FiveTuple(prod, tasks, prog, notifs, crs)
            }

            val auditStreams = combine(
                safeStream("audit", repository.observeAuditLogs(role, currentUserId, deptId), emptyList()),
                safeStream("imports", repository.observeExcelImports(role), emptyList()),
                _languageOverride
            ) { audits, imports, langOverride ->
                Triple(audits, imports, langOverride)
            }

            combine(baseStreams, opsStreams, auditStreams) { base, ops, auditTuple ->
                val effectiveAccount = if (auditTuple.third != null) {
                    account.copy(preferredLanguage = auditTuple.third!!.code)
                } else account

                val isDemo = scope.isDemo
                val scopedDepts = base.first.filter { it.demoData == isDemo }
                    .ifEmpty { base.first }
                val scopedEmpsAll = base.fourth.filter { it.demoData == isDemo }
                val scopedSalesAll = base.fifth.filter { it.demoData == isDemo }
                val scopedProdAll = ops.first.filter { it.demoData == isDemo }
                val scopedTasksAll = ops.second.filter { it.demoData == isDemo }
                val scopedProgressAll = ops.third.filter { it.demoData == isDemo }
                    .sortedByDescending { it.entryDate }
                val scopedNotifs = ops.fourth.filter { it.demoData == isDemo }
                    .sortedByDescending { it.createdAt?.seconds ?: 0L }
                val scopedCrs = ops.fifth.filter { it.demoData == isDemo }
                    .sortedByDescending { it.createdAt?.seconds ?: 0L }
                val scopedAudits = auditTuple.first.filter { it.demoData == isDemo }
                    .sortedByDescending { it.createdAt?.seconds ?: 0L }
                val scopedImports = auditTuple.second.filter { it.demoData == isDemo }
                    .sortedByDescending { it.createdAt?.seconds ?: 0L }

                val q = filter.searchQuery.trim().lowercase()
                val cutoffMs = if (filter.dateRangeDays > 0) {
                    System.currentTimeMillis() - filter.dateRangeDays.toLong() * 86400000L
                } else 0L

                val filteredEmps = scopedEmpsAll.filter { e ->
                    (filter.departmentId == "ALL" || e.departmentId == filter.departmentId) &&
                        (filter.employeeId == "ALL" || e.employeeCode == filter.employeeId) &&
                        (filter.designation == "ALL" || e.designation == filter.designation) &&
                        (filter.reportingManagerId == "ALL" || e.reportingManagerId == filter.reportingManagerId) &&
                        (q.isEmpty() || e.name.lowercase().contains(q) || e.employeeCode.lowercase().contains(q) || e.departmentName.lowercase().contains(q))
                }
                val allowedEmpCodes = filteredEmps.map { it.employeeCode }.toSet()

                val filteredSales = if (filter.targetType in listOf("ALL", "SALES")) {
                    scopedSalesAll.filter { s ->
                        (filter.departmentId == "ALL" || s.departmentId == filter.departmentId) &&
                            (filter.employeeId == "ALL" || s.employeeId == filter.employeeId) &&
                            (filter.designation == "ALL" && filter.reportingManagerId == "ALL" || s.employeeId in allowedEmpCodes) &&
                            (cutoffMs == 0L || s.endDate >= cutoffMs) &&
                            (q.isEmpty() || s.targetCode.lowercase().contains(q) || s.employeeName.lowercase().contains(q) || s.employeeId.lowercase().contains(q) || (s.productName ?: "").lowercase().contains(q))
                    }
                } else emptyList()

                val filteredProd = if (filter.targetType in listOf("ALL", "PRODUCTION")) {
                    scopedProdAll.filter { p ->
                        (filter.departmentId == "ALL" || p.departmentId == filter.departmentId) &&
                            (filter.employeeId == "ALL" || p.employeeId == filter.employeeId) &&
                            (filter.designation == "ALL" && filter.reportingManagerId == "ALL" || p.employeeId in allowedEmpCodes) &&
                            (cutoffMs == 0L || p.endDate >= cutoffMs) &&
                            (q.isEmpty() || p.targetCode.lowercase().contains(q) || p.employeeName.lowercase().contains(q) || p.employeeId.lowercase().contains(q) || p.productName.lowercase().contains(q))
                    }
                } else emptyList()

                val filteredTasks = if (filter.targetType in listOf("ALL", "TASK")) {
                    scopedTasksAll.filter { t ->
                        val effStatus = PerformanceCalculator.effectiveTaskStatus(t).name
                        (filter.departmentId == "ALL" || t.departmentId == filter.departmentId) &&
                            (filter.employeeId == "ALL" || t.assignedEmployeeId == filter.employeeId) &&
                            (filter.taskStatus == "ALL" || effStatus == filter.taskStatus) &&
                            (filter.designation == "ALL" && filter.reportingManagerId == "ALL" || t.assignedEmployeeId in allowedEmpCodes) &&
                            (cutoffMs == 0L || t.deadline >= cutoffMs) &&
                            (q.isEmpty() || t.taskCode.lowercase().contains(q) || t.title.lowercase().contains(q) || t.assignedEmployeeName.lowercase().contains(q) || t.assignedEmployeeId.lowercase().contains(q))
                    }
                } else emptyList()

                val metrics = PerformanceCalculator.computeCompanyMetrics(
                    employees = filteredEmps,
                    salesTargets = filteredSales,
                    productionTargets = filteredProd,
                    tasks = filteredTasks,
                    settings = base.third
                )
                val deptSummaries = PerformanceCalculator.computeDepartmentSummaries(
                    employees = filteredEmps,
                    salesTargets = filteredSales,
                    productionTargets = filteredProd,
                    tasks = filteredTasks
                )
                val rankings = PerformanceCalculator.computeEmployeeRankings(
                    employees = filteredEmps,
                    salesTargets = filteredSales,
                    productionTargets = filteredProd,
                    tasks = filteredTasks,
                    attentionThresholdPct = base.third.behindScheduleThresholdPct.toDouble()
                )
                val trends = PerformanceCalculator.computeMonthlyTrends(
                    dailyEntries = scopedProgressAll,
                    salesTargets = filteredSales,
                    productionTargets = filteredProd,
                    tasks = filteredTasks,
                    monthsBack = months
                )

                MainDashboardData(
                    account = effectiveAccount,
                    dataScope = scope,
                    filters = filter,
                    settings = base.third,
                    departments = scopedDepts,
                    designations = base.second,
                    employees = filteredEmps,
                    salesTargets = filteredSales,
                    productionTargets = filteredProd,
                    tasks = filteredTasks,
                    dailyProgress = scopedProgressAll,
                    notifications = scopedNotifs,
                    changeRequests = scopedCrs,
                    auditLogs = scopedAudits,
                    excelImports = scopedImports,
                    metrics = metrics,
                    departmentSummaries = deptSummaries,
                    employeeRankings = rankings,
                    monthlyTrends = trends,
                    unreadNotificationCount = scopedNotifs.count { !it.read }
                )
            }
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000L),
        initialValue = null
    )

    fun setDataScope(scope: DataScope) {
        _dataScope.value = scope
    }

    fun updateFilters(transform: (DashboardFilterState) -> DashboardFilterState) {
        _filters.value = transform(_filters.value)
    }

    fun clearFilters() {
        _filters.value = DashboardFilterState()
    }

    fun setTrendMonths(months: Int) {
        _trendMonths.value = months
    }

    fun clearSnackbar() {
        _snackbarMessage.value = null
    }

    fun showMessage(msg: String) {
        _snackbarMessage.value = msg
    }

    private fun runMutation(successMessage: String, block: suspend () -> Result<Unit>) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = block()
            _isBusy.value = false
            res.fold(
                onSuccess = { _snackbarMessage.value = successMessage },
                onFailure = { _snackbarMessage.value = unwrapFirestoreMessage(it, "Operation failed") }
            )
        }
    }

    fun saveEmployee(employee: Employee, isEdit: Boolean) = runMutation(
        if (isEdit) "Employee updated" else "Employee created"
    ) {
        repository.saveEmployee(employee.copy(demoData = _dataScope.value.isDemo), isEdit)
    }

    fun deleteEmployee(id: String) = runMutation("Employee removed") {
        repository.deleteEmployee(id)
    }

    fun createDepartment(code: String, name: String, headName: String) = runMutation("Department added") {
        repository.createDepartment(code, name, headName, _dataScope.value.isDemo)
    }

    fun updateDepartment(dept: Department) = runMutation("Department updated") {
        repository.updateDepartment(dept)
    }

    fun deleteDepartment(deptId: String) = runMutation("Department deleted") {
        repository.deleteDepartment(deptId)
    }

    fun createDesignation(title: String, deptId: String, category: String) = runMutation("Designation added") {
        repository.createDesignation(title, deptId, category, _dataScope.value.isDemo)
    }

    fun createSalesTarget(target: SalesTarget) = runMutation("Sales target assigned") {
        repository.createSalesTarget(target.copy(demoData = _dataScope.value.isDemo))
    }

    fun updateSalesTarget(target: SalesTarget) = runMutation("Sales target & dates updated") {
        repository.updateSalesTarget(target)
    }

    fun deleteSalesTarget(targetId: String) = runMutation("Sales target deleted") {
        repository.deleteSalesTarget(targetId)
    }

    fun createProductionTarget(target: ProductionTarget) = runMutation("Production target assigned") {
        repository.createProductionTarget(target.copy(demoData = _dataScope.value.isDemo))
    }

    fun updateProductionTarget(target: ProductionTarget) = runMutation("Production target & dates updated") {
        repository.updateProductionTarget(target)
    }

    fun deleteProductionTarget(targetId: String) = runMutation("Production target deleted") {
        repository.deleteProductionTarget(targetId)
    }

    fun createWorkTask(task: WorkTask) = runMutation("Task assigned") {
        repository.createWorkTask(task.copy(demoData = _dataScope.value.isDemo))
    }

    fun updateWorkTask(task: WorkTask) = runMutation("Task & deadline updated") {
        repository.updateWorkTask(task)
    }

    fun deleteWorkTask(taskId: String) = runMutation("Task deleted") {
        repository.deleteWorkTask(taskId)
    }

    fun submitSalesProgress(
        target: SalesTarget,
        amount: Double,
        qty: Double,
        customer: String?,
        remarks: String,
        attachmentNote: String?,
        actorName: String,
        attachment: TaskAttachment?
    ) = runMutation("Sales daily progress saved") {
        repository.submitSalesDailyProgress(target, amount, qty, customer, remarks, attachmentNote, actorName, attachment)
    }

    fun submitProductionProgress(
        target: ProductionTarget,
        produced: Double,
        rejected: Double,
        remarks: String,
        attachmentNote: String?,
        actorName: String,
        attachment: TaskAttachment?
    ) = runMutation("Production daily progress saved") {
        repository.submitProductionDailyProgress(target, produced, rejected, remarks, attachmentNote, actorName, attachment)
    }

    fun submitTaskProgress(
        task: WorkTask,
        progressPct: Int,
        hoursSpent: Double,
        workDescription: String,
        submitForApproval: Boolean,
        attachmentNote: String?,
        actorName: String,
        attachment: TaskAttachment?
    ) = runMutation(
        if (submitForApproval) "Task submitted for supervisor approval" else "Task progress updated"
    ) {
        repository.submitTaskDailyProgress(task, progressPct, hoursSpent, workDescription, submitForApproval, attachmentNote, actorName, attachment)
    }

    fun editDailyProgress(
        original: DailyProgressEntry,
        newSalesAmount: Double,
        newProductionQty: Double,
        newRejectedQty: Double,
        newTaskPct: Int,
        newRemarks: String,
        actorName: String
    ) = runMutation("Progress updated & audit log recorded") {
        repository.editDailyProgressWithAudit(original, newSalesAmount, newProductionQty, newRejectedQty, newTaskPct, newRemarks, actorName)
    }

    fun reviewTask(task: WorkTask, approved: Boolean, remarks: String, reviewerName: String) = runMutation(
        if (approved) "Task approved & marked Completed" else "Task returned for rework"
    ) {
        repository.reviewTaskSubmission(task, approved, remarks, reviewerName)
    }

    fun submitChangeRequest(req: TargetChangeRequest) = runMutation("Change request sent to administrator") {
        repository.submitChangeRequest(req.copy(demoData = _dataScope.value.isDemo))
    }

    fun reviewChangeRequest(req: TargetChangeRequest, approved: Boolean, remarks: String, reviewerName: String) = runMutation(
        if (approved) "Change request approved & applied" else "Change request rejected"
    ) {
        repository.reviewChangeRequest(req, approved, remarks, reviewerName)
    }

    fun commitExcelImport(
        fileName: String,
        rows: List<ValidatedImportRow>,
        overwriteDuplicates: Boolean,
        onComplete: (ExcelImportRecord) -> Unit
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.commitExcelImport(fileName, rows, overwriteDuplicates, _dataScope.value.isDemo)
            _isBusy.value = false
            res.fold(
                onSuccess = { record ->
                    _snackbarMessage.value = "Imported ${record.importedCount}, updated ${record.updatedCount}"
                    onComplete(record)
                },
                onFailure = {
                    _snackbarMessage.value = unwrapFirestoreMessage(it, "Excel import failed")
                }
            )
        }
    }

    fun commitEmployeeCsvImport(
        fileName: String,
        rows: List<ValidatedEmployeeCsvRow>,
        overwriteDuplicates: Boolean,
        onComplete: (ExcelImportRecord) -> Unit
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.commitEmployeeCsvImport(fileName, rows, overwriteDuplicates, _dataScope.value.isDemo)
            _isBusy.value = false
            res.fold(
                onSuccess = { record ->
                    _snackbarMessage.value = "Employees CSV imported: ${record.importedCount} created, ${record.updatedCount} updated"
                    onComplete(record)
                },
                onFailure = {
                    _snackbarMessage.value = unwrapFirestoreMessage(it, "Employee CSV import failed")
                }
            )
        }
    }

    fun markNotificationRead(id: String) {
        viewModelScope.launch {
            repository.markNotificationRead(id)
        }
    }

    fun setLanguage(lang: AppLanguage) {
        _languageOverride.value = lang
        viewModelScope.launch {
            repository.updatePreferredLanguage(lang.code)
        }
    }

    fun saveSettings(settings: AppSettings) = runMutation("Settings updated") {
        repository.saveAppSettings(settings)
    }

    fun seedDemoDataset(account: UserAccount) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = if (account.roleEnum() == UserRole.SUPER_ADMIN) {
                DemoDataSeeder.seedOrganizationDemoData(db)
            } else {
                DemoDataSeeder.seedPersonalEmployeeDemoWorkspace(db, account)
            }
            _isBusy.value = false
            res.fold(
                onSuccess = {
                    _dataScope.value = DataScope.DEMO_DATA
                    _snackbarMessage.value = "DEMO DATA loaded & active"
                },
                onFailure = {
                    _snackbarMessage.value = unwrapFirestoreMessage(it, "Failed to seed demo data")
                }
            )
        }
    }

    private data class FiveTuple<A, B, C, D, E>(
        val first: A,
        val second: B,
        val third: C,
        val fourth: D,
        val fifth: E
    )

    private companion object {
        const val TAG = "MainViewModel"
    }
}
