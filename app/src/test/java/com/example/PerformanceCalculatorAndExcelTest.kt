package com.example

import com.example.data.model.AppSettings
import com.example.data.model.Employee
import com.example.data.model.ProductionTarget
import com.example.data.model.SalesTarget
import com.example.data.model.TargetStatus
import com.example.data.model.TaskStatus
import com.example.data.model.WorkTask
import com.example.domain.ExcelEngine
import com.example.domain.ExcelTargetField
import com.example.domain.PerformanceBand
import com.example.domain.PerformanceCalculator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.ByteArrayInputStream

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class PerformanceCalculatorAndExcelTest {

    @Test
    fun `sales achievement is uncapped above 100 percent and safe on zero target`() {
        assertEquals(125.0, PerformanceCalculator.computeSalesAchievementPct(125000.0, 100000.0), 0.01)
        assertEquals(0.0, PerformanceCalculator.computeSalesAchievementPct(5000.0, 0.0, 0.0, 0.0), 0.01)
    }

    @Test
    fun `production accepted subtracts rejected and computes percentage safely`() {
        val accepted = PerformanceCalculator.computeAcceptedProduction(actualQty = 1050.0, rejectedQty = 50.0)
        assertEquals(1000.0, accepted, 0.01)
        val pct = PerformanceCalculator.computeProductionAchievementPct(accepted, 800.0)
        assertEquals(125.0, pct, 0.01)
        assertEquals(0.0, PerformanceCalculator.computeProductionAchievementPct(accepted, 0.0), 0.01)
    }

    @Test
    fun `overdue status and weighted scoring behave accurately`() {
        val pastDeadline = System.currentTimeMillis() - 86400000L
        val overdueTask = WorkTask(
            taskCode = "TSK-1",
            title = "Calibrate CNC",
            deadline = pastDeadline,
            status = TaskStatus.IN_PROGRESS.name
        )
        assertEquals(TaskStatus.OVERDUE, PerformanceCalculator.effectiveTaskStatus(overdueTask))

        val settings = AppSettings(
            weightedScoringEnabled = true,
            salesWeight = 50,
            productionWeight = 30,
            taskWeight = 20
        )
        val weighted = PerformanceCalculator.computeWeightedScore(80.0, 90.0, 50.0, settings)!!
        assertEquals(77.0, weighted, 0.01)
        assertEquals(PerformanceBand.ON_TRACK, PerformanceCalculator.bandFor(85.0, hasOverdue = false))
        assertEquals(PerformanceBand.CRITICAL, PerformanceCalculator.bandFor(85.0, hasOverdue = true))
    }

    @Test
    fun `xlsx round trip write parse validate and duplicate check`() {
        val (headers, templateRows) = ExcelEngine.buildTemplateRows("SALES")
        val bytes = ExcelEngine.buildXlsxBytes("Sales", listOf(headers) + templateRows)
        val parsed = ExcelEngine.parseXlsx(ByteArrayInputStream(bytes))

        assertTrue(parsed.size == 3)
        val parsedHeaders = parsed.first()
        val dataRows = parsed.drop(1)
        val mapping = ExcelEngine.autoMapColumns(parsedHeaders)

        assertTrue(mapping.containsKey(ExcelTargetField.EMPLOYEE_ID))
        assertTrue(mapping.containsKey(ExcelTargetField.TARGET_AMOUNT))

        val employees = listOf(
            Employee(id = "e1", employeeCode = "NI001", name = "Amit Kumar", departmentId = "sales", departmentName = "Sales"),
            Employee(id = "e4", employeeCode = "NI004", name = "Neha Verma", departmentId = "sales", departmentName = "Sales")
        )
        val startMs = ExcelEngine.parseDateMillis("01-12-2026")!!
        val endMs = ExcelEngine.parseDateMillis("31-12-2026")!!
        val existingSales = listOf(
            SalesTarget(id = "existing-1", employeeId = "NI001", startDate = startMs, endDate = endMs, status = TargetStatus.NOT_STARTED.name)
        )

        val validated = ExcelEngine.validateRows(
            rows = dataRows,
            mapping = mapping,
            employees = employees,
            existingSales = existingSales,
            existingProduction = emptyList<ProductionTarget>(),
            existingTasks = emptyList()
        )
        assertEquals(2, validated.size)
        assertTrue(validated[0].isValid)
        assertTrue(validated[0].isDuplicate)
        assertEquals("existing-1", validated[0].duplicateTargetId)
        assertTrue(validated[1].isValid)
        assertFalse(validated[1].isDuplicate)
    }
}
