package com.example.data

import androidx.compose.runtime.Immutable
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.time.format.ResolverStyle
import java.time.temporal.ChronoUnit
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone
import java.util.UUID

enum class FuelType(val key: String, val label: String) {
    PETROL("petrol", "Petrol"),
    DIESEL("diesel", "Diesel"),
    CNG("cng", "CNG"),
    ELECTRIC("electric", "Electric"),
    HYBRID("hybrid", "Hybrid"),
    LPG("lpg", "LPG"),
    OTHER("other", "Other");

    companion object {
        fun fromKey(key: String?): FuelType =
            entries.firstOrNull { it.key.equals(key, ignoreCase = true) } ?: PETROL
    }
}

@Immutable
data class CoreDocumentRecord(
    val documentNumber: String = "",
    val issueDate: String = "",
    val attachmentName: String = "",
    val attachmentLocalPath: String = "",
    val attachmentMimeType: String = "",
    val notes: String = "",
    val lastRenewedAtEpochMs: Long = 0L
) {
    fun sanitized(): CoreDocumentRecord = copy(
        documentNumber = documentNumber.trim().take(48),
        issueDate = issueDate.trim().take(24),
        attachmentName = attachmentName.trim().take(96),
        attachmentLocalPath = attachmentLocalPath.trim().take(260),
        attachmentMimeType = attachmentMimeType.trim().take(80),
        notes = notes.trim().take(200),
        lastRenewedAtEpochMs = lastRenewedAtEpochMs.coerceAtLeast(0L)
    )

    val isBlank: Boolean
        get() = documentNumber.isBlank() &&
            issueDate.isBlank() &&
            attachmentName.isBlank() &&
            attachmentLocalPath.isBlank() &&
            attachmentMimeType.isBlank() &&
            notes.isBlank() &&
            lastRenewedAtEpochMs <= 0L
}

@Immutable
data class CustomVehicleDocument(
    val id: String = UUID.randomUUID().toString(),
    val documentName: String = "",
    val expiryDate: String = "",
    val issueDate: String = "",
    val documentNumber: String = "",
    val attachmentName: String = "",
    val attachmentLocalPath: String = "",
    val attachmentMimeType: String = "",
    val notes: String = "",
    val categoryKey: String = ""
)

@Immutable
data class DocumentHistoryEntry(
    val id: String = UUID.randomUUID().toString(),
    val documentId: String = "",
    val documentTitle: String = "",
    val categoryKey: String = "",
    val actionType: String = "RENEWAL",
    val previousExpiryDate: String = "",
    val previousIssueDate: String = "",
    val previousDocumentNumber: String = "",
    val newIssueDate: String = "",
    val newExpiryDate: String = "",
    val newDocumentNumber: String = "",
    val attachmentName: String = "",
    val attachmentLocalPath: String = "",
    val notes: String = "",
    val recordedAtEpochMs: Long = 0L
)

enum class VehicleMaintenanceEntryType(val key: String, val label: String) {
    SERVICE("service", "Service"),
    REPAIR("repair", "Repair"),
    INSPECTION("inspection", "Inspection");

    companion object {
        fun fromKey(key: String?): VehicleMaintenanceEntryType =
            entries.firstOrNull { it.key.equals(key, ignoreCase = true) } ?: SERVICE
    }
}

@Immutable
data class VehicleMaintenanceRecord(
    val id: String = UUID.randomUUID().toString(),
    val title: String = "",
    val serviceDate: String = "",
    val odometerKm: Int = 0,
    val nextDueKm: Int = 0,
    val notes: String = "",
    val isCompleted: Boolean = true,
    val entryType: VehicleMaintenanceEntryType = VehicleMaintenanceEntryType.SERVICE,
    val serviceCenter: String = "",
    val costAmount: String = "",
    val partsSummary: String = "",
    val workPerformed: String = "",
    val invoiceAttachmentName: String = "",
    val invoiceAttachmentLocalPath: String = ""
)

@Immutable
data class VehicleReminder(
    val id: String = UUID.randomUUID().toString(),
    val title: String = "",
    val dueDate: String = "",
    val category: String = "Service",
    val isCompleted: Boolean = false,
    val linkedDocumentId: String = ""
)

