package com.example.data

import androidx.compose.runtime.Immutable
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate
import java.time.YearMonth
import java.util.Locale
import java.util.UUID
import kotlin.math.abs

enum class BudgetCategory(val key: String, val label: String) {
    FUEL("fuel", "Fuel"),
    SERVICE("service", "Service"),
    REPAIR("repair", "Repairs"),
    INSURANCE("insurance", "Insurance"),
    PUC_RTO("puc_rto", "PUC / RTO"),
    TOLL_PARKING("toll_parking", "Toll & Parking"),
    ACCESSORIES("accessories", "Accessories"),
    WASH_CARE("wash_care", "Wash & Care"),
    OTHER("other", "Other");

    companion object {
        fun fromKey(key: String?): BudgetCategory =
            entries.firstOrNull { it.key.equals(key, ignoreCase = true) } ?: OTHER
    }
}

@Immutable
data class VehicleExpenseRecord(
    val id: String = UUID.randomUUID().toString(),
    val title: String,
    val category: BudgetCategory = BudgetCategory.OTHER,
    val amountInr: Double,
    val dateText: String, // YYYY-MM-DD or user format parsed via VehicleDateHelper
    val odometerKm: Int = 0,
    val notes: String = "",
    val linkedServiceRecordId: String? = null,
    val createdAtEpochMs: Long = 0L
) {
    val isFromServiceHistory: Boolean
        get() = !linkedServiceRecordId.isNullOrBlank()
}

@Immutable
data class BudgetSummary(
    val effectiveRecords: List<VehicleExpenseRecord>,
    val thisMonthTotal: Double,
    val thisYearTotal: Double,
    val allTimeTotal: Double,
    val categoryTotals: Map<BudgetCategory, Double>,
    val linkedServiceCount: Int
)

@Immutable
data class FuelMileageRecord(
    val id: String = UUID.randomUUID().toString(),
    val dateText: String,
    val odometerKm: Int,
    val fuelLitres: Double,
    val totalCostInr: Double,
    val isFullTank: Boolean = true,
    val stationName: String = "",
    val notes: String = "",
    val createdAtEpochMs: Long = 0L
)

@Immutable
data class MileageIntervalEntry(
    val record: FuelMileageRecord,
    val distanceDeltaKm: Int?,
    val kmPerLitre: Double?,
    val costPerKmInr: Double?,
    val pricePerLitreInr: Double? = null,
    val accumulatedLitres: Double? = null,
    val statusNote: String = ""
)

@Immutable
data class MileageAnalytics(
    val entriesNewestFirst: List<MileageIntervalEntry>,
    val averageKmPerLitre: Double?,
    val averageCostPerKmInr: Double?,
    val totalTrackedDistanceKm: Int,
    val totalFuelLitres: Double,
    val totalFuelCostInr: Double,
    val validIntervalCount: Int,
    val bestKmPerLitre: Double? = null,
    val worstKmPerLitre: Double? = null,
    val averagePricePerLitreInr: Double? = null,
    val thisMonthFuelCostInr: Double = 0.0,
    val thisMonthFuelLitres: Double = 0.0,
    val thisMonthFillCount: Int = 0,
    val fullTankCount: Int = 0,
    val partialFillCount: Int = 0,
    val trendPointsOldestFirst: List<MileageIntervalEntry> = emptyList()
)

@Immutable
data class MonthlySpendPoint(
    val yearMonth: YearMonth,
    val monthLabel: String,
    val totalInr: Double,
    val count: Int
)

@Immutable
data class YearlySpendSummary(
    val year: Int,
    val totalInr: Double,
    val count: Int,
    val fuelTotalInr: Double,
    val serviceRepairTotalInr: Double
)

@Immutable
data class ExpenseCategoryShare(
    val category: BudgetCategory,
    val totalInr: Double,
    val percentOfTotal: Float,
    val count: Int
)

