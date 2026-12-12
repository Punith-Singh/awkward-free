package com.punith.awkwardfree.util

import kotlinx.coroutines.CancellationException
import java.util.logging.Logger

private val diagnostics = Logger.getLogger("AwkwardFree")

/** Use only constant operation names; never log record values, exception messages, or causes. */
internal fun reportFailure(
    operation: String,
    failure: Throwable,
) {
    if (failure is CancellationException || failure is Error) throw failure
    diagnostics.warning("$operation failed (${failure.javaClass.simpleName})")
}
