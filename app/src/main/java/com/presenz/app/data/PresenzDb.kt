package com.presenz.app.data

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper

data class Course(val id: Long, val code: String, val name: String, val section: String, val room: String, val enrolled: Int)

data class SessionRow(
    val id: Long, val courseId: Long, val courseCode: String, val courseName: String,
    val no: Int, val startedAt: Long, val present: Int, val late: Int, val enrolled: Int
) {
    val attended: Int get() = present + late
    val absent: Int get() = if (enrolled > 0) maxOf(enrolled - attended, 0) else 0
    val rate: Int? get() = if (enrolled > 0) attended * 100 / enrolled else null
}

data class AlertRow(val id: Long, val ts: Long, val message: String)

data class EventRow(
    val id: Long, val ts: Long, val kind: String,          // PRESENT, LATE or BLOCKED
    val courseCode: String, val courseName: String, val sessionNo: Int, val note: String
)

/**
 * Presenz's on-device SQLite database (no server).
 * Teacher side: course, roster, session, attendance, binding, alert.
 * Student side: my_event.
 */
class PresenzDb private constructor(context: Context) : SQLiteOpenHelper(context, "presenz.db", null, 2) {

    companion object {
        @Volatile private var inst: PresenzDb? = null
        fun get(context: Context): PresenzDb =
            inst ?: synchronized(this) { inst ?: PresenzDb(context.applicationContext).also { inst = it } }
    }

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL("CREATE TABLE course(id INTEGER PRIMARY KEY AUTOINCREMENT, code TEXT NOT NULL, name TEXT NOT NULL, section TEXT, room TEXT)")
        db.execSQL("CREATE TABLE roster(course_id INTEGER NOT NULL, sr_code TEXT NOT NULL, name TEXT NOT NULL, PRIMARY KEY(course_id, sr_code))")
        db.execSQL("CREATE TABLE session(id INTEGER PRIMARY KEY AUTOINCREMENT, course_id INTEGER NOT NULL, session_no INTEGER NOT NULL, started_at INTEGER NOT NULL, ended_at INTEGER)")
        db.execSQL("CREATE TABLE attendance(session_id INTEGER NOT NULL, sr_code TEXT NOT NULL, name TEXT NOT NULL, ts INTEGER NOT NULL, status TEXT NOT NULL, rssi INTEGER, device_id TEXT, PRIMARY KEY(session_id, sr_code))")
        db.execSQL("CREATE TABLE binding(sr_code TEXT PRIMARY KEY, device_id TEXT NOT NULL UNIQUE)")
        db.execSQL("CREATE TABLE alert(id INTEGER PRIMARY KEY AUTOINCREMENT, ts INTEGER NOT NULL, message TEXT NOT NULL)")
        db.execSQL("CREATE TABLE my_event(id INTEGER PRIMARY KEY AUTOINCREMENT, ts INTEGER NOT NULL, kind TEXT NOT NULL, course_code TEXT, course_name TEXT, session_no INTEGER, note TEXT)")
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        // prototype: rebuild the tables (only runs on phones that had an older test version)
        listOf("course", "roster", "session", "attendance", "binding", "alert", "my_event")
            .forEach { db.execSQL("DROP TABLE IF EXISTS $it") }
        onCreate(db)
    }

    // ---------- courses and roster (teacher) ----------

    fun addCourse(code: String, name: String, section: String, room: String): Long =
        writableDatabase.insert("course", null, ContentValues().apply {
            put("code", code); put("name", name); put("section", section); put("room", room)
        })

    fun courses(): List<Course> = readableDatabase.rawQuery(
        "SELECT c.id, c.code, c.name, c.section, c.room, (SELECT COUNT(*) FROM roster r WHERE r.course_id = c.id) FROM course c ORDER BY c.code",
        null
    ).use { c ->
        buildList { while (c.moveToNext()) add(Course(c.getLong(0), c.getString(1), c.getString(2), c.getString(3) ?: "", c.getString(4) ?: "", c.getInt(5))) }
    }

    /** Lines of "SR-code, Full name". Returns how many students were added. */
    fun importRoster(courseId: Long, text: String): Int {
        var n = 0
        val db = writableDatabase
        db.beginTransaction()
        try {
            text.lines().forEach { line ->
                val parts = line.split(Regex("[,;\\t]"), limit = 2).map { it.trim() }
                val head = parts.firstOrNull()?.lowercase()?.replace("-", "")?.replace(" ", "") ?: ""
                if (parts.size == 2 && parts[0].isNotEmpty() && parts[1].isNotEmpty() && head != "srcode") {
                    db.insertWithOnConflict("roster", null, ContentValues().apply {
                        put("course_id", courseId); put("sr_code", parts[0].uppercase()); put("name", parts[1])
                    }, SQLiteDatabase.CONFLICT_REPLACE)
                    n++
                }
            }
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
        return n
    }

    fun rosterName(courseId: Long, srCode: String): String? = readableDatabase.rawQuery(
        "SELECT name FROM roster WHERE course_id = ? AND sr_code = ?", arrayOf(courseId.toString(), srCode)
    ).use { if (it.moveToFirst()) it.getString(0) else null }

    // ---------- sessions and attendance (teacher) ----------

    fun startSession(courseId: Long): Pair<Long, Int> {
        val no = readableDatabase.rawQuery(
            "SELECT COALESCE(MAX(session_no), 0) + 1 FROM session WHERE course_id = ?", arrayOf(courseId.toString())
        ).use { it.moveToFirst(); it.getInt(0) }
        val id = writableDatabase.insert("session", null, ContentValues().apply {
            put("course_id", courseId); put("session_no", no); put("started_at", System.currentTimeMillis())
        })
        return id to no
    }

    fun endSession(id: Long) {
        writableDatabase.update("session", ContentValues().apply { put("ended_at", System.currentTimeMillis()) }, "id = ?", arrayOf(id.toString()))
    }

    fun addAttendance(sessionId: Long, r: AttendanceRecord): Boolean =
        writableDatabase.insertWithOnConflict("attendance", null, ContentValues().apply {
            put("session_id", sessionId); put("sr_code", r.studentId); put("name", r.studentName)
            put("ts", r.timestamp); put("status", r.status); put("rssi", r.rssi); put("device_id", r.deviceId)
        }, SQLiteDatabase.CONFLICT_IGNORE) != -1L

    fun attendanceOf(sessionId: Long): List<AttendanceRecord> = readableDatabase.rawQuery(
        "SELECT name, sr_code, ts, rssi, device_id, status FROM attendance WHERE session_id = ? ORDER BY ts", arrayOf(sessionId.toString())
    ).use { c ->
        buildList { while (c.moveToNext()) add(AttendanceRecord(c.getString(0), c.getString(1), c.getLong(2), c.getInt(3), c.getString(4) ?: "", c.getString(5))) }
    }

    fun absentOf(sessionId: Long, courseId: Long): List<Pair<String, String>> = readableDatabase.rawQuery(
        "SELECT r.sr_code, r.name FROM roster r WHERE r.course_id = ? AND r.sr_code NOT IN (SELECT sr_code FROM attendance WHERE session_id = ?) ORDER BY r.name",
        arrayOf(courseId.toString(), sessionId.toString())
    ).use { c -> buildList { while (c.moveToNext()) add(c.getString(0) to c.getString(1)) } }

    fun sessions(courseId: Long = 0, limit: Int = 200): List<SessionRow> {
        val where = if (courseId == 0L) "" else "WHERE s.course_id = $courseId"
        return readableDatabase.rawQuery(
            """SELECT s.id, s.course_id, c.code, c.name, s.session_no, s.started_at,
                 (SELECT COUNT(*) FROM attendance a WHERE a.session_id = s.id AND a.status = 'PRESENT'),
                 (SELECT COUNT(*) FROM attendance a WHERE a.session_id = s.id AND a.status = 'LATE'),
                 (SELECT COUNT(*) FROM roster r WHERE r.course_id = s.course_id)
               FROM session s JOIN course c ON c.id = s.course_id
               $where ORDER BY s.started_at DESC LIMIT $limit""", null
        ).use { c ->
            buildList { while (c.moveToNext()) add(SessionRow(c.getLong(0), c.getLong(1), c.getString(2), c.getString(3), c.getInt(4), c.getLong(5), c.getInt(6), c.getInt(7), c.getInt(8))) }
        }
    }

    fun sessionRow(id: Long): SessionRow? = sessions(0, 1000).firstOrNull { it.id == id }

    // ---------- one phone <-> one SR-code (teacher) ----------

    @Synchronized
    fun verifyAndBind(srCode: String, deviceId: String): Int {
        val db = writableDatabase
        val phoneOfCode = db.rawQuery("SELECT device_id FROM binding WHERE sr_code = ?", arrayOf(srCode))
            .use { if (it.moveToFirst()) it.getString(0) else null }
        val codeOfPhone = db.rawQuery("SELECT sr_code FROM binding WHERE device_id = ?", arrayOf(deviceId))
            .use { if (it.moveToFirst()) it.getString(0) else null }
        return when {
            phoneOfCode == null && codeOfPhone == null -> {
                db.insert("binding", null, ContentValues().apply { put("sr_code", srCode); put("device_id", deviceId) })
                BleConfig.STATUS_OK
            }
            phoneOfCode == deviceId && codeOfPhone == srCode -> BleConfig.STATUS_OK
            phoneOfCode != null && phoneOfCode != deviceId -> BleConfig.STATUS_CODE_OTHER_PHONE
            else -> BleConfig.STATUS_PHONE_OTHER_CODE
        }
    }

    fun bindingCount(): Int = readableDatabase.rawQuery("SELECT COUNT(*) FROM binding", null).use { it.moveToFirst(); it.getInt(0) }

    fun clearBindings() { writableDatabase.delete("binding", null, null) }

    // ---------- security alerts (teacher) ----------

    fun addAlert(message: String) {
        writableDatabase.insert("alert", null, ContentValues().apply { put("ts", System.currentTimeMillis()); put("message", message) })
    }

    fun alerts(limit: Int = 100): List<AlertRow> = readableDatabase.rawQuery(
        "SELECT id, ts, message FROM alert ORDER BY ts DESC LIMIT $limit", null
    ).use { c -> buildList { while (c.moveToNext()) add(AlertRow(c.getLong(0), c.getLong(1), c.getString(2))) } }

    // ---------- the student's own history ----------

    fun addEvent(kind: String, courseCode: String, courseName: String, sessionNo: Int, note: String) {
        writableDatabase.insert("my_event", null, ContentValues().apply {
            put("ts", System.currentTimeMillis()); put("kind", kind); put("course_code", courseCode)
            put("course_name", courseName); put("session_no", sessionNo); put("note", note)
        })
    }

    fun events(limit: Int = 200): List<EventRow> = readableDatabase.rawQuery(
        "SELECT id, ts, kind, course_code, course_name, session_no, note FROM my_event ORDER BY ts DESC LIMIT $limit", null
    ).use { c ->
        buildList { while (c.moveToNext()) add(EventRow(c.getLong(0), c.getLong(1), c.getString(2), c.getString(3) ?: "", c.getString(4) ?: "", c.getInt(5), c.getString(6) ?: "")) }
    }
}