@Immutable
data class ExpenseReportSnapshot(
    val selectedYear: Int,
    val availableYears: List<Int>,
    val monthlySeries: List<MonthlySpendPoint>,
    val yearlySummaries: List<YearlySpendSummary>,
    val selectedYearTotal: Double,
    val selectedYearCount: Int,
    val selectedYearFuelTotal: Double,
    val selectedYearServiceRepairTotal: Double,
    val undatedTotalInr: Double,
    val undatedCount: Int
)

@Immutable
data class ExpenseTimelineGroup(
    val yearMonth: YearMonth?,
    val headerLabel: String,
    val subtotalInr: Double,
    val records: List<VehicleExpenseRecord>
)

/**
 * Pure domain math & persistence codec for Creta Budget Dashboard and Mileage Studio.
 *
 * Guarantees:
 * - Zero fabricated averages or placeholder numbers.
 * - Duplicate prevention across manual expenses and linked Service History records.
 * - Service History costs appear in Budget totals without double-counting.
 * - Safe fallback on malformed/corrupt JSON without throwing or crashing.
 */
object VehicleFinanceEngine {

    fun parseCurrencyAmount(raw: String): Double? {
        val cleaned = raw
            .replace("₹", "")
            .replace("INR", "", ignoreCase = true)
            .replace("Rs.", "", ignoreCase = true)
            .replace("Rs", "", ignoreCase = true)
            .replace(",", "")
            .trim()
        if (cleaned.isBlank()) return null
        val value = cleaned.toDoubleOrNull() ?: return null
        return if (value.isFinite() && value > 0.0) value else null
    }

    /**
     * Checks whether [candidate] matches an existing expense on date, amount (within 0.01),
     * and category (or title/service link). Excludes [excludeId] when editing an existing record.
     */
    fun hasDuplicateExpense(
        existing: List<VehicleExpenseRecord>,
        candidate: VehicleExpenseRecord,
        excludeId: String? = null
    ): Boolean {
        val candidateDate = VehicleDateHelper.parseLocalDate(candidate.dateText)
        return existing.any { item ->
            if (excludeId != null && item.id == excludeId) return@any false
            if (!candidate.linkedServiceRecordId.isNullOrBlank() &&
                item.linkedServiceRecordId == candidate.linkedServiceRecordId
            ) {
                return@any true
            }
            val itemDate = VehicleDateHelper.parseLocalDate(item.dateText)
            val sameDate = (candidateDate != null && itemDate == candidateDate) ||
                item.dateText.trim().equals(candidate.dateText.trim(), ignoreCase = true)
            val sameCategory = item.category == candidate.category
            val sameAmount = abs(item.amountInr - candidate.amountInr) < 0.01
            val sameTitle = item.title.trim().equals(candidate.title.trim(), ignoreCase = true)
            sameDate && sameCategory && sameAmount && sameTitle
        }
    }

