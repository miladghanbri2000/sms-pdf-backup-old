package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.CallMade
import androidx.compose.material.icons.automirrored.rounded.CallReceived
import androidx.compose.material.icons.automirrored.rounded.Message
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.CallMissed
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.DateRange
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DoneAll
import androidx.compose.material.icons.rounded.FileOpen
import androidx.compose.material.icons.rounded.FolderCopy
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.MarkEmailRead
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Sms
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.InputChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.filter.CategoryFilter
import com.example.data.filter.DateRangeBounds
import com.example.data.model.CommunicationRecord
import com.example.data.model.RecordCategory
import com.example.data.model.RecordDirection
import com.example.ui.DatePreset
import com.example.ui.FilterState
import com.example.util.PersianFormatter

@Composable
fun RecordsScreen(
    records: List<CommunicationRecord>,
    totalRecordsCount: Int,
    filterState: FilterState,
    resolvedDateBounds: DateRangeBounds,
    selectedRecordIds: Set<Long>,
    isDarkTheme: Boolean,
    isGeneratingPdf: Boolean,
    isImporting: Boolean,
    onToggleTheme: () -> Unit,
    onShowInfo: () -> Unit,
    onSearchChange: (String) -> Unit,
    onSelectCategory: (CategoryFilter) -> Unit,
    onSelectDatePreset: (DatePreset) -> Unit,
    onOpenCustomDateRange: () -> Unit,
    onClearContactFilter: () -> Unit,
    onClearAllFilters: () -> Unit,
    onToggleRecordSelection: (Long) -> Unit,
    onSelectAllRecords: () -> Unit,
    onClearRecordSelection: () -> Unit,
    onLaunchFileImport: () -> Unit,
    onOpenAddImportSheet: () -> Unit,
    onExportSinglePdf: () -> Unit,
    onExportSeparateChatPdfs: () -> Unit,
    onDeleteRecord: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    val smsCount = records.count { it.category == RecordCategory.SMS }
    val callCount = records.count { it.category == RecordCategory.CALL }
    val selectedTargetCount = if (selectedRecordIds.isNotEmpty()) {
        records.count { it.id in selectedRecordIds }
    } else {
        records.size
    }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 720.dp),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item(key = "hero_header") {
                HeaderBannerCard(
                    totalCount = records.size,
                    smsCount = smsCount,
                    callCount = callCount,
                    isDarkTheme = isDarkTheme,
                    onToggleTheme = onToggleTheme,
                    onShowInfo = onShowInfo
                )
            }

            item(key = "search_and_date_range") {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = filterState.searchQuery,
                        onValueChange = onSearchChange,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("search_records_input"),
                        placeholder = { Text(stringResource(R.string.search_hint)) },
                        leadingIcon = {
                            Icon(Icons.Rounded.Search, contentDescription = null)
                        },
                        trailingIcon = {
                            if (filterState.searchQuery.isNotEmpty()) {
                                IconButton(onClick = { onSearchChange("") }) {
                                    Icon(Icons.Rounded.Close, contentDescription = "پاک کردن جستجو")
                                }
                            }
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(18.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = MaterialTheme.colorScheme.surface,
                            unfocusedContainerColor = MaterialTheme.colorScheme.surface
                        )
                    )

                    // Dedicated From-Date / To-Date Picker Bar
                    DateRangeBarCard(
                        resolvedDateBounds = resolvedDateBounds,
                        isCustomActive = filterState.datePreset != DatePreset.ALL,
                        onOpenDateRange = onOpenCustomDateRange,
                        onResetDates = { onSelectDatePreset(DatePreset.ALL) }
                    )
                }
            }

            item(key = "export_actions") {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = onExportSinglePdf,
                            enabled = !isGeneratingPdf && selectedTargetCount > 0,
                            modifier = Modifier
                                .weight(1f)
                                .height(50.dp)
                                .testTag("export_pdf_button"),
                            shape = RoundedCornerShape(16.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.primary
                            )
                        ) {
                            if (isGeneratingPdf) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    strokeWidth = 2.dp,
                                    color = MaterialTheme.colorScheme.onPrimary
                                )
                            } else {
                                Icon(Icons.Rounded.PictureAsPdf, contentDescription = null, modifier = Modifier.size(18.dp))
                            }
                            Spacer(Modifier.size(6.dp))
                            Text(
                                text = if (selectedTargetCount > 0) {
                                    "PDF یکجا (${PersianFormatter.formatNumber(selectedTargetCount)})"
                                } else {
                                    "PDF یکجا"
                                },
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        FilledTonalButton(
                            onClick = onExportSeparateChatPdfs,
                            enabled = !isGeneratingPdf && selectedTargetCount > 0,
                            modifier = Modifier
                                .weight(1f)
                                .height(50.dp)
                                .testTag("export_separate_chat_pdfs_button"),
                            shape = RoundedCornerShape(16.dp)
                        ) {
                            Icon(Icons.Rounded.FolderCopy, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.size(6.dp))
                            Text("PDF جدا هر چت", maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = onLaunchFileImport,
                            enabled = !isImporting,
                            modifier = Modifier
                                .weight(1.25f)
                                .height(48.dp)
                                .testTag("import_file_button"),
                            shape = RoundedCornerShape(16.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.secondary
                            )
                        ) {
                            if (isImporting) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    strokeWidth = 2.dp,
                                    color = MaterialTheme.colorScheme.onSecondary
                                )
                            } else {
                                Icon(Icons.Rounded.FileOpen, contentDescription = null, modifier = Modifier.size(18.dp))
                            }
                            Spacer(Modifier.size(6.dp))
                            Text(stringResource(R.string.action_import_file), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }

                        OutlinedButton(
                            onClick = onOpenAddImportSheet,
                            enabled = !isImporting,
                            modifier = Modifier
                                .weight(0.95f)
                                .height(48.dp)
                                .testTag("open_import_add_button"),
                            shape = RoundedCornerShape(16.dp)
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.size(4.dp))
                            Text("گزینه‌ها", maxLines = 1)
                        }
                    }
                }
            }

            item(key = "category_and_date_presets") {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(CategoryFilter.entries) { category ->
                            FilterChip(
                                selected = filterState.categoryFilter == category,
                                onClick = { onSelectCategory(category) },
                                label = { Text(category.label) },
                                leadingIcon = {
                                    val icon = when (category) {
                                        CategoryFilter.ALL -> null
                                        CategoryFilter.SMS -> Icons.Rounded.Sms
                                        CategoryFilter.CALL -> Icons.Rounded.Call
                                    }
                                    if (icon != null) {
                                        Icon(icon, contentDescription = null, modifier = Modifier.size(18.dp))
                                    }
                                },
                                modifier = Modifier.testTag("category_chip_${category.name.lowercase()}")
                            )
                        }
                    }

                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(DatePreset.entries) { preset ->
                            val isSelected = filterState.datePreset == preset
                            FilterChip(
                                selected = isSelected,
                                onClick = {
                                    if (preset == DatePreset.CUSTOM) {
                                        onOpenCustomDateRange()
                                    } else {
                                        onSelectDatePreset(preset)
                                    }
                                },
                                label = { Text(preset.label) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                                    selectedLabelColor = MaterialTheme.colorScheme.onSecondaryContainer
                                ),
                                modifier = Modifier.testTag("date_chip_${preset.name.lowercase()}")
                            )
                        }
                    }

                    AnimatedVisibility(visible = filterState.contactNumberFilter != null) {
                        InputChip(
                            selected = true,
                            onClick = onClearContactFilter,
                            label = { Text("مخاطب: ${filterState.contactNameFilter.orEmpty()}") },
                            trailingIcon = {
                                Icon(
                                    Icons.Rounded.Close,
                                    contentDescription = "حذف فیلتر مخاطب",
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        )
                    }
                }
            }

            if (records.isNotEmpty()) {
                item(key = "selection_bar") {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = if (selectedRecordIds.isNotEmpty()) {
                            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f)
                        } else {
                            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                        }
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 4.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = if (selectedRecordIds.isNotEmpty()) {
                                    "${PersianFormatter.formatNumber(selectedRecordIds.size)} مورد برای PDF انتخاب شده"
                                } else {
                                    "برای انتخاب موردی روی کادر چک هر سابقه بزنید"
                                },
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Row {
                                if (selectedRecordIds.size < records.size) {
                                    TextButton(
                                        onClick = onSelectAllRecords,
                                        modifier = Modifier.testTag("select_all_records_button")
                                    ) {
                                        Icon(Icons.Rounded.DoneAll, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.size(4.dp))
                                        Text("انتخاب همه")
                                    }
                                }
                                if (selectedRecordIds.isNotEmpty()) {
                                    TextButton(
                                        onClick = onClearRecordSelection,
                                        modifier = Modifier.testTag("clear_record_selection_button")
                                    ) {
                                        Text("لغو")
                                    }
                                }
                            }
                        }
                    }
                }
            }

            if (records.isEmpty()) {
                item(key = "empty_records") {
                    EmptyRecordsState(
                        hasAnyStoredRecords = totalRecordsCount > 0,
                        onLaunchFileImport = onLaunchFileImport,
                        onOpenAddSheet = onOpenAddImportSheet,
                        onClearFilters = onClearAllFilters
                    )
                }
            } else {
                items(records, key = { it.id }) { record ->
                    CommunicationRecordCard(
                        record = record,
                        isSelected = record.id in selectedRecordIds,
                        onToggleSelect = { onToggleRecordSelection(record.id) },
                        onDelete = { onDeleteRecord(record.id) }
                    )
                }
            }
        }
    }
}

