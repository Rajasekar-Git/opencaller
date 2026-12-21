package com.opencaller.screening

import com.opencaller.data.CallerEntry
import com.opencaller.data.Categories

/** Everything the screening decision depends on, gathered before deciding. */
data class ScreeningInput(
    val number: String,
    val entry: CallerEntry?,
    val allowed: Boolean,
    val numberBlocked: Boolean,
    val blockedCategories: Set<String>,
    val callerIdEnabled: Boolean,
    val spamBlockEnabled: Boolean,
    val silenceUnknown: Boolean,
    /** True when the call log shows you called / answered this number before. */
    val knownFromCallLog: Boolean,
)

enum class Notice { NONE, SPAM, TRUSTED }

data class ScreeningDecision(
    val reject: Boolean = false,
    val silence: Boolean = false,
    val notice: Notice = Notice.NONE,
    /** Non-null when the call goes in the Blocked Log. */
    val logReason: String? = null,
) {
    companion object {
        val ALLOW = ScreeningDecision()
    }
}

/** Pure decision logic for CallScreeningServiceImpl. */
object ScreeningPolicy {

    fun decide(i: ScreeningInput): ScreeningDecision {
        val entry = i.entry
        val trustedNotice = if (i.callerIdEnabled && entry != null && Categories.isTrusted(entry.category))
            Notice.TRUSTED else Notice.NONE

        if (i.number.isEmpty()) {
            // Private / withheld number: nothing to look up.
            return if (i.silenceUnknown) ScreeningDecision(silence = true, logReason = REASON_SILENCED)
            else ScreeningDecision.ALLOW
        }
        if (i.allowed) return ScreeningDecision(notice = trustedNotice)

        if (i.spamBlockEnabled) {
            if (i.numberBlocked) return ScreeningDecision(reject = true, logReason = REASON_NUMBER)
            if (entry != null && entry.category in i.blockedCategories) {
                return ScreeningDecision(reject = true, logReason = "$REASON_CATEGORY_PREFIX${entry.category}")
            }
        }

        val spam = entry != null && Categories.isSpam(entry.category)
        val unknown = (entry == null || spam) && !i.knownFromCallLog
        val silence = i.silenceUnknown && unknown
        val notice = when {
            spam && i.callerIdEnabled -> Notice.SPAM
            else -> trustedNotice
        }
        return ScreeningDecision(silence = silence, notice = notice, logReason = if (silence) REASON_SILENCED else null)
    }

    const val REASON_NUMBER = "number"
    const val REASON_CATEGORY_PREFIX = "category:"
    const val REASON_SILENCED = "silenced_unknown"
}
