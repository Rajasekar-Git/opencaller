package com.opencaller.ui

import android.provider.CallLog
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.CallMade
import androidx.compose.material.icons.automirrored.filled.CallMissed
import androidx.compose.material.icons.automirrored.filled.CallReceived
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.opencaller.BuildConfig
import com.opencaller.data.BlockRule
import com.opencaller.data.Categories
import com.opencaller.data.CallerEntry
import com.opencaller.screening.ScreeningPolicy
import com.opencaller.util.Labels
import com.opencaller.util.PhoneNumbers
import java.text.DateFormat
import java.util.Date

private fun fmt(time: Long) = DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT).format(Date(time))

@Composable
private fun SectionTitle(text: String) =
    Text(text, style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(16.dp, 16.dp, 16.dp, 4.dp))

@Composable
fun EntryBadge(entry: CallerEntry?) {
    when {
        entry == null -> Unit
        Categories.isSpam(entry.category) ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.Warning, null, tint = SpamRed, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("Suspected spam - ${Categories.label(entry.category)} - ${Labels.reports(entry.reportsCount)} - ${Labels.origin(entry.source)}",
                    color = SpamRed, style = MaterialTheme.typography.bodySmall)
            }
        else ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.Verified, null, tint = SafeGreen, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("${entry.name} - ${Labels.trustedLabel(entry)}", color = SafeGreen,
                    style = MaterialTheme.typography.bodySmall)
            }
    }
}

// ---------------------------------------------------------------- Home

@Composable
fun HomeScreen(
    vm: AppViewModel,
    modifier: Modifier,
    protectionOn: Boolean,
    notificationsOn: Boolean,
    callLogGranted: Boolean,
    onEnableProtection: () -> Unit,
    onEnableNotifications: () -> Unit,
    onRequestCallLog: () -> Unit,
    onSearch: (String) -> Unit,
    onSeeAllRecents: () -> Unit,
    onCopy: (String) -> Unit,
) {
    val blockedToday by vm.blockedToday.collectAsStateWithLifecycle()
    val settings by vm.settingsState.collectAsStateWithLifecycle()
    val recents by vm.recents.collectAsStateWithLifecycle()
    var query by rememberSaveable { mutableStateOf("") }
    LaunchedEffect(callLogGranted) { if (callLogGranted) vm.loadRecents() }

    LazyColumn(modifier.fillMaxSize()) {
        item {
            val on = protectionOn && settings.callerId
            Card(
                Modifier.fillMaxWidth().padding(16.dp),
                colors = CardDefaults.cardColors(
                    containerColor = if (on) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant,
                ),
            ) {
                Column(Modifier.padding(20.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.Shield, null, tint = if (on) SafeGreen else Color.Gray, modifier = Modifier.size(40.dp))
                        Spacer(Modifier.width(12.dp))
                        Column {
                            Text("Protection ${if (on) "ON" else "OFF"}", style = MaterialTheme.typography.headlineSmall,
                                fontWeight = FontWeight.Bold)
                            Text("$blockedToday spam blocked today", style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                    if (!protectionOn) {
                        Spacer(Modifier.height(12.dp))
                        Button(onClick = onEnableProtection) { Text("Turn on protection") }
                    } else if (!settings.callerId) {
                        Spacer(Modifier.height(8.dp))
                        Text("Caller ID is switched off in Settings.", style = MaterialTheme.typography.bodySmall)
                    }
                    if (protectionOn && !notificationsOn) {
                        Spacer(Modifier.height(8.dp))
                        OutlinedButton(onClick = onEnableNotifications) { Text("Allow notifications for caller name") }
                    }
                    Spacer(Modifier.height(8.dp))
                    Text("100% offline. No account, no ads, nothing uploaded.", style = MaterialTheme.typography.bodySmall)
                }
            }
        }
        item {
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                singleLine = true,
                leadingIcon = { Icon(Icons.Filled.Search, null) },
                placeholder = { Text("Search a number") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone, imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { onSearch(query) }),
            )
        }
        item {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                SectionTitle("Recent calls")
                Spacer(Modifier.weight(1f))
                if (callLogGranted) TextButton(onClick = onSeeAllRecents) { Text("See all") }
            }
        }
        if (!callLogGranted) {
            item {
                Column(Modifier.padding(16.dp)) {
                    Text("Allow call log access to see recent calls with caller names. Read on your phone only.")
                    TextButton(onClick = onRequestCallLog) { Text("Allow") }
                }
            }
        } else {
            items(recents.take(5)) { RecentRowItem(it, vm, onCopy) }
        }
    }
}

