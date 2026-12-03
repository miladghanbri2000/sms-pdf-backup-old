package com.example.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Backup
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.FolderCopy
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.ui.OperationProgress
import com.example.util.PersianFormatter

@Composable
fun OperationProgressDialog(progress: OperationProgress) {
    if (progress is OperationProgress.Idle) return

    val (icon, title, detailLine, fraction, percentText) = when (progress) {
        is OperationProgress.CreatingBackup -> {
            val total = progress.total.coerceAtLeast(1)
            val frac = (progress.processed.toFloat() / total.toFloat()).coerceIn(0f, 1f)
            val pct = (frac * 100f).toInt()
            ProgressUiModel(
                icon = Icons.Rounded.Backup,
                title = "در حال پردازش فایل بکاپ",
                detail = "${progress.phaseLabel}\n${PersianFormatter.formatNumber(progress.processed)} از ${PersianFormatter.formatNumber(progress.total)} مورد انجام شد",
                fraction = frac,
                percentLabel = "${PersianFormatter.formatNumber(pct)}٪"
            )
        }

        is OperationProgress.GeneratingSeparatePdfs -> {
            val total = progress.totalChats.coerceAtLeast(1)
            val frac = (progress.completedChats.toFloat() / total.toFloat()).coerceIn(0f, 1f)
            val pct = (frac * 100f).toInt()
            val chatNote = if (progress.currentChatName.isNotBlank()) {
                "در حال تبدیل چت: ${progress.currentChatName}\n"
            } else ""
            ProgressUiModel(
                icon = Icons.Rounded.FolderCopy,
                title = "تبدیل چت‌ها به PDF جداگانه",
                detail = "${chatNote}${PersianFormatter.formatNumber(progress.completedChats)} از ${PersianFormatter.formatNumber(progress.totalChats)} چت تبدیل شد",
                fraction = frac,
                percentLabel = "${PersianFormatter.formatNumber(pct)}٪"
            )
        }

        is OperationProgress.GeneratingSinglePdf -> {
            val frac = (progress.percent / 100f).coerceIn(0f, 1f)
            val remainingPct = (100 - progress.percent).coerceIn(0, 100)
            ProgressUiModel(
                icon = Icons.Rounded.PictureAsPdf,
                title = "در حال ساخت فایل PDF یکجا",
                detail = "${PersianFormatter.formatNumber(progress.percent)}٪ انجام شده — ${PersianFormatter.formatNumber(remainingPct)}٪ باقیمانده\n(${PersianFormatter.formatNumber(progress.processedRecords)} از ${PersianFormatter.formatNumber(progress.totalRecords)} سابقه)",
                fraction = frac,
                percentLabel = "${PersianFormatter.formatNumber(progress.percent)}٪"
            )
        }

        is OperationProgress.SavingPdfs -> {
            val frac = (progress.percent / 100f).coerceIn(0f, 1f)
            val detailText = if (progress.isSingleFile) {
                "فایل: ${progress.currentFileName}\n${PersianFormatter.formatNumber(progress.percent)}٪ ذخیره شده"
            } else {
                "فایل: ${progress.currentFileName}\n${PersianFormatter.formatNumber(progress.savedCount)} از ${PersianFormatter.formatNumber(progress.totalFiles)} فایل ذخیره شد"
            }
            ProgressUiModel(
                icon = Icons.Rounded.Download,
                title = if (progress.isSingleFile) "در حال ذخیره فایل PDF" else "در حال ذخیره فایل‌های PDF",
                detail = detailText,
                fraction = frac,
                percentLabel = "${PersianFormatter.formatNumber(progress.percent)}٪"
            )
        }

        OperationProgress.Idle -> return
    }

    val animatedFraction by animateFloatAsState(targetValue = fraction, label = "progress_anim")

    Dialog(
        onDismissRequest = {},
        properties = DialogProperties(
            dismissOnBackPress = false,
            dismissOnClickOutside = false
        )
    ) {
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 380.dp)
                .testTag("operation_progress_dialog"),
            shape = MaterialTheme.shapes.large,
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        text = percentText,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                }

                LinearProgressIndicator(
                    progress = { animatedFraction },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(10.dp)
                        .clip(RoundedCornerShape(999.dp))
                        .testTag("operation_linear_progress"),
                    color = MaterialTheme.colorScheme.primary,
                    trackColor = MaterialTheme.colorScheme.primaryContainer
                )

                Text(
                    text = detailLine,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

private data class ProgressUiModel(
    val icon: androidx.compose.ui.graphics.vector.ImageVector,
    val title: String,
    val detail: String,
    val fraction: Float,
    val percentLabel: String
)
