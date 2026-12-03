package com.example.ui

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.contacts.ContactsResolver
import com.example.data.filter.CategoryFilter
import com.example.data.filter.DateRangeBounds
import com.example.data.filter.RecordFilterEngine
import com.example.data.local.AppDatabase
import com.example.data.local.PreferencesManager
import com.example.data.model.CommunicationRecord
import com.example.data.model.ContactSummary
import com.example.data.model.PdfBackupRecord
import com.example.data.model.RecordCategory
import com.example.data.model.RecordDirection
import com.example.data.parser.BackupFileParser
import com.example.data.pdf.PdfBackupGenerator
import com.example.util.JalaliCalendar
import com.example.util.JalaliDate
import com.example.util.PersianFormatter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Calendar

enum class DatePreset(val label: String) {
    ALL("همه تاریخ‌ها"),
    TODAY("امروز"),
    LAST_7_DAYS("۷ روز اخیر"),
    LAST_30_DAYS("۳۰ روز اخیر"),
    THIS_MONTH("این ماه"),
    CUSTOM("بازه دلخواه")
}

data class FilterState(
    val searchQuery: String = "",
    val categoryFilter: CategoryFilter = CategoryFilter.ALL,
    val datePreset: DatePreset = DatePreset.ALL,
    val customStartDate: JalaliDate? = null,
    val customEndDate: JalaliDate? = null,
    val contactNumberFilter: String? = null,
    val contactNameFilter: String? = null
)

sealed class OperationProgress {
    data object Idle : OperationProgress()

    data class CreatingBackup(
        val processed: Int,
        val total: Int,
        val phaseLabel: String
    ) : OperationProgress()

    data class GeneratingSinglePdf(
        val processedRecords: Int,
        val totalRecords: Int,
        val percent: Int
    ) : OperationProgress()

    data class GeneratingSeparatePdfs(
        val completedChats: Int,
        val totalChats: Int,
        val currentChatName: String
    ) : OperationProgress()

    data class SavingPdfs(
        val savedCount: Int,
        val totalFiles: Int,
        val percent: Int,
        val isSingleFile: Boolean,
        val currentFileName: String
    ) : OperationProgress()
}

