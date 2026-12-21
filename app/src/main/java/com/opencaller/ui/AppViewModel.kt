package com.opencaller.ui

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.opencaller.app
import com.opencaller.data.AllowedNumber
import com.opencaller.data.BlockRule
import com.opencaller.data.BlockedLogEntry
import com.opencaller.data.CallLogReader
import com.opencaller.data.CallerEntry
import com.opencaller.data.JsonCodec
import com.opencaller.data.Repository
import com.opencaller.util.PhoneNumbers
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class SettingsState(val callerId: Boolean, val spamBlock: Boolean, val silenceUnknown: Boolean)

data class RecentRow(val call: CallLogReader.RecentCall, val entry: CallerEntry?)

sealed interface SearchResult {
    data object Idle : SearchResult
    data object Invalid : SearchResult
    data class Found(val entry: CallerEntry) : SearchResult
    data class NotFound(val number: String) : SearchResult
}

/** State for a number the user tapped (Recents / Search / Block list). */
data class NumberDetail(
    val number: String,
    /** The stored entry (shown even when the user marked it "Not spam", so they can undo). */
    val entry: CallerEntry?,
    val blocked: Boolean,
    val allowed: Boolean,
    val offerAutoBlock: Boolean = false,
    /** User said "Not spam / wrong label": the spam label is ignored on this phone. */
    val notSpam: Boolean = false,
)

class AppViewModel(application: Application) : AndroidViewModel(application) {
    private val repo = application.app.repository
    private val settings = application.app.settings