@Immutable
data class VehicleProfile(
    val isConfigured: Boolean = false,
    // Driver Information
    val driverName: String = "",
    // Vehicle Information
    val manufacturer: String = "",
    val model: String = "",
    val variant: String = "",
    val manufacturingYear: String = "",
    val vehicleColour: String = "",
    val fuelType: FuelType = FuelType.PETROL,
    val registrationNumber: String = "",
    val rtoRegistrationCode: String = "",
    val rtoRegistrationCity: String = "",
    val purchaseDate: String = "",
    val registrationDate: String = "",
    // Document Information
    val pucExpiryDate: String = "",
    val insuranceExpiryDate: String = "",
    val rcInformation: String = "",
    val rcRegistrationExpiryDate: String = "",
    val rcFitnessExpiryDate: String = "",
    val customDocuments: List<CustomVehicleDocument> = emptyList(),
    // Extended Document Metadata & Renewal History (Prompt 4)
    val pucRecord: CoreDocumentRecord = CoreDocumentRecord(),
    val insuranceRecord: CoreDocumentRecord = CoreDocumentRecord(),
    val rcRegistrationRecord: CoreDocumentRecord = CoreDocumentRecord(),
    val rcFitnessRecord: CoreDocumentRecord = CoreDocumentRecord(),
    val documentHistory: List<DocumentHistoryEntry> = emptyList(),
    // Vehicle Care: Odometer, Maintenance & Reminders
    val odometerKm: Int = 0,
    val lastServiceDate: String = "",
    val nextServiceDate: String = "",
    val maintenanceNotes: String = "",
    val maintenanceRecords: List<VehicleMaintenanceRecord> = emptyList(),
    val reminders: List<VehicleReminder> = emptyList(),
    // Expiry Reminder Configuration (default: 15 days before expiry, customizable per document)
    val globalExpiryRemindersEnabled: Boolean = true,
    val defaultReminderDaysBefore: Int = DEFAULT_EXPIRY_REMINDER_DAYS,
    val documentReminderDaysOverrides: Map<String, Int> = emptyMap(),
    // Metadata
    val configuredAtEpochMs: Long = 0L,
    val updatedAtEpochMs: Long = 0L
) {
    fun reminderDaysFor(documentId: String): Int {
        val overrideDays = documentReminderDaysOverrides[documentId]
        return (overrideDays ?: defaultReminderDaysBefore).coerceIn(MIN_EXPIRY_REMINDER_DAYS, MAX_EXPIRY_REMINDER_DAYS)
    }

    val displayVehicleTitle: String
        get() {
            val parts = listOf(manufacturer.trim(), model.trim(), variant.trim())
                .filter { it.isNotEmpty() }
            return if (parts.isNotEmpty()) parts.joinToString(" ") else "Vehicle Profile"
        }

    val sanitizedCustomDocuments: List<CustomVehicleDocument>
        get() = customDocuments.filter {
            it.documentName.isNotBlank() || it.expiryDate.isNotBlank() || it.documentNumber.isNotBlank()
        }

    fun sanitized(): VehicleProfile = copy(
        driverName = driverName.trim().take(48),
        manufacturer = manufacturer.trim().take(48),
        model = model.trim().take(48),
        variant = variant.trim().take(48),
        manufacturingYear = manufacturingYear.trim().filter { it.isDigit() }.take(4),
        vehicleColour = vehicleColour.trim().take(36),
        registrationNumber = registrationNumber.trim().uppercase(Locale.US).take(24),
        rtoRegistrationCode = rtoRegistrationCode.trim().uppercase(Locale.US).take(12),
        rtoRegistrationCity = rtoRegistrationCity.trim().take(48),
        purchaseDate = purchaseDate.trim().take(24),
        registrationDate = registrationDate.trim().take(24),
        pucExpiryDate = pucExpiryDate.trim().take(24),
        insuranceExpiryDate = insuranceExpiryDate.trim().take(24),
        rcInformation = rcInformation.trim().take(80),
        rcRegistrationExpiryDate = rcRegistrationExpiryDate.trim().take(24),
        rcFitnessExpiryDate = rcFitnessExpiryDate.trim().take(24),
        pucRecord = pucRecord.sanitized(),
        insuranceRecord = insuranceRecord.sanitized(),
        rcRegistrationRecord = rcRegistrationRecord.sanitized(),
        rcFitnessRecord = rcFitnessRecord.sanitized(),
        customDocuments = sanitizedCustomDocuments.map { doc ->
            doc.copy(
                id = doc.id.ifBlank { UUID.randomUUID().toString() },
                documentName = doc.documentName.trim().take(48),
                expiryDate = doc.expiryDate.trim().take(24),
                issueDate = doc.issueDate.trim().take(24),
                documentNumber = doc.documentNumber.trim().take(48),
                attachmentName = doc.attachmentName.trim().take(96),
                attachmentLocalPath = doc.attachmentLocalPath.trim().take(260),
                attachmentMimeType = doc.attachmentMimeType.trim().take(80),
                notes = doc.notes.trim().take(200),
                categoryKey = doc.categoryKey.trim().take(32)
            )
        },
        documentHistory = documentHistory
            .filter { it.documentTitle.isNotBlank() || it.documentId.isNotBlank() }
            .take(60)
            .map { entry ->
                entry.copy(
                    id = entry.id.ifBlank { UUID.randomUUID().toString() },
                    documentId = entry.documentId.trim().take(64),
                    documentTitle = entry.documentTitle.trim().take(64),
                    categoryKey = entry.categoryKey.trim().take(32),
                    actionType = entry.actionType.trim().ifBlank { "RENEWAL" }.take(24),
                    previousExpiryDate = entry.previousExpiryDate.trim().take(24),
                    previousIssueDate = entry.previousIssueDate.trim().take(24),
                    previousDocumentNumber = entry.previousDocumentNumber.trim().take(48),
                    newIssueDate = entry.newIssueDate.trim().take(24),
                    newExpiryDate = entry.newExpiryDate.trim().take(24),
                    newDocumentNumber = entry.newDocumentNumber.trim().take(48),
                    attachmentName = entry.attachmentName.trim().take(96),
                    attachmentLocalPath = entry.attachmentLocalPath.trim().take(260),
                    notes = entry.notes.trim().take(200)
                )
            },
        odometerKm = odometerKm.coerceIn(0, 2_000_000),
        lastServiceDate = lastServiceDate.trim().take(24),
        nextServiceDate = nextServiceDate.trim().take(24),
        maintenanceNotes = maintenanceNotes.trim().take(500),
        maintenanceRecords = maintenanceRecords
            .filter { it.title.isNotBlank() }
            .map { rec ->
                rec.copy(
                    id = rec.id.ifBlank { UUID.randomUUID().toString() },
                    title = rec.title.trim().take(64),
                    serviceDate = rec.serviceDate.trim().take(24),
                    odometerKm = rec.odometerKm.coerceIn(0, 2_000_000),
                    nextDueKm = rec.nextDueKm.coerceIn(0, 2_000_000),
                    notes = rec.notes.trim().take(160),
                    serviceCenter = rec.serviceCenter.trim().take(64),
                    costAmount = rec.costAmount.trim().take(24),
                    partsSummary = rec.partsSummary.trim().take(180),
                    workPerformed = rec.workPerformed.trim().take(240),
                    invoiceAttachmentName = rec.invoiceAttachmentName.trim().take(96),
                    invoiceAttachmentLocalPath = rec.invoiceAttachmentLocalPath.trim().take(260)
                )
            },
        reminders = reminders
            .filter { it.title.isNotBlank() }
            .map { rem ->
                rem.copy(
                    id = rem.id.ifBlank { UUID.randomUUID().toString() },
                    title = rem.title.trim().take(64),
                    dueDate = rem.dueDate.trim().take(24),
                    category = rem.category.trim().ifBlank { "Service" }.take(24),
                    linkedDocumentId = rem.linkedDocumentId.trim().take(64)
                )
            },
        defaultReminderDaysBefore = defaultReminderDaysBefore.coerceIn(MIN_EXPIRY_REMINDER_DAYS, MAX_EXPIRY_REMINDER_DAYS),
        documentReminderDaysOverrides = documentReminderDaysOverrides
            .filterKeys { it.isNotBlank() }
            .mapValues { (_, days) -> days.coerceIn(MIN_EXPIRY_REMINDER_DAYS, MAX_EXPIRY_REMINDER_DAYS) }
    )

    companion object {
        const val DEFAULT_EXPIRY_REMINDER_DAYS = 15
        const val MIN_EXPIRY_REMINDER_DAYS = 1
        const val MAX_EXPIRY_REMINDER_DAYS = 365
        val REMINDER_DAY_PRESETS = listOf(7, 15, 30, 45, 60)

        val SUGGESTED_MANUFACTURERS = listOf(
            "Hyundai",
            "Kia",
            "Tata",
            "Maruti Suzuki",
            "Mahindra",
            "Toyota",
            "Honda"
        )

        val SUGGESTED_COLOURS = listOf(
            "Warm Beige",
            "Polar White",
            "Phantom Black",
            "Titan Grey",
            "Typhoon Silver",
            "Denim Blue"
        )

        val SUGGESTED_DOCUMENT_NAMES = listOf(
            "Service Receipt",
            "FASTag",
            "Roadside Assistance",
            "Extended Warranty",
            "State Permit"
        )
    }
}