class MainViewModel(
    application: Application,
    private val database: AppDatabase,
    private val preferencesManager: PreferencesManager
) : AndroidViewModel(application) {

    private val communicationDao = database.communicationDao()
    private val pdfBackupDao = database.pdfBackupDao()

    private val _filterState = MutableStateFlow(FilterState())
    val filterState: StateFlow<FilterState> = _filterState.asStateFlow()

    private val _selectedRecordIds = MutableStateFlow<Set<Long>>(emptySet())
    val selectedRecordIds: StateFlow<Set<Long>> = _selectedRecordIds.asStateFlow()

    private val _selectedChatKeys = MutableStateFlow<Set<String>>(emptySet())
    val selectedChatKeys: StateFlow<Set<String>> = _selectedChatKeys.asStateFlow()

    private val _operationProgress = MutableStateFlow<OperationProgress>(OperationProgress.Idle)
    val operationProgress: StateFlow<OperationProgress> = _operationProgress.asStateFlow()

    private val _isImporting = MutableStateFlow(false)
    val isImporting: StateFlow<Boolean> = _isImporting.asStateFlow()

    private val _isGeneratingPdf = MutableStateFlow(false)
    val isGeneratingPdf: StateFlow<Boolean> = _isGeneratingPdf.asStateFlow()

    private val _statusMessage = MutableStateFlow<String?>(null)
    val statusMessage: StateFlow<String?> = _statusMessage.asStateFlow()

    val isDarkTheme: StateFlow<Boolean?> = preferencesManager.isDarkTheme
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    val allRecords: StateFlow<List<CommunicationRecord>> = communicationDao.observeAllRecords()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val pdfBackups: StateFlow<List<PdfBackupRecord>> = pdfBackupDao.observeAllBackups()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val filteredRecords: StateFlow<List<CommunicationRecord>> = combine(
        allRecords,
        _filterState
    ) { records, filter ->
        val dateBounds = resolveDateBounds(filter)
        RecordFilterEngine.filterRecords(
            records = records,
            dateRange = dateBounds,
            category = filter.categoryFilter,
            contactKey = filter.contactNumberFilter,
            searchQuery = filter.searchQuery
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val contactSummaries: StateFlow<List<ContactSummary>> = combine(
        allRecords,
        _filterState
    ) { records, filter ->
        val q = PersianFormatter.toEnglishDigits(filter.searchQuery).trim().lowercase()
        val dateBounds = resolveDateBounds(filter)
        val dateFiltered = RecordFilterEngine.filterRecords(
            records = records,
            dateRange = dateBounds,
            category = CategoryFilter.ALL,
            contactKey = null,
            searchQuery = ""
        )
        RecordFilterEngine.groupByChat(dateFiltered)
            .map { group ->
                ContactSummary(
                    normalizedNumber = group.chatKey,
                    displayNumber = group.phoneNumber,
                    contactName = group.contactName,
                    smsCount = group.records.count { it.category == RecordCategory.SMS },
                    callCount = group.records.count { it.category == RecordCategory.CALL },
                    totalDurationSeconds = group.records
                        .filter { it.category == RecordCategory.CALL }
                        .sumOf { it.durationSeconds },
                    lastTimestampMillis = group.records.maxOf { it.timestampMillis }
                )
            }
            .filter { summary ->
                if (q.isEmpty()) true
                else summary.contactName.lowercase().contains(q) ||
                    summary.displayNumber.lowercase().contains(q) ||
                    summary.normalizedNumber.contains(q)
            }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    fun updateSearchQuery(query: String) {
        _filterState.value = _filterState.value.copy(searchQuery = query)
    }

    fun updateCategoryFilter(category: CategoryFilter) {
        _filterState.value = _filterState.value.copy(categoryFilter = category)
    }

    fun selectDatePreset(preset: DatePreset) {
        _filterState.value = _filterState.value.copy(datePreset = preset)
    }

    fun setCustomDateRange(start: JalaliDate, end: JalaliDate) {
        val (orderedStart, orderedEnd) = if (start <= end) start to end else end to start
        _filterState.value = _filterState.value.copy(
            datePreset = DatePreset.CUSTOM,
            customStartDate = orderedStart,
            customEndDate = orderedEnd
        )
    }

    fun filterByContact(summary: ContactSummary?) {
        _filterState.value = if (summary == null) {
            _filterState.value.copy(contactNumberFilter = null, contactNameFilter = null)
        } else {
            _filterState.value.copy(
                contactNumberFilter = summary.normalizedNumber,
                contactNameFilter = summary.contactName.ifBlank { summary.displayNumber }
            )
        }
    }

    fun clearAllFilters() {
        _filterState.value = FilterState()
    }

    fun toggleRecordSelection(recordId: Long) {
        val current = _selectedRecordIds.value.toMutableSet()
        if (!current.add(recordId)) {
            current.remove(recordId)
        }
        _selectedRecordIds.value = current
    }

    fun selectAllFilteredRecords() {
        _selectedRecordIds.value = filteredRecords.value.map { it.id }.toSet()
    }

    fun clearRecordSelection() {
        _selectedRecordIds.value = emptySet()
    }

    fun toggleChatSelection(chatKey: String) {
        val current = _selectedChatKeys.value.toMutableSet()
        if (!current.add(chatKey)) {
            current.remove(chatKey)
        }
        _selectedChatKeys.value = current
    }

    fun selectAllVisibleChats() {
        _selectedChatKeys.value = contactSummaries.value.map { it.normalizedNumber }.toSet()
    }

    fun clearChatSelection() {
        _selectedChatKeys.value = emptySet()
    }

    fun setDarkTheme(isDark: Boolean) {
        viewModelScope.launch {
            preferencesManager.setDarkTheme(isDark)
        }
    }

    fun clearStatusMessage() {
        _statusMessage.value = null
    }

    private suspend fun enrichAndSaveRecords(
        parsed: List<CommunicationRecord>,
        totalStepsFallback: Int = 1
    ): Int {
        if (parsed.isEmpty()) return 0
        val context = getApplication<Application>()
        val contactsMap = ContactsResolver.loadAllContactsMap(context)
        val total = parsed.size.coerceAtLeast(totalStepsFallback)
        val enriched = ArrayList<CommunicationRecord>(parsed.size)
        parsed.forEachIndexed { index, rec ->
            val updated = if (rec.contactName.isBlank() && rec.normalizedNumber.isNotBlank()) {
                val matched = contactsMap[rec.normalizedNumber]
                if (!matched.isNullOrBlank()) rec.copy(contactName = matched) else rec
            } else rec
            enriched.add(updated)
            val done = index + 1
            if (done % 25 == 0 || done == parsed.size) {
                _operationProgress.value = OperationProgress.CreatingBackup(
                    processed = done,
                    total = total,
                    phaseLabel = "در حال پردازش و دسته‌بندی سوابق..."
                )
            }
        }
        _operationProgress.value = OperationProgress.CreatingBackup(
            processed = total,
            total = total,
            phaseLabel = "در حال ذخیره سوابق در پایگاه داده..."
        )
        communicationDao.insertRecords(enriched)
        return enriched.size
    }

    fun addManualRecord(
        contactName: String,
        phoneNumber: String,
        category: RecordCategory,
        direction: RecordDirection,
        timestampMillis: Long,
        body: String,
        durationSeconds: Int
    ) {
        viewModelScope.launch(Dispatchers.IO) {
            val normalized = PersianFormatter.normalizePhoneNumber(phoneNumber)
            val resolvedName = contactName.trim().ifBlank {
                ContactsResolver.loadAllContactsMap(getApplication())[normalized].orEmpty()
            }
            val record = CommunicationRecord(
                contactName = resolvedName,
                phoneNumber = PersianFormatter.formatPhoneForDisplay(phoneNumber),
                normalizedNumber = normalized,
                category = category,
                direction = direction,
                timestampMillis = timestampMillis,
                body = body.trim(),
                durationSeconds = if (category == RecordCategory.CALL) durationSeconds else 0,
                sourceLabel = "ثبت دستی"
            )
            communicationDao.insertRecord(record)
            _statusMessage.value = "سابقه جدید ذخیره شد."
        }
    }

    fun importFromUri(uri: Uri) {
        viewModelScope.launch {
            _isImporting.value = true
            _operationProgress.value = OperationProgress.CreatingBackup(
                processed = 0,
                total = 1,
                phaseLabel = "در حال خواندن فایل بکاپ..."
            )
            val count = withContext(Dispatchers.IO) {
                val context = getApplication<Application>()
                val parsed = BackupFileParser.parseUri(context, uri, "فایل واردشده")
                enrichAndSaveRecords(parsed)
            }
            _operationProgress.value = OperationProgress.Idle
            _isImporting.value = false
            _statusMessage.value = if (count > 0) {
                "${PersianFormatter.formatNumber(count)} سابقه ارتباطی وارد شد."
            } else {
                "سابقه‌ای در فایل انتخاب‌شده یافت نشد."
            }
        }
    }

    fun importFromText(rawText: String) {
        viewModelScope.launch {
            _isImporting.value = true
            _operationProgress.value = OperationProgress.CreatingBackup(
                processed = 0,
                total = 1,
                phaseLabel = "در حال تحلیل متن واردشده..."
            )
            val count = withContext(Dispatchers.IO) {
                val parsed = BackupFileParser.parseTextContent(rawText, "ورود متنی")
                enrichAndSaveRecords(parsed)
            }
            _operationProgress.value = OperationProgress.Idle
            _isImporting.value = false
            _statusMessage.value = if (count > 0) {
                "${PersianFormatter.formatNumber(count)} سابقه از متن استخراج شد."
            } else {
                "متن واردشده قابل تشخیص نبود."
            }
        }
    }

    fun syncContactNames() {
        viewModelScope.launch {
            val matchedCount = withContext(Dispatchers.IO) {
                val context = getApplication<Application>()
                val map = ContactsResolver.loadAllContactsMap(context)
                if (map.isEmpty()) return@withContext -1
                val current = communicationDao.getAllRecordsOnce()
                var updated = 0
                current.map { it.normalizedNumber }.distinct().forEach { norm ->
                    val name = map[norm]
                    if (!name.isNullOrBlank()) {
                        communicationDao.updateContactNameForNumber(norm, name)
                        updated++
                    }
                }
                updated
            }
            _statusMessage.value = when {
                matchedCount < 0 -> "مخاطبی در گوشی یافت نشد یا دسترسی مخاطبین فعال نیست."
                matchedCount == 0 -> "شماره جدیدی برای تطبیق یافت نشد."
                else -> "نام ${PersianFormatter.formatNumber(matchedCount)} مخاطب به‌روزرسانی شد."
            }
        }
    }

    fun deleteRecord(id: Long) {
        viewModelScope.launch(Dispatchers.IO) {
            communicationDao.deleteById(id)
            _selectedRecordIds.value = _selectedRecordIds.value - id
            _statusMessage.value = "سابقه حذف شد."
        }
    }

    /**
     * Exports selected records (or all filtered records if none selected) into a single combined PDF with progress.
     */
    fun generateSinglePdf(onSuccess: (PdfBackupRecord) -> Unit) {
        val filtered = filteredRecords.value
        val selectedIds = _selectedRecordIds.value
        val targetRecords = if (selectedIds.isNotEmpty()) {
            filtered.filter { it.id in selectedIds }
        } else {
            filtered
        }
        if (targetRecords.isEmpty()) {
            _statusMessage.value = "هیچ سابقه‌ای برای تبدیل به PDF انتخاب نشده است."
            return
        }
        val filter = _filterState.value
        val dateLabel = formatDateRangeLabel(filter)
        val distinctChats = RecordFilterEngine.groupByChat(targetRecords)
        val (contactNameForFile, phoneForFile, contactLabel) = if (distinctChats.size == 1) {
            val only = distinctChats.first()
            val cName = only.contactName.ifBlank { "مخاطب ناشناس" }
            Triple(cName, only.phoneNumber, "$cName (${only.phoneNumber})")
        } else {
            val label = filter.contactNameFilter ?: if (selectedIds.isNotEmpty()) {
                "${PersianFormatter.formatNumber(targetRecords.size)} سابقه انتخاب‌شده"
            } else {
                "همه مخاطبین"
            }
            Triple("همه مخاطبین", "همه شماره‌ها", label)
        }
        generateSinglePdfInternal(
            records = targetRecords,
            dateLabel = dateLabel,
            contactLabel = contactLabel,
            contactNameForFile = contactNameForFile,
            phoneForFile = phoneForFile,
            onSuccess = onSuccess
        )
    }

    fun generateSeparatePdfsForRecords(onComplete: (List<PdfBackupRecord>) -> Unit) {
        val filtered = filteredRecords.value
        val selectedIds = _selectedRecordIds.value
        val targetRecords = if (selectedIds.isNotEmpty()) {
            filtered.filter { it.id in selectedIds }
        } else {
            filtered
        }
        if (targetRecords.isEmpty()) {
            _statusMessage.value = "هیچ چتی برای خروجی PDF جداگانه وجود ندارد."
            return
        }
        val dateLabel = formatDateRangeLabel(_filterState.value)
        generateSeparatePdfsInternal(targetRecords, dateLabel, onComplete)
    }

    fun generateSeparatePdfsForContacts(onComplete: (List<PdfBackupRecord>) -> Unit) {
        val filter = _filterState.value
        val dateBounds = resolveDateBounds(filter)
        val dateFiltered = RecordFilterEngine.filterRecords(
            records = allRecords.value,
            dateRange = dateBounds
        )
        val selectedKeys = _selectedChatKeys.value
        val targetRecords = if (selectedKeys.isNotEmpty()) {
            dateFiltered.filter { RecordFilterEngine.resolveChatKey(it) in selectedKeys }
        } else {
            dateFiltered
        }
        if (targetRecords.isEmpty()) {
            _statusMessage.value = "هیچ چتی در این بازه زمانی یافت نشد."
            return
        }
        generateSeparatePdfsInternal(targetRecords, formatDateRangeLabel(filter), onComplete)
    }

    fun generatePdfForContact(contact: ContactSummary, onSuccess: (PdfBackupRecord) -> Unit) {
        val dateBounds = resolveDateBounds(_filterState.value)
        val records = RecordFilterEngine.filterRecords(
            records = allRecords.value,
            dateRange = dateBounds,
            contactKey = contact.normalizedNumber
        )
        if (records.isEmpty()) return
        val contactName = contact.contactName.ifBlank { "مخاطب ناشناس" }
        generateSinglePdfInternal(
            records = records,
            dateLabel = formatDateRangeLabel(_filterState.value),
            contactLabel = "$contactName (${contact.displayNumber})",
            contactNameForFile = contactName,
            phoneForFile = contact.displayNumber,
            onSuccess = onSuccess
        )
    }

    private fun generateSinglePdfInternal(
        records: List<CommunicationRecord>,
        dateLabel: String,
        contactLabel: String,
        contactNameForFile: String,
        phoneForFile: String,
        onSuccess: (PdfBackupRecord) -> Unit
    ) {
        viewModelScope.launch {
            _isGeneratingPdf.value = true
            _operationProgress.value = OperationProgress.GeneratingSinglePdf(
                processedRecords = 0,
                totalRecords = records.size,
                percent = 0
            )
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    val backup = PdfBackupGenerator.generatePdf(
                        context = getApplication(),
                        records = records,
                        dateRangeLabel = dateLabel,
                        contactFilterLabel = contactLabel,
                        contactNameForFile = contactNameForFile,
                        phoneNumberForFile = phoneForFile
                    ) { processed, total, percent ->
                        _operationProgress.value = OperationProgress.GeneratingSinglePdf(
                            processedRecords = processed,
                            totalRecords = total,
                            percent = percent
                        )
                    }
                    val insertedId = pdfBackupDao.insertBackup(backup)
                    backup.copy(id = insertedId)
                }.getOrNull()
            }
            _operationProgress.value = OperationProgress.Idle
            _isGeneratingPdf.value = false
            if (result != null) {
                _statusMessage.value = "فایل PDF با نام «${result.fileName}» ساخته شد."
                onSuccess(result)
            } else {
                _statusMessage.value = "خطا در ساخت فایل PDF."
            }
        }
    }

    private fun generateSeparatePdfsInternal(
        records: List<CommunicationRecord>,
        dateLabel: String,
        onComplete: (List<PdfBackupRecord>) -> Unit
    ) {
        viewModelScope.launch {
            _isGeneratingPdf.value = true
            val chatGroups = RecordFilterEngine.groupByChat(records)
            _operationProgress.value = OperationProgress.GeneratingSeparatePdfs(
                completedChats = 0,
                totalChats = chatGroups.size,
                currentChatName = chatGroups.firstOrNull()?.contactName.orEmpty()
            )

            val createdList = withContext(Dispatchers.IO) {
                val generated = PdfBackupGenerator.generateSeparatePdfsPerChat(
                    context = getApplication(),
                    chatGroups = chatGroups,
                    dateRangeLabel = dateLabel
                ) { completed, total, currentName ->
                    _operationProgress.value = OperationProgress.GeneratingSeparatePdfs(
                        completedChats = completed,
                        totalChats = total,
                        currentChatName = currentName
                    )
                }
                generated.map { item ->
                    val insertedId = pdfBackupDao.insertBackup(item)
                    item.copy(id = insertedId)
                }
            }
            _operationProgress.value = OperationProgress.Idle
            _isGeneratingPdf.value = false
            if (createdList.isNotEmpty()) {
                _selectedRecordIds.value = emptySet()
                _selectedChatKeys.value = emptySet()
                _statusMessage.value = "${PersianFormatter.formatNumber(createdList.size)} فایل PDF جداگانه برای چت‌ها ساخته شد."
                onComplete(createdList)
            } else {
                _statusMessage.value = "خطا در تولید فایل‌های PDF."
            }
        }
    }

    fun saveSingleBackupToDownloads(
        backup: PdfBackupRecord,
        onNeedSafFallback: (PdfBackupRecord) -> Unit
    ) {
        viewModelScope.launch {
            _operationProgress.value = OperationProgress.SavingPdfs(
                savedCount = 0,
                totalFiles = 1,
                percent = 0,
                isSingleFile = true,
                currentFileName = backup.fileName
            )
            val ok = withContext(Dispatchers.IO) {
                PdfBackupGenerator.savePdfToDownloads(getApplication(), backup) { pct ->
                    _operationProgress.value = OperationProgress.SavingPdfs(
                        savedCount = if (pct >= 100) 1 else 0,
                        totalFiles = 1,
                        percent = pct,
                        isSingleFile = true,
                        currentFileName = backup.fileName
                    )
                }
            }
            _operationProgress.value = OperationProgress.Idle
            if (ok) {
                _statusMessage.value = "فایل «${backup.fileName}» در پوشه Downloads/SMS_PDF_Backup ذخیره شد."
            } else {
                onNeedSafFallback(backup)
            }
        }
    }

    fun saveBackupToUriWithProgress(backup: PdfBackupRecord, destUri: Uri) {
        viewModelScope.launch {
            _operationProgress.value = OperationProgress.SavingPdfs(
                savedCount = 0,
                totalFiles = 1,
                percent = 0,
                isSingleFile = true,
                currentFileName = backup.fileName
            )
            val ok = withContext(Dispatchers.IO) {
                PdfBackupGenerator.copyPdfToUri(getApplication(), backup.filePath, destUri) { pct ->
                    _operationProgress.value = OperationProgress.SavingPdfs(
                        savedCount = if (pct >= 100) 1 else 0,
                        totalFiles = 1,
                        percent = pct,
                        isSingleFile = true,
                        currentFileName = backup.fileName
                    )
                }
            }
            _operationProgress.value = OperationProgress.Idle
            _statusMessage.value = if (ok) "فایل PDF با موفقیت ذخیره شد." else "خطا در ذخیره فایل PDF."
        }
    }

    fun saveAllBackupsToDownloads(backups: List<PdfBackupRecord>) {
        if (backups.isEmpty()) return
        viewModelScope.launch {
            val total = backups.size
            _operationProgress.value = OperationProgress.SavingPdfs(
                savedCount = 0,
                totalFiles = total,
                percent = 0,
                isSingleFile = false,
                currentFileName = backups.first().fileName
            )
            val savedCount = withContext(Dispatchers.IO) {
                val context = getApplication<Application>()
                var done = 0
                backups.forEach { backup ->
                    val saved = PdfBackupGenerator.savePdfToDownloads(context, backup)
                    if (saved) done++
                    val pct = (((done.toFloat() / total) * 100f)).toInt().coerceIn(0, 100)
                    _operationProgress.value = OperationProgress.SavingPdfs(
                        savedCount = done,
                        totalFiles = total,
                        percent = pct,
                        isSingleFile = false,
                        currentFileName = backup.fileName
                    )
                }
                done
            }
            _operationProgress.value = OperationProgress.Idle
            _statusMessage.value = if (savedCount > 0) {
                "${PersianFormatter.formatNumber(savedCount)} فایل PDF در پوشه Downloads/SMS_PDF_Backup ذخیره شد."
            } else {
                "برای ذخیره روی این نسخه اندروید، دکمه ذخیره هر فایل را بزنید."
            }
        }
    }

    fun deleteBackup(backup: PdfBackupRecord) {
        viewModelScope.launch(Dispatchers.IO) {
            runCatching { File(backup.filePath).delete() }
            pdfBackupDao.deleteBackupById(backup.id)
            _statusMessage.value = "فایل PDF حذف شد."
        }
    }

    fun notifyMessage(message: String) {
        _statusMessage.value = message
    }

    fun resolveDateBounds(filter: FilterState = _filterState.value): DateRangeBounds {
        val now = System.currentTimeMillis()
        val todayJalali = JalaliCalendar.fromMillis(now)
        return when (filter.datePreset) {
            DatePreset.ALL -> DateRangeBounds()
            DatePreset.TODAY -> DateRangeBounds(todayJalali, todayJalali)
            DatePreset.LAST_7_DAYS -> {
                val cal = Calendar.getInstance().apply {
                    timeInMillis = now
                    add(Calendar.DAY_OF_YEAR, -6)
                }
                DateRangeBounds(JalaliCalendar.fromMillis(cal.timeInMillis), todayJalali)
            }
            DatePreset.LAST_30_DAYS -> {
                val cal = Calendar.getInstance().apply {
                    timeInMillis = now
                    add(Calendar.DAY_OF_YEAR, -29)
                }
                DateRangeBounds(JalaliCalendar.fromMillis(cal.timeInMillis), todayJalali)
            }
            DatePreset.THIS_MONTH -> {
                val startOfMonth = JalaliDate(todayJalali.year, todayJalali.month, 1)
                val endOfMonth = JalaliDate(
                    todayJalali.year,
                    todayJalali.month,
                    JalaliCalendar.daysInMonth(todayJalali.year, todayJalali.month)
                )
                DateRangeBounds(startOfMonth, endOfMonth)
            }
            DatePreset.CUSTOM -> RecordFilterEngine.normalizeBounds(
                DateRangeBounds(filter.customStartDate, filter.customEndDate)
            )
        }
    }

    fun formatDateRangeLabel(filter: FilterState = _filterState.value): String {
        val bounds = resolveDateBounds(filter)
        return when (filter.datePreset) {
            DatePreset.ALL -> "همه تاریخ‌ها"
            DatePreset.TODAY -> "امروز (${JalaliCalendar.fromMillis(System.currentTimeMillis()).formatNumeric()})"
            DatePreset.LAST_7_DAYS -> "۷ روز اخیر (${bounds.formatLabel()})"
            DatePreset.LAST_30_DAYS -> "۳۰ روز اخیر (${bounds.formatLabel()})"
            DatePreset.THIS_MONTH -> {
                val jNow = JalaliCalendar.fromMillis(System.currentTimeMillis())
                "${JalaliCalendar.MONTH_NAMES[jNow.month - 1]} ${PersianFormatter.formatNumber(jNow.year)}"
            }
            DatePreset.CUSTOM -> bounds.formatLabel()
        }
    }

    class Factory(
        private val application: Application,
        private val database: AppDatabase,
        private val preferencesManager: PreferencesManager
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return MainViewModel(application, database, preferencesManager) as T
        }
    }
}
