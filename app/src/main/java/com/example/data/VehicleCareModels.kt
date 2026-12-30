package com.example.data

import androidx.compose.runtime.Immutable
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.temporal.ChronoUnit
import java.util.UUID
import kotlin.math.abs

enum class VehicleCareOverallStatus {
    HEALTHY,
    EXPIRING_SOON,
    EXPIRED,
    NO_DATES,
    UNCONFIGURED
}

enum class CoreDocumentKind {
    PUC,
    INSURANCE,
    RC_REGISTRATION,
    RC_FITNESS
}

enum class DocumentCategoryFilter(val label: String) {
    ALL("All"),
    PUC("PUC"),
    INSURANCE("Insurance"),
    RC_REGISTRATION("RC Registration"),
    RC_FITNESS("RC Fitness"),
    SERVICE_RECEIPTS("Service Receipts"),
    CUSTOM("Custom")
}

@Immutable
data class TrackedVehicleDocument(
    val id: String,
    val title: String,
    val expiryDate: String,
    val detailText: String = "",
    val status: DocumentExpiryStatus = DocumentExpiryStatus.NONE,
    val daysRemaining: Long? = null,
    val isCustom: Boolean = false,
    val coreKind: CoreDocumentKind? = null,
    val customDocId: String? = null,
    val categoryLabel: String = "",
    val issueDate: String = "",
    val documentNumber: String = "",
    val attachmentName: String = "",
    val attachmentLocalPath: String = "",
    val attachmentMimeType: String = "",
    val notes: String = "",
    val validityPeriodText: String = "",
    val lastRenewedAtEpochMs: Long = 0L,
    val reminderDaysBefore: Int = VehicleProfile.DEFAULT_EXPIRY_REMINDER_DAYS,
    val reminderStartDate: LocalDate? = null,
    val isServiceReceiptLink: Boolean = false,
    val linkedMaintenanceRecordId: String? = null
) {
    val categoryFilter: DocumentCategoryFilter
        get() = when {
            isServiceReceiptLink -> DocumentCategoryFilter.SERVICE_RECEIPTS
            coreKind == CoreDocumentKind.PUC -> DocumentCategoryFilter.PUC
            coreKind == CoreDocumentKind.INSURANCE -> DocumentCategoryFilter.INSURANCE
            coreKind == CoreDocumentKind.RC_REGISTRATION -> DocumentCategoryFilter.RC_REGISTRATION
            coreKind == CoreDocumentKind.RC_FITNESS -> DocumentCategoryFilter.RC_FITNESS
            categoryLabel.equals("Service Receipt", ignoreCase = true) ||
                categoryLabel.equals("Service Receipts", ignoreCase = true) -> DocumentCategoryFilter.SERVICE_RECEIPTS
            else -> DocumentCategoryFilter.CUSTOM
        }

    val hasAttachment: Boolean
        get() = attachmentName.isNotBlank() && attachmentLocalPath.isNotBlank()
}

@Immutable
data class DocumentExpiryAlert(
    val documentId: String,
    val documentTitle: String,
    val status: DocumentExpiryStatus,
    val expiryDate: String,
    val daysRemaining: Long,
    val message: String
)

@Immutable
data class DocumentRenewalSubmission(
    val targetDocument: TrackedVehicleDocument,
    val previousExpiryDate: String,
    val newIssueDate: String,
    val newExpiryDate: String,
    val newDocumentNumber: String,
    val attachmentName: String,
    val attachmentLocalPath: String,
    val attachmentMimeType: String,
    val notes: String,
    val userConfirmedExpiryUpdate: Boolean
)

@Immutable
data class CustomDocumentCreationSubmission(
    val documentName: String,
    val issueDate: String,
    val expiryDate: String,
    val documentNumber: String,
    val attachmentName: String,
    val attachmentLocalPath: String,
    val attachmentMimeType: String,
    val notes: String,
    val userConfirmedValidity: Boolean,
    val categoryKey: String = ""
)

@Immutable
data class VehicleCareSummary(
    val vehicleName: String,
    val vehicleModel: String,
    val registrationBadge: String,
    val overallStatus: VehicleCareOverallStatus,
    val attentionCount: Int,
    val expiredCount: Int,
    val expiringSoonCount: Int,
    val validCount: Int,
    val mostImportantUpcomingExpiry: TrackedVehicleDocument?,
    val nextUpcomingFutureExpiry: TrackedVehicleDocument?,
    val trackedDocuments: List<TrackedVehicleDocument>,
    val activeAlerts: List<DocumentExpiryAlert> = emptyList()
)

object VehicleCareHealthCalculator {

    fun computeLocalSummary(
        profile: VehicleProfile,
        nowEpochMillis: Long = System.currentTimeMillis(),
        zoneId: ZoneId = ZoneId.systemDefault()
    ): VehicleCareSummary = computeSummary(
        profile = profile,
        nowUtcMillis = nowEpochMillis,
        zoneId = zoneId
    )