@Composable
private fun DateRangeBarCard(
    resolvedDateBounds: DateRangeBounds,
    isCustomActive: Boolean,
    onOpenDateRange: () -> Unit,
    onResetDates: () -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            width = 1.dp,
            color = if (isCustomActive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onOpenDateRange)
                .padding(horizontal = 12.dp, vertical = 10.dp)
                .testTag("date_range_bar_button"),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.DateRange,
                contentDescription = "انتخاب بازه تاریخ",
                tint = MaterialTheme.colorScheme.primary
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "فیلتر بازه زمانی (تقویم خورشیدی)",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = resolvedDateBounds.formatLabel(),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
            if (isCustomActive) {
                IconButton(
                    onClick = onResetDates,
                    modifier = Modifier.minimumInteractiveComponentSize()
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "حذف فیلتر تاریخ"
                    )
                }
            } else {
                Text(
                    text = "تغییر بازه",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    }
}

@Composable
private fun HeaderBannerCard(
    totalCount: Int,
    smsCount: Int,
    callCount: Int,
    isDarkTheme: Boolean,
    onToggleTheme: () -> Unit,
    onShowInfo: () -> Unit
) {
    val gradient = Brush.linearGradient(
        colors = listOf(
            MaterialTheme.colorScheme.primary,
            MaterialTheme.colorScheme.secondary
        )
    )
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        shadowElevation = 4.dp
    ) {
        Column(
            modifier = Modifier
                .background(gradient)
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.title_app_header),
                        style = MaterialTheme.typography.headlineMedium,
                        color = Color.White
                    )
                    Text(
                        text = stringResource(R.string.subtitle_app_header),
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.White.copy(alpha = 0.85f)
                    )
                }
                Row {
                    IconButton(
                        onClick = onShowInfo,
                        modifier = Modifier.testTag("info_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Info,
                            contentDescription = "راهنما و حریم خصوصی",
                            tint = Color.White
                        )
                    }
                    IconButton(
                        onClick = onToggleTheme,
                        modifier = Modifier.testTag("theme_toggle_button")
                    ) {
                        Icon(
                            imageVector = if (isDarkTheme) Icons.Rounded.LightMode else Icons.Rounded.DarkMode,
                            contentDescription = stringResource(R.string.cd_theme_toggle),
                            tint = Color.White
                        )
                    }
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(Color.White.copy(alpha = 0.14f))
                    .padding(vertical = 10.dp, horizontal = 8.dp),
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                StatPill("کل سوابق", totalCount)
                StatPill("پیامک‌ها", smsCount)
                StatPill("تماس‌ها", callCount)
            }
        }
    }
}

