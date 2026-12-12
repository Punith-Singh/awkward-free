package com.punith.awkwardfree.util

import java.math.BigDecimal
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeParseException
import java.util.Date
import java.util.Locale

private val dueDateFormatter = DateTimeFormatter.ofPattern("d MMM yyyy", Locale.ENGLISH)

internal fun parseDueDateOrNull(date: String): LocalDate? =
    try {
        LocalDate.parse(date)
    } catch (_: DateTimeParseException) {
        null
    }

internal fun money(amount: String): String =
    "₹" + try {
        NumberFormat.getNumberInstance(Locale("en", "IN"))
            .apply {
                maximumFractionDigits = 2
                minimumFractionDigits = 0
            }.format(BigDecimal(amount))
    } catch (failure: NumberFormatException) {
        reportFailure("Format amount", failure)
        amount
    }

internal fun dateLabel(date: String): String =
    try {
        LocalDate.parse(date).format(dueDateFormatter)
    } catch (failure: DateTimeParseException) {
        reportFailure("Format due date", failure)
        date
    }

internal fun nudgeLabel(time: Long): String =
    if (time == 0L) {
        "Not nudged yet"
    } else {
        "Opened " + SimpleDateFormat("d MMM, h:mm a", Locale.getDefault()).format(Date(time))
    }