    fun computeSummary(
        profile: VehicleProfile,
        nowUtcMillis: Long = System.currentTimeMillis(),
        zoneId: ZoneId = ZoneId.systemDefault()
    ): VehicleCareSummary {
        val clean = profile.sanitized()
        val todayLocalDate = Instant.ofEpochMilli(nowUtcMillis).atZone(zoneId).toLocalDate()

        val vehicleName = buildVehicleName(clean)
        val vehicleModel = buildVehicleModel(clean)
        val regBadge = listOf(clean.registrationNumber, clean.rtoRegistrationCity)
            .filter { it.isNotBlank() }
            .joinToString(" • ")

        val rcRegNumber = clean.rcRegistrationRecord.documentNumber
            .ifBlank { clean.registrationNumber }
            .ifBlank { clean.rcInformation }
        val rcRegIssueDate = clean.rcRegistrationRecord.issueDate.ifBlank { clean.registrationDate }

        val coreDocs = listOf(
            buildTrackedDocument(
                id = "doc_puc",
                title = "PUC Certificate",
                categoryLabel = "PUC",
                expiryDate = clean.pucExpiryDate,
                issueDate = clean.pucRecord.issueDate,
                documentNumber = clean.pucRecord.documentNumber,
                attachmentName = clean.pucRecord.attachmentName,
                attachmentLocalPath = clean.pucRecord.attachmentLocalPath,
                attachmentMimeType = clean.pucRecord.attachmentMimeType,
                notes = clean.pucRecord.notes,
                lastRenewedAtEpochMs = clean.pucRecord.lastRenewedAtEpochMs,
                todayLocalDate = todayLocalDate,
                coreKind = CoreDocumentKind.PUC,
                reminderDaysBefore = clean.reminderDaysFor("doc_puc")
            ),
            buildTrackedDocument(
                id = "doc_insurance",
                title = "Vehicle Insurance",
                categoryLabel = "Insurance",
                expiryDate = clean.insuranceExpiryDate,
                issueDate = clean.insuranceRecord.issueDate,
                documentNumber = clean.insuranceRecord.documentNumber,
                attachmentName = clean.insuranceRecord.attachmentName,
                attachmentLocalPath = clean.insuranceRecord.attachmentLocalPath,
                attachmentMimeType = clean.insuranceRecord.attachmentMimeType,
                notes = clean.insuranceRecord.notes,
                lastRenewedAtEpochMs = clean.insuranceRecord.lastRenewedAtEpochMs,
                todayLocalDate = todayLocalDate,
                coreKind = CoreDocumentKind.INSURANCE,
                reminderDaysBefore = clean.reminderDaysFor("doc_insurance")
            ),
            buildTrackedDocument(
                id = "doc_rc_registration",
                title = "RC Registration",
                categoryLabel = "RC Registration",
                expiryDate = clean.rcRegistrationExpiryDate,
                issueDate = rcRegIssueDate,
                documentNumber = rcRegNumber,
                detailText = clean.rcInformation,
                attachmentName = clean.rcRegistrationRecord.attachmentName,
                attachmentLocalPath = clean.rcRegistrationRecord.attachmentLocalPath,
                attachmentMimeType = clean.rcRegistrationRecord.attachmentMimeType,
                notes = clean.rcRegistrationRecord.notes.ifBlank { clean.rcInformation },
                lastRenewedAtEpochMs = clean.rcRegistrationRecord.lastRenewedAtEpochMs,
                todayLocalDate = todayLocalDate,
                coreKind = CoreDocumentKind.RC_REGISTRATION,
                reminderDaysBefore = clean.reminderDaysFor("doc_rc_registration")
            ),
            buildTrackedDocument(
                id = "doc_rc_fitness",
                title = "RC Fitness",
                categoryLabel = "RC Fitness",
                expiryDate = clean.rcFitnessExpiryDate,
                issueDate = clean.rcFitnessRecord.issueDate,
                documentNumber = clean.rcFitnessRecord.documentNumber,
                detailText = clean.rcInformation,
                attachmentName = clean.rcFitnessRecord.attachmentName,
                attachmentLocalPath = clean.rcFitnessRecord.attachmentLocalPath,
                attachmentMimeType = clean.rcFitnessRecord.attachmentMimeType,
                notes = clean.rcFitnessRecord.notes,
                lastRenewedAtEpochMs = clean.rcFitnessRecord.lastRenewedAtEpochMs,
                todayLocalDate = todayLocalDate,
                coreKind = CoreDocumentKind.RC_FITNESS,
                reminderDaysBefore = clean.reminderDaysFor("doc_rc_fitness")
            )
        )

        val customDocs = clean.sanitizedCustomDocuments.mapIndexed { index, doc ->
            val customDocKey = "doc_custom_${doc.id.ifBlank { index.toString() }}"
            val resolvedCategoryLabel = when {
                doc.categoryKey.equals(DigitalGloveboxHelper.CATEGORY_SERVICE_RECEIPT, ignoreCase = true) ||
                    doc.documentName.contains("receipt", ignoreCase = true) ||
                    doc.documentName.contains("invoice", ignoreCase = true) -> "Service Receipt"
                else -> "Custom"
            }
            buildTrackedDocument(
                id = customDocKey,
                title = doc.documentName.ifBlank { "Custom Document" },
                categoryLabel = resolvedCategoryLabel,
                expiryDate = doc.expiryDate,
                issueDate = doc.issueDate,
                documentNumber = doc.documentNumber,
                attachmentName = doc.attachmentName,
                attachmentLocalPath = doc.attachmentLocalPath,
                attachmentMimeType = doc.attachmentMimeType,
                notes = doc.notes,
                todayLocalDate = todayLocalDate,
                isCustom = true,
                customDocId = doc.id,
                reminderDaysBefore = clean.reminderDaysFor(customDocKey)
            )
        }

        val allDocs = coreDocs + customDocs
        val datedDocs = allDocs.filter { it.daysRemaining != null }

        val expiredCount = allDocs.count { it.status == DocumentExpiryStatus.EXPIRED }
        val expiresTodayCount = allDocs.count { it.status == DocumentExpiryStatus.EXPIRES_TODAY }
        val expiringSoonCount = allDocs.count { it.status == DocumentExpiryStatus.EXPIRING_SOON }
        val validCount = allDocs.count { it.status == DocumentExpiryStatus.VALID }
        val attentionCount = expiredCount + expiresTodayCount + expiringSoonCount

        val hasAnyDate = datedDocs.isNotEmpty()
        val overallStatus = when {
            !clean.isConfigured && !hasAnyDate -> VehicleCareOverallStatus.UNCONFIGURED
            datedDocs.isEmpty() -> VehicleCareOverallStatus.NO_DATES
            expiredCount > 0 -> VehicleCareOverallStatus.EXPIRED
            expiresTodayCount > 0 || expiringSoonCount > 0 -> VehicleCareOverallStatus.EXPIRING_SOON
            else -> VehicleCareOverallStatus.HEALTHY
        }

        val sortedDocs = allDocs.sortedWith(
            compareBy<TrackedVehicleDocument>(
                { doc ->
                    when (doc.status) {
                        DocumentExpiryStatus.EXPIRED -> 0
                        DocumentExpiryStatus.EXPIRES_TODAY -> 1
                        DocumentExpiryStatus.EXPIRING_SOON -> 2
                        DocumentExpiryStatus.VALID -> 3
                        DocumentExpiryStatus.NONE -> 4
                    }
                },
                { doc -> doc.daysRemaining ?: Long.MAX_VALUE }
            )
        )

        val activeAlerts = sortedDocs.mapNotNull { doc ->
            val days = doc.daysRemaining ?: return@mapNotNull null
            if (doc.status == DocumentExpiryStatus.EXPIRED ||
                doc.status == DocumentExpiryStatus.EXPIRES_TODAY ||
                doc.status == DocumentExpiryStatus.EXPIRING_SOON
            ) {
                DocumentExpiryAlert(
                    documentId = doc.id,
                    documentTitle = doc.title,
                    status = doc.status,
                    expiryDate = doc.expiryDate,
                    daysRemaining = days,
                    message = "${doc.title}: ${formatDaysDeltaLabel(days, doc.reminderDaysBefore.toLong())} (${doc.expiryDate})"
                )
            } else {
                null
            }
        }

        val mostImportant = datedDocs.minByOrNull { it.daysRemaining ?: Long.MAX_VALUE }
        val nextUpcomingFuture = datedDocs
            .filter { (it.daysRemaining ?: -1L) >= 0L }
            .minByOrNull { it.daysRemaining ?: Long.MAX_VALUE }

        return VehicleCareSummary(
            vehicleName = vehicleName,
            vehicleModel = vehicleModel,
            registrationBadge = regBadge,
            overallStatus = overallStatus,
            attentionCount = attentionCount,
            expiredCount = expiredCount,
            expiringSoonCount = expiresTodayCount + expiringSoonCount,
            validCount = validCount,
            mostImportantUpcomingExpiry = mostImportant,
            nextUpcomingFutureExpiry = nextUpcomingFuture,
            trackedDocuments = sortedDocs,
            activeAlerts = activeAlerts
        )
    }

