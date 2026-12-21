package com.opencaller.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.ThumbUp
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.opencaller.data.Categories
import com.opencaller.util.Community
import com.opencaller.util.Labels
import com.opencaller.util.PhoneNumbers
import com.opencaller.util.WebSearch

/**
 * Bottom sheet for one number (from Recents, Blocked Log, Search, Block list):
 * copy, search, report spam, block / unblock, allow, search on the web, suggest to community.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NumberSheet(
    d: NumberDetail,
    vm: AppViewModel,
    onCopy: (String) -> Unit,
    onSearch: (String) -> Unit,
    onOpenUrl: (String) -> Unit,
) {
    var reporting by remember(d.number) { mutableStateOf(false) }
    var category by remember(d.number) {
        mutableStateOf(d.entry?.category?.takeIf { Categories.isSpam(it) } ?: Categories.TELEMARKETING)
    }

    if (d.offerAutoBlock) {
        AlertDialog(
            onDismissRequest = vm::closeDetail,
            title = { Text("Block this number?") },
            text = { Text("${PhoneNumbers.pretty(d.number)} has been reported ${d.entry?.reportsCount ?: 0} times. Block it automatically from now on?") },
            confirmButton = { TextButton(onClick = { vm.block(d.number) }) { Text("Block") } },
            dismissButton = { TextButton(onClick = vm::closeDetail) { Text("Not now") } },
        )
        return
    }

    ModalBottomSheet(
        onDismissRequest = vm::closeDetail,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
    ) {
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).navigationBarsPadding().padding(bottom = 16.dp)) {
            Column(Modifier.padding(horizontal = 24.dp)) {
                Text(PhoneNumbers.pretty(d.number), style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(4.dp))
                val spamLabel = d.entry != null && Categories.isSpam(d.entry.category)
                if (d.entry == null) Text("Not in local database", style = MaterialTheme.typography.bodyMedium)
                else if (spamLabel && d.notSpam) {
                    Text("You marked this as not spam", style = MaterialTheme.typography.titleMedium, color = SafeGreen)
                    Text(
                        "Ignored label: ${Categories.label(d.entry.category)} - ${Labels.origin(d.entry.source)}",
                        style = MaterialTheme.typography.bodySmall,
                    )
                } else {
                    Text(d.entry.name, style = MaterialTheme.typography.titleMedium)
                    EntryBadge(d.entry)
                }
                if (spamLabel) {
                    Text(Labels.DISCLAIMER, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                }
                if (d.blocked) Text("Blocked", color = SpamRed)
                if (d.allowed) Text("Allowed", color = SafeGreen)
            }
            Spacer(Modifier.height(8.dp))

            if (reporting) {
                Column(Modifier.padding(horizontal = 24.dp)) {
                    Text("What kind of spam?", style = MaterialTheme.typography.titleSmall)
                    Categories.reportable.forEach { c ->
                        Row(Modifier.fillMaxWidth().clickable { category = c }, verticalAlignment = Alignment.CenterVertically) {
                            RadioButton(selected = category == c, onClick = { category = c })
                            Text(Categories.label(c))
                        }
                    }
                    Text("Saved on this phone only.", style = MaterialTheme.typography.bodySmall)
                    Row {
                        TextButton(onClick = { reporting = false }) { Text("Cancel") }
                        Spacer(Modifier.weight(1f))
                        Button(onClick = { reporting = false; vm.report(d.number, category) }) { Text("Report") }
                    }
                }
                return@Column
            }

            SheetAction(Icons.Filled.ContentCopy, "Copy number") { onCopy(d.number) }
            SheetAction(Icons.Filled.Search, "Search", "Look it up in the local database") { onSearch(d.number) }
            SheetAction(Icons.Filled.Flag, "Report spam", "Saved on this phone only") { reporting = true }
            if (d.blocked) SheetAction(Icons.Filled.Block, "Unblock") { vm.unblock(d.number) }
            else SheetAction(Icons.Filled.Block, "Block", "Reject calls from this number silently") { vm.block(d.number) }
            if (d.entry != null && Categories.isSpam(d.entry.category)) {
                if (d.notSpam) SheetAction(Icons.AutoMirrored.Filled.Undo, "Show the spam label again") { vm.undoNotSpam(d.number) }
                else SheetAction(
                    Icons.Filled.ThumbUp, "Not spam / wrong label",
                    "Ignore this label on this phone only",
                ) { vm.markNotSpam(d.number) }
            }
            if (!d.allowed) SheetAction(Icons.Filled.CheckCircle, "Allow", "Never flag, block or silence this number") { vm.allow(d.number) }
            HorizontalDivider(Modifier.padding(vertical = 4.dp))
            Text(
                "These open your browser. Nothing else in OpenCaller goes online.",
                Modifier.padding(horizontal = 24.dp, vertical = 4.dp), style = MaterialTheme.typography.bodySmall,
            )
            SheetAction(
                Icons.Filled.Public, "Search on the web",
                "Opens your browser: the number goes to Google",
                trailing = Icons.AutoMirrored.Filled.OpenInNew,
            ) { onOpenUrl(WebSearch.googleUrl(d.number)) }
            SheetAction(
                Icons.Filled.Groups, "Suggest this number to community",
                "Opens a GitHub draft in your browser. Nothing is sent unless you submit it there.",
                trailing = Icons.AutoMirrored.Filled.OpenInNew,
            ) { onOpenUrl(Community.newIssueUrl(d.number, d.entry?.category ?: category, d.entry?.reportsCount ?: 0)) }
        }
    }
}

@Composable
private fun SheetAction(
    icon: ImageVector,
    title: String,
    subtitle: String? = null,
    trailing: ImageVector? = null,
    onClick: () -> Unit,
) {
    ListItem(
        modifier = Modifier.clickable(onClick = onClick),
        leadingContent = { Icon(icon, contentDescription = null) },
        headlineContent = { Text(title) },
        supportingContent = subtitle?.let { { Text(it) } },
        trailingContent = trailing?.let { { Icon(it, contentDescription = "Opens browser") } },
    )
}