    /**
     * Combines manual expenses with Service History records that carry a valid positive cost.
     * Prevents double-counting whenever a manual record already links to [VehicleMaintenanceRecord.id].
     */
    fun buildBudgetSummary(
        manualExpenses: List<VehicleExpenseRecord>,
        serviceRecords: List<VehicleMaintenanceRecord>,
        today: LocalDate = LocalDate.now()
    ): BudgetSummary {
        val linkedIds = manualExpenses.mapNotNull { it.linkedServiceRecordId?.takeIf(String::isNotBlank) }.toSet()

        val derivedFromService = serviceRecords.mapNotNull { rec ->
            if (rec.id in linkedIds) return@mapNotNull null
            val amount = parseCurrencyAmount(rec.costAmount) ?: return@mapNotNull null
            val category = when (rec.entryType) {
                VehicleMaintenanceEntryType.SERVICE -> BudgetCategory.SERVICE
                VehicleMaintenanceEntryType.REPAIR -> BudgetCategory.REPAIR
                VehicleMaintenanceEntryType.INSPECTION -> BudgetCategory.SERVICE
            }
            VehicleExpenseRecord(
                id = "svc_link_${rec.id}",
                title = rec.title.ifBlank { "${rec.entryType.label} Expense" },
                category = category,
                amountInr = amount,
                dateText = rec.serviceDate,
                odometerKm = rec.odometerKm,
                notes = rec.serviceCenter.ifBlank { rec.notes },
                linkedServiceRecordId = rec.id,
                createdAtEpochMs = 0L
            )
        }

        val combined = (manualExpenses + derivedFromService).sortedWith(
            compareByDescending<VehicleExpenseRecord> {
                VehicleDateHelper.parseLocalDate(it.dateText) ?: LocalDate.MIN
            }.thenByDescending { it.createdAtEpochMs }
        )

        val currentMonth = YearMonth.from(today)
        var monthTotal = 0.0
        var yearTotal = 0.0
        var allTotal = 0.0
        val byCategory = mutableMapOf<BudgetCategory, Double>()

        combined.forEach { rec ->
            if (!rec.amountInr.isFinite() || rec.amountInr <= 0.0) return@forEach
            allTotal += rec.amountInr
            byCategory[rec.category] = (byCategory[rec.category] ?: 0.0) + rec.amountInr
            val parsed = VehicleDateHelper.parseLocalDate(rec.dateText)
            if (parsed != null) {
                if (parsed.year == today.year) {
                    yearTotal += rec.amountInr
                }
                if (YearMonth.from(parsed) == currentMonth) {
                    monthTotal += rec.amountInr
                }
            }
        }

        return BudgetSummary(
            effectiveRecords = combined,
            thisMonthTotal = monthTotal,
            thisYearTotal = yearTotal,
            allTimeTotal = allTotal,
            categoryTotals = byCategory.toSortedMap(compareByDescending { byCategory[it] ?: 0.0 }),
            linkedServiceCount = derivedFromService.size + linkedIds.size
        )
    }

