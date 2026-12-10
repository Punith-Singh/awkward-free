package com.punith.awkwardfree.model

import java.time.LocalDate
import java.util.UUID

/** Stable per-draft IDs make retrying an uncertain create safe without banning legitimate equal expenses. */
internal fun splitEntryId(groupId: String, index: Int): String =
    UUID.nameUUIDFromBytes("$groupId:$index".toByteArray(Charsets.UTF_8)).toString()

internal sealed interface FormSavePlan {
    data class Write(val records: List<Due>) : FormSavePlan
    data object AlreadySaved : FormSavePlan
    data object Conflict : FormSavePlan
}

internal fun planFormSave(
    records: List<Due>,
    entries: List<Due>,
    editing: Boolean,
    today: LocalDate,
): FormSavePlan {
    if (entries.isEmpty() || entries.map { it.id }.distinct().size != entries.size) return FormSavePlan.Conflict
    val existing = records.associateBy { it.id }
    if (editing) {
        val entry = entries.singleOrNull() ?: return FormSavePlan.Conflict
        val previous = existing[entry.id] ?: return FormSavePlan.Conflict
        // A form may edit details, but must not overwrite payment or reminder history.
        val edited = entry.copy(
            paidAmount = previous.paidAmount,
            settled = previous.settled,
            lastNudged = previous.lastNudged,
            nudgeHistory = previous.nudgeHistory,
            splitGroupId = previous.splitGroupId,
        )
        if (edited.totalValue < previous.paidValue) return FormSavePlan.Conflict
        return FormSavePlan.Write(materializeMonthly(records.map { if (it.id == edited.id) edited else it }, today))
    }
    if (entries.any { existing.containsKey(it.id) }) {
        // Recurring entries may be materialized by storage. Compare their normalized form.
        val normalized = materializeMonthly(entries, today)
        val same = normalized.all { existing[it.id] == it }
        return if (same) FormSavePlan.AlreadySaved else FormSavePlan.Conflict
    }
    return FormSavePlan.Write(materializeMonthly(entries + records, today))
}

internal data class TabFormSnapshot(
    val name: String,
    val amount: String,
    val reason: String,
    val date: String,
    val phone: String,
    val owedByMe: Boolean,
    val repeatMonthly: Boolean,
)

internal data class SplitFormSnapshot(
    val amount: String,
    val reason: String,
    val date: String,
    val mode: String,
    val includeMe: Boolean,
    val myShare: String,
    val paidByMe: Boolean,
    val payerIndex: Int,
    val people: List<Triple<String, String, String>>,
)
