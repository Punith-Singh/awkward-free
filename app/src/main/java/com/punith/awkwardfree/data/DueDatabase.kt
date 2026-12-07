package com.punith.awkwardfree.data

import android.content.Context
import androidx.room.*
import com.punith.awkwardfree.model.Due
import java.math.BigDecimal
import java.time.LocalDate

@Entity(tableName = "dues", primaryKeys = ["owner", "id"],
    indices = [Index(value = ["owner", "dueEpochDay"]), Index(value = ["owner", "splitGroupId"])])
internal data class DueRow(
    val owner: String,
    val id: String,
    val position: Int,
    val name: String,
    val amountPaise: Long,
    val reason: String,
    val dueEpochDay: Long,
    val phone: String,
    val settled: Boolean,
    val lastNudged: Long,
    val paidPaise: Long,
    val owedByMe: Boolean,
    val nudgeHistory: String,
    val repeatMonthly: Boolean,
    val recurrenceEpochDay: Long?,
    val splitGroupId: String
) {
    fun toDue() = Due(
        id = id, name = name, amount = BigDecimal.valueOf(amountPaise, 2).toPlainString(),
        reason = reason, date = LocalDate.ofEpochDay(dueEpochDay).toString(), phone = phone,
        settled = settled, lastNudged = lastNudged,
        paidAmount = BigDecimal.valueOf(paidPaise, 2).toPlainString(), owedByMe = owedByMe,
        nudgeHistory = nudgeHistory.split(',').filter { it.isNotEmpty() }.map { it.toLong() },
        repeatMonthly = repeatMonthly,
        recurrenceThrough = recurrenceEpochDay?.let { LocalDate.ofEpochDay(it).toString() }.orEmpty(),
        splitGroupId = splitGroupId
    )

    companion object {
        fun from(owner: String, position: Int, due: Due) = DueRow(
            owner = owner, id = due.id, position = position, name = due.name,
            amountPaise = due.amount.toBigDecimal().movePointRight(2).longValueExact(),
            reason = due.reason, dueEpochDay = LocalDate.parse(due.date).toEpochDay(),
            phone = due.phone, settled = due.settled, lastNudged = due.lastNudged,
            paidPaise = due.paidAmount.toBigDecimal().movePointRight(2).longValueExact(),
            owedByMe = due.owedByMe, nudgeHistory = due.nudgeHistory.joinToString(","),
            repeatMonthly = due.repeatMonthly,
            recurrenceEpochDay = due.recurrenceThrough.takeIf { it.isNotEmpty() }?.let { LocalDate.parse(it).toEpochDay() },
            splitGroupId = due.splitGroupId
        )
    }
}

@Entity(tableName = "imported_owners")
internal data class ImportedOwner(@PrimaryKey val owner: String)

@Dao
internal interface DueDao {
    @Query("SELECT * FROM dues WHERE owner = :owner ORDER BY position")
    fun read(owner: String): List<DueRow>

    @Query("SELECT COUNT(*) FROM imported_owners WHERE owner = :owner")
    fun imported(owner: String): Int

    @Insert(onConflict = OnConflictStrategy.ABORT)
    fun insert(rows: List<DueRow>)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    fun markImported(owner: ImportedOwner)

    @Query("DELETE FROM dues WHERE owner = :owner")
    fun delete(owner: String)

    @Transaction
    fun importOnce(owner: String, rows: List<DueRow>) {
        if (imported(owner) == 0) {
            insert(rows)
            markImported(ImportedOwner(owner))
        }
    }

    @Transaction
    fun replace(owner: String, rows: List<DueRow>) {
        delete(owner)
        insert(rows)
        markImported(ImportedOwner(owner))
    }
}

@Database(entities = [DueRow::class, ImportedOwner::class], version = 1, exportSchema = false)
internal abstract class DueDatabase : RoomDatabase() {
    abstract fun dues(): DueDao

    companion object {
        @Volatile private var instance: DueDatabase? = null
        fun get(context: Context): DueDatabase = instance ?: synchronized(this) {
            instance ?: Room.databaseBuilder(context.applicationContext, DueDatabase::class.java, "awkward-dues.db")
                .build().also { instance = it }
        }
    }
}