enum class DocumentExpiryStatus {
    NONE,
    VALID,
    EXPIRING_SOON,
    EXPIRES_TODAY,
    EXPIRED
}

object VehicleDateHelper {
    private const val DISPLAY_PATTERN = "dd/MM/yyyy"
    private const val ISO_PATTERN = "yyyy-MM-dd"
    private const val THIRTY_DAYS = 30L

    private val STRICT_DISPLAY_FORMATTER: DateTimeFormatter =
        DateTimeFormatter.ofPattern("dd/MM/uuuu", Locale.US).withResolverStyle(ResolverStyle.STRICT)
    private val STRICT_FLEX_SLASH_FORMATTER: DateTimeFormatter =
        DateTimeFormatter.ofPattern("d/M/uuuu", Locale.US).withResolverStyle(ResolverStyle.STRICT)
    private val STRICT_DASH_FORMATTER: DateTimeFormatter =
        DateTimeFormatter.ofPattern("dd-MM-uuuu", Locale.US).withResolverStyle(ResolverStyle.STRICT)
    private val STRICT_FLEX_DASH_FORMATTER: DateTimeFormatter =
        DateTimeFormatter.ofPattern("d-M-uuuu", Locale.US).withResolverStyle(ResolverStyle.STRICT)
    private val STRICT_ISO_FORMATTER: DateTimeFormatter =
        DateTimeFormatter.ofPattern("uuuu-MM-dd", Locale.US).withResolverStyle(ResolverStyle.STRICT)
    private val STRICT_DOT_FORMATTER: DateTimeFormatter =
        DateTimeFormatter.ofPattern("dd.MM.uuuu", Locale.US).withResolverStyle(ResolverStyle.STRICT)
    private val STRICT_FLEX_DOT_FORMATTER: DateTimeFormatter =
        DateTimeFormatter.ofPattern("d.M.uuuu", Locale.US).withResolverStyle(ResolverStyle.STRICT)
    private val STRICT_SHORT_YEAR_SLASH_FORMATTER: DateTimeFormatter =
        java.time.format.DateTimeFormatterBuilder()
            .appendPattern("d/M/")
            .appendValueReduced(java.time.temporal.ChronoField.YEAR, 2, 2, 2000)
            .toFormatter(Locale.US)
            .withResolverStyle(ResolverStyle.STRICT)
    private val STRICT_SHORT_YEAR_DASH_FORMATTER: DateTimeFormatter =
        java.time.format.DateTimeFormatterBuilder()
            .appendPattern("d-M-")
            .appendValueReduced(java.time.temporal.ChronoField.YEAR, 2, 2, 2000)
            .toFormatter(Locale.US)
            .withResolverStyle(ResolverStyle.STRICT)
    private val STRICT_SHORT_YEAR_DOT_FORMATTER: DateTimeFormatter =
        java.time.format.DateTimeFormatterBuilder()
            .appendPattern("d.M.")
            .appendValueReduced(java.time.temporal.ChronoField.YEAR, 2, 2, 2000)
            .toFormatter(Locale.US)
            .withResolverStyle(ResolverStyle.STRICT)
    private val STRICT_TEXT_SHORT_FORMATTER: DateTimeFormatter =
        java.time.format.DateTimeFormatterBuilder()
            .parseCaseInsensitive()
            .appendPattern("d MMM uuuu")
            .toFormatter(Locale.US)
            .withResolverStyle(ResolverStyle.STRICT)
    private val STRICT_TEXT_LONG_FORMATTER: DateTimeFormatter =
        java.time.format.DateTimeFormatterBuilder()
            .parseCaseInsensitive()
            .appendPattern("d MMMM uuuu")
            .toFormatter(Locale.US)
            .withResolverStyle(ResolverStyle.STRICT)
    private val READABLE_DATE_FORMATTER: DateTimeFormatter =
        DateTimeFormatter.ofPattern("d MMMM uuuu", Locale.US)

    private val PARSE_FORMATTERS: List<DateTimeFormatter> = listOf(
        STRICT_DISPLAY_FORMATTER,
        STRICT_FLEX_SLASH_FORMATTER,
        STRICT_ISO_FORMATTER,
        STRICT_DASH_FORMATTER,
        STRICT_FLEX_DASH_FORMATTER,
        STRICT_DOT_FORMATTER,
        STRICT_FLEX_DOT_FORMATTER,
        STRICT_SHORT_YEAR_SLASH_FORMATTER,
        STRICT_SHORT_YEAR_DASH_FORMATTER,
        STRICT_SHORT_YEAR_DOT_FORMATTER,
        STRICT_TEXT_LONG_FORMATTER,
        STRICT_TEXT_SHORT_FORMATTER
    )