    /**
     * Computes genuine interval mileage (km/L), fuel cost/km, and price/L strictly from valid
     * chronologically sorted odometer readings. Partial top-ups accumulate until the next
     * full-tank fill-up so economy is never distorted by incomplete fills.
     * Never invents or estimates averages when fewer than 2 suitable full-tank readings exist.
     */
    fun computeMileageAnalytics(
        records: List<FuelMileageRecord>,
        today: LocalDate = LocalDate.now()
    ): MileageAnalytics {
        val valid = records.filter { it.odometerKm > 0 && it.fuelLitres.isFinite() && it.fuelLitres > 0.0 }
        if (valid.isEmpty()) {
            return MileageAnalytics(
                entriesNewestFirst = emptyList(),
                averageKmPerLitre = null,
                averageCostPerKmInr = null,
                totalTrackedDistanceKm = 0,
                totalFuelLitres = 0.0,
                totalFuelCostInr = 0.0,
                validIntervalCount = 0
            )
        }

        val sortedOldestFirst = valid.sortedWith(
            compareBy<FuelMileageRecord> {
                VehicleDateHelper.parseLocalDate(it.dateText) ?: LocalDate.MIN
            }.thenBy { it.odometerKm }.thenBy { it.createdAtEpochMs }
        )

        val currentMonth = YearMonth.from(today)
        var totalIntervalDistance = 0
        var totalIntervalLitres = 0.0
        var totalIntervalCost = 0.0
        var validIntervals = 0
        var bestKmpl: Double? = null
        var worstKmpl: Double? = null
        var pricedLitres = 0.0
        var pricedCost = 0.0
        var monthCost = 0.0
        var monthLitres = 0.0
        var monthCount = 0
        var fullCount = 0
        var partialCount = 0

        var lastFullAnchor: FuelMileageRecord? = null
        var pendingPartialLitres = 0.0
        var pendingPartialCost = 0.0
        var pendingHasMissingCost = false
        val trendPoints = mutableListOf<MileageIntervalEntry>()

        val intervals = sortedOldestFirst.map { rec ->
            val cleanCost = rec.totalCostInr.takeIf { it.isFinite() && it > 0.0 } ?: 0.0
            val pricePerLitre = if (cleanCost > 0.0) cleanCost / rec.fuelLitres else null
            if (cleanCost > 0.0) {
                pricedLitres += rec.fuelLitres
                pricedCost += cleanCost
            }
            val parsedDate = VehicleDateHelper.parseLocalDate(rec.dateText)
            if (parsedDate != null && YearMonth.from(parsedDate) == currentMonth) {
                monthCount++
                monthLitres += rec.fuelLitres
                monthCost += cleanCost
            }
            if (rec.isFullTank) fullCount++ else partialCount++

            if (!rec.isFullTank) {
                if (lastFullAnchor != null) {
                    pendingPartialLitres += rec.fuelLitres
                    pendingPartialCost += cleanCost
                    if (cleanCost <= 0.0) pendingHasMissingCost = true
                }
                MileageIntervalEntry(
                    record = rec,
                    distanceDeltaKm = null,
                    kmPerLitre = null,
                    costPerKmInr = null,
                    pricePerLitreInr = pricePerLitre,
                    statusNote = if (lastFullAnchor != null) "Partial fill (queued)" else "Partial (no baseline)"
                )
            } else {
                val anchor = lastFullAnchor
                if (anchor == null) {
                    lastFullAnchor = rec
                    pendingPartialLitres = 0.0
                    pendingPartialCost = 0.0
                    pendingHasMissingCost = false
                    MileageIntervalEntry(
                        record = rec,
                        distanceDeltaKm = null,
                        kmPerLitre = null,
                        costPerKmInr = null,
                        pricePerLitreInr = pricePerLitre,
                        statusNote = "Baseline"
                    )
                } else {
                    val deltaKm = rec.odometerKm - anchor.odometerKm
                    if (deltaKm > 0) {
                        val combinedLitres = pendingPartialLitres + rec.fuelLitres
                        val combinedCost = pendingPartialCost + cleanCost
                        val kmpl = deltaKm.toDouble() / combinedLitres
                        val costPerKm = if (cleanCost > 0.0 && !pendingHasMissingCost) {
                            combinedCost / deltaKm.toDouble()
                        } else if (pendingPartialLitres == 0.0 && cleanCost > 0.0) {
                            cleanCost / deltaKm.toDouble()
                        } else {
                            null
                        }

                        totalIntervalDistance += deltaKm
                        totalIntervalLitres += combinedLitres
                        if (costPerKm != null) {
                            totalIntervalCost += combinedCost
                        }
                        validIntervals++
                        bestKmpl = bestKmpl?.let { maxOf(it, kmpl) } ?: kmpl
                        worstKmpl = worstKmpl?.let { minOf(it, kmpl) } ?: kmpl

                        val entry = MileageIntervalEntry(
                            record = rec,
                            distanceDeltaKm = deltaKm,
                            kmPerLitre = kmpl,
                            costPerKmInr = costPerKm,
                            pricePerLitreInr = pricePerLitre,
                            accumulatedLitres = combinedLitres,
                            statusNote = if (pendingPartialLitres > 0.0) "Full + partial sum" else "Full tank"
                        )
                        trendPoints.add(entry)
                        lastFullAnchor = rec
                        pendingPartialLitres = 0.0
                        pendingPartialCost = 0.0
                        pendingHasMissingCost = false
                        entry
                    } else {
                        // Non-increasing odometer: keep prior anchor? Reset anchor only if invalid check flagged
                        MileageIntervalEntry(
                            record = rec,
                            distanceDeltaKm = null,
                            kmPerLitre = null,
                            costPerKmInr = null,
                            pricePerLitreInr = pricePerLitre,
                            statusNote = "Check odometer"
                        )
                    }
                }
            }
        }

        val avgKmpl = if (validIntervals > 0 && totalIntervalLitres > 0.0) {
            totalIntervalDistance.toDouble() / totalIntervalLitres
        } else {
            null
        }
        val avgCostPerKm = if (validIntervals > 0 && totalIntervalDistance > 0 && totalIntervalCost > 0.0) {
            totalIntervalCost / totalIntervalDistance.toDouble()
        } else {
            null
        }
        val avgPricePerLitre = if (pricedLitres > 0.0 && pricedCost > 0.0) {
            pricedCost / pricedLitres
        } else {
            null
        }

        return MileageAnalytics(
            entriesNewestFirst = intervals.asReversed(),
            averageKmPerLitre = avgKmpl,
            averageCostPerKmInr = avgCostPerKm,
            totalTrackedDistanceKm = totalIntervalDistance,
            totalFuelLitres = valid.sumOf { it.fuelLitres },
            totalFuelCostInr = valid.sumOf { it.totalCostInr.coerceAtLeast(0.0) },
            validIntervalCount = validIntervals,
            bestKmPerLitre = bestKmpl,
            worstKmPerLitre = worstKmpl,
            averagePricePerLitreInr = avgPricePerLitre,
            thisMonthFuelCostInr = monthCost,
            thisMonthFuelLitres = monthLitres,
            thisMonthFillCount = monthCount,
            fullTankCount = fullCount,
            partialFillCount = partialCount,
            trendPointsOldestFirst = trendPoints
        )
    }

