package com.example.data.repository

import com.example.data.model.AccountStatus
import com.example.data.model.AppNotification
import com.example.data.model.AppSettings
import com.example.data.model.DailyProgressEntry
import com.example.data.model.Department
import com.example.data.model.Designation
import com.example.data.model.Employee
import com.example.data.model.ProductionTarget
import com.example.data.model.ReportingFrequency
import com.example.data.model.SalesTarget
import com.example.data.model.ShiftType
import com.example.data.model.TargetChangeRequest
import com.example.data.model.TargetStatus
import com.example.data.model.TaskPriority
import com.example.data.model.TaskStatus
import com.example.data.model.UserAccount
import com.example.data.model.UserRole
import com.example.data.model.WorkTask
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.tasks.await
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

object DemoDataSeeder {

    suspend fun seedOrganizationDemoData(db: FirebaseFirestore): Result<Unit> {
        val actorUid = Firebase.auth.currentUser?.uid
            ?: return Result.failure(IllegalStateException("Must be signed in"))
        return try {
            val cal = Calendar.getInstance()
            val monthStartCal = (cal.clone() as Calendar).apply {
                set(Calendar.DAY_OF_MONTH, 1)
                set(Calendar.HOUR_OF_DAY, 0)
                set(Calendar.MINUTE, 0)
            }
            val monthEndCal = (cal.clone() as Calendar).apply {
                set(Calendar.DAY_OF_MONTH, getActualMaximum(Calendar.DAY_OF_MONTH))
                set(Calendar.HOUR_OF_DAY, 23)
                set(Calendar.MINUTE, 59)
            }
            val startMs = monthStartCal.timeInMillis
            val endMs = monthEndCal.timeInMillis
            val nowMs = System.currentTimeMillis()
            val pastDueMs = nowMs - 3L * 24 * 60 * 60 * 1000
            val upcomingMs = nowMs + 4L * 24 * 60 * 60 * 1000

            val departments = listOf(
                "sales" to Department(code = "SLS", name = "Sales", headEmployeeId = "NI-SUP-1", headName = "Priya Nair", demoData = true),
                "production" to Department(code = "PRD", name = "Production", headEmployeeId = "NI-SUP-2", headName = "Harpreet Singh", demoData = true),
                "quality" to Department(code = "QAC", name = "Quality Control", headEmployeeId = "NI-SUP-2", headName = "Harpreet Singh", demoData = true),
                "maintenance" to Department(code = "MNT", name = "Maintenance", headEmployeeId = "NI-SUP-2", headName = "Harpreet Singh", demoData = true),
                "warehouse" to Department(code = "WHS", name = "Warehouse", headEmployeeId = "NI-SUP-1", headName = "Priya Nair", demoData = true),
                "dispatch" to Department(code = "DSP", name = "Dispatch", headEmployeeId = "NI-SUP-1", headName = "Priya Nair", demoData = true),
                "admin" to Department(code = "ADM", name = "Administration", headEmployeeId = "NI-ADM-0", headName = "Vikram Mehta", demoData = true)
            )

            val employees = listOf(
                // 1 Super Admin
                "demo_ni_adm0" to Employee(
                    employeeCode = "NI-ADM-0", uid = actorUid, name = "Vikram Mehta (DEMO)",
                    mobileNumber = "+919810010000", email = "it.helpdesk@nationalindustries.in",
                    departmentId = "admin", departmentName = "Administration",
                    designation = "Plant & Operations Director", category = "Administration",
                    reportingManagerId = "", reportingManagerName = "Board",
                    dateOfJoining = "2020-01-15", loginId = "it.helpdesk@nationalindustries.in",
                    role = UserRole.SUPER_ADMIN.name, accountStatus = AccountStatus.ACTIVE.name, demoData = true
                ),
                // 2 Department Supervisors
                "demo_ni_sup1" to Employee(
                    employeeCode = "NI-SUP-1", uid = "demo_uid_sup1", name = "Priya Nair (DEMO)",
                    mobileNumber = "+919810010001", email = "priya.nair@nationalindustries.in",
                    departmentId = "sales", departmentName = "Sales",
                    designation = "Regional Sales Manager", category = "Sales Staff",
                    reportingManagerId = "NI-ADM-0", reportingManagerName = "Vikram Mehta",
                    dateOfJoining = "2021-03-10", loginId = "priya.nair@nationalindustries.in",
                    role = UserRole.DEPARTMENT_ADMIN.name, accountStatus = AccountStatus.ACTIVE.name, demoData = true
                ),
                "demo_ni_sup2" to Employee(
                    employeeCode = "NI-SUP-2", uid = "demo_uid_sup2", name = "Harpreet Singh (DEMO)",
                    mobileNumber = "+919810010002", email = "harpreet.singh@nationalindustries.in",
                    departmentId = "production", departmentName = "Production",
                    designation = "Plant Production Supervisor", category = "Production Staff",
                    reportingManagerId = "NI-ADM-0", reportingManagerName = "Vikram Mehta",
                    dateOfJoining = "2021-06-01", loginId = "harpreet.singh@nationalindustries.in",
                    role = UserRole.DEPARTMENT_ADMIN.name, accountStatus = AccountStatus.ACTIVE.name, demoData = true
                ),
                // 2 Sales Employees
                "demo_ni001" to Employee(
                    employeeCode = "NI001", uid = "demo_uid_001", name = "Amit Kumar (DEMO)",
                    mobileNumber = "+919810010011", email = "amit.kumar@nationalindustries.in",
                    departmentId = "sales", departmentName = "Sales",
                    designation = "Senior Sales Executive", category = "Sales Staff",
                    reportingManagerId = "NI-SUP-1", reportingManagerName = "Priya Nair",
                    dateOfJoining = "2022-04-12", loginId = "amit.kumar@nationalindustries.in", demoData = true
                ),
                "demo_ni004" to Employee(
                    employeeCode = "NI004", uid = "demo_uid_004", name = "Neha Verma (DEMO)",
                    mobileNumber = "+919810010012", email = "neha.verma@nationalindustries.in",
                    departmentId = "sales", departmentName = "Sales",
                    designation = "Key Account Executive", category = "Sales Staff",
                    reportingManagerId = "NI-SUP-1", reportingManagerName = "Priya Nair",
                    dateOfJoining = "2023-01-18", loginId = "neha.verma@nationalindustries.in", demoData = true
                ),
                // 5 Production Employees
                "demo_ni002" to Employee(
                    employeeCode = "NI002", uid = "demo_uid_002", name = "Rajesh Kumar (DEMO)",
                    mobileNumber = "+919810010021", email = "rajesh.kumar@nationalindustries.in",
                    departmentId = "production", departmentName = "Production",
                    designation = "CNC Lead Operator", category = "Production Staff",
                    reportingManagerId = "NI-SUP-2", reportingManagerName = "Harpreet Singh",
                    dateOfJoining = "2021-09-05", loginId = "rajesh.kumar@nationalindustries.in", demoData = true
                ),
                "demo_ni003" to Employee(
                    employeeCode = "NI003", uid = "demo_uid_003", name = "Sunil Sharma (DEMO)",
                    mobileNumber = "+919810010022", email = "sunil.sharma@nationalindustries.in",
                    departmentId = "production", departmentName = "Production",
                    designation = "Lathe Specialist", category = "Production Staff",
                    reportingManagerId = "NI-SUP-2", reportingManagerName = "Harpreet Singh",
                    dateOfJoining = "2022-02-14", loginId = "sunil.sharma@nationalindustries.in", demoData = true
                ),
                "demo_ni005" to Employee(
                    employeeCode = "NI005", uid = "demo_uid_005", name = "Manoj Yadav (DEMO)",
                    mobileNumber = "+919810010023", email = "manoj.yadav@nationalindustries.in",
                    departmentId = "production", departmentName = "Production",
                    designation = "Assembly Technician", category = "Production Staff",
                    reportingManagerId = "NI-SUP-2", reportingManagerName = "Harpreet Singh",
                    dateOfJoining = "2022-11-21", loginId = "manoj.yadav@nationalindustries.in", demoData = true
                ),
                "demo_ni006" to Employee(
                    employeeCode = "NI006", uid = "demo_uid_006", name = "Gurpreet Kaur (DEMO)",
                    mobileNumber = "+919810010024", email = "gurpreet.kaur@nationalindustries.in",
                    departmentId = "production", departmentName = "Production",
                    designation = "Press Line Operator", category = "Production Staff",
                    reportingManagerId = "NI-SUP-2", reportingManagerName = "Harpreet Singh",
                    dateOfJoining = "2023-05-09", loginId = "gurpreet.kaur@nationalindustries.in", demoData = true
                ),
                "demo_ni007" to Employee(
                    employeeCode = "NI007", uid = "demo_uid_007", name = "Ramesh Tiwari (DEMO)",
                    mobileNumber = "+919810010025", email = "ramesh.tiwari@nationalindustries.in",
                    departmentId = "production", departmentName = "Production",
                    designation = "Forging Operator", category = "Production Staff",
                    reportingManagerId = "NI-SUP-2", reportingManagerName = "Harpreet Singh",
                    dateOfJoining = "2023-08-19", loginId = "ramesh.tiwari@nationalindustries.in", demoData = true
                ),
                // 1 Quality Employee
                "demo_ni008" to Employee(
                    employeeCode = "NI008", uid = "demo_uid_008", name = "Suresh Patel (DEMO)",
                    mobileNumber = "+919810010031", email = "suresh.patel@nationalindustries.in",
                    departmentId = "quality", departmentName = "Quality Control",
                    designation = "QA Inspector", category = "Quality Control",
                    reportingManagerId = "NI-SUP-2", reportingManagerName = "Harpreet Singh",
                    dateOfJoining = "2022-07-01", loginId = "suresh.patel@nationalindustries.in", demoData = true
                ),
                // 1 Maintenance Employee
                "demo_ni009" to Employee(
                    employeeCode = "NI009", uid = "demo_uid_009", name = "Deepak Singh (DEMO)",
                    mobileNumber = "+919810010041", email = "deepak.singh@nationalindustries.in",
                    departmentId = "maintenance", departmentName = "Maintenance",
                    designation = "Plant Maintenance Engineer", category = "Maintenance",
                    reportingManagerId = "NI-SUP-2", reportingManagerName = "Harpreet Singh",
                    dateOfJoining = "2021-12-11", loginId = "deepak.singh@nationalindustries.in", demoData = true
                ),
                // 1 Warehouse Employee
                "demo_ni010" to Employee(
                    employeeCode = "NI010", uid = "demo_uid_010", name = "Kavita Joshi (DEMO)",
                    mobileNumber = "+919810010051", email = "kavita.joshi@nationalindustries.in",
                    departmentId = "warehouse", departmentName = "Warehouse",
                    designation = "Inventory & Dispatch Coordinator", category = "Warehouse",
                    reportingManagerId = "NI-SUP-1", reportingManagerName = "Priya Nair",
                    dateOfJoining = "2023-02-27", loginId = "kavita.joshi@nationalindustries.in", demoData = true
                )
            )

            val salesTargets = listOf(
                "demo_st_001" to SalesTarget(
                    targetCode = "DEMO-ST-001", employeeUid = "demo_uid_001", employeeId = "NI001",
                    employeeName = "Amit Kumar (DEMO)", employeeEmail = "amit.kumar@nationalindustries.in",
                    departmentId = "sales", departmentName = "Sales",
                    customerName = "Apex Motors Pvt Ltd", productName = "Hydraulic Valves",
                    targetQuantity = 100.0, targetSalesAmount = 500000.0,
                    actualSalesQuantity = 74.0, actualSalesAmount = 370000.0,
                    startDate = startMs, endDate = endMs,
                    reportingFrequency = ReportingFrequency.MONTHLY.name,
                    remarks = "DEMO DATA: On-track regional sales", status = TargetStatus.IN_PROGRESS.name, demoData = true
                ),
                "demo_st_002" to SalesTarget(
                    targetCode = "DEMO-ST-002", employeeUid = "demo_uid_004", employeeId = "NI004",
                    employeeName = "Neha Verma (DEMO)", employeeEmail = "neha.verma@nationalindustries.in",
                    departmentId = "sales", departmentName = "Sales",
                    customerName = "Bharat Heavy Steel", productName = "Industrial Couplings",
                    targetQuantity = 80.0, targetSalesAmount = 350000.0,
                    actualSalesQuantity = 88.0, actualSalesAmount = 385000.0,
                    startDate = startMs, endDate = endMs,
                    reportingFrequency = ReportingFrequency.MONTHLY.name,
                    remarks = "DEMO DATA: Exceeded monthly quota (110%)", status = TargetStatus.COMPLETED.name, demoData = true
                )
            )

            val prodTargets = listOf(
                "demo_pt_001" to ProductionTarget(
                    targetCode = "DEMO-PT-001", employeeUid = "demo_uid_002", employeeId = "NI002",
                    employeeName = "Rajesh Kumar (DEMO)", employeeEmail = "rajesh.kumar@nationalindustries.in",
                    departmentId = "production", departmentName = "Production",
                    productName = "Precision Flange M12", productCode = "PF-M12", productionLine = "Line A",
                    targetProductionQuantity = 10000.0, actualProductionQuantity = 8600.0,
                    rejectedQuantity = 200.0, acceptedQuantity = 8400.0,
                    startDate = startMs, endDate = endMs, shift = ShiftType.DAY.name,
                    remarks = "DEMO DATA: High yield rate", status = TargetStatus.IN_PROGRESS.name, demoData = true
                ),
                "demo_pt_002" to ProductionTarget(
                    targetCode = "DEMO-PT-002", employeeUid = "demo_uid_003", employeeId = "NI003",
                    employeeName = "Sunil Sharma (DEMO)", employeeEmail = "sunil.sharma@nationalindustries.in",
                    departmentId = "production", departmentName = "Production",
                    productName = "Steel Shaft 40mm", productCode = "SS-040", productionLine = "Line B",
                    targetProductionQuantity = 8000.0, actualProductionQuantity = 4300.0,
                    rejectedQuantity = 260.0, acceptedQuantity = 4040.0,
                    startDate = startMs, endDate = endMs, shift = ShiftType.NIGHT.name,
                    remarks = "DEMO DATA: Needs attention on scrap rate", status = TargetStatus.IN_PROGRESS.name, demoData = true
                ),
                "demo_pt_003" to ProductionTarget(
                    targetCode = "DEMO-PT-003", employeeUid = "demo_uid_005", employeeId = "NI005",
                    employeeName = "Manoj Yadav (DEMO)", employeeEmail = "manoj.yadav@nationalindustries.in",
                    departmentId = "production", departmentName = "Production",
                    productName = "Valve Housing Cast", productCode = "VH-200", productionLine = "Line C",
                    targetProductionQuantity = 5000.0, actualProductionQuantity = 5250.0,
                    rejectedQuantity = 100.0, acceptedQuantity = 5150.0,
                    startDate = startMs, endDate = endMs, shift = ShiftType.DAY.name,
                    remarks = "DEMO DATA: Target achieved", status = TargetStatus.COMPLETED.name, demoData = true
                ),
                "demo_pt_004" to ProductionTarget(
                    targetCode = "DEMO-PT-004", employeeUid = "demo_uid_006", employeeId = "NI006",
                    employeeName = "Gurpreet Kaur (DEMO)", employeeEmail = "gurpreet.kaur@nationalindustries.in",
                    departmentId = "production", departmentName = "Production",
                    productName = "Stamped Bracket S8", productCode = "SB-008", productionLine = "Press 2",
                    targetProductionQuantity = 6000.0, actualProductionQuantity = 3900.0,
                    rejectedQuantity = 120.0, acceptedQuantity = 3780.0,
                    startDate = startMs, endDate = endMs, shift = ShiftType.GENERAL.name,
                    remarks = "DEMO DATA: Steady progress", status = TargetStatus.IN_PROGRESS.name, demoData = true
                ),
                "demo_pt_005" to ProductionTarget(
                    targetCode = "DEMO-PT-005", employeeUid = "demo_uid_007", employeeId = "NI007",
                    employeeName = "Ramesh Tiwari (DEMO)", employeeEmail = "ramesh.tiwari@nationalindustries.in",
                    departmentId = "production", departmentName = "Production",
                    productName = "Forged Gear Blank", productCode = "FG-110", productionLine = "Forge 1",
                    targetProductionQuantity = 4000.0, actualProductionQuantity = 1600.0,
                    rejectedQuantity = 180.0, acceptedQuantity = 1420.0,
                    startDate = startMs - 25L * 86400000L, endDate = pastDueMs, shift = ShiftType.NIGHT.name,
                    remarks = "DEMO DATA: Behind schedule due to die wear", status = TargetStatus.OVERDUE.name, demoData = true
                )
            )

            val tasks = listOf(
                "demo_tsk_001" to WorkTask(
                    taskCode = "DEMO-TSK-01", title = "ISO-9001 Batch Tensile Audit",
                    description = "Inspect tensile strength reports for Batch #44-49",
                    assignedEmployeeUid = "demo_uid_008", assignedEmployeeId = "NI008",
                    assignedEmployeeName = "Suresh Patel (DEMO)", assignedEmployeeEmail = "suresh.patel@nationalindustries.in",
                    departmentId = "quality", departmentName = "Quality Control",
                    priority = TaskPriority.HIGH.name, assignedDate = startMs, startDate = startMs, deadline = upcomingMs,
                    estimatedHours = 12.0, actualHours = 11.5, progressPercentage = 100,
                    status = TaskStatus.PENDING_APPROVAL.name, employeeRemarks = "All 6 batch certificates uploaded", demoData = true
                ),
                "demo_tsk_002" to WorkTask(
                    taskCode = "DEMO-TSK-02", title = "CNC Press Preventive Calibration",
                    description = "Laser alignment & coolant flush on Line A CNC presses",
                    assignedEmployeeUid = "demo_uid_009", assignedEmployeeId = "NI009",
                    assignedEmployeeName = "Deepak Singh (DEMO)", assignedEmployeeEmail = "deepak.singh@nationalindustries.in",
                    departmentId = "maintenance", departmentName = "Maintenance",
                    priority = TaskPriority.URGENT.name, assignedDate = startMs, startDate = startMs, deadline = pastDueMs,
                    estimatedHours = 16.0, actualHours = 9.0, progressPercentage = 55,
                    status = TaskStatus.OVERDUE.name, employeeRemarks = "Waiting for replacement servo seal", demoData = true
                ),
                "demo_tsk_003" to WorkTask(
                    taskCode = "DEMO-TSK-03", title = "Q4 Finished Goods Cycle Count",
                    description = "Verify Bay 1-4 pallet counts against ERP ledger",
                    assignedEmployeeUid = "demo_uid_010", assignedEmployeeId = "NI010",
                    assignedEmployeeName = "Kavita Joshi (DEMO)", assignedEmployeeEmail = "kavita.joshi@nationalindustries.in",
                    departmentId = "warehouse", departmentName = "Warehouse",
                    priority = TaskPriority.MEDIUM.name, assignedDate = startMs, startDate = startMs, deadline = upcomingMs,
                    estimatedHours = 10.0, actualHours = 10.0, progressPercentage = 100,
                    status = TaskStatus.COMPLETED.name, supervisorRemarks = "Zero variance confirmed", completionDate = nowMs, demoData = true
                ),
                "demo_tsk_004" to WorkTask(
                    taskCode = "DEMO-TSK-04", title = "Enterprise Distributor Renewal Deck",
                    description = "Finalize FY27 pricing slabs for North Zone dealers",
                    assignedEmployeeUid = "demo_uid_001", assignedEmployeeId = "NI001",
                    assignedEmployeeName = "Amit Kumar (DEMO)", assignedEmployeeEmail = "amit.kumar@nationalindustries.in",
                    departmentId = "sales", departmentName = "Sales",
                    priority = TaskPriority.HIGH.name, assignedDate = startMs, startDate = startMs, deadline = upcomingMs,
                    estimatedHours = 8.0, actualHours = 5.0, progressPercentage = 65,
                    status = TaskStatus.IN_PROGRESS.name, employeeRemarks = "8 of 12 dealer tiers reviewed", demoData = true
                )
            )

            val batch = db.batch()
            departments.forEach { (id, d) ->
                batch.set(db.collection("departments").document(id), d.toCreateMap(actorUid))
            }
            batch.set(
                db.collection("designations").document("demo_des_sales"),
                Designation(title = "Senior Sales Executive", departmentId = "sales", category = "Sales Staff", demoData = true).toCreateMap(actorUid)
            )
            batch.set(
                db.collection("designations").document("demo_des_prod"),
                Designation(title = "CNC Lead Operator", departmentId = "production", category = "Production Staff", demoData = true).toCreateMap(actorUid)
            )
            employees.forEach { (id, e) ->
                batch.set(db.collection("employees").document(id), e.toCreateMap(actorUid))
            }
            salesTargets.forEach { (id, st) ->
                batch.set(db.collection("sales_targets").document(id), st.toCreateMap(actorUid))
            }
            prodTargets.forEach { (id, pt) ->
                batch.set(db.collection("production_targets").document(id), pt.toCreateMap(actorUid))
            }
            tasks.forEach { (id, t) ->
                batch.set(db.collection("tasks").document(id), t.toCreateMap(actorUid))
            }

            // 30 days of realistic daily progress entries
            val isoFmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)
            for (dayOffset in 0 until 30 step 2) {
                val dCal = (cal.clone() as Calendar).apply { add(Calendar.DAY_OF_YEAR, -dayOffset) }
                val dateStr = isoFmt.format(dCal.time)
                val salesDayAmt = 18000.0 + ((30 - dayOffset) * 750.0)
                batch.set(
                    db.collection("daily_progress").document("demo_dp_sales_$dayOffset"),
                    DailyProgressEntry(
                        entryDate = dateStr, recordType = "SALES", targetId = "demo_st_001",
                        targetTitle = "DEMO-ST-001 Hydraulic Valves",
                        employeeUid = "demo_uid_001", employeeId = "NI001", employeeName = "Amit Kumar (DEMO)",
                        departmentId = "sales", departmentName = "Sales",
                        todaySalesAmount = salesDayAmt, todaySalesQuantity = 4.0, customerName = "Apex Motors",
                        cumulativeAchievement = 370000.0, remainingTarget = 130000.0,
                        remarks = "DEMO DATA daily sales order log", demoData = true
                    ).toCreateMap(actorUid)
                )
                val prodDayQty = 480.0 + (dayOffset % 5) * 35.0
                val rejDayQty = 12.0 + (dayOffset % 3) * 4.0
                batch.set(
                    db.collection("daily_progress").document("demo_dp_prod_$dayOffset"),
                    DailyProgressEntry(
                        entryDate = dateStr, recordType = "PRODUCTION", targetId = "demo_pt_001",
                        targetTitle = "DEMO-PT-001 Precision Flange M12",
                        employeeUid = "demo_uid_002", employeeId = "NI002", employeeName = "Rajesh Kumar (DEMO)",
                        departmentId = "production", departmentName = "Production",
                        todayProductionQty = prodDayQty, todayRejectedQty = rejDayQty,
                        todayAcceptedQty = prodDayQty - rejDayQty,
                        cumulativeAchievement = 8400.0, remainingTarget = 1600.0,
                        remarks = "DEMO DATA shift output", demoData = true
                    ).toCreateMap(actorUid)
                )
            }

            batch.set(
                db.collection("target_change_requests").document("demo_cr_001"),
                TargetChangeRequest(
                    targetType = "PRODUCTION", targetId = "demo_pt_005",
                    targetTitle = "DEMO-PT-005 Forged Gear Blank",
                    employeeUid = "demo_uid_007", employeeId = "NI007", employeeName = "Ramesh Tiwari (DEMO)",
                    departmentId = "production", requestedField = "End Date",
                    currentValue = "Past Due", requestedValue = "05-12-2026",
                    reason = "DEMO DATA: Die replacement completed; requesting 7-day extension",
                    status = "PENDING", demoData = true
                ).toCreateMap(actorUid)
            )

            batch.set(
                db.collection("notifications").document("demo_notif_001"),
                AppNotification(
                    recipientUid = actorUid, recipientEmployeeId = "NI-ADM-0",
                    departmentId = "quality", type = "TASK_COMPLETED",
                    title = "DEMO DATA: Task Awaiting Approval",
                    message = "Suresh Patel submitted DEMO-TSK-01 (ISO-9001 Batch Tensile Audit) for verification.",
                    relatedId = "demo_tsk_001", relatedType = "TASK", read = false, demoData = true
                ).toCreateMap(actorUid)
            )

            batch.set(
                db.collection("app_settings").document("global"),
                AppSettings(weightedScoringEnabled = true).toCreateMap(actorUid)
            )

            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "demo_seed")
            Result.failure(e)
        }
    }

    suspend fun seedPersonalEmployeeDemoWorkspace(
        db: FirebaseFirestore,
        account: UserAccount
    ): Result<Unit> {
        val uid = Firebase.auth.currentUser?.uid
            ?: return Result.failure(IllegalStateException("Must be signed in"))
        return try {
            val cal = Calendar.getInstance()
            val startMs = (cal.clone() as Calendar).apply { set(Calendar.DAY_OF_MONTH, 1) }.timeInMillis
            val endMs = (cal.clone() as Calendar).apply { set(Calendar.DAY_OF_MONTH, getActualMaximum(Calendar.DAY_OF_MONTH)) }.timeInMillis
            val upcomingMs = System.currentTimeMillis() + 5L * 86400000L
            val pastDueMs = System.currentTimeMillis() - 2L * 86400000L
            val empId = account.employeeId.ifBlank { "NI-EMP" }
            val deptId = account.departmentId.ifBlank { "sales" }
            val deptName = account.departmentName.ifBlank { "Sales" }

            val batch = db.batch()
            batch.set(
                db.collection("sales_targets").document("demo_personal_st_$uid"),
                SalesTarget(
                    targetCode = "DEMO-MY-ST1", employeeUid = uid, employeeId = empId,
                    employeeName = account.displayName, employeeEmail = account.email,
                    departmentId = deptId, departmentName = deptName,
                    customerName = "Apex Motors (DEMO)", productName = "Hydraulic Valves",
                    targetQuantity = 100.0, targetSalesAmount = 500000.0,
                    actualSalesQuantity = 70.0, actualSalesAmount = 350000.0,
                    startDate = startMs, endDate = endMs,
                    reportingFrequency = ReportingFrequency.MONTHLY.name,
                    remarks = "DEMO DATA: Sample personal sales target",
                    status = TargetStatus.IN_PROGRESS.name, demoData = true
                ).toCreateMap(uid)
            )
            batch.set(
                db.collection("production_targets").document("demo_personal_pt_$uid"),
                ProductionTarget(
                    targetCode = "DEMO-MY-PT1", employeeUid = uid, employeeId = empId,
                    employeeName = account.displayName, employeeEmail = account.email,
                    departmentId = deptId, departmentName = deptName,
                    productName = "Precision Flange M12 (DEMO)", productCode = "PF-M12",
                    productionLine = "Line A", targetProductionQuantity = 2000.0,
                    actualProductionQuantity = 1650.0, rejectedQuantity = 40.0, acceptedQuantity = 1610.0,
                    startDate = startMs, endDate = endMs, shift = ShiftType.DAY.name,
                    remarks = "DEMO DATA: Sample production target",
                    status = TargetStatus.IN_PROGRESS.name, demoData = true
                ).toCreateMap(uid)
            )
            batch.set(
                db.collection("tasks").document("demo_personal_tsk1_$uid"),
                WorkTask(
                    taskCode = "DEMO-MY-T1", title = "Monthly Client Audit Checklist (DEMO)",
                    description = "Sample task to test daily progress & approval workflow",
                    assignedEmployeeUid = uid, assignedEmployeeId = empId,
                    assignedEmployeeName = account.displayName, assignedEmployeeEmail = account.email,
                    departmentId = deptId, departmentName = deptName,
                    priority = TaskPriority.HIGH.name, assignedDate = startMs, startDate = startMs,
                    deadline = upcomingMs, estimatedHours = 10.0, actualHours = 6.0,
                    progressPercentage = 60, status = TaskStatus.IN_PROGRESS.name,
                    employeeRemarks = "DEMO DATA: In progress", demoData = true
                ).toCreateMap(uid)
            )
            batch.set(
                db.collection("tasks").document("demo_personal_tsk2_$uid"),
                WorkTask(
                    taskCode = "DEMO-MY-T2", title = "Safety Compliance Log (DEMO)",
                    description = "Overdue sample task to demonstrate overdue alerts & change request",
                    assignedEmployeeUid = uid, assignedEmployeeId = empId,
                    assignedEmployeeName = account.displayName, assignedEmployeeEmail = account.email,
                    departmentId = deptId, departmentName = deptName,
                    priority = TaskPriority.URGENT.name, assignedDate = startMs, startDate = startMs,
                    deadline = pastDueMs, estimatedHours = 4.0, actualHours = 1.0,
                    progressPercentage = 25, status = TaskStatus.OVERDUE.name,
                    employeeRemarks = "DEMO DATA: Overdue sample", demoData = true
                ).toCreateMap(uid)
            )

            val isoFmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)
            for (d in 0 until 15 step 3) {
                val dCal = (cal.clone() as Calendar).apply { add(Calendar.DAY_OF_YEAR, -d) }
                batch.set(
                    db.collection("daily_progress").document("demo_personal_dp_${uid}_$d"),
                    DailyProgressEntry(
                        entryDate = isoFmt.format(dCal.time), recordType = "SALES",
                        targetId = "demo_personal_st_$uid", targetTitle = "DEMO-MY-ST1 Hydraulic Valves",
                        employeeUid = uid, employeeId = empId, employeeName = account.displayName,
                        departmentId = deptId, departmentName = deptName,
                        todaySalesAmount = 25000.0 + d * 1000.0, todaySalesQuantity = 5.0,
                        cumulativeAchievement = 350000.0, remainingTarget = 150000.0,
                        remarks = "DEMO DATA daily submission", demoData = true
                    ).toCreateMap(uid)
                )
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "demo_personal")
            Result.failure(e)
        }
    }
}
