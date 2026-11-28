package com.presenz.app.data

import android.content.Context
import android.content.Intent
import android.os.ParcelUuid
import androidx.core.content.FileProvider
import java.io.File
import java.nio.ByteBuffer
import java.security.SecureRandom
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec

data class AttendanceRecord(
    val studentName: String,
    val studentId: String,
    val timestamp: Long,
    val rssi: Int,
    val deviceId: String,
    val status: String = "PRESENT"      // PRESENT or LATE
)

object BleConfig {
    val SERVICE_UUID: UUID = UUID.fromString("0000A7E1-0000-1000-8000-00805F9B34FB")
    val CHECKIN_CHAR: UUID = UUID.fromString("0000A7E2-0000-1000-8000-00805F9B34FB")
    val RESULT_CHAR: UUID = UUID.fromString("0000A7E3-0000-1000-8000-00805F9B34FB")
    val SERVICE_PARCEL = ParcelUuid(SERVICE_UUID)

    const val RSSI_MIN = -80          // weaker than this = "too far". Tune in your classroom!

    // Custom GATT status codes (0x80-0x9F are application-defined)
    const val STATUS_OK = 0
    const val STATUS_DUPLICATE = 0x81
    const val STATUS_EXPIRED = 0x82
    const val STATUS_BAD = 0x83
    const val STATUS_CODE_OTHER_PHONE = 0x84   // this SR-code is registered to a different phone
    const val STATUS_PHONE_OTHER_CODE = 0x85   // this phone is registered to a different SR-code
    const val STATUS_NOT_ENROLLED = 0x86       // SR-code is not on this class's list
}

/** Rotating 6-digit code: HMAC(secret, time-window). Changes every 30 s. */
object CodeGenerator {
    const val WINDOW_MS = 30_000L

    fun newSecret(): ByteArray = ByteArray(16).also { SecureRandom().nextBytes(it) }

    fun currentWindow(now: Long = System.currentTimeMillis()) = now / WINDOW_MS

    fun msLeft(now: Long = System.currentTimeMillis()) = WINDOW_MS - (now % WINDOW_MS)

    fun codeFor(secret: ByteArray, window: Long): String {
        val mac = Mac.getInstance("HmacSHA256")
        mac.init(SecretKeySpec(secret, "HmacSHA256"))
        val h = mac.doFinal(ByteBuffer.allocate(8).putLong(window).array())
        val n = ((h[0].toInt() and 0x7f) shl 24) or
                ((h[1].toInt() and 0xff) shl 16) or
                ((h[2].toInt() and 0xff) shl 8) or
                (h[3].toInt() and 0xff)
        return (n % 1_000_000).toString().padStart(6, '0')
    }

    /** Accept the current window and the previous one (so a code isn't rejected mid-check-in). */
    fun isValid(secret: ByteArray, code: String, now: Long = System.currentTimeMillis()): Boolean {
        val w = currentWindow(now)
        return code == codeFor(secret, w) || code == codeFor(secret, w - 1)
    }
}

object CsvExporter {
    private fun esc(s: String) = "\"" + s.replace("\"", "\"\"") + "\""

    fun share(context: Context, subject: String, records: List<AttendanceRecord>) {
        val sdf = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault())
        val csv = buildString {
            appendLine("Subject,${esc(subject)}")
            appendLine("Student Name,Student ID,Time Checked In,Signal (dBm)")
            records.sortedBy { it.timestamp }.forEach {
                appendLine("${esc(it.studentName)},${esc(it.studentId)},${sdf.format(Date(it.timestamp))},${it.rssi}")
            }
        }
        val file = File(context.cacheDir, "attendance_${System.currentTimeMillis()}.csv")
        file.writeText(csv)
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.provider", file)
        val send = Intent(Intent.ACTION_SEND).apply {
            type = "text/csv"
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(send, "Export attendance").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }
}