    fun formatDaysDeltaLabel(
        daysRemaining: Long?,
        expiringSoonThresholdDays: Long = VehicleProfile.DEFAULT_EXPIRY_REMINDER_DAYS.toLong()
    ): String {
        if (daysRemaining == null) return "Date not set"
        val safeThreshold = expiringSoonThresholdDays.coerceIn(1L, 365L)
        return when {
            daysRemaining < -1L -> "Expired ${abs(daysRemaining)}d ago"
            daysRemaining == -1L -> "Expired yesterday"
            daysRemaining == 0L -> "Expires today"
            daysRemaining == 1L -> "Expires tomorrow"
            daysRemaining <= safeThreshold -> "Due in ${daysRemaining}d"
            else -> "Valid (${daysRemaining}d left)"
        }
    }

    fun formatValidityPeriod(issueDate: String, expiryDate: String): String {
        val cleanIssue = issueDate.trim()
        val cleanExpiry = expiryDate.trim()
        return when {
            cleanIssue.isNotBlank() && cleanExpiry.isNotBlank() -> "$cleanIssue → $cleanExpiry"
            cleanExpiry.isNotBlank() -> "Valid until $cleanExpiry"
            cleanIssue.isNotBlank() -> "Issued $cleanIssue"
            else -> "Validity not recorded"
        }
    }

    private fun buildVehicleName(profile: VehicleProfile): String {
        val makeAndModel = listOf(profile.manufacturer, profile.model)
            .filter { it.isNotBlank() }
            .joinToString(" ")
        return when {
            makeAndModel.isNotBlank() -> makeAndModel
            profile.driverName.isNotBlank() -> "${profile.driverName}'s Vehicle"
            else -> "Hyundai Creta"
        }
    }

    private fun buildVehicleModel(profile: VehicleProfile): String {
        val parts = listOf(profile.model, profile.variant, profile.manufacturingYear)
            .filter { it.isNotBlank() }
        return if (parts.isNotEmpty()) {
            parts.joinToString(" • ")
        } else if (!profile.isConfigured) {
            "Setup Pending"
        } else {
            "Model Not Specified"
        }
    }