    fun formatInr(amount: Double): String {
        val rounded = if (amount >= 1000.0) {
            String.format(Locale.US, "%,.0f", amount)
        } else {
            String.format(Locale.US, "%,.2f", amount)
        }
        return "₹$rounded"
    }

    /**
     * Builds a 12-month spend trend and yearly breakdown strictly from real recorded rows.
     * Never fabricates expenses, fuel consumption, or missing months' spending.
     */
    fun buildExpenseReport(
        effectiveRecords: List<VehicleExpenseRecord>,
        selectedYear: Int,
        today: LocalDate = LocalDate.now()
    ): ExpenseReportSnapshot {
        val monthlyTotals = DoubleArray(12)
        val monthlyCounts = IntArray(12)
        val yearBuckets = mutableMapOf<Int, DoubleArray>() // [total, fuel, serviceRepair]
        val yearCounts = mutableMapOf<Int, Int>()
        val discoveredYears = mutableSetOf(today.year)
        var undatedTotal = 0.0
        var undatedCount = 0

        effectiveRecords.forEach { rec ->
            if (!rec.amountInr.isFinite() || rec.amountInr <= 0.0) return@forEach
            val parsed = VehicleDateHelper.parseLocalDate(rec.dateText)
            if (parsed == null) {
                undatedTotal += rec.amountInr
                undatedCount++
                return@forEach
            }
            discoveredYears.add(parsed.year)
            val bucket = yearBuckets.getOrPut(parsed.year) { DoubleArray(3) }
            bucket[0] += rec.amountInr
            if (rec.category == BudgetCategory.FUEL) {
                bucket[1] += rec.amountInr
            } else if (rec.category == BudgetCategory.SERVICE || rec.category == BudgetCategory.REPAIR) {
                bucket[2] += rec.amountInr
            }
            yearCounts[parsed.year] = (yearCounts[parsed.year] ?: 0) + 1

            if (parsed.year == selectedYear) {
                val monthIndex = parsed.monthValue - 1
                monthlyTotals[monthIndex] += rec.amountInr
                monthlyCounts[monthIndex]++
            }
        }

        val resolvedYears = discoveredYears.sortedDescending()
        val monthShortNames = arrayOf("Jan", "Feb", "Mar", "Apr", "May", "Jun", "Jul", "Aug", "Sep", "Oct", "Nov", "Dec")
        val monthlySeries = (1..12).map { monthValue ->
            val idx = monthValue - 1
            MonthlySpendPoint(
                yearMonth = YearMonth.of(selectedYear, monthValue),
                monthLabel = monthShortNames[idx],
                totalInr = monthlyTotals[idx],
                count = monthlyCounts[idx]
            )
        }

        val yearlySummaries = yearBuckets.keys.sortedDescending().map { year ->
            val b = yearBuckets[year] ?: DoubleArray(3)
            YearlySpendSummary(
                year = year,
                totalInr = b[0],
                count = yearCounts[year] ?: 0,
                fuelTotalInr = b[1],
                serviceRepairTotalInr = b[2]
            )
        }

        val selectedBucket = yearBuckets[selectedYear]
        return ExpenseReportSnapshot(
            selectedYear = selectedYear,
            availableYears = resolvedYears,
            monthlySeries = monthlySeries,
            yearlySummaries = yearlySummaries,
            selectedYearTotal = selectedBucket?.get(0) ?: 0.0,
            selectedYearCount = yearCounts[selectedYear] ?: 0,
            selectedYearFuelTotal = selectedBucket?.get(1) ?: 0.0,
            selectedYearServiceRepairTotal = selectedBucket?.get(2) ?: 0.0,
            undatedTotalInr = undatedTotal,
            undatedCount = undatedCount
        )
    }