    fun formatUtcMillis(utcMillis: Long): String {
        val formatter = SimpleDateFormat(DISPLAY_PATTERN, Locale.US).apply {
            timeZone = TimeZone.getTimeZone("UTC")
        }
        return formatter.format(utcMillis)
    }

    fun parseToUtcMillis(raw: String): Long? {
        val localDate = parseLocalDate(raw) ?: return null
        return localDate.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
    }

    /**
     * Strictly parses common Indian/ISO date formats into a calendar [LocalDate] without
     * swapping day and month or applying timezone offsets. Accurately validates leap years
     * (e.g., 29/02/2024 valid, 29/02/2025 invalid).
     *
     * Supported formats: dd/MM/yyyy, d/M/yyyy, yyyy-MM-dd, dd-MM-yyyy, d-M-yyyy,
     * d MMM yyyy, d MMMM yyyy (e.g., "18/12/2026", "3/12/2026", "18 December 2026").
     */
    fun parseLocalDate(raw: String): LocalDate? {
        val normalized = raw.trim().replace(Regex("\\s+"), " ")
        if (normalized.isEmpty()) return null
        for (formatter in PARSE_FORMATTERS) {
            val parsed = runCatching { LocalDate.parse(normalized, formatter) }.getOrNull()
            if (parsed != null) return parsed
        }
        return null
    }

    fun formatLocalDate(date: LocalDate): String = date.format(STRICT_DISPLAY_FORMATTER)

    fun formatReadableLocalDate(date: LocalDate): String = date.format(READABLE_DATE_FORMATTER)

    fun formatReadableDate(raw: String): String {
        val parsed = parseLocalDate(raw)
        return parsed?.format(READABLE_DATE_FORMATTER) ?: raw.trim()
    }

    fun hasAnyDocumentExpiryDates(profile: VehicleProfile): Boolean {
        val clean = profile.sanitized()
        if (clean.pucExpiryDate.isNotBlank() && parseLocalDate(clean.pucExpiryDate) != null) return true
        if (clean.insuranceExpiryDate.isNotBlank() && parseLocalDate(clean.insuranceExpiryDate) != null) return true
        if (clean.rcRegistrationExpiryDate.isNotBlank() && parseLocalDate(clean.rcRegistrationExpiryDate) != null) return true
        if (clean.rcFitnessExpiryDate.isNotBlank() && parseLocalDate(clean.rcFitnessExpiryDate) != null) return true
        return clean.sanitizedCustomDocuments.any {
            it.expiryDate.isNotBlank() && parseLocalDate(it.expiryDate) != null
        }
    }

    fun todayLocalDate(
        nowEpochMillis: Long = System.currentTimeMillis(),
        zoneId: ZoneId = ZoneId.systemDefault()
    ): LocalDate = Instant.ofEpochMilli(nowEpochMillis).atZone(zoneId).toLocalDate()

    fun localDaysUntilExpiry(
        dateText: String,
        nowEpochMillis: Long = System.currentTimeMillis(),
        zoneId: ZoneId = ZoneId.systemDefault()
    ): Long? {
        val targetDate = parseLocalDate(dateText) ?: return null
        val today = todayLocalDate(nowEpochMillis, zoneId)
        return ChronoUnit.DAYS.between(today, targetDate)
    }

    fun computeLocalTriggerEpochMillis(
        targetLocalDate: LocalDate,
        hour: Int = 8,
        minute: Int = 0,
        zoneId: ZoneId = ZoneId.systemDefault()
    ): Long {
        val zdt: ZonedDateTime = targetLocalDate.atTime(hour.coerceIn(0, 23), minute.coerceIn(0, 59)).atZone(zoneId)
        return zdt.toInstant().toEpochMilli()
    }

    fun classifyExpiryStatus(
        dateText: String,
        nowUtcMillis: Long = System.currentTimeMillis(),
        zoneId: ZoneId = ZoneId.systemDefault(),
        expiringSoonThresholdDays: Long = VehicleProfile.DEFAULT_EXPIRY_REMINDER_DAYS.toLong()
    ): DocumentExpiryStatus {
        val days = localDaysUntilExpiry(dateText, nowUtcMillis, zoneId) ?: return DocumentExpiryStatus.NONE
        val safeThreshold = expiringSoonThresholdDays.coerceIn(1L, 365L)
        return when {
            days < 0L -> DocumentExpiryStatus.EXPIRED
            days == 0L -> DocumentExpiryStatus.EXPIRES_TODAY
            days <= safeThreshold -> DocumentExpiryStatus.EXPIRING_SOON
            else -> DocumentExpiryStatus.VALID
        }
    }

    fun classifyExpiryStatusLocal(
        dateText: String,
        nowEpochMillis: Long = System.currentTimeMillis(),
        zoneId: ZoneId = ZoneId.systemDefault(),
        expiringSoonThresholdDays: Long = VehicleProfile.DEFAULT_EXPIRY_REMINDER_DAYS.toLong()
    ): DocumentExpiryStatus = classifyExpiryStatus(dateText, nowEpochMillis, zoneId, expiringSoonThresholdDays)

    fun extractRtoCodeFromRegistration(registrationNumber: String): String {
        val compact = registrationNumber
            .uppercase(Locale.US)
            .replace(" ", "")
            .replace("-", "")
        val match = Regex("^([A-Z]{2}[0-9]{1,2})").find(compact)
        return match?.groupValues?.getOrNull(1).orEmpty()
    }
}

