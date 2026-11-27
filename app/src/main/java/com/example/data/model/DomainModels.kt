package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class UserRole(val label: String) {
    SUPER_ADMIN("Super Admin"),
    DEPARTMENT_ADMIN("Department Supervisor"),
    EMPLOYEE("Employee / Staff");

    companion object {
        fun fromRaw(raw: String?): UserRole =
            entries.firstOrNull { it.name == raw } ?: EMPLOYEE
    }
}

enum class AccountStatus(val label: String) {
    ACTIVE("Active"),
    INACTIVE("Inactive");

    companion object {
        fun fromRaw(raw: String?): AccountStatus =
            entries.firstOrNull { it.name == raw } ?: ACTIVE
    }
}

enum class TargetStatus(val label: String) {
    NOT_STARTED("Not Started"),
    IN_PROGRESS("In Progress"),
    PENDING_APPROVAL("Pending Approval"),
    COMPLETED("Completed"),
    OVERDUE("Overdue");

    companion object {
        fun fromRaw(raw: String?): TargetStatus =
            entries.firstOrNull { it.name == raw } ?: NOT_STARTED
    }
}

enum class TaskStatus(val label: String) {
    NOT_STARTED("Not Started"),
    IN_PROGRESS("In Progress"),
    PENDING_APPROVAL("Pending Approval"),
    COMPLETED("Completed"),
    OVERDUE("Overdue"),
    ON_HOLD("On Hold"),
    REJECTED("Rejected");

    companion object {
        fun fromRaw(raw: String?): TaskStatus =
            entries.firstOrNull { it.name == raw } ?: NOT_STARTED
    }
}

enum class TaskPriority(val label: String) {
    LOW("Low"),
    MEDIUM("Medium"),
    HIGH("High"),
    URGENT("Urgent");

    companion object {
        fun fromRaw(raw: String?): TaskPriority =
            entries.firstOrNull { it.name == raw } ?: MEDIUM
    }
}

enum class ReportingFrequency(val label: String) {
    DAILY("Daily"),
    WEEKLY("Weekly"),
    MONTHLY("Monthly");

    companion object {
        fun fromRaw(raw: String?): ReportingFrequency =
            entries.firstOrNull { it.name == raw } ?: MONTHLY
    }
}

enum class ShiftType(val label: String) {
    DAY("Day Shift"),
    NIGHT("Night Shift"),
    GENERAL("General Shift");

    companion object {
        fun fromRaw(raw: String?): ShiftType =
            entries.firstOrNull { it.name == raw } ?: GENERAL
    }
}

enum class TargetRecordType(val label: String) {
    SALES("Sales"),
    PRODUCTION("Production"),
    TASK("Task");

    companion object {
        fun fromRaw(raw: String?): TargetRecordType =
            entries.firstOrNull { it.name == raw } ?: TASK
    }
}

enum class ChangeRequestStatus(val label: String) {
    PENDING("Pending"),
    APPROVED("Approved"),
    REJECTED("Rejected");

    companion object {
        fun fromRaw(raw: String?): ChangeRequestStatus =
            entries.firstOrNull { it.name == raw } ?: PENDING
    }
}

object EmployeeCategories {
    val defaultCategories = listOf(
        "Sales Staff",
        "Production Staff",
        "Quality Control",
        "Maintenance",
        "Warehouse",
        "Dispatch",
        "Administration",
        "Other"
    )
}