    private fun buildTrackedDocument(
        id: String,
        title: String,
        categoryLabel: String,
        expiryDate: String,
        issueDate: String = "",
        documentNumber: String = "",
        detailText: String = "",
        attachmentName: String = "",
        attachmentLocalPath: String = "",
        attachmentMimeType: String = "",
        notes: String = "",
        lastRenewedAtEpochMs: Long = 0L,
        todayLocalDate: LocalDate,
        isCustom: Boolean = false,
        coreKind: CoreDocumentKind? = null,
        customDocId: String? = null,
        reminderDaysBefore: Int = VehicleProfile.DEFAULT_EXPIRY_REMINDER_DAYS
    ): TrackedVehicleDocument {
        val safeReminderDays = reminderDaysBefore.coerceIn(
            VehicleProfile.MIN_EXPIRY_REMINDER_DAYS,
            VehicleProfile.MAX_EXPIRY_REMINDER_DAYS
        )
        val parsedLocalDate = VehicleDateHelper.parseLocalDate(expiryDate)
        val daysRemaining = parsedLocalDate?.let { ChronoUnit.DAYS.between(todayLocalDate, it) }
        val reminderStartDate = parsedLocalDate?.minusDays(safeReminderDays.toLong())
        val status = when {
            daysRemaining == null -> DocumentExpiryStatus.NONE
            daysRemaining < 0L -> DocumentExpiryStatus.EXPIRED
            daysRemaining == 0L -> DocumentExpiryStatus.EXPIRES_TODAY
            daysRemaining <= safeReminderDays.toLong() -> DocumentExpiryStatus.EXPIRING_SOON
            else -> DocumentExpiryStatus.VALID
        }
        return TrackedVehicleDocument(
            id = id,
            title = title,
            expiryDate = expiryDate,
            detailText = detailText,
            status = status,
            daysRemaining = daysRemaining,
            isCustom = isCustom,
            coreKind = coreKind,
            customDocId = customDocId,
            categoryLabel = categoryLabel,
            issueDate = issueDate,
            documentNumber = documentNumber,
            attachmentName = attachmentName,
            attachmentLocalPath = attachmentLocalPath,
            attachmentMimeType = attachmentMimeType,
            notes = notes,
            validityPeriodText = formatValidityPeriod(issueDate, expiryDate),
            lastRenewedAtEpochMs = lastRenewedAtEpochMs,
            reminderDaysBefore = safeReminderDays,
            reminderStartDate = reminderStartDate
        )
    }

    fun resolveShowcaseDisplay(profile: VehicleProfile): VehicleCareShowcaseDisplay {
        val clean = profile.sanitized()
        val year = clean.manufacturingYear.ifBlank { DEFAULT_CRETA_YEAR }
        val manufacturer = clean.manufacturer.ifBlank { DEFAULT_CRETA_MANUFACTURER }
        val model = clean.model.ifBlank { DEFAULT_CRETA_MODEL }
        val variant = clean.variant.ifBlank { DEFAULT_CRETA_VARIANT }
        val colour = clean.vehicleColour.ifBlank { DEFAULT_CRETA_COLOUR }
        val odometer = if (clean.odometerKm > 0) clean.odometerKm else DEFAULT_CRETA_ODOMETER_KM
        val usingSampleVehicle = clean.manufacturer.isBlank() &&
            clean.model.isBlank() &&
            clean.variant.isBlank() &&
            clean.manufacturingYear.isBlank()
        val effectiveMaintenance = clean.maintenanceRecords.ifEmpty { DEFAULT_MAINTENANCE_RECORDS }
        val effectiveReminders = clean.reminders.ifEmpty { DEFAULT_REMINDERS }
        return VehicleCareShowcaseDisplay(
            fullTitle = "$year $manufacturer $model $variant".trim(),
            manufacturer = manufacturer,
            model = model,
            variant = variant,
            year = year,
            colour = colour,
            fuelType = clean.fuelType,
            odometerKm = odometer,
            isUsingSampleOdometer = clean.odometerKm <= 0,
            isUsingSampleVehicle = usingSampleVehicle,
            maintenanceRecords = effectiveMaintenance,
            isUsingDefaultMaintenance = clean.maintenanceRecords.isEmpty(),
            reminders = effectiveReminders,
            isUsingDefaultReminders = clean.reminders.isEmpty()
        )
    }

    const val DEFAULT_CRETA_YEAR = "2020"
    const val DEFAULT_CRETA_MANUFACTURER = "Hyundai"
    const val DEFAULT_CRETA_MODEL = "Creta"
    const val DEFAULT_CRETA_VARIANT = "E"
    const val DEFAULT_CRETA_COLOUR = "Polar White"
    const val DEFAULT_CRETA_ODOMETER_KM = 28_450

    val DEFAULT_MAINTENANCE_RECORDS: List<VehicleMaintenanceRecord> = listOf(
        VehicleMaintenanceRecord(
            id = "default_maint_1",
            title = "30,000 km Periodic Service",
            serviceDate = "Scheduled",
            odometerKm = 28_450,
            nextDueKm = 30_000,
            notes = "Engine oil, oil filter & cabin air filter due",
            isCompleted = false,
            entryType = VehicleMaintenanceEntryType.SERVICE
        ),
        VehicleMaintenanceRecord(
            id = "default_maint_2",
            title = "20,000 km Engine Oil & Filter",
            serviceDate = "18/05/2025",
            odometerKm = 20_120,
            nextDueKm = 30_000,
            notes = "5W-30 synthetic oil + alignment check",
            isCompleted = true,
            entryType = VehicleMaintenanceEntryType.SERVICE
        )
    )