    private fun <T> Flow<T>.state(initial: T): StateFlow<T> =
        stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), initial)

    val settingsState: StateFlow<SettingsState> = settings.changes()
        .map { SettingsState(settings.callerIdEnabled, settings.spamBlockEnabled, settings.silenceUnknown) }
        .state(SettingsState(settings.callerIdEnabled, settings.spamBlockEnabled, settings.silenceUnknown))

    val blockedToday = repo.blockedToday().state(0)
    val totalNumbers = repo.totalNumbers().state(0)
    val lastUpdated = repo.lastUpdated().state(null)
    val blockRules: StateFlow<List<BlockRule>> = repo.blockRules().state(emptyList())
    val allowed: StateFlow<List<AllowedNumber>> = repo.allowed().state(emptyList())
    val blockedLog: StateFlow<List<BlockedLogEntry>> = repo.blockedLog().state(emptyList())

    private val _recents = MutableStateFlow<List<RecentRow>>(emptyList())
    val recents = _recents.asStateFlow()

    /** Text in the Search box; kept here so other screens can open Search with a number filled in. */
    private val _searchQuery = MutableStateFlow("")
    val searchQuery = _searchQuery.asStateFlow()
    fun setSearchQuery(q: String) { _searchQuery.value = q }

    private val _search = MutableStateFlow<SearchResult>(SearchResult.Idle)
    val search = _search.asStateFlow()

    private val _detail = MutableStateFlow<NumberDetail?>(null)
    val detail = _detail.asStateFlow()

    private val _message = MutableStateFlow<String?>(null)
    val message = _message.asStateFlow()
    fun messageShown() { _message.value = null }

    fun setCallerId(v: Boolean) { settings.callerIdEnabled = v }
    fun setSpamBlock(v: Boolean) { settings.spamBlockEnabled = v }
    fun setSilenceUnknown(v: Boolean) { settings.silenceUnknown = v }

    fun loadRecents() = viewModelScope.launch {
        _recents.value = withContext(Dispatchers.IO) {
            val calls = CallLogReader.recent(getApplication())
            val cache = HashMap<String, CallerEntry?>()
            calls.map { c -> RecentRow(c, cache.getOrPut(c.number) { if (c.number.isEmpty()) null else repo.lookup(c.number) }) }
        }
    }

    fun search(query: String) = viewModelScope.launch {
        _searchQuery.value = query
        val number = PhoneNumbers.searchKey(query)
        _search.value = when {
            query.isBlank() -> SearchResult.Idle
            number == null -> SearchResult.Invalid
            else -> repo.lookup(number)?.let { SearchResult.Found(it) } ?: SearchResult.NotFound(number)
        }
    }

    fun openDetail(raw: String) = viewModelScope.launch {
        val number = PhoneNumbers.normalize(raw)
        if (number.isEmpty()) { _message.value = "Private number: nothing to look up"; return@launch }
        refreshDetail(number)
    }

    private suspend fun refreshDetail(number: String, offerAutoBlock: Boolean = false) {
        _detail.value = NumberDetail(
            number, repo.lookupStored(number), repo.isNumberBlocked(number), repo.isAllowed(number), offerAutoBlock,
            notSpam = repo.isMarkedNotSpam(number),
        )
    }

    fun closeDetail() { _detail.value = null }

    fun report(number: String, category: String) = viewModelScope.launch {
        val outcome = repo.reportSpam(number, category)
        refreshDetail(number, outcome.offerAutoBlock)
        _message.value = "Reported. This number now has ${outcome.entry.reportsCount} report(s) on this phone."
        afterChange()
    }

    fun block(number: String) = viewModelScope.launch {
        repo.blockNumber(number); refreshDetail(number); _message.value = "Blocked"; afterChange()
    }

    fun unblock(number: String) = viewModelScope.launch {
        repo.unblockNumber(number); if (_detail.value?.number == number) refreshDetail(number); _message.value = "Unblocked"
    }

    fun allow(number: String) = viewModelScope.launch {
        repo.allowNumber(number); refreshDetail(number); _message.value = "Allowed: never flagged or blocked"
    }

    fun markNotSpam(number: String) = viewModelScope.launch {
        repo.markNotSpam(number); refreshDetail(number)
        _message.value = "Marked not spam on this phone. The shared label is ignored here."
        afterChange()
    }

    fun undoNotSpam(number: String) = viewModelScope.launch {
        repo.undoNotSpam(number); refreshDetail(number); _message.value = "Label shown again"; afterChange()
    }

    fun removeAllowed(number: String) = viewModelScope.launch { repo.removeAllowed(number) }

    fun setCategoryBlocked(category: String, blocked: Boolean) = viewModelScope.launch {
        repo.setCategoryBlocked(category, blocked)
    }

    fun clearBlockedLog() = viewModelScope.launch { repo.clearBlockedLog() }

    fun exportTo(uri: Uri) = viewModelScope.launch {
        try {
            val json = repo.exportJson()
            withContext(Dispatchers.IO) {
                getApplication<Application>().contentResolver.openOutputStream(uri, "wt")?.use {
                    it.write(json.toByteArray())
                } ?: error("Could not open file")
            }
            _message.value = "Exported"
        } catch (e: Exception) {
            _message.value = "Export failed: ${e.message}"
        }
    }

    /** Import waiting for the user's "Import" tap. Nothing is written before that. */
    private val _importPreview = MutableStateFlow<Repository.ImportPreview?>(null)
    val importPreview = _importPreview.asStateFlow()

    fun importFrom(uri: Uri) = viewModelScope.launch {
        try {
            val json = withContext(Dispatchers.IO) {
                val stream = getApplication<Application>().contentResolver.openInputStream(uri)
                    ?: throw JsonCodec.ImportException("Could not open the file")
                stream.use { JsonCodec.readLimited(it) }
            }
            val p = repo.previewImport(json)
            if (p.isEmpty) _message.value = "Nothing to import in this file" +
                if (p.backup.skipped > 0) " (${p.backup.skipped} invalid rows skipped)" else ""
            else _importPreview.value = p
        } catch (e: JsonCodec.ImportException) {
            _message.value = "Import failed: ${e.message}"
        } catch (e: Exception) {
            // Do not echo exception text: it may contain file content.
            _message.value = "Import failed: the file could not be read"
        }
    }

    fun confirmImport() = viewModelScope.launch {
        val p = _importPreview.value ?: return@launch
        _importPreview.value = null
        val s = repo.applyImport(p)
        _message.value = "Imported ${s.numbers} numbers, ${s.blocks} block rules, ${s.allowed} allowed" +
            if (s.skipped > 0) " (${s.skipped} skipped)" else ""
        afterChange()
    }

    fun cancelImport() { _importPreview.value = null }

    private fun afterChange() {
        if (_recents.value.isNotEmpty()) loadRecents()
        (_search.value as? SearchResult.Found)?.let { search(it.entry.number) }
        (_search.value as? SearchResult.NotFound)?.let { search(it.number) }
    }
}