@Composable
private fun RecentRowItem(row: RecentRow, vm: AppViewModel, onCopy: (String) -> Unit) {
    val icon = when (row.call.type) {
        CallLog.Calls.OUTGOING_TYPE -> Icons.AutoMirrored.Filled.CallMade
        CallLog.Calls.MISSED_TYPE -> Icons.AutoMirrored.Filled.CallMissed
        CallLog.Calls.BLOCKED_TYPE, CallLog.Calls.REJECTED_TYPE -> Icons.Filled.Block
        else -> Icons.AutoMirrored.Filled.CallReceived
    }
    val number = row.call.number
    ListItem(
        // Tap: actions sheet. Long-press: copy straight away.
        modifier = Modifier.combinedClickable(
            onClick = { vm.openDetail(number.ifEmpty { row.call.rawNumber }) },
            onLongClick = { if (number.isNotEmpty()) onCopy(number) },
            onLongClickLabel = "Copy number",
        ),
        leadingContent = { Icon(icon, null) },
        headlineContent = { Text(if (row.call.number.isEmpty()) "Private number" else PhoneNumbers.pretty(row.call.number)) },
        supportingContent = {
            Column {
                EntryBadge(row.entry)
                Text(fmt(row.call.date), style = MaterialTheme.typography.bodySmall)
            }
        },
    )
}

// ---------------------------------------------------------------- Recents

@Composable
fun RecentsScreen(vm: AppViewModel, modifier: Modifier, granted: Boolean, onRequest: () -> Unit, onCopy: (String) -> Unit) {
    val recents by vm.recents.collectAsStateWithLifecycle()
    LaunchedEffect(granted) { if (granted) vm.loadRecents() }
    if (!granted) {
        Column(modifier.padding(24.dp)) {
            Text("Recent calls", style = MaterialTheme.typography.headlineSmall)
            Spacer(Modifier.height(8.dp))
            Text("OpenCaller needs call log access to list your recent calls. The call log is read on your phone only and never uploaded.")
            Spacer(Modifier.height(12.dp))
            Button(onClick = onRequest) { Text("Allow call log access") }
        }
        return
    }
    LazyColumn(modifier.fillMaxSize()) {
        item { SectionTitle("Recent calls - tap for actions, long-press to copy") }
        if (recents.isEmpty()) item { Text("No calls yet.", Modifier.padding(16.dp)) }
        items(recents) { RecentRowItem(it, vm, onCopy) }
    }
}

// ---------------------------------------------------------------- Search

@Composable
fun SearchScreen(vm: AppViewModel, modifier: Modifier) {
    val result by vm.search.collectAsStateWithLifecycle()
    val query by vm.searchQuery.collectAsStateWithLifecycle()
    Column(modifier.fillMaxSize().padding(16.dp)) {
        Text("Search", style = MaterialTheme.typography.headlineSmall)
        Spacer(Modifier.height(8.dp))
        OutlinedTextField(
            value = query,
            onValueChange = vm::setSearchQuery,
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
            label = { Text("Paste or type a number") },
            supportingText = { Text("Spaces, dashes, +91 or a leading 0 are fine") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone, imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(onSearch = { vm.search(query) }),
            trailingIcon = { TextButton(onClick = { vm.search(query) }) { Text("Find") } },
        )
        Spacer(Modifier.height(16.dp))
        when (val r = result) {
            SearchResult.Idle -> Text("Looks only in the database on this phone.", style = MaterialTheme.typography.bodySmall)
            SearchResult.Invalid -> Text("That does not look like a phone number.")
            is SearchResult.NotFound -> Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp)) {
                    Text(PhoneNumbers.pretty(r.number), style = MaterialTheme.typography.titleMedium)
                    Text("Not in local database")
                    TextButton(onClick = { vm.openDetail(r.number) }) { Text("Report or block this number") }
                }
            }
            is SearchResult.Found -> Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp)) {
                    Text(PhoneNumbers.pretty(r.entry.number), style = MaterialTheme.typography.titleMedium)
                    Text(r.entry.name)
                    EntryBadge(r.entry)
                    Text("Source: ${r.entry.source} - updated ${fmt(r.entry.lastUpdated)}", style = MaterialTheme.typography.bodySmall)
                    TextButton(onClick = { vm.openDetail(r.entry.number) }) { Text("Report, block or allow") }
                }
            }
        }
    }
}

