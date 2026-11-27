package com.example.data.repository

import android.content.Context
import com.example.R
import com.example.data.model.AppNotification
import com.example.data.model.AppSettings
import com.example.data.model.ApprovalRecord
import com.example.data.model.AuditLog
import com.example.data.model.ChangeRequestStatus
import com.example.data.model.DailyProgressEntry
import com.example.data.model.Department
import com.example.data.model.Designation
import com.example.data.model.Employee
import com.example.data.model.ExcelImportRecord
import com.example.data.model.ProductionTarget
import com.example.data.model.SalesTarget
import com.example.data.model.TargetChangeRequest
import com.example.data.model.TargetStatus
import com.example.data.model.TaskAttachment
import com.example.data.model.TaskStatus
import com.example.data.model.UserAccount
import com.example.data.model.UserRole
import com.example.data.model.WorkTask
import com.example.domain.PerformanceCalculator
import com.example.domain.ValidatedEmployeeCsvRow
import com.example.domain.ValidatedImportRow
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class PerformanceRepository(private val db: FirebaseFirestore) {

    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private val auth = Firebase.auth

    private fun requireUserId(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")
    }

    private fun <T> observeQuery(
        path: String,
        queryProvider: () -> Query,
        mapper: (DocumentSnapshot) -> T?
    ): Flow<List<T>> = flow {
        val uid = requireUserId()
        emitAll(
            queryProvider().snapshots()
                .map { snapshot -> snapshot.documents.mapNotNull(mapper) }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<com.google.firebase.firestore.FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeCurrentUserProfile(uid: String): Flow<UserAccount?> = flow {
        val currentUid = requireUserId()
        check(currentUid == uid) { "Cannot observe another user's profile stream." }
        emitAll(
            db.collection("users").document(uid).snapshots()
                .map { snap ->
                    snap.toObject(UserAccount::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<com.google.firebase.firestore.FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == currentUid) {
                        handleFirestoreError(exceptionToLog, OperationType.GET, "users/$uid")
                    }
                    throw error
                }
        )
    }

    fun observeDepartments(): Flow<List<Department>> =
        observeQuery("departments", { db.collection("departments") }) {
            it.toObject(Department::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
        }

    fun observeDesignations(): Flow<List<Designation>> =
        observeQuery("designations", { db.collection("designations") }) {
            it.toObject(Designation::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
        }

    fun observeAppSettings(): Flow<AppSettings> = flow {
        val uid = requireUserId()
        emitAll(
            db.collection("app_settings").document("global").snapshots()
                .map { snap ->
                    snap.toObject(AppSettings::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        ?: AppSettings()
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<com.google.firebase.firestore.FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.GET, "app_settings/global")
                    }
                    emit(AppSettings())
                }
        )
    }

    fun observeEmployees(role: UserRole, uid: String, departmentId: String): Flow<List<Employee>> =
        observeQuery("employees", {
            when (role) {
                UserRole.SUPER_ADMIN -> db.collection("employees")
                UserRole.DEPARTMENT_ADMIN -> db.collection("employees").whereEqualTo("departmentId", departmentId)
                UserRole.EMPLOYEE -> db.collection("employees").whereEqualTo("uid", uid)
            }
        }) {
            it.toObject(Employee::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
        }

    fun observeSalesTargets(role: UserRole, uid: String, departmentId: String): Flow<List<SalesTarget>> =
        observeQuery("sales_targets", {
            when (role) {
                UserRole.SUPER_ADMIN -> db.collection("sales_targets")
                UserRole.DEPARTMENT_ADMIN -> db.collection("sales_targets").whereEqualTo("departmentId", departmentId)
                UserRole.EMPLOYEE -> db.collection("sales_targets").whereEqualTo("employeeUid", uid)
            }
        }) {
            it.toObject(SalesTarget::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
        }

    fun observeProductionTargets(role: UserRole, uid: String, departmentId: String): Flow<List<ProductionTarget>> =
        observeQuery("production_targets", {
            when (role) {
                UserRole.SUPER_ADMIN -> db.collection("production_targets")
                UserRole.DEPARTMENT_ADMIN -> db.collection("production_targets").whereEqualTo("departmentId", departmentId)
                UserRole.EMPLOYEE -> db.collection("production_targets").whereEqualTo("employeeUid", uid)
            }
        }) {
            it.toObject(ProductionTarget::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
        }

    fun observeTasks(role: UserRole, uid: String, departmentId: String): Flow<List<WorkTask>> =
        observeQuery("tasks", {
            when (role) {
                UserRole.SUPER_ADMIN -> db.collection("tasks")
                UserRole.DEPARTMENT_ADMIN -> db.collection("tasks").whereEqualTo("departmentId", departmentId)
                UserRole.EMPLOYEE -> db.collection("tasks").whereEqualTo("assignedEmployeeUid", uid)
            }
        }) {
            it.toObject(WorkTask::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
        }

    fun observeDailyProgress(role: UserRole, uid: String, departmentId: String): Flow<List<DailyProgressEntry>> =
        observeQuery("daily_progress", {
            when (role) {
                UserRole.SUPER_ADMIN -> db.collection("daily_progress")
                UserRole.DEPARTMENT_ADMIN -> db.collection("daily_progress").whereEqualTo("departmentId", departmentId)
                UserRole.EMPLOYEE -> db.collection("daily_progress").whereEqualTo("employeeUid", uid)
            }
        }) {
            it.toObject(DailyProgressEntry::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
        }

    fun observeNotifications(role: UserRole, uid: String, departmentId: String): Flow<List<AppNotification>> =
        observeQuery("notifications", {
            when (role) {
                UserRole.SUPER_ADMIN -> db.collection("notifications")
                UserRole.DEPARTMENT_ADMIN -> db.collection("notifications").whereEqualTo("departmentId", departmentId)
                UserRole.EMPLOYEE -> db.collection("notifications").whereEqualTo("recipientUid", uid)
            }
        }) {
            it.toObject(AppNotification::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
        }

    fun observeChangeRequests(role: UserRole, uid: String, departmentId: String): Flow<List<TargetChangeRequest>> =
        observeQuery("target_change_requests", {
            when (role) {
                UserRole.SUPER_ADMIN -> db.collection("target_change_requests")
                UserRole.DEPARTMENT_ADMIN -> db.collection("target_change_requests").whereEqualTo("departmentId", departmentId)
                UserRole.EMPLOYEE -> db.collection("target_change_requests").whereEqualTo("employeeUid", uid)
            }
        }) {
            it.toObject(TargetChangeRequest::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
        }

    fun observeAuditLogs(role: UserRole, uid: String, departmentId: String): Flow<List<AuditLog>> =
        observeQuery("audit_logs", {
            when (role) {
                UserRole.SUPER_ADMIN -> db.collection("audit_logs")
                UserRole.DEPARTMENT_ADMIN -> db.collection("audit_logs").whereEqualTo("departmentId", departmentId)
                UserRole.EMPLOYEE -> db.collection("audit_logs").whereEqualTo("actorUid", uid)
            }
        }) {
            it.toObject(AuditLog::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
        }

    fun observeExcelImports(role: UserRole): Flow<List<ExcelImportRecord>> =
        if (role == UserRole.EMPLOYEE) {
            flow { emit(emptyList()) }
        } else {
            observeQuery("excel_import_history", { db.collection("excel_import_history") }) {
                it.toObject(ExcelImportRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            }
        }

    // --- EMPLOYEE & DEPARTMENT MANAGEMENT ---

    suspend fun saveEmployee(employee: Employee, isEdit: Boolean): Result<Unit> {
        var path = "employees"
        return try {
            val actorUid = requireUserId()
            require(employee.employeeCode.trim().length >= 2) { "Employee ID must be at least 2 characters" }
            require(employee.name.trim().length >= 2) { "Employee Name is required" }
            require(employee.email.contains("@")) { "Valid email address is required" }

            val docRef = if (isEdit && employee.id.isNotBlank()) {
                db.collection("employees").document(employee.id)
            } else {
                db.collection("employees").document()
            }
            path = docRef.path

            var resolvedUid = employee.uid.trim()
            if (resolvedUid.isBlank()) {
                val emailTrimmed = employee.email.trim()
                val emailLower = emailTrimmed.lowercase()
                val userMatch = db.collection("users")
                    .whereEqualTo("email", emailTrimmed)
                    .get()
                    .await()
                    .documents
                    .firstOrNull()
                    ?: if (emailLower != emailTrimmed) {
                        db.collection("users")
                            .whereEqualTo("email", emailLower)
                            .get()
                            .await()
                            .documents
                            .firstOrNull()
                    } else null
                if (userMatch != null) {
                    resolvedUid = userMatch.getString("uid")?.takeIf { it.isNotBlank() } ?: userMatch.id
                }
            }

            val batch = db.batch()
            if (isEdit) {
                val empUpdates = mutableMapOf<String, Any>(
                    "name" to employee.name.trim(),
                    "mobileNumber" to employee.mobileNumber.trim(),
                    "email" to employee.email.trim(),
                    "departmentId" to employee.departmentId,
                    "departmentName" to employee.departmentName,
                    "designation" to employee.designation.trim(),
                    "category" to employee.category,
                    "reportingManagerId" to employee.reportingManagerId,
                    "reportingManagerName" to employee.reportingManagerName,
                    "dateOfJoining" to employee.dateOfJoining,
                    "role" to employee.role,
                    "accountStatus" to employee.accountStatus,
                    "updatedAt" to FieldValue.serverTimestamp(),
                    "updatedBy" to actorUid
                )
                if (resolvedUid.isNotBlank() && employee.uid.isBlank()) {
                    empUpdates["uid"] = resolvedUid
                }
                batch.update(docRef, empUpdates)
            } else {
                val toCreate = if (resolvedUid.isNotBlank() && employee.uid.isBlank()) {
                    employee.copy(uid = resolvedUid)
                } else {
                    employee
                }
                batch.set(docRef, toCreate.toCreateMap(actorUid))
            }

            if (resolvedUid.isNotBlank()) {
                val userRef = db.collection("users").document(resolvedUid)
                val userSnap = userRef.get().await()
                if (userSnap.exists()) {
                    batch.update(
                        userRef,
                        mapOf(
                            "role" to employee.role,
                            "employeeId" to employee.employeeCode,
                            "departmentId" to employee.departmentId,
                            "departmentName" to employee.departmentName,
                            "accountStatus" to employee.accountStatus,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
            }

            val logRef = db.collection("audit_logs").document()
            batch.set(
                logRef,
                AuditLog(
                    entityType = "EMPLOYEE",
                    entityId = docRef.id,
                    action = if (isEdit) "UPDATE" else "CREATE",
                    fieldChanged = "employeeProfile",
                    originalValue = if (isEdit) employee.employeeCode else "",
                    updatedValue = "${employee.name} (${employee.role})",
                    actorUid = actorUid,
                    actorName = auth.currentUser?.displayName ?: "Admin",
                    employeeId = employee.employeeCode,
                    departmentId = employee.departmentId,
                    demoData = employee.demoData
                ).toCreateMap(actorUid)
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteEmployee(employeeId: String): Result<Unit> {
        val path = "employees/$employeeId"
        return try {
            requireUserId()
            require(employeeId.isNotBlank()) { "Invalid employee ID" }
            db.collection("employees").document(employeeId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun createDepartment(code: String, name: String, headName: String, demoData: Boolean): Result<Unit> {
        var path = "departments"
        return try {
            val uid = requireUserId()
            require(code.isNotBlank() && name.trim().length >= 2) { "Department code and name are required" }
            val docId = code.trim().lowercase().replace(Regex("[^a-z0-9_\\-]"), "_")
            val docRef = db.collection("departments").document(docId)
            path = docRef.path
            val dept = Department(
                code = code.trim().uppercase(),
                name = name.trim(),
                headEmployeeId = "",
                headName = headName.trim().ifBlank { "Department Head" },
                active = true,
                demoData = demoData
            )
            docRef.set(dept.toCreateMap(uid)).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateDepartment(dept: Department): Result<Unit> {
        val path = "departments/${dept.id}"
        return try {
            val uid = requireUserId()
            require(dept.id.isNotBlank()) { "Invalid department ID" }
            require(dept.code.isNotBlank() && dept.name.trim().length >= 2) { "Department code and name are required" }
            db.collection("departments").document(dept.id).update(
                mapOf(
                    "code" to dept.code.trim().uppercase(),
                    "name" to dept.name.trim(),
                    "headEmployeeId" to dept.headEmployeeId,
                    "headName" to dept.headName.trim().ifBlank { "Department Head" },
                    "active" to dept.active,
                    "updatedAt" to FieldValue.serverTimestamp(),
                    "updatedBy" to uid
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteDepartment(deptId: String): Result<Unit> {
        val path = "departments/$deptId"
        return try {
            requireUserId()
            require(deptId.isNotBlank()) { "Invalid department ID" }
            db.collection("departments").document(deptId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun createDesignation(title: String, departmentId: String, category: String, demoData: Boolean): Result<Unit> {
        var path = "designations"
        return try {
            val uid = requireUserId()
            require(title.trim().length >= 2) { "Designation title is required" }
            val docRef = db.collection("designations").document()
            path = docRef.path
            val des = Designation(
                title = title.trim(),
                departmentId = departmentId,
                category = category,
                active = true,
                demoData = demoData
            )
            docRef.set(des.toCreateMap(uid)).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    // --- TARGET & TASK CREATION (ADMIN / SUPERVISOR) ---

    suspend fun createSalesTarget(target: SalesTarget): Result<Unit> {
        var path = "sales_targets"
        return try {
            val uid = requireUserId()
            require(target.targetSalesAmount > 0.0 || target.targetQuantity > 0.0) {
                "Sales target amount or quantity must be greater than 0"
            }
            val docRef = db.collection("sales_targets").document()
            path = docRef.path
            val batch = db.batch()
            batch.set(docRef, target.toCreateMap(uid))

            if (target.employeeUid.isNotBlank()) {
                val notifRef = db.collection("notifications").document()
                batch.set(
                    notifRef,
                    AppNotification(
                        recipientUid = target.employeeUid,
                        recipientEmployeeId = target.employeeId,
                        departmentId = target.departmentId,
                        type = "TARGET_ASSIGNED",
                        title = "New Sales Target Assigned",
                        message = "${target.targetCode}: ${PerformanceCalculator.formatCurrency(target.targetSalesAmount)} assigned.",
                        relatedId = docRef.id,
                        relatedType = "SALES",
                        read = false,
                        demoData = target.demoData
                    ).toCreateMap(uid)
                )
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun createProductionTarget(target: ProductionTarget): Result<Unit> {
        var path = "production_targets"
        return try {
            val uid = requireUserId()
            require(target.targetProductionQuantity > 0.0) { "Target production quantity must be > 0" }
            val docRef = db.collection("production_targets").document()
            path = docRef.path
            val accepted = PerformanceCalculator.computeAcceptedProduction(
                target.actualProductionQuantity,
                target.rejectedQuantity
            )
            val batch = db.batch()
            batch.set(docRef, target.copy(acceptedQuantity = accepted).toCreateMap(uid))
            if (target.employeeUid.isNotBlank()) {
                val notifRef = db.collection("notifications").document()
                batch.set(
                    notifRef,
                    AppNotification(
                        recipientUid = target.employeeUid,
                        recipientEmployeeId = target.employeeId,
                        departmentId = target.departmentId,
                        type = "TARGET_ASSIGNED",
                        title = "New Production Target Assigned",
                        message = "${target.productName}: ${target.targetProductionQuantity.toInt()} units assigned.",
                        relatedId = docRef.id,
                        relatedType = "PRODUCTION",
                        read = false,
                        demoData = target.demoData
                    ).toCreateMap(uid)
                )
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun createWorkTask(task: WorkTask): Result<Unit> {
        var path = "tasks"
        return try {
            val uid = requireUserId()
            require(task.title.trim().length >= 2) { "Task title must be at least 2 characters" }
            val docRef = db.collection("tasks").document()
            path = docRef.path
            val batch = db.batch()
            batch.set(docRef, task.toCreateMap(uid))
            if (task.assignedEmployeeUid.isNotBlank()) {
                val notifRef = db.collection("notifications").document()
                batch.set(
                    notifRef,
                    AppNotification(
                        recipientUid = task.assignedEmployeeUid,
                        recipientEmployeeId = task.assignedEmployeeId,
                        departmentId = task.departmentId,
                        type = "TASK_ASSIGNED",
                        title = "New Task Assigned",
                        message = "${task.taskCode}: ${task.title} (${task.priority})",
                        relatedId = docRef.id,
                        relatedType = "TASK",
                        read = false,
                        demoData = task.demoData
                    ).toCreateMap(uid)
                )
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateSalesTarget(target: SalesTarget): Result<Unit> {
        val path = "sales_targets/${target.id}"
        return try {
            val uid = requireUserId()
            require(target.id.isNotBlank()) { "Invalid sales target ID" }
            require(target.targetSalesAmount > 0.0 || target.targetQuantity > 0.0) {
                "Sales target amount or quantity must be greater than 0"
            }
            require(target.endDate >= target.startDate) { "End date cannot be before start date" }
            val updates = mutableMapOf<String, Any>(
                "employeeUid" to target.employeeUid,
                "employeeId" to target.employeeId,
                "employeeName" to target.employeeName,
                "employeeEmail" to target.employeeEmail,
                "departmentId" to target.departmentId,
                "departmentName" to target.departmentName,
                "targetQuantity" to target.targetQuantity,
                "targetSalesAmount" to target.targetSalesAmount,
                "startDate" to target.startDate,
                "endDate" to target.endDate,
                "reportingFrequency" to target.reportingFrequency,
                "status" to target.status,
                "updatedAt" to FieldValue.serverTimestamp(),
                "updatedBy" to uid
            )
            target.customerName?.takeIf { it.isNotBlank() }?.let { updates["customerName"] = it }
            target.productName?.takeIf { it.isNotBlank() }?.let { updates["productName"] = it }
            target.remarks?.takeIf { it.isNotBlank() }?.let { updates["remarks"] = it }
            db.collection("sales_targets").document(target.id).update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteSalesTarget(targetId: String): Result<Unit> {
        val path = "sales_targets/$targetId"
        return try {
            requireUserId()
            require(targetId.isNotBlank()) { "Invalid sales target ID" }
            db.collection("sales_targets").document(targetId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun updateProductionTarget(target: ProductionTarget): Result<Unit> {
        val path = "production_targets/${target.id}"
        return try {
            val uid = requireUserId()
            require(target.id.isNotBlank()) { "Invalid production target ID" }
            require(target.targetProductionQuantity > 0.0) { "Target production quantity must be > 0" }
            require(target.endDate >= target.startDate) { "End date cannot be before start date" }
            val updates = mutableMapOf<String, Any>(
                "employeeUid" to target.employeeUid,
                "employeeId" to target.employeeId,
                "employeeName" to target.employeeName,
                "employeeEmail" to target.employeeEmail,
                "departmentId" to target.departmentId,
                "departmentName" to target.departmentName,
                "productName" to target.productName.trim(),
                "productCode" to target.productCode.trim(),
                "targetProductionQuantity" to target.targetProductionQuantity,
                "startDate" to target.startDate,
                "endDate" to target.endDate,
                "shift" to target.shift,
                "status" to target.status,
                "updatedAt" to FieldValue.serverTimestamp(),
                "updatedBy" to uid
            )
            target.productionLine?.takeIf { it.isNotBlank() }?.let { updates["productionLine"] = it }
            target.remarks?.takeIf { it.isNotBlank() }?.let { updates["remarks"] = it }
            db.collection("production_targets").document(target.id).update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteProductionTarget(targetId: String): Result<Unit> {
        val path = "production_targets/$targetId"
        return try {
            requireUserId()
            require(targetId.isNotBlank()) { "Invalid production target ID" }
            db.collection("production_targets").document(targetId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun updateWorkTask(task: WorkTask): Result<Unit> {
        val path = "tasks/${task.id}"
        return try {
            val uid = requireUserId()
            require(task.id.isNotBlank()) { "Invalid task ID" }
            require(task.title.trim().length >= 2) { "Task title must be at least 2 characters" }
            require(task.deadline >= task.startDate) { "Deadline cannot be before start date" }
            val updates = mutableMapOf<String, Any>(
                "title" to task.title.trim(),
                "description" to task.description.trim(),
                "assignedEmployeeUid" to task.assignedEmployeeUid,
                "assignedEmployeeId" to task.assignedEmployeeId,
                "assignedEmployeeName" to task.assignedEmployeeName,
                "assignedEmployeeEmail" to task.assignedEmployeeEmail,
                "departmentId" to task.departmentId,
                "departmentName" to task.departmentName,
                "priority" to task.priority,
                "startDate" to task.startDate,
                "deadline" to task.deadline,
                "estimatedHours" to task.estimatedHours,
                "status" to task.status,
                "updatedAt" to FieldValue.serverTimestamp(),
                "updatedBy" to uid
            )
            task.supervisorRemarks?.takeIf { it.isNotBlank() }?.let { updates["supervisorRemarks"] = it }
            db.collection("tasks").document(task.id).update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteWorkTask(taskId: String): Result<Unit> {
        val path = "tasks/$taskId"
        return try {
            requireUserId()
            require(taskId.isNotBlank()) { "Invalid task ID" }
            db.collection("tasks").document(taskId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- DAILY PROGRESS SUBMISSION & CONCURRENT-SAFE ATOMIC UPDATES ---

    suspend fun submitSalesDailyProgress(
        target: SalesTarget,
        todaySalesAmount: Double,
        todaySalesQty: Double,
        customerName: String?,
        remarks: String,
        attachmentNote: String?,
        actorName: String,
        attachment: TaskAttachment? = null
    ): Result<Unit> {
        val targetPath = "sales_targets/${target.id}"
        return try {
            val uid = requireUserId()
            require(todaySalesAmount >= 0.0 && todaySalesQty >= 0.0) { "Negative values are not allowed" }
            require(todaySalesAmount > 0.0 || todaySalesQty > 0.0) { "Enter today's sales amount or quantity" }

            // Transaction prevents concurrent submissions from overwriting each other
            db.runTransaction { tx ->
                val targetRef = db.collection("sales_targets").document(target.id)
                val snap = tx.get(targetRef)
                val latestAmt = snap.getDouble("actualSalesAmount") ?: target.actualSalesAmount
                val latestQty = snap.getDouble("actualSalesQuantity") ?: target.actualSalesQuantity
                val targetAmt = snap.getDouble("targetSalesAmount") ?: target.targetSalesAmount
                val targetQty = snap.getDouble("targetQuantity") ?: target.targetQuantity

                val newAmt = latestAmt + todaySalesAmount
                val newQty = latestQty + todaySalesQty
                val pct = PerformanceCalculator.computeSalesAchievementPct(newAmt, targetAmt, newQty, targetQty)
                val newStatus = if (pct >= 100.0) TargetStatus.COMPLETED.name else TargetStatus.IN_PROGRESS.name
                val remaining = if (targetAmt > 0.0) PerformanceCalculator.computeRemaining(targetAmt, newAmt)
                else PerformanceCalculator.computeRemaining(targetQty, newQty)

                tx.update(
                    targetRef,
                    mapOf(
                        "actualSalesAmount" to newAmt,
                        "actualSalesQuantity" to newQty,
                        "status" to newStatus,
                        "remarks" to remarks.ifBlank { snap.getString("remarks") ?: "" },
                        "updatedAt" to FieldValue.serverTimestamp(),
                        "updatedBy" to uid
                    )
                )

                val progressRef = db.collection("daily_progress").document()
                val entry = DailyProgressEntry(
                    entryDate = PerformanceCalculator.todayIso(),
                    recordType = "SALES",
                    targetId = target.id,
                    targetTitle = "${target.targetCode} ${target.productName ?: target.customerName ?: "Sales"}".trim(),
                    employeeUid = uid,
                    employeeId = target.employeeId,
                    employeeName = target.employeeName.ifBlank { actorName },
                    departmentId = target.departmentId,
                    departmentName = target.departmentName,
                    todaySalesAmount = todaySalesAmount,
                    todaySalesQuantity = todaySalesQty,
                    customerName = customerName,
                    cumulativeAchievement = if (targetAmt > 0.0) newAmt else newQty,
                    remainingTarget = remaining,
                    remarks = remarks,
                    attachmentNote = attachmentNote,
                    editCount = 0,
                    demoData = target.demoData
                )
                tx.set(progressRef, entry.toCreateMap(uid))

                if (attachment != null) {
                    val attRef = db.collection("task_attachments").document()
                    tx.set(attRef, attachment.copy(progressId = progressRef.id, employeeUid = uid).toCreateMap(uid))
                }
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, targetPath)
            Result.failure(e)
        }
    }

    suspend fun submitProductionDailyProgress(
        target: ProductionTarget,
        todayProducedQty: Double,
        todayRejectedQty: Double,
        remarks: String,
        attachmentNote: String?,
        actorName: String,
        attachment: TaskAttachment? = null
    ): Result<Unit> {
        val targetPath = "production_targets/${target.id}"
        return try {
            val uid = requireUserId()
            require(todayProducedQty > 0.0) { "Produced quantity must be greater than 0" }
            require(todayRejectedQty >= 0.0 && todayRejectedQty <= todayProducedQty) {
                "Rejected quantity must be between 0 and today's produced quantity"
            }

            db.runTransaction { tx ->
                val targetRef = db.collection("production_targets").document(target.id)
                val snap = tx.get(targetRef)
                val latestActual = snap.getDouble("actualProductionQuantity") ?: target.actualProductionQuantity
                val latestRejected = snap.getDouble("rejectedQuantity") ?: target.rejectedQuantity
                val targetQty = snap.getDouble("targetProductionQuantity") ?: target.targetProductionQuantity

                val newActual = latestActual + todayProducedQty
                val newRejected = latestRejected + todayRejectedQty
                val newAccepted = PerformanceCalculator.computeAcceptedProduction(newActual, newRejected)
                val pct = PerformanceCalculator.computeProductionAchievementPct(newAccepted, targetQty)
                val newStatus = if (pct >= 100.0) TargetStatus.COMPLETED.name else TargetStatus.IN_PROGRESS.name
                val remaining = PerformanceCalculator.computeRemaining(targetQty, newAccepted)
                val todayAccepted = PerformanceCalculator.computeAcceptedProduction(todayProducedQty, todayRejectedQty)

                tx.update(
                    targetRef,
                    mapOf(
                        "actualProductionQuantity" to newActual,
                        "rejectedQuantity" to newRejected,
                        "acceptedQuantity" to newAccepted,
                        "status" to newStatus,
                        "remarks" to remarks.ifBlank { snap.getString("remarks") ?: "" },
                        "updatedAt" to FieldValue.serverTimestamp(),
                        "updatedBy" to uid
                    )
                )

                val progressRef = db.collection("daily_progress").document()
                val entry = DailyProgressEntry(
                    entryDate = PerformanceCalculator.todayIso(),
                    recordType = "PRODUCTION",
                    targetId = target.id,
                    targetTitle = "${target.targetCode} - ${target.productName}",
                    employeeUid = uid,
                    employeeId = target.employeeId,
                    employeeName = target.employeeName.ifBlank { actorName },
                    departmentId = target.departmentId,
                    departmentName = target.departmentName,
                    todayProductionQty = todayProducedQty,
                    todayRejectedQty = todayRejectedQty,
                    todayAcceptedQty = todayAccepted,
                    cumulativeAchievement = newAccepted,
                    remainingTarget = remaining,
                    remarks = remarks,
                    attachmentNote = attachmentNote,
                    editCount = 0,
                    demoData = target.demoData
                )
                tx.set(progressRef, entry.toCreateMap(uid))

                if (attachment != null) {
                    val attRef = db.collection("task_attachments").document()
                    tx.set(attRef, attachment.copy(progressId = progressRef.id, employeeUid = uid).toCreateMap(uid))
                }
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, targetPath)
            Result.failure(e)
        }
    }

    suspend fun submitTaskDailyProgress(
        task: WorkTask,
        newProgressPct: Int,
        hoursSpentToday: Double,
        workDescription: String,
        submitForVerification: Boolean,
        attachmentNote: String?,
        actorName: String,
        attachment: TaskAttachment? = null
    ): Result<Unit> {
        val taskPath = "tasks/${task.id}"
        return try {
            val uid = requireUserId()
            require(newProgressPct in 0..100) { "Progress percentage must be 0..100" }
            require(hoursSpentToday >= 0.0) { "Hours spent cannot be negative" }

            // Business rule: Employee NEVER directly sets COMPLETED; 100% requires submission -> PENDING_APPROVAL
            val nextStatus = if (submitForVerification) {
                TaskStatus.PENDING_APPROVAL.name
            } else {
                TaskStatus.IN_PROGRESS.name
            }

            db.runTransaction { tx ->
                val taskRef = db.collection("tasks").document(task.id)
                val snap = tx.get(taskRef)
                val latestHours = snap.getDouble("actualHours") ?: task.actualHours
                val latestAttCount = (snap.getLong("attachmentCount") ?: task.attachmentCount.toLong()).toInt()

                tx.update(
                    taskRef,
                    mapOf(
                        "progressPercentage" to newProgressPct,
                        "actualHours" to (latestHours + hoursSpentToday),
                        "status" to nextStatus,
                        "employeeRemarks" to workDescription.take(500),
                        "attachmentCount" to if (attachment != null) latestAttCount + 1 else latestAttCount,
                        "updatedAt" to FieldValue.serverTimestamp(),
                        "updatedBy" to uid
                    )
                )

                val progressRef = db.collection("daily_progress").document()
                val entry = DailyProgressEntry(
                    entryDate = PerformanceCalculator.todayIso(),
                    recordType = "TASK",
                    targetId = task.id,
                    targetTitle = "${task.taskCode}: ${task.title}",
                    employeeUid = uid,
                    employeeId = task.assignedEmployeeId,
                    employeeName = task.assignedEmployeeName.ifBlank { actorName },
                    departmentId = task.departmentId,
                    departmentName = task.departmentName,
                    taskProgressPct = newProgressPct,
                    hoursSpent = hoursSpentToday,
                    workDescription = workDescription,
                    cumulativeAchievement = newProgressPct.toDouble(),
                    remainingTarget = (100 - newProgressPct).toDouble(),
                    remarks = workDescription.take(500),
                    attachmentNote = attachmentNote,
                    editCount = 0,
                    demoData = task.demoData
                )
                tx.set(progressRef, entry.toCreateMap(uid))

                if (attachment != null) {
                    val attRef = db.collection("task_attachments").document()
                    tx.set(attRef, attachment.copy(progressId = progressRef.id, employeeUid = uid).toCreateMap(uid))
                }
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, taskPath)
            Result.failure(e)
        }
    }

    suspend fun editDailyProgressWithAudit(
        original: DailyProgressEntry,
        newSalesAmount: Double,
        newProductionQty: Double,
        newRejectedQty: Double,
        newTaskPct: Int,
        newRemarks: String,
        actorName: String
    ): Result<Unit> {
        val path = "daily_progress/${original.id}"
        return try {
            val uid = requireUserId()
            require(original.id.isNotBlank()) { "Missing progress entry ID" }
            val accepted = PerformanceCalculator.computeAcceptedProduction(newProductionQty, newRejectedQty)

            val batch = db.batch()
            val entryRef = db.collection("daily_progress").document(original.id)
            batch.update(
                entryRef,
                mapOf(
                    "todaySalesAmount" to newSalesAmount,
                    "todayProductionQty" to newProductionQty,
                    "todayRejectedQty" to newRejectedQty,
                    "todayAcceptedQty" to accepted,
                    "taskProgressPct" to newTaskPct,
                    "remarks" to newRemarks,
                    "editCount" to (original.editCount + 1),
                    "updatedAt" to FieldValue.serverTimestamp(),
                    "updatedBy" to uid
                )
            )

            val origVal = when (original.recordType) {
                "SALES" -> "Sales=${original.todaySalesAmount}, Remarks=${original.remarks}"
                "PRODUCTION" -> "Prod=${original.todayProductionQty}, Rej=${original.todayRejectedQty}"
                else -> "Progress=${original.taskProgressPct}%, Remarks=${original.remarks}"
            }
            val newVal = when (original.recordType) {
                "SALES" -> "Sales=$newSalesAmount, Remarks=$newRemarks"
                "PRODUCTION" -> "Prod=$newProductionQty, Rej=$newRejectedQty"
                else -> "Progress=$newTaskPct%, Remarks=$newRemarks"
            }

            val logRef = db.collection("audit_logs").document()
            batch.set(
                logRef,
                AuditLog(
                    entityType = "DAILY_PROGRESS",
                    entityId = original.id,
                    action = "EDIT_PROGRESS",
                    fieldChanged = original.recordType,
                    originalValue = origVal.take(450),
                    updatedValue = newVal.take(450),
                    actorUid = uid,
                    actorName = actorName,
                    employeeId = original.employeeId,
                    departmentId = original.departmentId,
                    demoData = original.demoData
                ).toCreateMap(uid)
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // --- APPROVALS & CHANGE REQUESTS ---

    suspend fun reviewTaskSubmission(
        task: WorkTask,
        approved: Boolean,
        supervisorRemarks: String,
        reviewerName: String
    ): Result<Unit> {
        val path = "tasks/${task.id}"
        return try {
            val uid = requireUserId()
            val batch = db.batch()
            val taskRef = db.collection("tasks").document(task.id)
            val newStatus = if (approved) TaskStatus.COMPLETED.name else TaskStatus.REJECTED.name
            val updateMap = mutableMapOf<String, Any>(
                "status" to newStatus,
                "supervisorRemarks" to supervisorRemarks.trim(),
                "updatedAt" to FieldValue.serverTimestamp(),
                "updatedBy" to uid
            )
            if (approved) {
                updateMap["completionDate"] = System.currentTimeMillis()
                updateMap["progressPercentage"] = 100
            }
            batch.update(taskRef, updateMap)

            val approvalRef = db.collection("approvals").document()
            batch.set(
                approvalRef,
                ApprovalRecord(
                    entityType = "TASK",
                    entityId = task.id,
                    entityTitle = "${task.taskCode}: ${task.title}",
                    employeeUid = task.assignedEmployeeUid,
                    employeeId = task.assignedEmployeeId,
                    employeeName = task.assignedEmployeeName,
                    departmentId = task.departmentId,
                    action = if (approved) "APPROVED" else "REJECTED",
                    reviewerUid = uid,
                    reviewerName = reviewerName,
                    remarks = supervisorRemarks.trim(),
                    demoData = task.demoData
                ).toCreateMap(uid)
            )

            if (task.assignedEmployeeUid.isNotBlank()) {
                val notifRef = db.collection("notifications").document()
                batch.set(
                    notifRef,
                    AppNotification(
                        recipientUid = task.assignedEmployeeUid,
                        recipientEmployeeId = task.assignedEmployeeId,
                        departmentId = task.departmentId,
                        type = if (approved) "TASK_APPROVED" else "TASK_REJECTED",
                        title = if (approved) "Task Approved" else "Task Needs Rework",
                        message = "${task.taskCode}: ${task.title} — ${supervisorRemarks.ifBlank { newStatus }}",
                        relatedId = task.id,
                        relatedType = "TASK",
                        read = false,
                        demoData = task.demoData
                    ).toCreateMap(uid)
                )
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun submitChangeRequest(request: TargetChangeRequest): Result<Unit> {
        var path = "target_change_requests"
        return try {
            val uid = requireUserId()
            require(request.reason.trim().length >= 3) { "Please provide a clear reason (min 3 characters)" }
            require(request.requestedValue.isNotBlank()) { "Requested value is required" }
            val docRef = db.collection("target_change_requests").document()
            path = docRef.path
            docRef.set(request.copy(employeeUid = uid).toCreateMap(uid)).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun reviewChangeRequest(
        request: TargetChangeRequest,
        approved: Boolean,
        reviewerRemarks: String,
        reviewerName: String
    ): Result<Unit> {
        val path = "target_change_requests/${request.id}"
        return try {
            val uid = requireUserId()
            val batch = db.batch()
            val reqRef = db.collection("target_change_requests").document(request.id)
            val status = if (approved) ChangeRequestStatus.APPROVED.name else ChangeRequestStatus.REJECTED.name

            batch.update(
                reqRef,
                mapOf(
                    "status" to status,
                    "reviewerUid" to uid,
                    "reviewerName" to reviewerName,
                    "reviewerRemarks" to reviewerRemarks.trim(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                    "updatedBy" to uid
                )
            )

            // If approved and requested value parses cleanly, apply modification to the target/task
            if (approved) {
                val parsedNumber = request.requestedValue.replace(",", "").replace("₹", "").trim().toDoubleOrNull()
                val parsedDate = com.example.domain.ExcelEngine.parseDateMillis(request.requestedValue)
                when (request.targetType) {
                    "SALES" -> {
                        val ref = db.collection("sales_targets").document(request.targetId)
                        if (request.requestedField.contains("Amount", ignoreCase = true) && parsedNumber != null) {
                            batch.update(ref, mapOf("targetSalesAmount" to parsedNumber, "updatedAt" to FieldValue.serverTimestamp(), "updatedBy" to uid))
                        } else if (request.requestedField.contains("Date", ignoreCase = true) && parsedDate != null) {
                            batch.update(ref, mapOf("endDate" to parsedDate, "updatedAt" to FieldValue.serverTimestamp(), "updatedBy" to uid))
                        }
                    }
                    "PRODUCTION" -> {
                        val ref = db.collection("production_targets").document(request.targetId)
                        if (request.requestedField.contains("Qty", ignoreCase = true) || request.requestedField.contains("Quantity", ignoreCase = true)) {
                            if (parsedNumber != null) {
                                batch.update(ref, mapOf("targetProductionQuantity" to parsedNumber, "updatedAt" to FieldValue.serverTimestamp(), "updatedBy" to uid))
                            }
                        } else if (request.requestedField.contains("Date", ignoreCase = true) && parsedDate != null) {
                            batch.update(ref, mapOf("endDate" to parsedDate, "updatedAt" to FieldValue.serverTimestamp(), "updatedBy" to uid))
                        }
                    }
                    "TASK" -> {
                        val ref = db.collection("tasks").document(request.targetId)
                        if (request.requestedField.contains("Deadline", ignoreCase = true) && parsedDate != null) {
                            batch.update(ref, mapOf("deadline" to parsedDate, "updatedAt" to FieldValue.serverTimestamp(), "updatedBy" to uid))
                        }
                    }
                }
            }

            if (request.employeeUid.isNotBlank()) {
                val notifRef = db.collection("notifications").document()
                batch.set(
                    notifRef,
                    AppNotification(
                        recipientUid = request.employeeUid,
                        recipientEmployeeId = request.employeeId,
                        departmentId = request.departmentId,
                        type = "TARGET_MODIFIED",
                        title = "Change Request $status",
                        message = "${request.targetTitle}: ${request.requestedField} -> ${request.requestedValue}",
                        relatedId = request.targetId,
                        relatedType = request.targetType,
                        read = false,
                        demoData = request.demoData
                    ).toCreateMap(uid)
                )
            }

            val logRef = db.collection("audit_logs").document()
            batch.set(
                logRef,
                AuditLog(
                    entityType = "CHANGE_REQUEST",
                    entityId = request.id,
                    action = status,
                    fieldChanged = request.requestedField,
                    originalValue = request.currentValue,
                    updatedValue = request.requestedValue,
                    actorUid = uid,
                    actorName = reviewerName,
                    employeeId = request.employeeId,
                    departmentId = request.departmentId,
                    demoData = request.demoData
                ).toCreateMap(uid)
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // --- BULK EXCEL IMPORT ---

    suspend fun commitExcelImport(
        fileName: String,
        rows: List<ValidatedImportRow>,
        overwriteDuplicates: Boolean,
        demoData: Boolean
    ): Result<ExcelImportRecord> {
        var path = "excel_import_history"
        return try {
            val uid = requireUserId()
            val batch = db.batch()
            var imported = 0
            var updated = 0
            var duplicatesSkipped = 0
            val errorLines = mutableListOf<String>()

            rows.forEach { row ->
                if (!row.isValid || row.resolvedEmployee == null) {
                    errorLines.add("Row ${row.rowNumber}: ${row.errors.joinToString("; ")}")
                    return@forEach
                }
                val emp = row.resolvedEmployee
                if (row.isDuplicate && !overwriteDuplicates) {
                    duplicatesSkipped++
                    return@forEach
                }

                when (row.targetType) {
                    "SALES" -> {
                        if (row.isDuplicate && row.duplicateTargetId != null) {
                            val ref = db.collection("sales_targets").document(row.duplicateTargetId)
                            batch.update(
                                ref,
                                mapOf(
                                    "targetQuantity" to row.targetQuantity,
                                    "targetSalesAmount" to row.targetAmount,
                                    "updatedAt" to FieldValue.serverTimestamp(),
                                    "updatedBy" to uid
                                )
                            )
                            updated++
                        } else {
                            val ref = db.collection("sales_targets").document()
                            val target = SalesTarget(
                                targetCode = "ST-IMP-${row.rowNumber}",
                                employeeUid = emp.uid,
                                employeeId = emp.employeeCode,
                                employeeName = emp.name,
                                employeeEmail = emp.email,
                                departmentId = emp.departmentId,
                                departmentName = emp.departmentName,
                                customerName = row.customerName.ifBlank { null },
                                productName = row.productName.ifBlank { null },
                                targetQuantity = row.targetQuantity,
                                targetSalesAmount = row.targetAmount,
                                startDate = row.startDateMillis,
                                endDate = row.endDateMillis,
                                status = TargetStatus.NOT_STARTED.name,
                                demoData = demoData
                            )
                            batch.set(ref, target.toCreateMap(uid))
                            imported++
                        }
                    }
                    "PRODUCTION" -> {
                        if (row.isDuplicate && row.duplicateTargetId != null) {
                            val ref = db.collection("production_targets").document(row.duplicateTargetId)
                            batch.update(
                                ref,
                                mapOf(
                                    "targetProductionQuantity" to row.targetQuantity,
                                    "updatedAt" to FieldValue.serverTimestamp(),
                                    "updatedBy" to uid
                                )
                            )
                            updated++
                        } else {
                            val ref = db.collection("production_targets").document()
                            val target = ProductionTarget(
                                targetCode = "PT-IMP-${row.rowNumber}",
                                employeeUid = emp.uid,
                                employeeId = emp.employeeCode,
                                employeeName = emp.name,
                                employeeEmail = emp.email,
                                departmentId = emp.departmentId,
                                departmentName = emp.departmentName,
                                productName = row.productName.ifBlank { "Industrial Unit" },
                                productCode = row.productCode.ifBlank { "NI-PROD" },
                                targetProductionQuantity = row.targetQuantity,
                                startDate = row.startDateMillis,
                                endDate = row.endDateMillis,
                                shift = row.shift,
                                status = TargetStatus.NOT_STARTED.name,
                                demoData = demoData
                            )
                            batch.set(ref, target.toCreateMap(uid))
                            imported++
                        }
                    }
                    else -> {
                        if (row.isDuplicate && row.duplicateTargetId != null) {
                            val ref = db.collection("tasks").document(row.duplicateTargetId)
                            batch.update(
                                ref,
                                mapOf(
                                    "priority" to row.priority,
                                    "deadline" to row.endDateMillis,
                                    "updatedAt" to FieldValue.serverTimestamp(),
                                    "updatedBy" to uid
                                )
                            )
                            updated++
                        } else {
                            val ref = db.collection("tasks").document()
                            val task = WorkTask(
                                taskCode = "TSK-IMP-${row.rowNumber}",
                                title = row.taskTitle.ifBlank { "Imported Task" },
                                description = "Allocated via Excel Import ($fileName)",
                                assignedEmployeeUid = emp.uid,
                                assignedEmployeeId = emp.employeeCode,
                                assignedEmployeeName = emp.name,
                                assignedEmployeeEmail = emp.email,
                                departmentId = emp.departmentId,
                                departmentName = emp.departmentName,
                                priority = row.priority,
                                assignedDate = System.currentTimeMillis(),
                                startDate = row.startDateMillis,
                                deadline = row.endDateMillis,
                                estimatedHours = 8.0,
                                status = TaskStatus.NOT_STARTED.name,
                                demoData = demoData
                            )
                            batch.set(ref, task.toCreateMap(uid))
                            imported++
                        }
                    }
                }
            }

            val historyRef = db.collection("excel_import_history").document()
            path = historyRef.path
            val summary = ExcelImportRecord(
                id = historyRef.id,
                fileName = fileName,
                targetType = rows.firstOrNull()?.targetType ?: "MIXED",
                totalRows = rows.size,
                importedCount = imported,
                updatedCount = updated,
                duplicateCount = duplicatesSkipped,
                failedCount = errorLines.size,
                errorSummary = errorLines.take(25).joinToString("\n"),
                departmentId = "",
                demoData = demoData
            )
            batch.set(historyRef, summary.toCreateMap(uid))
            batch.commit().await()
            Result.success(summary)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun commitEmployeeCsvImport(
        fileName: String,
        rows: List<ValidatedEmployeeCsvRow>,
        overwriteDuplicates: Boolean,
        demoData: Boolean
    ): Result<ExcelImportRecord> {
        var path = "employees"
        return try {
            val actorUid = requireUserId()
            val usersSnap = db.collection("users").get().await()
            val uidByEmail = usersSnap.documents.mapNotNull { doc ->
                val em = doc.getString("email")?.trim()?.lowercase().orEmpty()
                val resolved = doc.getString("uid")?.takeIf { it.isNotBlank() } ?: doc.id
                if (em.isNotBlank()) em to resolved else null
            }.toMap()
            val existingUserDocs = usersSnap.documents.map { it.id }.toSet()

            var imported = 0
            var updated = 0
            var duplicatesSkipped = 0
            val errorLines = mutableListOf<String>()
            val actionable = mutableListOf<ValidatedEmployeeCsvRow>()

            rows.forEach { row ->
                if (!row.isValid) {
                    errorLines.add("Row ${row.rowNumber}: ${row.errors.joinToString("; ")}")
                } else if (row.isDuplicate && !overwriteDuplicates) {
                    duplicatesSkipped++
                } else {
                    actionable.add(row)
                }
            }

            if (actionable.isEmpty()) {
                throw IllegalArgumentException("No valid new or updatable employee rows to import.")
            }

            actionable.chunked(180).forEach { chunk ->
                val batch = db.batch()
                chunk.forEach { item ->
                    val emp = item.employee
                    val linkedUid = item.existingUid.ifBlank {
                        uidByEmail[emp.email.trim().lowercase()].orEmpty()
                    }
                    if (item.isDuplicate && item.existingDocumentId != null) {
                        val ref = db.collection("employees").document(item.existingDocumentId)
                        path = ref.path
                        val empUpdates = mutableMapOf<String, Any>(
                            "name" to emp.name.trim(),
                            "mobileNumber" to emp.mobileNumber.trim(),
                            "email" to emp.email.trim(),
                            "departmentId" to emp.departmentId,
                            "departmentName" to emp.departmentName,
                            "designation" to emp.designation.trim(),
                            "category" to emp.category,
                            "reportingManagerId" to emp.reportingManagerId,
                            "reportingManagerName" to emp.reportingManagerName,
                            "dateOfJoining" to emp.dateOfJoining,
                            "loginId" to emp.email.trim(),
                            "role" to emp.role,
                            "accountStatus" to emp.accountStatus,
                            "updatedAt" to FieldValue.serverTimestamp(),
                            "updatedBy" to actorUid
                        )
                        if (linkedUid.isNotBlank() && item.existingUid.isBlank()) {
                            empUpdates["uid"] = linkedUid
                        }
                        batch.update(ref, empUpdates)
                        updated++
                    } else {
                        val ref = db.collection("employees").document()
                        path = ref.path
                        val toCreate = emp.copy(uid = linkedUid, demoData = demoData)
                        batch.set(ref, toCreate.toCreateMap(actorUid))
                        imported++
                    }

                    if (linkedUid.isNotBlank() && linkedUid in existingUserDocs) {
                        val userRef = db.collection("users").document(linkedUid)
                        batch.update(
                            userRef,
                            mapOf(
                                "role" to emp.role,
                                "employeeId" to emp.employeeCode,
                                "departmentId" to emp.departmentId,
                                "departmentName" to emp.departmentName,
                                "accountStatus" to emp.accountStatus,
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        )
                    }
                }
                batch.commit().await()
            }

            val metaBatch = db.batch()
            val historyRef = db.collection("excel_import_history").document()
            path = historyRef.path
            val summary = ExcelImportRecord(
                id = historyRef.id,
                fileName = fileName.take(200),
                targetType = "EMPLOYEES_CSV",
                totalRows = rows.size,
                importedCount = imported,
                updatedCount = updated,
                duplicateCount = duplicatesSkipped,
                failedCount = errorLines.size,
                errorSummary = errorLines.take(25).joinToString("\n").take(2000),
                departmentId = "",
                demoData = demoData
            )
            metaBatch.set(historyRef, summary.toCreateMap(actorUid))

            val logRef = db.collection("audit_logs").document()
            metaBatch.set(
                logRef,
                AuditLog(
                    entityType = "EMPLOYEE",
                    entityId = historyRef.id,
                    action = "BULK_CSV_IMPORT",
                    fieldChanged = "employeesMaster",
                    originalValue = fileName.take(200),
                    updatedValue = "Imported $imported, Updated $updated, Skipped $duplicatesSkipped, Errors ${errorLines.size}",
                    actorUid = actorUid,
                    actorName = auth.currentUser?.displayName ?: "Admin",
                    employeeId = "",
                    departmentId = "",
                    demoData = demoData
                ).toCreateMap(actorUid)
            )
            metaBatch.commit().await()
            Result.success(summary)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    // --- NOTIFICATIONS & SETTINGS ---

    suspend fun markNotificationRead(notificationId: String): Result<Unit> {
        val path = "notifications/$notificationId"
        return try {
            val uid = requireUserId()
            db.collection("notifications").document(notificationId).update(
                mapOf(
                    "read" to true,
                    "updatedAt" to FieldValue.serverTimestamp(),
                    "updatedBy" to uid
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun updatePreferredLanguage(langCode: String): Result<Unit> {
        return try {
            val uid = requireUserId()
            db.collection("users").document(uid).update(
                mapOf(
                    "preferredLanguage" to langCode,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "users/${auth.currentUser?.uid}")
            Result.failure(e)
        }
    }

    suspend fun saveAppSettings(settings: AppSettings): Result<Unit> {
        val path = "app_settings/global"
        return try {
            val uid = requireUserId()
            require(settings.salesWeight + settings.productionWeight + settings.taskWeight == 100) {
                "Weights must sum to 100%"
            }
            val ref = db.collection("app_settings").document("global")
            val snap = ref.get().await()
            if (snap.exists()) {
                ref.update(
                    mapOf(
                        "weightedScoringEnabled" to settings.weightedScoringEnabled,
                        "salesWeight" to settings.salesWeight,
                        "productionWeight" to settings.productionWeight,
                        "taskWeight" to settings.taskWeight,
                        "dailyReminderHour" to settings.dailyReminderHour,
                        "dailyReminderMinute" to settings.dailyReminderMinute,
                        "behindScheduleThresholdPct" to settings.behindScheduleThresholdPct,
                        "requireSupervisorApproval" to settings.requireSupervisorApproval,
                        "demoBannerVisible" to settings.demoBannerVisible,
                        "updatedAt" to FieldValue.serverTimestamp(),
                        "updatedBy" to uid
                    )
                ).await()
            } else {
                ref.set(settings.toCreateMap(uid)).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }
}