    /**
     * Computes category-wise totals and percentage shares for ALL categories in [records].
     */
    fun buildCategoryShares(records: List<VehicleExpenseRecord>): List<ExpenseCategoryShare> {
        val valid = records.filter { it.amountInr.isFinite() && it.amountInr > 0.0 }
        if (valid.isEmpty()) return emptyList()
        val grandTotal = valid.sumOf { it.amountInr }.takeIf { it > 0.0 } ?: return emptyList()
        val grouped = valid.groupBy { it.category }
        return grouped.entries.map { (category, rows) ->
            val catTotal = rows.sumOf { it.amountInr }
            ExpenseCategoryShare(
                category = category,
                totalInr = catTotal,
                percentOfTotal = ((catTotal / grandTotal) * 100.0).toFloat().coerceIn(0f, 100f),
                count = rows.size
            )
        }.sortedByDescending { it.totalInr }
    }

    /**
     * Filters expenses by optional [category], optional [yearFilter], and free-text [query].
     */
    fun filterExpenses(
        records: List<VehicleExpenseRecord>,
        category: BudgetCategory? = null,
        yearFilter: Int? = null,
        query: String = ""
    ): List<VehicleExpenseRecord> {
        val normalizedQuery = query.trim().lowercase(Locale.US)
        return records.filter { rec ->
            if (category != null && rec.category != category) return@filter false
            if (yearFilter != null) {
                val parsed = VehicleDateHelper.parseLocalDate(rec.dateText)
                if (parsed == null || parsed.year != yearFilter) return@filter false
            }
            if (normalizedQuery.isNotEmpty()) {
                val matchesTitle = rec.title.lowercase(Locale.US).contains(normalizedQuery)
                val matchesNotes = rec.notes.lowercase(Locale.US).contains(normalizedQuery)
                val matchesCategory = rec.category.label.lowercase(Locale.US).contains(normalizedQuery)
                val matchesDate = rec.dateText.lowercase(Locale.US).contains(normalizedQuery)
                val matchesOdo = rec.odometerKm > 0 && rec.odometerKm.toString().contains(normalizedQuery)
                if (!matchesTitle && !matchesNotes && !matchesCategory && !matchesDate && !matchesOdo) {
                    return@filter false
                }
            }
            true
        }
    }