// ---------------------------------------------------------------- Block list

@Composable
fun BlockListScreen(vm: AppViewModel, modifier: Modifier, onCopy: (String) -> Unit) {
    val rules by vm.blockRules.collectAsStateWithLifecycle()
    val allowed by vm.allowed.collectAsStateWithLifecycle()
    val log by vm.blockedLog.collectAsStateWithLifecycle()
    val blockedCats = rules.filter { it.type == BlockRule.TYPE_CATEGORY }.map { it.value }.toSet()
    val blockedNums = rules.filter { it.type == BlockRule.TYPE_NUMBER }

    LazyColumn(modifier.fillMaxSize()) {
        item { SectionTitle("Block by category") }
        item {
            Text("Calls from numbers in a blocked category are rejected silently (they still appear in your call log).",
                Modifier.padding(horizontal = 16.dp), style = MaterialTheme.typography.bodySmall)
        }
        items(Categories.reportable) { cat ->
            ListItem(
                headlineContent = { Text(Categories.label(cat)) },
                trailingContent = { Switch(checked = cat in blockedCats, onCheckedChange = { vm.setCategoryBlocked(cat, it) }) },
            )
        }
        item { HorizontalDivider() }
        item { SectionTitle("Blocked numbers (${blockedNums.size})") }
        if (blockedNums.isEmpty()) item { Text("None yet. Block from Recents, Search or a spam notification.", Modifier.padding(16.dp)) }
        items(blockedNums, key = { "n" + it.id }) { r ->
            ListItem(
                modifier = Modifier.clickable { vm.openDetail(r.value) },
                headlineContent = { Text(PhoneNumbers.pretty(r.value)) },
                supportingContent = { Text("Blocked ${fmt(r.createdAt)}") },
                trailingContent = { TextButton(onClick = { vm.unblock(r.value) }) { Text("Unblock") } },
            )
        }
        if (allowed.isNotEmpty()) {
            item { HorizontalDivider() }
            item { SectionTitle("Allowed numbers (${allowed.size})") }
            items(allowed, key = { "a" + it.number }) { a ->
                ListItem(
                    headlineContent = { Text(PhoneNumbers.pretty(a.number)) },
                    trailingContent = { TextButton(onClick = { vm.removeAllowed(a.number) }) { Text("Remove") } },
                )
            }
        }
        item { HorizontalDivider() }
        item {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                SectionTitle("Blocked log")
                Spacer(Modifier.weight(1f))
                if (log.isNotEmpty()) TextButton(onClick = { vm.clearBlockedLog() }) { Text("Clear") }
            }
        }
        if (log.isEmpty()) item { Text("Nothing blocked yet.", Modifier.padding(16.dp)) }
        items(log, key = { "l" + it.id }) { e ->
            val why = when {
                e.reason == ScreeningPolicy.REASON_NUMBER -> "Blocked number"
                e.reason == ScreeningPolicy.REASON_SILENCED -> "Silenced (unknown caller)"
                e.reason.startsWith(ScreeningPolicy.REASON_CATEGORY_PREFIX) ->
                    "Blocked category: " + Categories.label(e.reason.removePrefix(ScreeningPolicy.REASON_CATEGORY_PREFIX))
                else -> e.reason
            }
            ListItem(
                modifier = Modifier.combinedClickable(
                    enabled = e.number.isNotEmpty(),
                    onClick = { vm.openDetail(e.number) },
                    onLongClick = { onCopy(e.number) },
                    onLongClickLabel = "Copy number",
                ),
                headlineContent = { Text(if (e.number.isEmpty()) "Private number" else PhoneNumbers.pretty(e.number)) },
                supportingContent = { Text("$why - ${fmt(e.timestamp)}") },
            )
        }
    }
}