@Composable
private fun StatPill(label: String, count: Int) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = PersianFormatter.formatNumber(count),
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            color = Color.White
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = Color.White.copy(alpha = 0.85f)
        )
    }
}

@Composable
private fun CommunicationRecordCard(
    record: CommunicationRecord,
    isSelected: Boolean,
    onToggleSelect: () -> Unit,
    onDelete: () -> Unit
) {
    val context = LocalContext.current
    val contactDisplay = record.contactName.ifBlank { stringResource(R.string.unknown_contact) }
    val avatarChar = contactDisplay.firstOrNull()?.toString() ?: "؟"

    val (badgeText, badgeContainer, badgeContent, badgeIcon) = when (record.category) {
        RecordCategory.SMS -> if (record.direction == RecordDirection.OUTGOING) {
            Quad(
                stringResource(R.string.type_sms_sent),
                MaterialTheme.colorScheme.secondaryContainer,
                MaterialTheme.colorScheme.onSecondaryContainer,
                Icons.AutoMirrored.Rounded.Message
            )
        } else {
            Quad(
                stringResource(R.string.type_sms_received),
                MaterialTheme.colorScheme.primaryContainer,
                MaterialTheme.colorScheme.onPrimaryContainer,
                Icons.Rounded.MarkEmailRead
            )
        }

        RecordCategory.CALL -> when (record.direction) {
            RecordDirection.MISSED -> Quad(
                stringResource(R.string.type_call_missed),
                MaterialTheme.colorScheme.errorContainer,
                MaterialTheme.colorScheme.onErrorContainer,
                Icons.Rounded.CallMissed
            )
            RecordDirection.OUTGOING -> Quad(
                stringResource(R.string.type_call_outgoing),
                MaterialTheme.colorScheme.tertiaryContainer,
                MaterialTheme.colorScheme.onTertiaryContainer,
                Icons.AutoMirrored.Rounded.CallMade
            )
            RecordDirection.INCOMING -> Quad(
                stringResource(R.string.type_call_incoming),
                MaterialTheme.colorScheme.primaryContainer,
                MaterialTheme.colorScheme.onPrimaryContainer,
                Icons.AutoMirrored.Rounded.CallReceived
            )
        }
    }

    ElevatedCard(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onToggleSelect)
            .testTag("record_card_${record.id}"),
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.elevatedCardColors(
            containerColor = if (isSelected) {
                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.28f)
            } else {
                MaterialTheme.colorScheme.surface
            }
        ),
        elevation = CardDefaults.elevatedCardElevation(defaultElevation = 1.5.dp)
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Checkbox(
                    checked = isSelected,
                    onCheckedChange = { onToggleSelect() },
                    modifier = Modifier.testTag("record_checkbox_${record.id}")
                )

                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(badgeContainer),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = avatarChar,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = badgeContent
                    )
                }

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = contactDisplay,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                        Text(
                            text = record.phoneNumber.ifBlank { "بدون شماره" },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = badgeContainer
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = badgeIcon,
                            contentDescription = null,
                            tint = badgeContent,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = badgeText,
                            style = MaterialTheme.typography.labelSmall,
                            color = badgeContent,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }

            if (record.category == RecordCategory.SMS) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = record.body.ifBlank { "(پیام بدون متن)" },
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "وضعیت: $badgeText  •  مدت: ${PersianFormatter.formatDuration(record.durationSeconds)}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    if (record.body.isNotBlank()) {
                        Text(
                            text = record.body,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = PersianFormatter.formatJalaliDateTime(record.timestampMillis),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                    if (record.normalizedNumber.isNotBlank()) {
                        IconButton(
                            onClick = {
                                val intent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:${record.phoneNumber}"))
                                runCatching { context.startActivity(intent) }
                            }
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Call,
                                contentDescription = stringResource(R.string.cd_call_contact),
                                modifier = Modifier.size(20.dp),
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                        IconButton(
                            onClick = {
                                val intent = Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:${record.phoneNumber}"))
                                runCatching { context.startActivity(intent) }
                            }
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Sms,
                                contentDescription = stringResource(R.string.cd_message_contact),
                                modifier = Modifier.size(20.dp),
                                tint = MaterialTheme.colorScheme.secondary
                            )
                        }
                    }
                    IconButton(onClick = onDelete) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteOutline,
                            contentDescription = stringResource(R.string.cd_delete_record),
                            modifier = Modifier.size(20.dp),
                            tint = MaterialTheme.colorScheme.error
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun EmptyRecordsState(
    hasAnyStoredRecords: Boolean,
    onLaunchFileImport: () -> Unit,
    onOpenAddSheet: () -> Unit,
    onClearFilters: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 8.dp),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(
            modifier = Modifier.padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Image(
                painter = painterResource(id = R.drawable.img_backup_banner_1796240685144),
                contentDescription = stringResource(R.string.cd_hero_illustration),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(165.dp)
                    .clip(MaterialTheme.shapes.medium),
                contentScale = ContentScale.Crop
            )
            Text(
                text = if (hasAnyStoredRecords) {
                    "سابقه‌ای در این بازه تاریخ یافت نشد"
                } else {
                    stringResource(R.string.empty_records_title)
                },
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = if (hasAnyStoredRecords) {
                    "بازه «از تاریخ تا تاریخ» یا فیلتر جستجو را تغییر دهید."
                } else {
                    stringResource(R.string.empty_records_desc)
                },
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            if (hasAnyStoredRecords) {
                Button(
                    onClick = onClearFilters,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("clear_filters_button")
                ) {
                    Text(stringResource(R.string.action_clear_filters))
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Button(
                        onClick = onLaunchFileImport,
                        modifier = Modifier
                            .weight(1.2f)
                            .height(48.dp)
                            .testTag("empty_import_file_button")
                    ) {
                        Icon(Icons.Rounded.FileOpen, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.size(6.dp))
                        Text(stringResource(R.string.action_import_file), maxLines = 1)
                    }
                    OutlinedButton(
                        onClick = onOpenAddSheet,
                        modifier = Modifier
                            .weight(0.8f)
                            .height(48.dp)
                            .testTag("empty_add_manual_button")
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.size(4.dp))
                        Text("ثبت / متن", maxLines = 1)
                    }
                }
            }
        }
    }
}

private data class Quad<A, B, C, D>(
    val first: A,
    val second: B,
    val third: C,
    val fourth: D
)
