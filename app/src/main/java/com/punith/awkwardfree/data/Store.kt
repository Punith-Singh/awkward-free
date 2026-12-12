package com.punith.awkwardfree.data

import android.content.Context
import com.punith.awkwardfree.model.Due
import com.punith.awkwardfree.util.reportFailure
import com.punith.awkwardfree.widget.updateBalanceWidgets
import org.json.JSONArray
import org.json.JSONObject
import java.math.BigDecimal
import java.time.LocalDate

internal data class Backup(
    val dues: List<Due>,
    val upi: String,
    val displayName: String,
)

internal class Store(
    context: Context,
    userId: String? = null,
) {
    private val appContext = context.applicationContext
    private val prefsName = if (userId == null) "awkward_free" else "awkward_free_user_$userId"
    private val prefs = context.getSharedPreferences(prefsName, 0)
    private val mirror = AutoBackupMirror(appContext)
    private val dao by lazy { DueDatabase.get(appContext).dues() }
    private val ownerKey = userId.orEmpty()
    private val storageLock = storageLocks.computeIfAbsent(ownerKey) { Any() }

    private companion object {
        val storageLocks = java.util.concurrent.ConcurrentHashMap<String, Any>()
    }

    @Volatile
    var automaticSnapshotHealthy: Boolean = true
        private set

    init {
        synchronized(storageLock) {
            mirror.restoreIfAbsent(prefsName, prefs, ::parseBackup)
            if (dao.imported(ownerKey) != 0) {
                // Never publish an older compatibility mirror after a crash between
                // the Room transaction and preference write.
                val raw = prefs.getString("dues", "[]") ?: "[]"
                val valid =
                    try {
                        parseDues(JSONArray(raw))
                        true
                    } catch (failure: Exception) {
                        reportFailure("Validate legacy records", failure)
                        false
                    }
                if (!valid) keepUnreadable(raw)
                snapshotForBackup()
            } else if (prefs.all.isNotEmpty()) {
                automaticSnapshotHealthy = mirror.snapshot(prefsName, prefs, ::parseBackup)
            }
            val migrated = java.io.File(appContext.noBackupFilesDir, "app_backup_migrated")
            if (!migrated.exists() && mirror.snapshotExistingAccounts(::parseBackup)) {
                try {
                    migrated.writeText("1")
                } catch (failure: java.io.IOException) {
                    reportFailure("Write backup migration marker", failure)
                }
            }
        }
    }

    private fun snapshotForBackup() = synchronized(storageLock) {
        // Room is authoritative. Rebuild the compatibility copy before each snapshot
        // so a previous failed preference write cannot publish stale payment data.
        if (dao.imported(ownerKey) != 0) {
            val records = dao.read(ownerKey).map { it.toDue() }
            val saved = prefs.edit().putString("dues", encodeDues(records).toString()).commit()
            if (!saved) {
                automaticSnapshotHealthy = false
                return@synchronized
            }
        }
        automaticSnapshotHealthy = mirror.snapshot(prefsName, prefs, ::parseBackup)
    }

    private fun saveMirroredSetting(edit: android.content.SharedPreferences.Editor.() -> Unit) {
        synchronized(storageLock) {
            val saved = prefs.edit().apply(edit).commit()
            if (saved) snapshotForBackup() else automaticSnapshotHealthy = false
        }
    }

    var upi: String
        get() = prefs.getString("upi", "") ?: ""
        set(value) { saveMirroredSetting { putString("upi", value) } }
    var displayName: String
        get() = prefs.getString("display_name", "") ?: ""
        set(value) { saveMirroredSetting { putString("display_name", value) } }
    var remindersEnabled: Boolean
        get() = prefs.getBoolean("reminders_enabled", false)
        set(value) { saveMirroredSetting { putBoolean("reminders_enabled", value) } }
    var quietHoursEnabled: Boolean
        get() = prefs.getBoolean("quiet_hours", true)
        set(value) { saveMirroredSetting { putBoolean("quiet_hours", value) } }
    var reminderHour: Int
        get() = prefs.getInt("reminder_hour", 9).coerceIn(8, 21)
        set(value) { prefs.edit().putInt("reminder_hour", value.coerceIn(8, 21)).apply() }
    var reminderLeadDays: Int
        get() = prefs.getInt("reminder_lead_days", 1).coerceIn(0, 7)
        set(value) { prefs.edit().putInt("reminder_lead_days", value.coerceIn(0, 7)).apply() }
    var remindPayables: Boolean
        get() = prefs.getBoolean("remind_payables", true)
        set(value) { prefs.edit().putBoolean("remind_payables", value).apply() }
    var remindReceivables: Boolean
        get() = prefs.getBoolean("remind_receivables", true)
        set(value) { prefs.edit().putBoolean("remind_receivables", value).apply() }
    private fun readLegacy(): List<Due> {
        val raw = prefs.getString("dues", "[]") ?: "[]"
        val array = try { JSONArray(raw) } catch (failure: Exception) { reportFailure("Parse legacy records", failure); keepUnreadable(raw); return emptyList() }
        val readable = ArrayList<Due>(array.length())
        var skipped = false
        for (i in 0 until array.length()) {
            try { readable += parseDues(JSONArray().put(array.get(i))).single() }
            catch (failure: Exception) { reportFailure("Parse legacy record", failure); skipped = true }
        }
        if (skipped) keepUnreadable(raw)
        return readable
    }
    private fun ensureImported() {
        if (dao.imported(ownerKey) != 0) return
        val legacy = readLegacy()
        if (legacy.map { it.id }.distinct().size != legacy.size) {
            keepUnreadable(prefs.getString("dues", "[]") ?: "[]")
        }
        val rows = legacy.distinctBy { it.id }.mapIndexed { index, due -> DueRow.from(ownerKey, index, due) }
        dao.importOnce(ownerKey, rows)
    }
    fun read(): List<Due> = synchronized(storageLock) {
        ensureImported()
        dao.read(ownerKey).map { it.toDue() }
    }
    fun hasUnreadableRecords(): Boolean = prefs.contains("dues_unreadable")
    fun unreadableRaw(): String? = prefs.getString("dues_unreadable", null)
    private fun keepUnreadable(raw: String) {
        if (!prefs.contains("dues_unreadable")) prefs.edit().putString("dues_unreadable", raw).commit()
    }
    fun write(dues: List<Due>) = synchronized(storageLock) {
        ensureImported()
        val rows = dues.mapIndexed { index, due -> DueRow.from(ownerKey, index, due) }
        val json = encodeDues(dues).toString()
        dao.replace(ownerKey, rows)
        // Keep a compatibility mirror for existing encrypted Android backups.
        val mirrored = prefs.edit().putString("dues", json).commit()
        if (mirrored) snapshotForBackup() else automaticSnapshotHealthy = false
        updateBalanceWidgets(appContext)
    }
    fun exportBackup(): String = synchronized(storageLock) {
        JSONObject().put("version", 5).put("dues", encodeDues(read()))
            .put("upi", upi).put("displayName", displayName).toString(2)
    }
    fun parseBackup(text: String): Backup {
        require(text.length <= 2_000_000) { "Backup file is too large." }
        val json = JSONObject(text)
        require(json.getInt("version") in 1..5) { "This backup version isn't supported." }
        val entries = json.getJSONArray("dues")
        require(entries.length() <= 10000) { "Too many records." }
        val items = parseDues(entries)
        require(items.map { it.id }.toSet().size == items.size) { "Duplicate records in backup." }
        val restoredUpi = json.getString("upi")
        val restoredName = json.getString("displayName")
        require(restoredUpi.length <= 200 && restoredName.length <= 200) { "Invalid settings." }
        return Backup(items, restoredUpi, restoredName)
    }
    fun restore(backup: Backup): Boolean = synchronized(storageLock) {
        ensureImported()
        val rows = backup.dues.mapIndexed { index, due -> DueRow.from(ownerKey, index, due) }
        val json = encodeDues(backup.dues).toString()
        dao.replace(ownerKey, rows)
        val saved = prefs.edit().putString("dues", json)
            .putString("upi", backup.upi).putString("display_name", backup.displayName).commit()
        if (saved) { snapshotForBackup(); updateBalanceWidgets(appContext) }
        else automaticSnapshotHealthy = false
        saved
    }
    private fun encodeDues(dues: List<Due>): JSONArray = JSONArray().also { array -> dues.forEach { d ->
        array.put(JSONObject().put("id", d.id).put("name", d.name).put("amount", d.amount).put("reason", d.reason)
            .put("date", d.date).put("phone", d.phone).put("settled", d.settled).put("lastNudged", d.lastNudged).put("paidAmount", d.paidAmount).put("owedByMe", d.owedByMe).put("nudgeHistory", JSONArray(d.nudgeHistory)).put("repeatMonthly", d.repeatMonthly).put("recurrenceThrough", d.recurrenceThrough).put("splitGroupId", d.splitGroupId))
    } }
    private fun parseDues(data: JSONArray): List<Due> = (0 until data.length()).map { i -> data.getJSONObject(i).let { o ->
        val amount = o.getString("amount").toBigDecimal(); val paid = o.optString("paidAmount", "0.00").toBigDecimal()
        require(amount > BigDecimal.ZERO && amount.scale() <= 2 && amount <= BigDecimal("10000000") && paid >= BigDecimal.ZERO && paid.scale() <= 2 && paid <= amount) { "Invalid amount." }
        val id = o.getString("id"); val name = o.getString("name"); val reason = o.getString("reason"); val date = o.getString("date"); val phone = o.optString("phone")
        require(id.isNotBlank() && name.isNotBlank() && reason.isNotBlank() && id.length <= 200 && name.length <= 500 && reason.length <= 1000 && phone.length <= 15) { "Invalid due." }
        LocalDate.parse(date)
        val historyJson = o.optJSONArray("nudgeHistory") ?: JSONArray()
        require(historyJson.length() <= 100) { "Too much reminder history." }
        val history = (0 until historyJson.length()).map { historyJson.getLong(it).also { timestamp -> require(timestamp > 0) } }
        val recurrenceThrough = o.optString("recurrenceThrough", "")
        if (recurrenceThrough.isNotEmpty()) require(!LocalDate.parse(recurrenceThrough).isBefore(LocalDate.parse(date))) { "Invalid recurring cursor." }
        val splitGroupId = o.optString("splitGroupId", "")
        require(splitGroupId.length <= 200) { "Invalid split group." }
        Due(
            id = id, name = name, amount = amount.toPlainString(), reason = reason,
            date = date, phone = phone, settled = o.optBoolean("settled"),
            lastNudged = o.optLong("lastNudged"), paidAmount = paid.toPlainString(),
            owedByMe = o.optBoolean("owedByMe", false), nudgeHistory = history,
            repeatMonthly = o.optBoolean("repeatMonthly", false),
            recurrenceThrough = recurrenceThrough, splitGroupId = splitGroupId
        )
    } }
}