    val DEFAULT_REMINDERS: List<VehicleReminder> = listOf(
        VehicleReminder(
            id = "default_rem_1",
            title = "Periodic Service @ 30,000 km",
            dueDate = "1,550 km left",
            category = "Service",
            isCompleted = false
        ),
        VehicleReminder(
            id = "default_rem_oil",
            title = "Engine Oil & Filter Change",
            dueDate = "Every 10,000 km / 12 mo",
            category = "Oil Change",
            isCompleted = false
        ),
        VehicleReminder(
            id = "default_rem_battery",
            title = "12V Battery Terminal & Health Check",
            dueDate = "Every 6 months",
            category = "Battery",
            isCompleted = false
        ),
        VehicleReminder(
            id = "default_rem_2",
            title = "Tyre Inspection, Rotation & Alignment",
            dueDate = "Every 10,000 km",
            category = "Tyres",
            isCompleted = false
        ),
        VehicleReminder(
            id = "default_rem_3",
            title = "PUC & Insurance Renewal Check",
            dueDate = "Annual Check",
            category = "Compliance",
            isCompleted = false
        )
    )
}

@Immutable
data class VehicleCareShowcaseDisplay(
    val fullTitle: String,
    val manufacturer: String,
    val model: String,
    val variant: String,
    val year: String,
    val colour: String,
    val fuelType: FuelType,
    val odometerKm: Int,
    val isUsingSampleOdometer: Boolean,
    val isUsingSampleVehicle: Boolean,
    val maintenanceRecords: List<VehicleMaintenanceRecord>,
    val isUsingDefaultMaintenance: Boolean,
    val reminders: List<VehicleReminder>,
    val isUsingDefaultReminders: Boolean
)

enum class MaintenanceHistoryFilter(val label: String) {
    ALL("All"),
    SERVICE("Service History"),
    REPAIR("Repair History"),
    INSPECTION("Inspections")
}

@Immutable
data class VehicleMaintenanceSnapshot(
    val lastServiceDate: String,
    val nextServiceDate: String,
    val maintenanceNotes: String,
    val oilChangeReminders: List<VehicleReminder>,
    val batteryInspectionReminders: List<VehicleReminder>,
    val tyreInspectionReminders: List<VehicleReminder>,
    val allReminders: List<VehicleReminder>,
    val serviceHistory: List<VehicleMaintenanceRecord>,
    val repairHistory: List<VehicleMaintenanceRecord>,
    val inspectionHistory: List<VehicleMaintenanceRecord>,
    val allRecords: List<VehicleMaintenanceRecord>,
    val isUsingDefaultRecords: Boolean,
    val isUsingDefaultReminders: Boolean
)

/**
 * Computes manual maintenance summaries, category-specific reminders (oil, battery, tyres),
 * and separated Service / Repair / Inspection history from persisted [VehicleProfile].
 * Never fabricates live ECU or OBD sensor telemetry.
 */
object VehicleMaintenanceTracker {

    fun buildSnapshot(profile: VehicleProfile): VehicleMaintenanceSnapshot {
        val clean = profile.sanitized()
        val effectiveRecords = clean.maintenanceRecords.ifEmpty {
            VehicleCareHealthCalculator.DEFAULT_MAINTENANCE_RECORDS
        }
        val effectiveReminders = clean.reminders.ifEmpty {
            VehicleCareHealthCalculator.DEFAULT_REMINDERS
        }

        val resolvedLastService = clean.lastServiceDate.ifBlank {
            effectiveRecords.firstOrNull {
                it.entryType == VehicleMaintenanceEntryType.SERVICE &&
                    it.isCompleted &&
                    it.serviceDate.isNotBlank() &&
                    !it.serviceDate.equals("Scheduled", ignoreCase = true)
            }?.serviceDate.orEmpty()
        }

        val oilReminders = effectiveReminders.filter { rem ->
            rem.category.contains("oil", ignoreCase = true) ||
                rem.title.contains("oil", ignoreCase = true)
        }
        val batteryReminders = effectiveReminders.filter { rem ->
            rem.category.contains("battery", ignoreCase = true) ||
                rem.title.contains("battery", ignoreCase = true)
        }
        val tyreReminders = effectiveReminders.filter { rem ->
            rem.category.contains("tyre", ignoreCase = true) ||
                rem.category.contains("tire", ignoreCase = true) ||
                rem.title.contains("tyre", ignoreCase = true) ||
                rem.title.contains("tire", ignoreCase = true) ||
                rem.title.contains("wheel", ignoreCase = true)
        }

        return VehicleMaintenanceSnapshot(
            lastServiceDate = resolvedLastService,
            nextServiceDate = clean.nextServiceDate,
            maintenanceNotes = clean.maintenanceNotes,
            oilChangeReminders = oilReminders,
            batteryInspectionReminders = batteryReminders,
            tyreInspectionReminders = tyreReminders,
            allReminders = effectiveReminders,
            serviceHistory = effectiveRecords.filter { it.entryType == VehicleMaintenanceEntryType.SERVICE },
            repairHistory = effectiveRecords.filter { it.entryType == VehicleMaintenanceEntryType.REPAIR },
            inspectionHistory = effectiveRecords.filter { it.entryType == VehicleMaintenanceEntryType.INSPECTION },
            allRecords = effectiveRecords,
            isUsingDefaultRecords = clean.maintenanceRecords.isEmpty(),
            isUsingDefaultReminders = clean.reminders.isEmpty()
        )
    }
}

/**
 * Pure domain engine for Document Centre renewals, updates, custom documents,
 * immutable history tracking, and automatic reminder/alert recalculation.
 *
 * Policy invariant: Never automatically extends an expiry date without explicit user confirmation.
 */
object DocumentRenewalEngine {