@Keep
@IgnoreExtraProperties
data class UserAccount(
    @DocumentId val id: String = "",
    val uid: String = "",
    val email: String = "",
    val displayName: String = "",
    val role: String = UserRole.EMPLOYEE.name,
    val employeeId: String = "",
    val departmentId: String = "",
    val departmentName: String = "",
    val accountStatus: String = AccountStatus.ACTIVE.name,
    val preferredLanguage: String = "en",
    val photoUrl: String? = null,
    val fcmToken: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun roleEnum(): UserRole = UserRole.fromRaw(role)
    fun statusEnum(): AccountStatus = AccountStatus.fromRaw(accountStatus)

    fun toCreateMap(): Map<String, Any> {
        val raw = mutableMapOf<String, Any?>(
            "uid" to uid,
            "email" to email,
            "displayName" to displayName,
            "role" to role,
            "employeeId" to employeeId,
            "departmentId" to departmentId,
            "departmentName" to departmentName,
            "accountStatus" to accountStatus,
            "preferredLanguage" to preferredLanguage,
            "photoUrl" to photoUrl,
            "fcmToken" to fcmToken,
            "createdAt" to (createdAt ?: FieldValue.serverTimestamp()),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        @Suppress("UNCHECKED_CAST")
        return raw.filterValues { it != null } as Map<String, Any>
    }
}

@Keep
@IgnoreExtraProperties
data class Employee(
    @DocumentId val id: String = "",
    val employeeCode: String = "",
    val uid: String = "",
    val name: String = "",
    val mobileNumber: String = "",
    val email: String = "",
    val departmentId: String = "",
    val departmentName: String = "",
    val designation: String = "",
    val category: String = "Other",
    val reportingManagerId: String = "",
    val reportingManagerName: String = "",
    val dateOfJoining: String = "",
    val loginId: String = "",
    val role: String = UserRole.EMPLOYEE.name,
    val accountStatus: String = AccountStatus.ACTIVE.name,
    val demoData: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
    val createdBy: String = "",
    val updatedBy: String = ""
) {
    fun roleEnum(): UserRole = UserRole.fromRaw(role)
    fun statusEnum(): AccountStatus = AccountStatus.fromRaw(accountStatus)

    fun toCreateMap(actorUid: String): Map<String, Any> = mapOf(
        "employeeCode" to employeeCode,
        "uid" to uid,
        "name" to name,
        "mobileNumber" to mobileNumber,
        "email" to email,
        "departmentId" to departmentId,
        "departmentName" to departmentName,
        "designation" to designation,
        "category" to category,
        "reportingManagerId" to reportingManagerId,
        "reportingManagerName" to reportingManagerName,
        "dateOfJoining" to dateOfJoining,
        "loginId" to loginId,
        "role" to role,
        "accountStatus" to accountStatus,
        "demoData" to demoData,
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp(),
        "createdBy" to actorUid,
        "updatedBy" to actorUid
    )
}

@Keep
@IgnoreExtraProperties
data class Department(
    @DocumentId val id: String = "",
    val code: String = "",
    val name: String = "",
    val headEmployeeId: String = "",
    val headName: String = "",
    val active: Boolean = true,
    val demoData: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
    val createdBy: String = "",
    val updatedBy: String = ""
) {
    fun toCreateMap(actorUid: String): Map<String, Any> = mapOf(
        "code" to code,
        "name" to name,
        "headEmployeeId" to headEmployeeId,
        "headName" to headName,
        "active" to active,
        "demoData" to demoData,
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp(),
        "createdBy" to actorUid,
        "updatedBy" to actorUid
    )
}

@Keep
@IgnoreExtraProperties
data class Designation(
    @DocumentId val id: String = "",
    val title: String = "",
    val departmentId: String = "",
    val category: String = "",
    val active: Boolean = true,
    val demoData: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
    val createdBy: String = "",
    val updatedBy: String = ""
) {
    fun toCreateMap(actorUid: String): Map<String, Any> = mapOf(
        "title" to title,
        "departmentId" to departmentId,
        "category" to category,
        "active" to active,
        "demoData" to demoData,
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp(),
        "createdBy" to actorUid,
        "updatedBy" to actorUid
    )
}

@Keep
@IgnoreExtraProperties
data class SalesTarget(
    @DocumentId val id: String = "",
    val targetCode: String = "",
    val employeeUid: String = "",
    val employeeId: String = "",
    val employeeName: String = "",
    val employeeEmail: String = "",
    val departmentId: String = "",
    val departmentName: String = "",
    val customerName: String? = null,
    val productName: String? = null,
    val targetQuantity: Double = 0.0,
    val targetSalesAmount: Double = 0.0,
    val actualSalesQuantity: Double = 0.0,
    val actualSalesAmount: Double = 0.0,
    val startDate: Long = 0L,
    val endDate: Long = 0L,
    val reportingFrequency: String = ReportingFrequency.MONTHLY.name,
    val remarks: String? = null,
    val status: String = TargetStatus.NOT_STARTED.name,
    val demoData: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
    val createdBy: String = "",
    val updatedBy: String = ""
) {
    fun statusEnum(): TargetStatus = TargetStatus.fromRaw(status)
    fun frequencyEnum(): ReportingFrequency = ReportingFrequency.fromRaw(reportingFrequency)

    fun toCreateMap(actorUid: String): Map<String, Any> {
        val raw = mutableMapOf<String, Any?>(
            "targetCode" to targetCode,
            "employeeUid" to employeeUid,
            "employeeId" to employeeId,
            "employeeName" to employeeName,
            "employeeEmail" to employeeEmail,
            "departmentId" to departmentId,
            "departmentName" to departmentName,
            "customerName" to customerName?.takeIf { it.isNotBlank() },
            "productName" to productName?.takeIf { it.isNotBlank() },
            "targetQuantity" to targetQuantity,
            "targetSalesAmount" to targetSalesAmount,
            "actualSalesQuantity" to actualSalesQuantity,
            "actualSalesAmount" to actualSalesAmount,
            "startDate" to startDate,
            "endDate" to endDate,
            "reportingFrequency" to reportingFrequency,
            "remarks" to remarks?.takeIf { it.isNotBlank() },
            "status" to status,
            "demoData" to demoData,
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp(),
            "createdBy" to actorUid,
            "updatedBy" to actorUid
        )
        @Suppress("UNCHECKED_CAST")
        return raw.filterValues { it != null } as Map<String, Any>
    }
}

@Keep
@IgnoreExtraProperties
data class ProductionTarget(
    @DocumentId val id: String = "",
    val targetCode: String = "",
    val employeeUid: String = "",
    val employeeId: String = "",
    val employeeName: String = "",
    val employeeEmail: String = "",
    val departmentId: String = "",
    val departmentName: String = "",
    val productName: String = "",
    val productCode: String = "",
    val productionLine: String? = null,
    val targetProductionQuantity: Double = 0.0,
    val actualProductionQuantity: Double = 0.0,
    val rejectedQuantity: Double = 0.0,
    val acceptedQuantity: Double = 0.0,
    val startDate: Long = 0L,
    val endDate: Long = 0L,
    val shift: String = ShiftType.DAY.name,
    val remarks: String? = null,
    val status: String = TargetStatus.NOT_STARTED.name,
    val demoData: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
    val createdBy: String = "",
    val updatedBy: String = ""
) {
    fun statusEnum(): TargetStatus = TargetStatus.fromRaw(status)
    fun shiftEnum(): ShiftType = ShiftType.fromRaw(shift)

    fun toCreateMap(actorUid: String): Map<String, Any> {
        val raw = mutableMapOf<String, Any?>(
            "targetCode" to targetCode,
            "employeeUid" to employeeUid,
            "employeeId" to employeeId,
            "employeeName" to employeeName,
            "employeeEmail" to employeeEmail,
            "departmentId" to departmentId,
            "departmentName" to departmentName,
            "productName" to productName,
            "productCode" to productCode,
            "productionLine" to productionLine?.takeIf { it.isNotBlank() },
            "targetProductionQuantity" to targetProductionQuantity,
            "actualProductionQuantity" to actualProductionQuantity,
            "rejectedQuantity" to rejectedQuantity,
            "acceptedQuantity" to acceptedQuantity,
            "startDate" to startDate,
            "endDate" to endDate,
            "shift" to shift,
            "remarks" to remarks?.takeIf { it.isNotBlank() },
            "status" to status,
            "demoData" to demoData,
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp(),
            "createdBy" to actorUid,
            "updatedBy" to actorUid
        )
        @Suppress("UNCHECKED_CAST")
        return raw.filterValues { it != null } as Map<String, Any>
    }
}

@Keep
@IgnoreExtraProperties
data class WorkTask(
    @DocumentId val id: String = "",
    val taskCode: String = "",
    val title: String = "",
    val description: String = "",
    val assignedEmployeeUid: String = "",
    val assignedEmployeeId: String = "",
    val assignedEmployeeName: String = "",
    val assignedEmployeeEmail: String = "",
    val departmentId: String = "",
    val departmentName: String = "",
    val priority: String = TaskPriority.MEDIUM.name,
    val assignedDate: Long = 0L,
    val startDate: Long = 0L,
    val deadline: Long = 0L,
    val estimatedHours: Double = 0.0,
    val actualHours: Double = 0.0,
    val progressPercentage: Int = 0,
    val status: String = TaskStatus.NOT_STARTED.name,
    val employeeRemarks: String? = null,
    val supervisorRemarks: String? = null,
    val attachmentCount: Int = 0,
    val completionDate: Long? = null,
    val demoData: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
    val createdBy: String = "",
    val updatedBy: String = ""
) {
    fun statusEnum(): TaskStatus = TaskStatus.fromRaw(status)
    fun priorityEnum(): TaskPriority = TaskPriority.fromRaw(priority)

    fun toCreateMap(actorUid: String): Map<String, Any> {
        val raw = mutableMapOf<String, Any?>(
            "taskCode" to taskCode,
            "title" to title,
            "description" to description,
            "assignedEmployeeUid" to assignedEmployeeUid,
            "assignedEmployeeId" to assignedEmployeeId,
            "assignedEmployeeName" to assignedEmployeeName,
            "assignedEmployeeEmail" to assignedEmployeeEmail,
            "departmentId" to departmentId,
            "departmentName" to departmentName,
            "priority" to priority,
            "assignedDate" to assignedDate,
            "startDate" to startDate,
            "deadline" to deadline,
            "estimatedHours" to estimatedHours,
            "actualHours" to actualHours,
            "progressPercentage" to progressPercentage,
            "status" to status,
            "employeeRemarks" to employeeRemarks?.takeIf { it.isNotBlank() },
            "supervisorRemarks" to supervisorRemarks?.takeIf { it.isNotBlank() },
            "attachmentCount" to attachmentCount,
            "completionDate" to completionDate,
            "demoData" to demoData,
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp(),
            "createdBy" to actorUid,
            "updatedBy" to actorUid
        )
        @Suppress("UNCHECKED_CAST")
        return raw.filterValues { it != null } as Map<String, Any>
    }
}

@Keep
@IgnoreExtraProperties
data class DailyProgressEntry(
    @DocumentId val id: String = "",
    val entryDate: String = "",
    val recordType: String = TargetRecordType.SALES.name,
    val targetId: String = "",
    val targetTitle: String = "",
    val employeeUid: String = "",
    val employeeId: String = "",
    val employeeName: String = "",
    val departmentId: String = "",
    val departmentName: String = "",
    val todaySalesAmount: Double = 0.0,
    val todaySalesQuantity: Double = 0.0,
    val customerName: String? = null,
    val todayProductionQty: Double = 0.0,
    val todayRejectedQty: Double = 0.0,
    val todayAcceptedQty: Double = 0.0,
    val taskProgressPct: Int = 0,
    val hoursSpent: Double = 0.0,
    val workDescription: String = "",
    val cumulativeAchievement: Double = 0.0,
    val remainingTarget: Double = 0.0,
    val remarks: String = "",
    val attachmentNote: String? = null,
    val editCount: Int = 0,
    val demoData: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
    val createdBy: String = "",
    val updatedBy: String = ""
) {
    fun recordTypeEnum(): TargetRecordType = TargetRecordType.fromRaw(recordType)

    fun toCreateMap(actorUid: String): Map<String, Any> {
        val raw = mutableMapOf<String, Any?>(
            "entryDate" to entryDate,
            "recordType" to recordType,
            "targetId" to targetId,
            "targetTitle" to targetTitle,
            "employeeUid" to employeeUid,
            "employeeId" to employeeId,
            "employeeName" to employeeName,
            "departmentId" to departmentId,
            "departmentName" to departmentName,
            "todaySalesAmount" to todaySalesAmount,
            "todaySalesQuantity" to todaySalesQuantity,
            "customerName" to customerName?.takeIf { it.isNotBlank() },
            "todayProductionQty" to todayProductionQty,
            "todayRejectedQty" to todayRejectedQty,
            "todayAcceptedQty" to todayAcceptedQty,
            "taskProgressPct" to taskProgressPct,
            "hoursSpent" to hoursSpent,
            "workDescription" to workDescription,
            "cumulativeAchievement" to cumulativeAchievement,
            "remainingTarget" to remainingTarget,
            "remarks" to remarks,
            "attachmentNote" to attachmentNote?.takeIf { it.isNotBlank() },
            "editCount" to editCount,
            "demoData" to demoData,
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp(),
            "createdBy" to actorUid,
            "updatedBy" to actorUid
        )
        @Suppress("UNCHECKED_CAST")
        return raw.filterValues { it != null } as Map<String, Any>
    }
}

@Keep
@IgnoreExtraProperties
data class TaskAttachment(
    @DocumentId val id: String = "",
    val taskId: String = "",
    val progressId: String? = null,
    val employeeUid: String = "",
    val employeeId: String = "",
    val departmentId: String = "",
    val fileName: String = "",
    val mimeType: String = "",
    val sizeBytes: Long = 0L,
    val thumbnailBase64: String? = null,
    val notes: String? = null,
    val demoData: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
    val createdBy: String = "",
    val updatedBy: String = ""
) {
    fun toCreateMap(actorUid: String): Map<String, Any> {
        val raw = mutableMapOf<String, Any?>(
            "taskId" to taskId,
            "progressId" to progressId?.takeIf { it.isNotBlank() },
            "employeeUid" to employeeUid,
            "employeeId" to employeeId,
            "departmentId" to departmentId,
            "fileName" to fileName,
            "mimeType" to mimeType,
            "sizeBytes" to sizeBytes,
            "thumbnailBase64" to thumbnailBase64?.takeIf { it.isNotBlank() },
            "notes" to notes?.takeIf { it.isNotBlank() },
            "demoData" to demoData,
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp(),
            "createdBy" to actorUid,
            "updatedBy" to actorUid
        )
        @Suppress("UNCHECKED_CAST")
        return raw.filterValues { it != null } as Map<String, Any>
    }
}

@Keep
@IgnoreExtraProperties
data class AppNotification(
    @DocumentId val id: String = "",
    val recipientUid: String = "",
    val recipientEmployeeId: String = "",
    val departmentId: String = "",
    val type: String = "",
    val title: String = "",
    val message: String = "",
    val relatedId: String = "",
    val relatedType: String = "",
    val read: Boolean = false,
    val demoData: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
    val createdBy: String = "",
    val updatedBy: String = ""
) {
    fun toCreateMap(actorUid: String): Map<String, Any> = mapOf(
        "recipientUid" to recipientUid,
        "recipientEmployeeId" to recipientEmployeeId,
        "departmentId" to departmentId,
        "type" to type,
        "title" to title,
        "message" to message,
        "relatedId" to relatedId,
        "relatedType" to relatedType,
        "read" to read,
        "demoData" to demoData,
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp(),
        "createdBy" to actorUid,
        "updatedBy" to actorUid
    )
}

@Keep
@IgnoreExtraProperties
data class TargetChangeRequest(
    @DocumentId val id: String = "",
    val targetType: String = TargetRecordType.SALES.name,
    val targetId: String = "",
    val targetTitle: String = "",
    val employeeUid: String = "",
    val employeeId: String = "",
    val employeeName: String = "",
    val departmentId: String = "",
    val requestedField: String = "",
    val currentValue: String = "",
    val requestedValue: String = "",
    val reason: String = "",
    val status: String = ChangeRequestStatus.PENDING.name,
    val reviewerUid: String? = null,
    val reviewerName: String? = null,
    val reviewerRemarks: String? = null,
    val demoData: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
    val createdBy: String = "",
    val updatedBy: String = ""
) {
    fun statusEnum(): ChangeRequestStatus = ChangeRequestStatus.fromRaw(status)

    fun toCreateMap(actorUid: String): Map<String, Any> = mapOf(
        "targetType" to targetType,
        "targetId" to targetId,
        "targetTitle" to targetTitle,
        "employeeUid" to employeeUid,
        "employeeId" to employeeId,
        "employeeName" to employeeName,
        "departmentId" to departmentId,
        "requestedField" to requestedField,
        "currentValue" to currentValue,
        "requestedValue" to requestedValue,
        "reason" to reason,
        "status" to ChangeRequestStatus.PENDING.name,
        "demoData" to demoData,
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp(),
        "createdBy" to actorUid,
        "updatedBy" to actorUid
    )
}

@Keep
@IgnoreExtraProperties
data class ApprovalRecord(
    @DocumentId val id: String = "",
    val entityType: String = "",
    val entityId: String = "",
    val entityTitle: String = "",
    val employeeUid: String = "",
    val employeeId: String = "",
    val employeeName: String = "",
    val departmentId: String = "",
    val action: String = "APPROVED",
    val reviewerUid: String = "",
    val reviewerName: String = "",
    val remarks: String = "",
    val demoData: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
    val createdBy: String = "",
    val updatedBy: String = ""
) {
    fun toCreateMap(actorUid: String): Map<String, Any> = mapOf(
        "entityType" to entityType,
        "entityId" to entityId,
        "entityTitle" to entityTitle,
        "employeeUid" to employeeUid,
        "employeeId" to employeeId,
        "employeeName" to employeeName,
        "departmentId" to departmentId,
        "action" to action,
        "reviewerUid" to reviewerUid,
        "reviewerName" to reviewerName,
        "remarks" to remarks,
        "demoData" to demoData,
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp(),
        "createdBy" to actorUid,
        "updatedBy" to actorUid
    )
}

@Keep
@IgnoreExtraProperties
data class ExcelImportRecord(
    @DocumentId val id: String = "",
    val fileName: String = "",
    val targetType: String = "",
    val totalRows: Int = 0,
    val importedCount: Int = 0,
    val updatedCount: Int = 0,
    val duplicateCount: Int = 0,
    val failedCount: Int = 0,
    val errorSummary: String = "",
    val departmentId: String = "",
    val demoData: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
    val createdBy: String = "",
    val updatedBy: String = ""
) {
    fun toCreateMap(actorUid: String): Map<String, Any> = mapOf(
        "fileName" to fileName,
        "targetType" to targetType,
        "totalRows" to totalRows,
        "importedCount" to importedCount,
        "updatedCount" to updatedCount,
        "duplicateCount" to duplicateCount,
        "failedCount" to failedCount,
        "errorSummary" to errorSummary,
        "departmentId" to departmentId,
        "demoData" to demoData,
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp(),
        "createdBy" to actorUid,
        "updatedBy" to actorUid
    )
}

@Keep
@IgnoreExtraProperties
data class AuditLog(
    @DocumentId val id: String = "",
    val entityType: String = "",
    val entityId: String = "",
    val action: String = "",
    val fieldChanged: String = "",
    val originalValue: String = "",
    val updatedValue: String = "",
    val actorUid: String = "",
    val actorName: String = "",
    val employeeId: String = "",
    val departmentId: String = "",
    val demoData: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
    val createdBy: String = "",
    val updatedBy: String = ""
) {
    fun toCreateMap(actorUidParam: String): Map<String, Any> = mapOf(
        "entityType" to entityType,
        "entityId" to entityId,
        "action" to action,
        "fieldChanged" to fieldChanged,
        "originalValue" to originalValue,
        "updatedValue" to updatedValue,
        "actorUid" to actorUid,
        "actorName" to actorName,
        "employeeId" to employeeId,
        "departmentId" to departmentId,
        "demoData" to demoData,
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp(),
        "createdBy" to actorUidParam,
        "updatedBy" to actorUidParam
    )
}

@Keep
@IgnoreExtraProperties
data class AppSettings(
    @DocumentId val id: String = "",
    val weightedScoringEnabled: Boolean = false,
    val salesWeight: Int = 40,
    val productionWeight: Int = 40,
    val taskWeight: Int = 20,
    val dailyReminderHour: Int = 18,
    val dailyReminderMinute: Int = 0,
    val behindScheduleThresholdPct: Int = 65,
    val requireSupervisorApproval: Boolean = true,
    val demoBannerVisible: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
    val createdBy: String = "",
    val updatedBy: String = ""
) {
    fun toCreateMap(actorUid: String): Map<String, Any> = mapOf(
        "weightedScoringEnabled" to weightedScoringEnabled,
        "salesWeight" to salesWeight,
        "productionWeight" to productionWeight,
        "taskWeight" to taskWeight,
        "dailyReminderHour" to dailyReminderHour,
        "dailyReminderMinute" to dailyReminderMinute,
        "behindScheduleThresholdPct" to behindScheduleThresholdPct,
        "requireSupervisorApproval" to requireSupervisorApproval,
        "demoBannerVisible" to demoBannerVisible,
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp(),
        "createdBy" to actorUid,
        "updatedBy" to actorUid
    )
}
