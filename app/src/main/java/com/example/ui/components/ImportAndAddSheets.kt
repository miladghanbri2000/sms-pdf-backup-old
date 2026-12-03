package com.example.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.Contacts
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.FileOpen
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Sms
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.contacts.PickedContact
import com.example.data.model.RecordCategory
import com.example.data.model.RecordDirection
import com.example.util.JalaliCalendar
import com.example.util.PersianFormatter

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddOrImportBottomSheet(
    pickedContact: PickedContact?,
    onClearPickedContact: () -> Unit,
    onDismiss: () -> Unit,
    onLaunchFilePicker: () -> Unit,
    onLaunchContactPicker: () -> Unit,
    onImportRawText: (String) -> Unit,
    onSaveManualRecord: (
        contactName: String,
        phoneNumber: String,
        category: RecordCategory,
        direction: RecordDirection,
        timestampMillis: Long,
        body: String,
        durationSeconds: Int
    ) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var selectedTab by remember { mutableIntStateOf(0) }

    var contactName by remember(pickedContact) {
        mutableStateOf(pickedContact?.name.orEmpty())
    }
    var phoneNumber by remember(pickedContact) {
        mutableStateOf(pickedContact?.phoneNumber.orEmpty())
    }
    var category by remember { mutableStateOf(RecordCategory.SMS) }
    var direction by remember { mutableStateOf(RecordDirection.INCOMING) }
    var selectedDate by remember { mutableStateOf(JalaliCalendar.fromMillis(System.currentTimeMillis())) }
    var showDatePicker by remember { mutableStateOf(false) }
    var bodyText by remember { mutableStateOf("") }
    var durationSecondsText by remember { mutableStateOf("60") }
    var rawPasteText by remember { mutableStateOf("") }
    var validationError by remember { mutableStateOf<String?>(null) }

    ModalBottomSheet(
        onDismissRequest = {
            onClearPickedContact()
            onDismiss()
        },
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Text(
                text = "ورود بکاپ یا ثبت سابقه",
                style = MaterialTheme.typography.headlineSmall
            )

            TabRow(selectedTabIndex = selectedTab) {
                Tab(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    text = { Text("فایل بکاپ / متن") },
                    modifier = Modifier.testTag("tab_import_file_text")
                )
                Tab(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    text = { Text("ثبت دستی") },
                    modifier = Modifier.testTag("tab_manual_entry")
                )
            }

            when (selectedTab) {
                0 -> {
                    Card(
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
                        ),
                        shape = MaterialTheme.shapes.medium
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = "ورود از فایل پشتیبان یا اشتراک‌گذاری",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "فایل خروجی XML، CSV، JSON یا TXT پیامک‌ها و تماس‌های خود را انتخاب کنید یا مستقیم به این برنامه به اشتراک بگذارید.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Button(
                                onClick = {
                                    onDismiss()
                                    onLaunchFilePicker()
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(50.dp)
                                    .testTag("pick_backup_file_button")
                            ) {
                                Icon(Icons.Rounded.FileOpen, contentDescription = null)
                                Spacer(Modifier.size(8.dp))
                                Text("انتخاب فایل بکاپ (XML / CSV / JSON / TXT)")
                            }
                        }
                    }

                    OutlinedTextField(
                        value = rawPasteText,
                        onValueChange = { rawPasteText = it },
                        label = { Text("یا متن پیامک/تماس را اینجا بچسبانید") },
                        minLines = 4,
                        maxLines = 7,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("paste_backup_text_input")
                    )
                    Button(
                        onClick = {
                            if (rawPasteText.isNotBlank()) {
                                onImportRawText(rawPasteText)
                                onDismiss()
                            }
                        },
                        enabled = rawPasteText.isNotBlank(),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .testTag("submit_paste_import_button")
                    ) {
                        Icon(Icons.Rounded.ContentPaste, contentDescription = null)
                        Spacer(Modifier.size(8.dp))
                        Text("استخراج و ذخیره از متن")
                    }
                }

                1 -> {
                    OutlinedButton(
                        onClick = onLaunchContactPicker,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("pick_contact_button")
                    ) {
                        Icon(Icons.Rounded.Contacts, contentDescription = null)
                        Spacer(Modifier.size(8.dp))
                        Text("انتخاب نام و شماره از مخاطبین")
                    }

                    OutlinedTextField(
                        value = contactName,
                        onValueChange = { contactName = it },
                        label = { Text("نام مخاطب (اختیاری)") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("manual_contact_name_input")
                    )

                    OutlinedTextField(
                        value = phoneNumber,
                        onValueChange = {
                            phoneNumber = it
                            validationError = null
                        },
                        label = { Text("شماره تلفن مخاطب") },
                        placeholder = { Text("مثلاً 09123456789") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("manual_phone_input")
                    )

                    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                        SegmentedButton(
                            selected = category == RecordCategory.SMS,
                            onClick = {
                                category = RecordCategory.SMS
                                if (direction == RecordDirection.MISSED) {
                                    direction = RecordDirection.INCOMING
                                }
                            },
                            shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2),
                            icon = { Icon(Icons.Rounded.Sms, contentDescription = null) },
                            modifier = Modifier.testTag("segment_sms")
                        ) {
                            Text("پیامک")
                        }
                        SegmentedButton(
                            selected = category == RecordCategory.CALL,
                            onClick = { category = RecordCategory.CALL },
                            shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2),
                            icon = { Icon(Icons.Rounded.Call, contentDescription = null) },
                            modifier = Modifier.testTag("segment_call")
                        ) {
                            Text("تماس")
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilterChip(
                            selected = direction == RecordDirection.INCOMING,
                            onClick = { direction = RecordDirection.INCOMING },
                            label = { Text(if (category == RecordCategory.SMS) "دریافتی" else "ورودی") }
                        )
                        FilterChip(
                            selected = direction == RecordDirection.OUTGOING,
                            onClick = { direction = RecordDirection.OUTGOING },
                            label = { Text(if (category == RecordCategory.SMS) "ارسالی" else "خروجی") }
                        )
                        if (category == RecordCategory.CALL) {
                            FilterChip(
                                selected = direction == RecordDirection.MISSED,
                                onClick = { direction = RecordDirection.MISSED },
                                label = { Text("بی‌پاسخ") }
                            )
                        }
                    }

                    OutlinedButton(
                        onClick = { showDatePicker = true },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("manual_date_picker_button")
                    ) {
                        Icon(Icons.Rounded.CalendarToday, contentDescription = null)
                        Spacer(Modifier.size(8.dp))
                        Text("تاریخ شمسی: ${selectedDate.formatLong()}")
                    }

                    if (category == RecordCategory.CALL) {
                        OutlinedTextField(
                            value = durationSecondsText,
                            onValueChange = { durationSecondsText = it },
                            label = { Text("مدت تماس (به ثانیه)") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("manual_duration_input")
                        )
                    }

                    OutlinedTextField(
                        value = bodyText,
                        onValueChange = { bodyText = it },
                        label = { Text(if (category == RecordCategory.SMS) "متن پیامک" else "یادداشت تماس (اختیاری)") },
                        minLines = 2,
                        maxLines = 4,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("manual_body_input")
                    )

                    validationError?.let { err ->
                        Text(
                            text = err,
                            color = MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.bodySmall
                        )
                    }

                    Button(
                        onClick = {
                            if (phoneNumber.isBlank() && contactName.isBlank()) {
                                validationError = "لطفاً حداقل شماره تماس یا نام مخاطب را وارد کنید."
                                return@Button
                            }
                            val nowCal = java.util.Calendar.getInstance()
                            val millis = JalaliCalendar.toMillis(
                                selectedDate,
                                nowCal.get(java.util.Calendar.HOUR_OF_DAY),
                                nowCal.get(java.util.Calendar.MINUTE)
                            )
                            val dur = PersianFormatter.toEnglishDigits(durationSecondsText).toIntOrNull() ?: 0
                            onSaveManualRecord(
                                contactName,
                                phoneNumber,
                                category,
                                direction,
                                millis,
                                bodyText,
                                dur
                            )
                            onClearPickedContact()
                            onDismiss()
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .testTag("save_manual_record_button")
                    ) {
                        Text("ذخیره سابقه")
                    }
                }
            }
        }
    }

    if (showDatePicker) {
        SingleJalaliDateDialog(
            initialDate = selectedDate,
            onDismiss = { showDatePicker = false },
            onConfirmDate = {
                selectedDate = it
                showDatePicker = false
            }
        )
    }
}

@Composable
fun ComplianceInfoDialog(onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Rounded.Info, contentDescription = null) },
        title = { Text("درباره برنامه و حریم خصوصی") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "این برنامه فایل‌های پشتیبان (XML، CSV، JSON و TXT)، متن‌های به اشتراک‌گذاشته‌شده یا سوابق ثبت‌شده دستی شما را بدون نیاز به دسترسی پیامک یا تاریخچه تماس و بدون تغییر روی گوشی، به فایل‌های PDF منظم تبدیل می‌کند.",
                    style = MaterialTheme.typography.bodyMedium
                )
                Text(
                    text = "تمامی اطلاعات و فایل‌های PDF کاملاً به‌صورت آفلاین در حافظه دستگاه شما پردازش می‌شوند و هیچ اطلاعاتی به بیرون ارسال نمی‌شود.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("متوجه شدم")
            }
        }
    )
}