object VehicleProfileStorageCodec {
    private const val KEY_IS_CONFIGURED = "isConfigured"
    private const val KEY_DRIVER_NAME = "driverName"
    private const val KEY_MANUFACTURER = "manufacturer"
    private const val KEY_MODEL = "model"
    private const val KEY_VARIANT = "variant"
    private const val KEY_MANUFACTURING_YEAR = "manufacturingYear"
    private const val KEY_VEHICLE_COLOUR = "vehicleColour"
    private const val KEY_FUEL_TYPE = "fuelType"
    private const val KEY_REGISTRATION_NUMBER = "registrationNumber"
    private const val KEY_RTO_CODE = "rtoRegistrationCode"
    private const val KEY_RTO_CITY = "rtoRegistrationCity"
    private const val KEY_PURCHASE_DATE = "purchaseDate"
    private const val KEY_REGISTRATION_DATE = "registrationDate"
    private const val KEY_PUC_EXPIRY = "pucExpiryDate"
    private const val KEY_INSURANCE_EXPIRY = "insuranceExpiryDate"
    private const val KEY_RC_INFO = "rcInformation"
    private const val KEY_RC_REG_EXPIRY = "rcRegistrationExpiryDate"
    private const val KEY_RC_FITNESS_EXPIRY = "rcFitnessExpiryDate"
    private const val KEY_CUSTOM_DOCS = "customDocuments"
    private const val KEY_DOC_ID = "id"
    private const val KEY_DOC_NAME = "documentName"
    private const val KEY_DOC_EXPIRY = "expiryDate"
    private const val KEY_DOC_ISSUE = "issueDate"
    private const val KEY_DOC_NUMBER = "documentNumber"
    private const val KEY_DOC_ATT_NAME = "attachmentName"
    private const val KEY_DOC_ATT_PATH = "attachmentLocalPath"
    private const val KEY_DOC_ATT_MIME = "attachmentMimeType"
    private const val KEY_DOC_NOTES = "notes"
    private const val KEY_DOC_CATEGORY = "categoryKey"
    private const val KEY_DOC_RENEWED_AT = "lastRenewedAtEpochMs"
    private const val KEY_PUC_RECORD = "pucRecord"
    private const val KEY_INSURANCE_RECORD = "insuranceRecord"
    private const val KEY_RC_REG_RECORD = "rcRegistrationRecord"
    private const val KEY_RC_FITNESS_RECORD = "rcFitnessRecord"
    private const val KEY_DOC_HISTORY = "documentHistory"
    private const val KEY_HIST_DOC_ID = "documentId"
    private const val KEY_HIST_DOC_TITLE = "documentTitle"
    private const val KEY_HIST_CAT = "categoryKey"
    private const val KEY_HIST_ACTION = "actionType"
    private const val KEY_HIST_PREV_EXP = "previousExpiryDate"
    private const val KEY_HIST_PREV_ISS = "previousIssueDate"
    private const val KEY_HIST_PREV_NUM = "previousDocumentNumber"
    private const val KEY_HIST_NEW_ISS = "newIssueDate"
    private const val KEY_HIST_NEW_EXP = "newExpiryDate"
    private const val KEY_HIST_NEW_NUM = "newDocumentNumber"
    private const val KEY_HIST_RECORDED_AT = "recordedAtEpochMs"
    private const val KEY_ODOMETER_KM = "odometerKm"
    private const val KEY_LAST_SERVICE_DATE = "lastServiceDate"
    private const val KEY_NEXT_SERVICE_DATE = "nextServiceDate"
    private const val KEY_MAINTENANCE_NOTES = "maintenanceNotes"
    private const val KEY_MAINTENANCE_RECORDS = "maintenanceRecords"
    private const val KEY_MAINT_TITLE = "title"
    private const val KEY_MAINT_DATE = "serviceDate"
    private const val KEY_MAINT_ODO = "odometerKm"
    private const val KEY_MAINT_NEXT_KM = "nextDueKm"
    private const val KEY_MAINT_NOTES = "notes"
    private const val KEY_MAINT_DONE = "isCompleted"
    private const val KEY_MAINT_ENTRY_TYPE = "entryType"
    private const val KEY_MAINT_CENTER = "serviceCenter"
    private const val KEY_MAINT_COST = "costAmount"
    private const val KEY_MAINT_PARTS = "partsSummary"
    private const val KEY_MAINT_WORK = "workPerformed"
    private const val KEY_MAINT_INV_NAME = "invoiceAttachmentName"
    private const val KEY_MAINT_INV_PATH = "invoiceAttachmentLocalPath"
    private const val KEY_REMINDERS = "reminders"
    private const val KEY_REM_TITLE = "title"
    private const val KEY_REM_DUE = "dueDate"
    private const val KEY_REM_CATEGORY = "category"
    private const val KEY_REM_DONE = "isCompleted"
    private const val KEY_REM_LINKED_DOC = "linkedDocumentId"
    private const val KEY_GLOBAL_REMINDERS_ENABLED = "globalExpiryRemindersEnabled"
    private const val KEY_DEFAULT_REMINDER_DAYS = "defaultReminderDaysBefore"
    private const val KEY_DOC_REMINDER_OVERRIDES = "documentReminderDaysOverrides"
    private const val KEY_CONFIGURED_AT = "configuredAtEpochMs"
    private const val KEY_UPDATED_AT = "updatedAtEpochMs"

    private fun encodeCoreRecord(record: CoreDocumentRecord): JSONObject = JSONObject().apply {
        put(KEY_DOC_NUMBER, record.documentNumber)
        put(KEY_DOC_ISSUE, record.issueDate)
        put(KEY_DOC_ATT_NAME, record.attachmentName)
        put(KEY_DOC_ATT_PATH, record.attachmentLocalPath)
        put(KEY_DOC_ATT_MIME, record.attachmentMimeType)
        put(KEY_DOC_NOTES, record.notes)
        put(KEY_DOC_RENEWED_AT, record.lastRenewedAtEpochMs)
    }

    private fun decodeCoreRecord(obj: JSONObject?): CoreDocumentRecord {
        if (obj == null) return CoreDocumentRecord()
        return CoreDocumentRecord(
            documentNumber = obj.optString(KEY_DOC_NUMBER, ""),
            issueDate = obj.optString(KEY_DOC_ISSUE, ""),
            attachmentName = obj.optString(KEY_DOC_ATT_NAME, ""),
            attachmentLocalPath = obj.optString(KEY_DOC_ATT_PATH, ""),
            attachmentMimeType = obj.optString(KEY_DOC_ATT_MIME, ""),
            notes = obj.optString(KEY_DOC_NOTES, ""),
            lastRenewedAtEpochMs = obj.optLong(KEY_DOC_RENEWED_AT, 0L)
        )
    }