    /**
     * Groups expense records chronologically descending by month for the history timeline.
     * Records with unparseable dates are placed cleanly at the end under "Undated Records".
     */
    fun groupExpensesByMonth(records: List<VehicleExpenseRecord>): List<ExpenseTimelineGroup> {
        if (records.isEmpty()) return emptyList()
        val monthFormatter = java.time.format.DateTimeFormatter.ofPattern("MMMM yyyy", Locale.US)
        val byMonth = mutableMapOf<YearMonth, MutableList<VehicleExpenseRecord>>()
        val undated = mutableListOf<VehicleExpenseRecord>()

        records.forEach { rec ->
            val parsed = VehicleDateHelper.parseLocalDate(rec.dateText)
            if (parsed == null) {
                undated.add(rec)
            } else {
                byMonth.getOrPut(YearMonth.from(parsed)) { mutableListOf() }.add(rec)
            }
        }

        val sortedGroups = byMonth.entries
            .sortedByDescending { it.key }
            .map { (ym, rows) ->
                val sortedRows = rows.sortedWith(
                    compareByDescending<VehicleExpenseRecord> {
                        VehicleDateHelper.parseLocalDate(it.dateText) ?: LocalDate.MIN
                    }.thenByDescending { it.createdAtEpochMs }
                )
                ExpenseTimelineGroup(
                    yearMonth = ym,
                    headerLabel = ym.format(monthFormatter),
                    subtotalInr = sortedRows.sumOf { it.amountInr.coerceAtLeast(0.0) },
                    records = sortedRows
                )
            }

        return if (undated.isEmpty()) {
            sortedGroups
        } else {
            sortedGroups + ExpenseTimelineGroup(
                yearMonth = null,
                headerLabel = "Undated Records",
                subtotalInr = undated.sumOf { it.amountInr.coerceAtLeast(0.0) },
                records = undated
            )
        }
    }

    /**
     * Exports [records] as RFC 4180 compliant UTF-8 CSV with spreadsheet formula-injection protection.
     */
    fun exportExpensesToCsv(records: List<VehicleExpenseRecord>): String {
        val sb = StringBuilder()
        sb.appendLine("Date,Category,Description,Amount (INR),Odometer (km),Notes,Source")
        records.forEach { rec ->
            val source = if (rec.isFromServiceHistory) "Service History" else "Manual Entry"
            val odo = if (rec.odometerKm > 0) rec.odometerKm.toString() else ""
            val amountStr = String.format(Locale.US, "%.2f", rec.amountInr)
            sb.append(escapeCsvCell(rec.dateText))
                .append(',')
                .append(escapeCsvCell(rec.category.label))
                .append(',')
                .append(escapeCsvCell(rec.title))
                .append(',')
                .append(amountStr)
                .append(',')
                .append(odo)
                .append(',')
                .append(escapeCsvCell(rec.notes))
                .append(',')
                .append(escapeCsvCell(source))
                .appendLine()
        }
        return sb.toString()
    }

    /**
     * Exports [records] as structured JSON suitable for local backup.
     */
    fun exportExpensesToJson(records: List<VehicleExpenseRecord>, today: LocalDate = LocalDate.now()): String {
        val root = JSONObject()
        root.put("format", "autodeck_vehicle_expenses_v1")
        root.put("exportedDate", today.toString())
        root.put("exportedCount", records.size)
        root.put("totalInr", records.sumOf { it.amountInr.coerceAtLeast(0.0) })
        root.put("expenses", JSONArray(VehicleFinanceStorageCodec.encodeExpenses(records)))
        return root.toString(2)
    }

    fun exportFilename(extension: String, today: LocalDate = LocalDate.now()): String {
        val cleanExt = extension.trimStart('.').lowercase(Locale.US)
        return "autodeck_vehicle_expenses_${today}.$cleanExt"
    }

    private fun escapeCsvCell(raw: String): String {
        val normalized = raw.replace("\r\n", " ").replace('\n', ' ').replace('\r', ' ')
        val safe = if (normalized.isNotEmpty() && normalized[0] in charArrayOf('=', '+', '-', '@', '\t')) {
            "'$normalized"
        } else {
            normalized
        }
        val needsQuoting = safe.contains(',') || safe.contains('"') || safe.contains('\n') || safe.contains('\r')
        return if (needsQuoting) {
            "\"${safe.replace("\"", "\"\"")}\""
        } else {
            safe
        }
    }
}

