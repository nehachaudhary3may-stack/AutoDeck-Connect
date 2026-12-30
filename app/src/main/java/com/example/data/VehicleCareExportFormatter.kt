package com.example.data

import org.json.JSONArray
import org.json.JSONObject
import java.time.Instant
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * Pure offline export formatters for Digital Glovebox JSON backups and
 * Mileage & Fuel Logbook CSV exports. Used with zero-permission Android SAF
 * (`ActivityResultContracts.CreateDocument`), compatible with Android 10 and USB drives.
 * Excludes private device-internal URIs or security credentials (e.g., Valet PINs).
 */
object VehicleCareExportFormatter {

    fun buildGloveboxBackupJson(
        profile: VehicleProfile,
        mileageRecords: List<FuelMileageRecord>,
        budgetExpenses: List<VehicleExpenseRecord>,
        exportedAtEpochMs: Long = System.currentTimeMillis()
    ): String {
        val clean = profile.sanitized()
        val exportedIso = DateTimeFormatter.ISO_INSTANT.format(
            Instant.ofEpochMilli(exportedAtEpochMs).atOffset(ZoneOffset.UTC)
        )
        val root = JSONObject().apply {
            put("format", "autodeck_vehicle_care_backup")
            put("version", 1)
            put("exportedAtUtc", exportedIso)

            put("vehicle", JSONObject().apply {
                put("manufacturer", clean.manufacturer)
                put("model", clean.model)
                put("variant", clean.variant)
                put("year", clean.manufacturingYear)
                put("colour", clean.vehicleColour)
                put("registrationNumber", clean.registrationNumber)
                put("rtoCode", clean.rtoRegistrationCode)
                put("rtoCity", clean.rtoRegistrationCity)
                put("fuelType", clean.fuelType.name)
                put("odometerKm", clean.odometerKm)
                put("lastServiceDate", clean.lastServiceDate)
                put("nextServiceDate", clean.nextServiceDate)
                put("maintenanceNotes", clean.maintenanceNotes)
            })

            val summary = VehicleCareHealthCalculator.computeLocalSummary(clean, exportedAtEpochMs)
            put("documents", JSONArray().apply {
                summary.trackedDocuments.forEach { doc ->
                    put(
                        JSONObject().apply {
                            put("id", doc.id)
                            put("title", doc.title)
                            put("category", doc.categoryFilter.name)
                            put("documentNumber", doc.documentNumber)
                            put("issueDate", doc.issueDate)
                            put("expiryDate", doc.expiryDate)
                            put("status", doc.status.name)
                            put("reminderDaysBefore", doc.reminderDaysBefore)
                            put("notes", doc.notes)
                            put("hasAttachment", doc.attachmentName.isNotBlank())
                            put("attachmentName", doc.attachmentName)
                        }
                    )
                }
            })

            put("maintenanceRecords", JSONArray().apply {
                clean.maintenanceRecords.forEach { rec ->
                    put(
                        JSONObject().apply {
                            put("id", rec.id)
                            put("title", rec.title)
                            put("entryType", rec.entryType.name)
                            put("serviceDate", rec.serviceDate)
                            put("odometerKm", rec.odometerKm)
                            put("nextDueKm", rec.nextDueKm)
                            put("serviceCenter", rec.serviceCenter)
                            put("costAmount", rec.costAmount)
                            put("partsSummary", rec.partsSummary)
                            put("workPerformed", rec.workPerformed)
                            put("notes", rec.notes)
                            put("isCompleted", rec.isCompleted)
                        }
                    )
                }
            })

            put("reminders", JSONArray().apply {
                clean.reminders.forEach { rem ->
                    put(
                        JSONObject().apply {
                            put("id", rem.id)
                            put("title", rem.title)
                            put("category", rem.category)
                            put("dueDate", rem.dueDate)
                            put("isCompleted", rem.isCompleted)
                        }
                    )
                }
            })

            put("fuelMileageRecords", JSONArray().apply {
                mileageRecords.forEach { m ->
                    put(
                        JSONObject().apply {
                            put("id", m.id)
                            put("date", m.dateText)
                            put("odometerKm", m.odometerKm)
                            put("fuelLitres", m.fuelLitres)
                            put("totalCostInr", m.totalCostInr)
                            put("isFullTank", m.isFullTank)
                            put("stationName", m.stationName)
                            put("notes", m.notes)
                        }
                    )
                }
            })

            put("budgetExpenses", JSONArray().apply {
                budgetExpenses.forEach { exp ->
                    put(
                        JSONObject().apply {
                            put("id", exp.id)
                            put("date", exp.dateText)
                            put("category", exp.category.name)
                            put("title", exp.title)
                            put("amountInr", exp.amountInr)
                            put("notes", exp.notes)
                        }
                    )
                }
            })
        }
        return root.toString(2)
    }

    fun buildMileageCsv(records: List<FuelMileageRecord>): String {
        val analytics = VehicleFinanceEngine.computeMileageAnalytics(records)
        val sb = StringBuilder()
        sb.appendLine("Date,Odometer_km,Fuel_Litres,Cost_INR,Full_Tank,Distance_km,Efficiency_km_per_L,Cost_per_km_INR,Station,Notes")
        analytics.entriesNewestFirst.forEach { entry ->
            val r = entry.record
            val dist = entry.distanceDeltaKm?.toString().orEmpty()
            val eff = entry.kmPerLitre?.let { String.format(Locale.US, "%.2f", it) }.orEmpty()
            val cpk = entry.costPerKmInr?.let { String.format(Locale.US, "%.2f", it) }.orEmpty()
            sb.appendLine(
                listOf(
                    csvCell(r.dateText),
                    r.odometerKm.toString(),
                    String.format(Locale.US, "%.2f", r.fuelLitres),
                    String.format(Locale.US, "%.2f", r.totalCostInr),
                    if (r.isFullTank) "Yes" else "No",
                    dist,
                    eff,
                    cpk,
                    csvCell(r.stationName),
                    csvCell(r.notes)
                ).joinToString(",")
            )
        }
        return sb.toString()
    }

    /** Parses numeric INR cost strings cleanly (e.g. "₹4,850" -> 4850.0) for timeline spend totals. */
    fun parseCostAmount(raw: String): Double? {
        if (raw.isBlank()) return null
        val cleaned = raw.replace(Regex("[^0-9.]"), "")
        if (cleaned.isBlank()) return null
        return cleaned.toDoubleOrNull()?.takeIf { it > 0.0 && it.isFinite() }
    }

    private fun csvCell(value: String): String {
        val safe = value.replace("\r", " ").replace("\n", " ")
        return if (safe.contains(",") || safe.contains("\"")) {
            "\"${safe.replace("\"", "\"\"")}\""
        } else {
            safe
        }
    }
}