    fun encode(profile: VehicleProfile): String {
        val clean = profile.sanitized()
        val root = JSONObject().apply {
            put(KEY_IS_CONFIGURED, clean.isConfigured)
            put(KEY_DRIVER_NAME, clean.driverName)
            put(KEY_MANUFACTURER, clean.manufacturer)
            put(KEY_MODEL, clean.model)
            put(KEY_VARIANT, clean.variant)
            put(KEY_MANUFACTURING_YEAR, clean.manufacturingYear)
            put(KEY_VEHICLE_COLOUR, clean.vehicleColour)
            put(KEY_FUEL_TYPE, clean.fuelType.key)
            put(KEY_REGISTRATION_NUMBER, clean.registrationNumber)
            put(KEY_RTO_CODE, clean.rtoRegistrationCode)
            put(KEY_RTO_CITY, clean.rtoRegistrationCity)
            put(KEY_PURCHASE_DATE, clean.purchaseDate)
            put(KEY_REGISTRATION_DATE, clean.registrationDate)
            put(KEY_PUC_EXPIRY, clean.pucExpiryDate)
            put(KEY_INSURANCE_EXPIRY, clean.insuranceExpiryDate)
            put(KEY_RC_INFO, clean.rcInformation)
            if (clean.rcRegistrationExpiryDate.isNotBlank()) {
                put(KEY_RC_REG_EXPIRY, clean.rcRegistrationExpiryDate)
            }
            put(KEY_RC_FITNESS_EXPIRY, clean.rcFitnessExpiryDate)
            if (!clean.pucRecord.isBlank) put(KEY_PUC_RECORD, encodeCoreRecord(clean.pucRecord))
            if (!clean.insuranceRecord.isBlank) put(KEY_INSURANCE_RECORD, encodeCoreRecord(clean.insuranceRecord))
            if (!clean.rcRegistrationRecord.isBlank) put(KEY_RC_REG_RECORD, encodeCoreRecord(clean.rcRegistrationRecord))
            if (!clean.rcFitnessRecord.isBlank) put(KEY_RC_FITNESS_RECORD, encodeCoreRecord(clean.rcFitnessRecord))
            put(KEY_ODOMETER_KM, clean.odometerKm)
            if (clean.lastServiceDate.isNotBlank()) put(KEY_LAST_SERVICE_DATE, clean.lastServiceDate)
            if (clean.nextServiceDate.isNotBlank()) put(KEY_NEXT_SERVICE_DATE, clean.nextServiceDate)
            if (clean.maintenanceNotes.isNotBlank()) put(KEY_MAINTENANCE_NOTES, clean.maintenanceNotes)
            put(KEY_CONFIGURED_AT, clean.configuredAtEpochMs)
            put(KEY_UPDATED_AT, clean.updatedAtEpochMs)
            val docsArray = JSONArray()
            clean.customDocuments.forEach { doc ->
                docsArray.put(
                    JSONObject().apply {
                        put(KEY_DOC_ID, doc.id)
                        put(KEY_DOC_NAME, doc.documentName)
                        put(KEY_DOC_EXPIRY, doc.expiryDate)
                        if (doc.issueDate.isNotBlank()) put(KEY_DOC_ISSUE, doc.issueDate)
                        if (doc.documentNumber.isNotBlank()) put(KEY_DOC_NUMBER, doc.documentNumber)
                        if (doc.attachmentName.isNotBlank()) put(KEY_DOC_ATT_NAME, doc.attachmentName)
                        if (doc.attachmentLocalPath.isNotBlank()) put(KEY_DOC_ATT_PATH, doc.attachmentLocalPath)
                        if (doc.attachmentMimeType.isNotBlank()) put(KEY_DOC_ATT_MIME, doc.attachmentMimeType)
                        if (doc.notes.isNotBlank()) put(KEY_DOC_NOTES, doc.notes)
                        if (doc.categoryKey.isNotBlank()) put(KEY_DOC_CATEGORY, doc.categoryKey)
                    }
                )
            }
            put(KEY_CUSTOM_DOCS, docsArray)

            if (clean.documentHistory.isNotEmpty()) {
                val histArray = JSONArray()
                clean.documentHistory.forEach { hist ->
                    histArray.put(
                        JSONObject().apply {
                            put(KEY_DOC_ID, hist.id)
                            put(KEY_HIST_DOC_ID, hist.documentId)
                            put(KEY_HIST_DOC_TITLE, hist.documentTitle)
                            put(KEY_HIST_CAT, hist.categoryKey)
                            put(KEY_HIST_ACTION, hist.actionType)
                            put(KEY_HIST_PREV_EXP, hist.previousExpiryDate)
                            put(KEY_HIST_PREV_ISS, hist.previousIssueDate)
                            put(KEY_HIST_PREV_NUM, hist.previousDocumentNumber)
                            put(KEY_HIST_NEW_ISS, hist.newIssueDate)
                            put(KEY_HIST_NEW_EXP, hist.newExpiryDate)
                            put(KEY_HIST_NEW_NUM, hist.newDocumentNumber)
                            put(KEY_DOC_ATT_NAME, hist.attachmentName)
                            put(KEY_DOC_ATT_PATH, hist.attachmentLocalPath)
                            put(KEY_DOC_NOTES, hist.notes)
                            put(KEY_HIST_RECORDED_AT, hist.recordedAtEpochMs)
                        }
                    )
                }
                put(KEY_DOC_HISTORY, histArray)
            }

            val maintArray = JSONArray()
            clean.maintenanceRecords.forEach { rec ->
                maintArray.put(
                    JSONObject().apply {
                        put(KEY_DOC_ID, rec.id)
                        put(KEY_MAINT_TITLE, rec.title)
                        put(KEY_MAINT_DATE, rec.serviceDate)
                        put(KEY_MAINT_ODO, rec.odometerKm)
                        put(KEY_MAINT_NEXT_KM, rec.nextDueKm)
                        put(KEY_MAINT_NOTES, rec.notes)
                        put(KEY_MAINT_DONE, rec.isCompleted)
                        put(KEY_MAINT_ENTRY_TYPE, rec.entryType.key)
                        if (rec.serviceCenter.isNotBlank()) put(KEY_MAINT_CENTER, rec.serviceCenter)
                        if (rec.costAmount.isNotBlank()) put(KEY_MAINT_COST, rec.costAmount)
                        if (rec.partsSummary.isNotBlank()) put(KEY_MAINT_PARTS, rec.partsSummary)
                        if (rec.workPerformed.isNotBlank()) put(KEY_MAINT_WORK, rec.workPerformed)
                        if (rec.invoiceAttachmentName.isNotBlank()) put(KEY_MAINT_INV_NAME, rec.invoiceAttachmentName)
                        if (rec.invoiceAttachmentLocalPath.isNotBlank()) put(KEY_MAINT_INV_PATH, rec.invoiceAttachmentLocalPath)
                    }
                )
            }
            put(KEY_MAINTENANCE_RECORDS, maintArray)

            val remArray = JSONArray()
            clean.reminders.forEach { rem ->
                remArray.put(
                    JSONObject().apply {
                        put(KEY_DOC_ID, rem.id)
                        put(KEY_REM_TITLE, rem.title)
                        put(KEY_REM_DUE, rem.dueDate)
                        put(KEY_REM_CATEGORY, rem.category)
                        put(KEY_REM_DONE, rem.isCompleted)
                        if (rem.linkedDocumentId.isNotBlank()) put(KEY_REM_LINKED_DOC, rem.linkedDocumentId)
                    }
                )
            }
            put(KEY_REMINDERS, remArray)
            put(KEY_GLOBAL_REMINDERS_ENABLED, clean.globalExpiryRemindersEnabled)
            put(KEY_DEFAULT_REMINDER_DAYS, clean.defaultReminderDaysBefore)
            if (clean.documentReminderDaysOverrides.isNotEmpty()) {
                val overridesObj = JSONObject()
                clean.documentReminderDaysOverrides.forEach { (docId, days) ->
                    overridesObj.put(docId, days)
                }
                put(KEY_DOC_REMINDER_OVERRIDES, overridesObj)
            }
        }
        return root.toString()
    }