    fun applyRenewal(
        profile: VehicleProfile,
        submission: DocumentRenewalSubmission,
        nowUtcMillis: Long = System.currentTimeMillis()
    ): VehicleProfile {
        require(submission.userConfirmedExpiryUpdate) {
            "User confirmation is required before updating document validity."
        }

        val target = submission.targetDocument
        val newIssue = submission.newIssueDate.trim().take(24)
        val newExpiry = submission.newExpiryDate.trim().take(24)
        val newNumber = submission.newDocumentNumber.trim().take(48)
        val attName = submission.attachmentName.trim().take(96)
        val attPath = submission.attachmentLocalPath.trim().take(260)
        val attMime = submission.attachmentMimeType.trim().take(80)
        val notes = submission.notes.trim().take(200)
        val prevExpiry = submission.previousExpiryDate.trim().ifBlank { target.expiryDate }.take(24)

        val historyEntry = DocumentHistoryEntry(
            id = UUID.randomUUID().toString(),
            documentId = target.id,
            documentTitle = target.title,
            categoryKey = target.categoryLabel.ifBlank { target.categoryFilter.label },
            actionType = if (target.coreKind == CoreDocumentKind.RC_REGISTRATION) "UPDATE" else "RENEWAL",
            previousExpiryDate = prevExpiry,
            previousIssueDate = target.issueDate,
            previousDocumentNumber = target.documentNumber,
            newIssueDate = newIssue,
            newExpiryDate = newExpiry,
            newDocumentNumber = newNumber,
            attachmentName = attName,
            attachmentLocalPath = attPath,
            notes = notes,
            recordedAtEpochMs = nowUtcMillis
        )

        val coreMeta = CoreDocumentRecord(
            documentNumber = newNumber,
            issueDate = newIssue,
            attachmentName = attName,
            attachmentLocalPath = attPath,
            attachmentMimeType = attMime,
            notes = notes,
            lastRenewedAtEpochMs = nowUtcMillis
        )

        val updatedFields = when (target.coreKind) {
            CoreDocumentKind.PUC -> profile.copy(
                pucExpiryDate = newExpiry,
                pucRecord = coreMeta
            )
            CoreDocumentKind.INSURANCE -> profile.copy(
                insuranceExpiryDate = newExpiry,
                insuranceRecord = coreMeta
            )
            CoreDocumentKind.RC_REGISTRATION -> {
                val updatedRegNumber = if (profile.registrationNumber.isBlank() && newNumber.isNotBlank()) {
                    newNumber
                } else {
                    profile.registrationNumber
                }
                val updatedRegDate = newIssue.ifBlank { profile.registrationDate }
                val updatedRcInfo = notes.ifBlank {
                    newNumber.ifBlank { profile.rcInformation }
                }
                profile.copy(
                    registrationNumber = updatedRegNumber,
                    registrationDate = updatedRegDate,
                    rcInformation = updatedRcInfo,
                    rcRegistrationExpiryDate = newExpiry,
                    rcRegistrationRecord = coreMeta
                )
            }
            CoreDocumentKind.RC_FITNESS -> profile.copy(
                rcFitnessExpiryDate = newExpiry,
                rcFitnessRecord = coreMeta
            )
            null -> {
                val customId = target.customDocId
                if (customId.isNullOrBlank()) {
                    profile
                } else {
                    profile.copy(
                        customDocuments = profile.customDocuments.map { item ->
                            if (item.id == customId) {
                                item.copy(
                                    expiryDate = newExpiry,
                                    issueDate = newIssue,
                                    documentNumber = newNumber,
                                    attachmentName = attName,
                                    attachmentLocalPath = attPath,
                                    attachmentMimeType = attMime,
                                    notes = notes
                                )
                            } else {
                                item
                            }
                        }
                    )
                }
            }
        }

        val updatedReminders = recalculateRemindersForDocument(
            existingReminders = updatedFields.reminders,
            documentId = target.id,
            documentTitle = target.title,
            newExpiryDate = newExpiry,
            nowUtcMillis = nowUtcMillis,
            expiringSoonThresholdDays = updatedFields.reminderDaysFor(target.id).toLong()
        )

        return updatedFields.copy(
            isConfigured = true,
            documentHistory = (listOf(historyEntry) + profile.documentHistory).take(60),
            reminders = updatedReminders
        ).sanitized()
    }