/** A local data-source choice, not a login. Never merge or delete previous account records. */
internal fun localDataOwner(context: Context): String? =
    context.getSharedPreferences("local_data_selection", Context.MODE_PRIVATE).getString("owner", null)?.ifEmpty { null }

internal fun localDataSelected(context: Context): Boolean =
    context.getSharedPreferences("local_data_selection", Context.MODE_PRIVATE).contains("owner")

internal fun chooseLocalData(context: Context, owner: String?): Boolean =
    context.getSharedPreferences("local_data_selection", Context.MODE_PRIVATE)
        .edit().putString("owner", owner.orEmpty()).commit()

internal fun reminderHourFor(context: Context, owner: String?): Int {
    val name = if (owner == null) "awkward_free" else "awkward_free_user_$owner"
    return context.getSharedPreferences(name, Context.MODE_PRIVATE).getInt("reminder_hour", 9).coerceIn(8, 21)
}

internal fun previousLocalOwners(context: Context): List<String> =
    java.io.File(context.applicationInfo.dataDir, "shared_prefs").listFiles()
        ?.filter { it.isFile && it.name.startsWith("awkward_free_user_") && it.name.endsWith(".xml") }
        ?.map { it.name.removePrefix("awkward_free_user_").removeSuffix(".xml") }
        ?.filter { it.isNotBlank() }?.distinct()?.sorted().orEmpty()
