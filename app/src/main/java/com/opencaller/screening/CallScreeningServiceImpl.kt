package com.opencaller.screening

import android.os.Build
import android.telecom.Call
import android.telecom.CallScreeningService
import android.util.Log
import com.opencaller.app
import com.opencaller.data.CallLogReader
import com.opencaller.util.PhoneNumbers
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

/**
 * Called by Android for each incoming call once OpenCaller holds the call-screening role.
 * Everything is a local Room lookup by primary key (typically a few ms); no network is involved.
 */
class CallScreeningServiceImpl : CallScreeningService() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onScreenCall(details: Call.Details) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q &&
            details.callDirection != Call.Details.DIRECTION_INCOMING
        ) {
            respondToCall(details, CallResponse.Builder().build())
            return
        }
        val raw = details.handle?.schemeSpecificPart
        val number = PhoneNumbers.normalize(raw)
        scope.launch {
            val started = System.nanoTime()
            val decision = try {
                decide(number)
            } catch (t: Throwable) {
                Log.w(TAG, "lookup failed, letting call through", t)
                ScreeningDecision.ALLOW
            }
            respondToCall(details, buildResponse(decision))
            Log.d(TAG, "screened in ${(System.nanoTime() - started) / 1_000_000} ms")
            val repo = app.repository
            decision.logReason?.let { repo.logBlocked(number, it) }
            when (decision.notice) {
                Notice.SPAM -> repo.lookup(number)?.let { SpamNotifier.showSpam(this@CallScreeningServiceImpl, it) }
                Notice.TRUSTED -> repo.lookup(number)?.let { SpamNotifier.showTrusted(this@CallScreeningServiceImpl, it) }
                Notice.NONE -> Unit
            }
        }
    }

    private suspend fun decide(number: String): ScreeningDecision {
        val repo = app.repository
        val settings = app.settings
        val entry = if (number.isEmpty()) null else repo.lookup(number)
        val input = ScreeningInput(
            number = number,
            entry = entry,
            allowed = number.isNotEmpty() && repo.isAllowed(number),
            numberBlocked = number.isNotEmpty() && repo.isNumberBlocked(number),
            blockedCategories = repo.blockedCategories(),
            callerIdEnabled = settings.callerIdEnabled,
            spamBlockEnabled = settings.spamBlockEnabled,
            silenceUnknown = settings.silenceUnknown,
            // Only consult the call log when it can change the outcome.
            knownFromCallLog = settings.silenceUnknown && number.isNotEmpty() &&
                CallLogReader.hasTalkedTo(this, number),
        )
        return ScreeningPolicy.decide(input)
    }

    private fun buildResponse(d: ScreeningDecision): CallResponse {
        val b = CallResponse.Builder()
        if (d.reject) {
            b.setDisallowCall(true)
                .setRejectCall(true)
                .setSkipCallLog(false)
                .setSkipNotification(true)
        } else if (d.silence && Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            b.setSilenceCall(true)
        }
        return b.build()
    }

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }

    companion object { private const val TAG = "OpenCaller" }
}