object VehicleFinanceStorageCodec {

    fun encodeExpenses(records: List<VehicleExpenseRecord>): String {
        val arr = JSONArray()
        records.take(300).forEach { rec ->
            arr.put(
                JSONObject().apply {
                    put("id", rec.id)
                    put("title", rec.title.trim().take(80))
                    put("category", rec.category.key)
                    put("amountInr", rec.amountInr)
                    put("dateText", rec.dateText.trim().take(24))
                    put("odometerKm", rec.odometerKm.coerceAtLeast(0))
                    put("notes", rec.notes.trim().take(240))
                    if (!rec.linkedServiceRecordId.isNullOrBlank()) {
                        put("linkedServiceRecordId", rec.linkedServiceRecordId)
                    }
                    put("createdAtEpochMs", rec.createdAtEpochMs)
                }
            )
        }
        return arr.toString()
    }

    fun decodeExpenses(rawJson: String?): List<VehicleExpenseRecord> {
        if (rawJson.isNullOrBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(rawJson)
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val amount = obj.optDouble("amountInr", Double.NaN)
                    if (!amount.isFinite() || amount <= 0.0) continue
                    val title = obj.optString("title").trim()
                    if (title.isBlank()) continue
                    val linked = obj.optString("linkedServiceRecordId").takeIf { it.isNotBlank() }
                    add(
                        VehicleExpenseRecord(
                            id = obj.optString("id").ifBlank { UUID.randomUUID().toString() },
                            title = title.take(80),
                            category = BudgetCategory.fromKey(obj.optString("category")),
                            amountInr = amount,
                            dateText = obj.optString("dateText").trim().take(24),
                            odometerKm = obj.optInt("odometerKm", 0).coerceAtLeast(0),
                            notes = obj.optString("notes").trim().take(240),
                            linkedServiceRecordId = linked,
                            createdAtEpochMs = obj.optLong("createdAtEpochMs", 0L)
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    fun encodeMileageRecords(records: List<FuelMileageRecord>): String {
        val arr = JSONArray()
        records.take(300).forEach { rec ->
            arr.put(
                JSONObject().apply {
                    put("id", rec.id)
                    put("dateText", rec.dateText.trim().take(24))
                    put("odometerKm", rec.odometerKm.coerceAtLeast(0))
                    put("fuelLitres", rec.fuelLitres)
                    put("totalCostInr", rec.totalCostInr.coerceAtLeast(0.0))
                    put("isFullTank", rec.isFullTank)
                    put("stationName", rec.stationName.trim().take(64))
                    put("notes", rec.notes.trim().take(200))
                    put("createdAtEpochMs", rec.createdAtEpochMs)
                }
            )
        }
        return arr.toString()
    }

    fun decodeMileageRecords(rawJson: String?): List<FuelMileageRecord> {
        if (rawJson.isNullOrBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(rawJson)
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val odo = obj.optInt("odometerKm", 0)
                    val litres = obj.optDouble("fuelLitres", Double.NaN)
                    if (odo <= 0 || !litres.isFinite() || litres <= 0.0) continue
                    add(
                        FuelMileageRecord(
                            id = obj.optString("id").ifBlank { UUID.randomUUID().toString() },
                            dateText = obj.optString("dateText").trim().take(24),
                            odometerKm = odo,
                            fuelLitres = litres,
                            totalCostInr = obj.optDouble("totalCostInr", 0.0).let {
                                if (it.isFinite() && it >= 0.0) it else 0.0
                            },
                            isFullTank = obj.optBoolean("isFullTank", true),
                            stationName = obj.optString("stationName").trim().take(64),
                            notes = obj.optString("notes").trim().take(200),
                            createdAtEpochMs = obj.optLong("createdAtEpochMs", 0L)
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }
}