    fun decode(rawJson: String?): VehicleProfile {
        if (rawJson.isNullOrBlank()) return VehicleProfile()
        return try {
            val root = JSONObject(rawJson)
            val docsArray = root.optJSONArray(KEY_CUSTOM_DOCS)
            val docs = buildList {
                if (docsArray != null) {
                    for (index in 0 until docsArray.length()) {
                        val obj = docsArray.optJSONObject(index) ?: continue
                        val name = obj.optString(KEY_DOC_NAME, "").trim()
                        val expiry = obj.optString(KEY_DOC_EXPIRY, "").trim()
                        val docNum = obj.optString(KEY_DOC_NUMBER, "").trim()
                        if (name.isNotEmpty() || expiry.isNotEmpty() || docNum.isNotEmpty()) {
                            add(
                                CustomVehicleDocument(
                                    id = obj.optString(KEY_DOC_ID, "").ifBlank {
                                        UUID.randomUUID().toString()
                                    },
                                    documentName = name,
                                    expiryDate = expiry,
                                    issueDate = obj.optString(KEY_DOC_ISSUE, "").trim(),
                                    documentNumber = docNum,
                                    attachmentName = obj.optString(KEY_DOC_ATT_NAME, "").trim(),
                                    attachmentLocalPath = obj.optString(KEY_DOC_ATT_PATH, "").trim(),
                                    attachmentMimeType = obj.optString(KEY_DOC_ATT_MIME, "").trim(),
                                    notes = obj.optString(KEY_DOC_NOTES, "").trim(),
                                    categoryKey = obj.optString(KEY_DOC_CATEGORY, "").trim()
                                )
                            )
                        }
                    }
                }
            }
            val histArray = root.optJSONArray(KEY_DOC_HISTORY)
            val historyEntries = buildList {
                if (histArray != null) {
                    for (index in 0 until histArray.length()) {
                        val obj = histArray.optJSONObject(index) ?: continue
                        val title = obj.optString(KEY_HIST_DOC_TITLE, "").trim()
                        val docId = obj.optString(KEY_HIST_DOC_ID, "").trim()
                        if (title.isNotEmpty() || docId.isNotEmpty()) {
                            add(
                                DocumentHistoryEntry(
                                    id = obj.optString(KEY_DOC_ID, "").ifBlank { UUID.randomUUID().toString() },
                                    documentId = docId,
                                    documentTitle = title,
                                    categoryKey = obj.optString(KEY_HIST_CAT, ""),
                                    actionType = obj.optString(KEY_HIST_ACTION, "RENEWAL"),
                                    previousExpiryDate = obj.optString(KEY_HIST_PREV_EXP, ""),
                                    previousIssueDate = obj.optString(KEY_HIST_PREV_ISS, ""),
                                    previousDocumentNumber = obj.optString(KEY_HIST_PREV_NUM, ""),
                                    newIssueDate = obj.optString(KEY_HIST_NEW_ISS, ""),
                                    newExpiryDate = obj.optString(KEY_HIST_NEW_EXP, ""),
                                    newDocumentNumber = obj.optString(KEY_HIST_NEW_NUM, ""),
                                    attachmentName = obj.optString(KEY_DOC_ATT_NAME, ""),
                                    attachmentLocalPath = obj.optString(KEY_DOC_ATT_PATH, ""),
                                    notes = obj.optString(KEY_DOC_NOTES, ""),
                                    recordedAtEpochMs = obj.optLong(KEY_HIST_RECORDED_AT, 0L)
                                )
                            )
                        }
                    }
                }
            }
            val maintArray = root.optJSONArray(KEY_MAINTENANCE_RECORDS)
            val maintRecords = buildList {
                if (maintArray != null) {
                    for (index in 0 until maintArray.length()) {
                        val obj = maintArray.optJSONObject(index) ?: continue
                        val title = obj.optString(KEY_MAINT_TITLE, "").trim()
                        if (title.isNotEmpty()) {
                            add(
                                VehicleMaintenanceRecord(
                                    id = obj.optString(KEY_DOC_ID, "").ifBlank { UUID.randomUUID().toString() },
                                    title = title,
                                    serviceDate = obj.optString(KEY_MAINT_DATE, ""),
                                    odometerKm = obj.optInt(KEY_MAINT_ODO, 0),
                                    nextDueKm = obj.optInt(KEY_MAINT_NEXT_KM, 0),
                                    notes = obj.optString(KEY_MAINT_NOTES, ""),
                                    isCompleted = obj.optBoolean(KEY_MAINT_DONE, true),
                                    entryType = VehicleMaintenanceEntryType.fromKey(obj.optString(KEY_MAINT_ENTRY_TYPE, "")),
                                    serviceCenter = obj.optString(KEY_MAINT_CENTER, ""),
                                    costAmount = obj.optString(KEY_MAINT_COST, ""),
                                    partsSummary = obj.optString(KEY_MAINT_PARTS, ""),
                                    workPerformed = obj.optString(KEY_MAINT_WORK, ""),
                                    invoiceAttachmentName = obj.optString(KEY_MAINT_INV_NAME, ""),
                                    invoiceAttachmentLocalPath = obj.optString(KEY_MAINT_INV_PATH, "")
                                )
                            )
                        }
                    }
                }
            }
            val remArray = root.optJSONArray(KEY_REMINDERS)
            val reminders = buildList {
                if (remArray != null) {
                    for (index in 0 until remArray.length()) {
                        val obj = remArray.optJSONObject(index) ?: continue
                        val title = obj.optString(KEY_REM_TITLE, "").trim()
                        if (title.isNotEmpty()) {
                            add(
                                VehicleReminder(
                                    id = obj.optString(KEY_DOC_ID, "").ifBlank { UUID.randomUUID().toString() },
                                    title = title,
                                    dueDate = obj.optString(KEY_REM_DUE, ""),
                                    category = obj.optString(KEY_REM_CATEGORY, "Service"),
                                    isCompleted = obj.optBoolean(KEY_REM_DONE, false),
                                    linkedDocumentId = obj.optString(KEY_REM_LINKED_DOC, "")
                                )
                            )
                        }
                    }
                }
            }
            VehicleProfile(
                isConfigured = root.optBoolean(KEY_IS_CONFIGURED, false),
                driverName = root.optString(KEY_DRIVER_NAME, ""),
                manufacturer = root.optString(KEY_MANUFACTURER, ""),
                model = root.optString(KEY_MODEL, ""),
                variant = root.optString(KEY_VARIANT, ""),
                manufacturingYear = root.optString(KEY_MANUFACTURING_YEAR, ""),
                vehicleColour = root.optString(KEY_VEHICLE_COLOUR, ""),
                fuelType = FuelType.fromKey(root.optString(KEY_FUEL_TYPE, "")),
                registrationNumber = root.optString(KEY_REGISTRATION_NUMBER, ""),
                rtoRegistrationCode = root.optString(KEY_RTO_CODE, ""),
                rtoRegistrationCity = root.optString(KEY_RTO_CITY, ""),
                purchaseDate = root.optString(KEY_PURCHASE_DATE, ""),
                registrationDate = root.optString(KEY_REGISTRATION_DATE, ""),
                pucExpiryDate = root.optString(KEY_PUC_EXPIRY, ""),
                insuranceExpiryDate = root.optString(KEY_INSURANCE_EXPIRY, ""),
                rcInformation = root.optString(KEY_RC_INFO, ""),
                rcRegistrationExpiryDate = root.optString(KEY_RC_REG_EXPIRY, ""),
                rcFitnessExpiryDate = root.optString(KEY_RC_FITNESS_EXPIRY, ""),
                customDocuments = docs,
                pucRecord = decodeCoreRecord(root.optJSONObject(KEY_PUC_RECORD)),
                insuranceRecord = decodeCoreRecord(root.optJSONObject(KEY_INSURANCE_RECORD)),
                rcRegistrationRecord = decodeCoreRecord(root.optJSONObject(KEY_RC_REG_RECORD)),
                rcFitnessRecord = decodeCoreRecord(root.optJSONObject(KEY_RC_FITNESS_RECORD)),
                documentHistory = historyEntries,
                odometerKm = root.optInt(KEY_ODOMETER_KM, 0),
                lastServiceDate = root.optString(KEY_LAST_SERVICE_DATE, ""),
                nextServiceDate = root.optString(KEY_NEXT_SERVICE_DATE, ""),
                maintenanceNotes = root.optString(KEY_MAINTENANCE_NOTES, ""),
                maintenanceRecords = maintRecords,
                reminders = reminders,
                globalExpiryRemindersEnabled = root.optBoolean(KEY_GLOBAL_REMINDERS_ENABLED, true),
                defaultReminderDaysBefore = root.optInt(
                    KEY_DEFAULT_REMINDER_DAYS,
                    VehicleProfile.DEFAULT_EXPIRY_REMINDER_DAYS
                ).coerceIn(VehicleProfile.MIN_EXPIRY_REMINDER_DAYS, VehicleProfile.MAX_EXPIRY_REMINDER_DAYS),
                documentReminderDaysOverrides = buildMap {
                    val overridesObj = root.optJSONObject(KEY_DOC_REMINDER_OVERRIDES)
                    if (overridesObj != null) {
                        val keys = overridesObj.keys()
                        while (keys.hasNext()) {
                            val k = keys.next()
                            val v = overridesObj.optInt(k, VehicleProfile.DEFAULT_EXPIRY_REMINDER_DAYS)
                            if (k.isNotBlank() && v >= VehicleProfile.MIN_EXPIRY_REMINDER_DAYS) {
                                put(k, v.coerceAtMost(VehicleProfile.MAX_EXPIRY_REMINDER_DAYS))
                            }
                        }
                    }
                },
                configuredAtEpochMs = root.optLong(KEY_CONFIGURED_AT, 0L),
                updatedAtEpochMs = root.optLong(KEY_UPDATED_AT, 0L)
            )
        } catch (_: Throwable) {
            VehicleProfile()
        }
    }
}
