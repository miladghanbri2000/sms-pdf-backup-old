package com.example.data.model

import androidx.room.Entity
import androidx.room.PrimaryKey

enum class RecordCategory {
    SMS,
    CALL
}

enum class RecordDirection {
    INCOMING,
    OUTGOING,
    MISSED
}

@Entity(tableName = "communication_records")
data class CommunicationRecord(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val contactName: String,
    val phoneNumber: String,
    val normalizedNumber: String,
    val category: RecordCategory,
    val direction: RecordDirection,
    val timestampMillis: Long,
    val body: String = "",
    val durationSeconds: Int = 0,
    val sourceLabel: String = "ثبت دستی"
)

@Entity(tableName = "pdf_backups")
data class PdfBackupRecord(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val fileName: String,
    val filePath: String,
    val createdAtMillis: Long,
    val recordCount: Int,
    val smsCount: Int,
    val callCount: Int,
    val dateRangeLabel: String,
    val contactFilterLabel: String,
    val fileSizeBytes: Long
)

data class ContactSummary(
    val normalizedNumber: String,
    val displayNumber: String,
    val contactName: String,
    val smsCount: Int,
    val callCount: Int,
    val totalDurationSeconds: Int,
    val lastTimestampMillis: Long
)