// ---------------------------------------------------------------- Settings

@Composable
fun SettingsScreen(vm: AppViewModel, modifier: Modifier, roleHeld: Boolean, onEnableProtection: () -> Unit) {
    val s by vm.settingsState.collectAsStateWithLifecycle()
    val total by vm.totalNumbers.collectAsStateWithLifecycle()
    val last by vm.lastUpdated.collectAsStateWithLifecycle()
    val exportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) {
        it?.let(vm::exportTo)
    }
    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) {
        it?.let(vm::importFrom)
    }
    val preview by vm.importPreview.collectAsStateWithLifecycle()
    preview?.let { p ->
        AlertDialog(
            onDismissRequest = vm::cancelImport,
            title = { Text("Import this file?") },
            text = {
                Text(
                    "${p.newNumbers} new numbers, ${p.changed} existing numbers would get a new label, " +
                        "${p.blockRules} block rules, ${p.allowed} allowed numbers." +
                        (if (p.keptYours > 0) " ${p.keptYours} numbers you reported yourself are kept as they are." else "") +
                        (if (p.backup.skipped > 0) " ${p.backup.skipped} invalid rows will be skipped." else "") +
                        "\n\nOnly import files from people you trust. ${Labels.DISCLAIMER}",
                )
            },
            confirmButton = { TextButton(onClick = vm::confirmImport) { Text("Import") } },
            dismissButton = { TextButton(onClick = vm::cancelImport) { Text("Cancel") } },
        )
    }

    LazyColumn(modifier.fillMaxSize()) {
        item { SectionTitle("Protection") }
        item {
            ListItem(
                headlineContent = { Text("Call screening role") },
                supportingContent = { Text(if (roleHeld) "OpenCaller is your caller ID & spam app" else "Not set. Needed for caller ID and blocking.") },
                trailingContent = { if (!roleHeld) TextButton(onClick = onEnableProtection) { Text("Set") } },
            )
        }
        item { SettingSwitch("Caller ID", "Show spam / business name while the phone rings", s.callerId, vm::setCallerId) }
        item { SettingSwitch("Spam blocking", "Reject calls from your blocked numbers and categories", s.spamBlock, vm::setSpamBlock) }
        item {
            SettingSwitch(
                "Silence unknown callers",
                "Ring silently (not rejected) for numbers you have never called or answered, and that are not a known business. " +
                    "Uses the call log if you allowed it.",
                s.silenceUnknown, vm::setSilenceUnknown,
            )
        }
        item { HorizontalDivider() }
        item { SectionTitle("Your data") }
        item {
            Column(Modifier.padding(horizontal = 16.dp)) {
                Text("Export or import the database as a JSON file. You pick the file; no storage permission needed.",
                    style = MaterialTheme.typography.bodySmall)
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = { exportLauncher.launch("opencaller-backup.json") }) { Text("Export JSON") }
                    OutlinedButton(onClick = { importLauncher.launch(arrayOf("application/json", "text/plain", "*/*")) }) { Text("Import JSON") }
                }
            }
        }
        item { HorizontalDivider(Modifier.padding(top = 16.dp)) }
        item { SectionTitle("Stats") }
        item { ListItem(headlineContent = { Text("Numbers in local database") }, trailingContent = { Text("$total") }) }
        item { ListItem(headlineContent = { Text("Last updated") }, trailingContent = { Text(last?.let(::fmt) ?: "-") }) }
        item { ListItem(headlineContent = { Text("Version") }, trailingContent = { Text(BuildConfig.VERSION_NAME) }) }
        item {
            Text(
                "OpenCaller is open source (MIT). It has no internet permission: no server, no analytics, " +
                    "and it never uploads your contacts or call log.",
                Modifier.padding(16.dp), style = MaterialTheme.typography.bodySmall,
            )
        }
    }
}

@Composable
private fun SettingSwitch(title: String, subtitle: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    ListItem(
        modifier = Modifier.clickable { onChange(!checked) },
        headlineContent = { Text(title) },
        supportingContent = { Text(subtitle) },
        trailingContent = { Switch(checked = checked, onCheckedChange = onChange) },
    )
}