    fun addCustomDocumentWithTracking(
        profile: VehicleProfile,
        submission: CustomDocumentCreationSubmission,
        nowUtcMillis: Long = System.currentTimeMillis()
    ): VehicleProfile {
        require(submission.userConfirmedValidity) {
            "User confirmation is required before adding document validity."
        }
        val cleanName = submission.documentName.trim().take(48)
        val cleanIssue = submission.issueDate.trim().take(24)
        val cleanExpiry = submission.expiryDate.trim().take(24)
        val cleanNumber = submission.documentNumber.trim().take(48)
        if (cleanName.isBlank() && cleanExpiry.isBlank() && cleanNumber.isBlank()) {
            return profile
        }
        val customId = UUID.randomUUID().toString()
        val trackedId = "doc_custom_$customId"
        val normalizedCategoryKey = submission.categoryKey.trim().lowercase().let { raw ->
            when {
                raw == DigitalGloveboxHelper.CATEGORY_SERVICE_RECEIPT -> DigitalGloveboxHelper.CATEGORY_SERVICE_RECEIPT
                raw == "service receipt" || raw == "service receipts" -> DigitalGloveboxHelper.CATEGORY_SERVICE_RECEIPT
                else -> ""
            }
        }
        val historyCategory = if (normalizedCategoryKey == DigitalGloveboxHelper.CATEGORY_SERVICE_RECEIPT) {
            "Service Receipt"
        } else {
            "Custom"
        }
        val newDoc = CustomVehicleDocument(
            id = customId,
            documentName = cleanName.ifBlank { "Custom Document" },
            expiryDate = cleanExpiry,
            issueDate = cleanIssue,
            documentNumber = cleanNumber,
            attachmentName = submission.attachmentName.trim().take(96),
            attachmentLocalPath = submission.attachmentLocalPath.trim().take(260),
            attachmentMimeType = submission.attachmentMimeType.trim().take(80),
            notes = submission.notes.trim().take(200),
            categoryKey = normalizedCategoryKey
        )
        val historyEntry = DocumentHistoryEntry(
            id = UUID.randomUUID().toString(),
            documentId = trackedId,
            documentTitle = newDoc.documentName,
            categoryKey = historyCategory,
            actionType = "CREATED",
            previousExpiryDate = "",
            previousIssueDate = "",
            previousDocumentNumber = "",
            newIssueDate = cleanIssue,
            newExpiryDate = cleanExpiry,
            newDocumentNumber = cleanNumber,
            attachmentName = newDoc.attachmentName,
            attachmentLocalPath = newDoc.attachmentLocalPath,
            notes = newDoc.notes,
            recordedAtEpochMs = nowUtcMillis
        )
        val updatedReminders = recalculateRemindersForDocument(
            existingReminders = profile.reminders,
            documentId = trackedId,
            documentTitle = newDoc.documentName,
            newExpiryDate = cleanExpiry,
            nowUtcMillis = nowUtcMillis,
            expiringSoonThresholdDays = profile.reminderDaysFor(trackedId).toLong()
        )
        return profile.copy(
            isConfigured = true,
            customDocuments = profile.customDocuments + newDoc,
            documentHistory = (listOf(historyEntry) + profile.documentHistory).take(60),
            reminders = updatedReminders
        ).sanitized()
    }

    /**
     * Removes any obsolete document expiry alerts/reminders linked to [documentId]
     * (including legacy generic compliance check reminders when PUC/Insurance are updated),
     * and inserts a freshly recalculated reminder based strictly on [newExpiryDate].
     */
    fun recalculateRemindersForDocument(
        existingReminders: List<VehicleReminder>,
        documentId: String,
        documentTitle: String,
        newExpiryDate: String,
        nowUtcMillis: Long = System.currentTimeMillis(),
        expiringSoonThresholdDays: Long = VehicleProfile.DEFAULT_EXPIRY_REMINDER_DAYS.toLong(),
        zoneId: ZoneId = ZoneId.systemDefault()
    ): List<VehicleReminder> {
        val seedList = existingReminders.ifEmpty { VehicleCareHealthCalculator.DEFAULT_REMINDERS }
        val reminderId = "doc_rem_$documentId"

        val cleanedReminders = seedList.filterNot { rem ->
            val matchesId = rem.linkedDocumentId == documentId || rem.id == reminderId
            val isLegacyPucInsuranceDefault = rem.id == "default_rem_3" &&
                (documentId == "doc_puc" || documentId == "doc_insurance")
            val matchesDocAlertTitle = rem.category.equals("Compliance", ignoreCase = true) &&
                rem.title.startsWith(documentTitle, ignoreCase = true)
            matchesId || isLegacyPucInsuranceDefault || matchesDocAlertTitle
        }

        val cleanExpiry = newExpiryDate.trim()
        if (cleanExpiry.isBlank()) {
            return cleanedReminders
        }

        val status = VehicleDateHelper.classifyExpiryStatus(
            dateText = cleanExpiry,
            nowUtcMillis = nowUtcMillis,
            zoneId = zoneId,
            expiringSoonThresholdDays = expiringSoonThresholdDays
        )
        val recalculatedTitle = when (status) {
            DocumentExpiryStatus.EXPIRED -> "$documentTitle expired — renew now"
            DocumentExpiryStatus.EXPIRES_TODAY -> "$documentTitle expires today — renew now"
            DocumentExpiryStatus.EXPIRING_SOON -> "$documentTitle expiring soon"
            DocumentExpiryStatus.VALID -> "$documentTitle renewal due"
            DocumentExpiryStatus.NONE -> "$documentTitle validity check"
        }

        val newReminder = VehicleReminder(
            id = reminderId,
            title = recalculatedTitle,
            dueDate = cleanExpiry,
            category = "Compliance",
            isCompleted = false,
            linkedDocumentId = documentId
        )

        return listOf(newReminder) + cleanedReminders
    }

    fun removeRemindersForDocument(
        existingReminders: List<VehicleReminder>,
        documentId: String
    ): List<VehicleReminder> {
        val seedList = existingReminders.ifEmpty { return emptyList() }
        val reminderId = "doc_rem_$documentId"
        return seedList.filterNot { it.linkedDocumentId == documentId || it.id == reminderId }
    }

    /**
     * Replaces ONLY the attached file reference for a document or linked Vehicle Care
     * service receipt, leaving expiry dates, document numbers, and reminders untouched.
     */
    fun updateAttachmentOnly(
        profile: VehicleProfile,
        target: TrackedVehicleDocument,
        attachmentName: String,
        attachmentLocalPath: String,
        attachmentMimeType: String
    ): VehicleProfile {
        val cleanName = attachmentName.trim().take(96)
        val cleanPath = attachmentLocalPath.trim().take(260)
        val cleanMime = attachmentMimeType.trim().take(80)
        return when {
            target.isServiceReceiptLink && !target.linkedMaintenanceRecordId.isNullOrBlank() -> {
                profile.copy(
                    maintenanceRecords = profile.maintenanceRecords.map { rec ->
                        if (rec.id == target.linkedMaintenanceRecordId) {
                            rec.copy(
                                invoiceAttachmentName = cleanName,
                                invoiceAttachmentLocalPath = cleanPath
                            )
                        } else {
                            rec
                        }
                    }
                ).sanitized()
            }
            target.coreKind == CoreDocumentKind.PUC -> profile.copy(
                isConfigured = true,
                pucRecord = profile.pucRecord.copy(
                    attachmentName = cleanName,
                    attachmentLocalPath = cleanPath,
                    attachmentMimeType = cleanMime
                )
            ).sanitized()
            target.coreKind == CoreDocumentKind.INSURANCE -> profile.copy(
                isConfigured = true,
                insuranceRecord = profile.insuranceRecord.copy(
                    attachmentName = cleanName,
                    attachmentLocalPath = cleanPath,
                    attachmentMimeType = cleanMime
                )
            ).sanitized()
            target.coreKind == CoreDocumentKind.RC_REGISTRATION -> profile.copy(
                isConfigured = true,
                rcRegistrationRecord = profile.rcRegistrationRecord.copy(
                    attachmentName = cleanName,
                    attachmentLocalPath = cleanPath,
                    attachmentMimeType = cleanMime
                )
            ).sanitized()
            target.coreKind == CoreDocumentKind.RC_FITNESS -> profile.copy(
                isConfigured = true,
                rcFitnessRecord = profile.rcFitnessRecord.copy(
                    attachmentName = cleanName,
                    attachmentLocalPath = cleanPath,
                    attachmentMimeType = cleanMime
                )
            ).sanitized()
            !target.customDocId.isNullOrBlank() -> profile.copy(
                customDocuments = profile.customDocuments.map { doc ->
                    if (doc.id == target.customDocId) {
                        doc.copy(
                            attachmentName = cleanName,
                            attachmentLocalPath = cleanPath,
                            attachmentMimeType = cleanMime
                        )
                    } else {
                        doc
                    }
                }
            ).sanitized()
            else -> profile
        }
    }

    /**
     * Checks whether any active document, linked service receipt, or archived history entry
     * still references [localPath] before physically deleting an app-private file.
     */
    fun isAttachmentPathReferenced(profile: VehicleProfile, localPath: String): Boolean {
        val target = localPath.trim()
        if (target.isBlank()) return false
        return profile.pucRecord.attachmentLocalPath.trim() == target ||
            profile.insuranceRecord.attachmentLocalPath.trim() == target ||
            profile.rcRegistrationRecord.attachmentLocalPath.trim() == target ||
            profile.rcFitnessRecord.attachmentLocalPath.trim() == target ||
            profile.customDocuments.any { it.attachmentLocalPath.trim() == target } ||
            profile.maintenanceRecords.any { it.invoiceAttachmentLocalPath.trim() == target } ||
            profile.documentHistory.any { it.attachmentLocalPath.trim() == target }
    }
}

/**
 * Projects existing Vehicle Care service invoices/receipts directly into the Digital Glovebox
 * without duplicating maintenance records or inventing placeholder entries.
 */
object DigitalGloveboxHelper {
    const val CATEGORY_SERVICE_RECEIPT = "service_receipt"

    fun buildServiceReceiptLinks(profile: VehicleProfile): List<TrackedVehicleDocument> {
        return profile.maintenanceRecords
            .filter { it.invoiceAttachmentName.isNotBlank() || it.invoiceAttachmentLocalPath.isNotBlank() }
            .sortedByDescending { rec ->
                VehicleDateHelper.parseLocalDate(rec.serviceDate) ?: LocalDate.MIN
            }
            .map { rec ->
                val detailParts = buildList {
                    if (rec.serviceCenter.isNotBlank()) add(rec.serviceCenter)
                    if (rec.costAmount.isNotBlank()) add("Cost: ${rec.costAmount}")
                    if (rec.odometerKm > 0) add("${"%,d".format(rec.odometerKm)} km")
                }
                val notesCombined = listOf(rec.workPerformed, rec.partsSummary, rec.notes)
                    .filter { it.isNotBlank() }
                    .joinToString(" • ")
                TrackedVehicleDocument(
                    id = "svc_receipt_${rec.id}",
                    title = rec.title.ifBlank { "Service Receipt" },
                    expiryDate = "",
                    detailText = detailParts.joinToString(" • "),
                    status = DocumentExpiryStatus.NONE,
                    daysRemaining = null,
                    isCustom = false,
                    coreKind = null,
                    customDocId = null,
                    categoryLabel = "Service Receipt",
                    issueDate = rec.serviceDate,
                    documentNumber = rec.serviceCenter,
                    attachmentName = rec.invoiceAttachmentName,
                    attachmentLocalPath = rec.invoiceAttachmentLocalPath,
                    attachmentMimeType = guessMimeType(rec.invoiceAttachmentName.ifBlank { rec.invoiceAttachmentLocalPath }),
                    notes = notesCombined.take(160),
                    validityPeriodText = if (rec.serviceDate.isNotBlank()) "Service date ${rec.serviceDate}" else "Linked from Vehicle Care",
                    isServiceReceiptLink = true,
                    linkedMaintenanceRecordId = rec.id
                )
            }
    }

    fun guessMimeType(nameOrPath: String): String {
        val ext = nameOrPath.substringAfterLast('.', "").lowercase()
        return when (ext) {
            "pdf" -> "application/pdf"
            "jpg", "jpeg" -> "image/jpeg"
            "png" -> "image/png"
            "webp" -> "image/webp"
            else -> ""
        }
    }
}

