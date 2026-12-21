package com.opencaller.ui

import android.Manifest
import android.app.role.RoleManager
import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.opencaller.util.PhoneNumbers
import com.opencaller.util.SafeUrls

enum class Tab(val label: String, val icon: ImageVector) {
    HOME("Home", Icons.Filled.Home),
    RECENTS("Recents", Icons.Filled.History),
    SEARCH("Search", Icons.Filled.Search),
    BLOCKED("Block list", Icons.Filled.Block),
    SETTINGS("Settings", Icons.Filled.Settings),
}

/** A permission or role we are about to ask for, with the plain-language reason shown first. */
data class Ask(val title: String, val reason: String, val onAccept: () -> Unit)

const val PRIVACY_LINE = "We never upload your data. OpenCaller has no internet permission."

class MainActivity : ComponentActivity() {
    private val vm: AppViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        setContent { OpenCallerTheme { App(vm) } }
    }

    fun isScreeningRoleHeld(): Boolean =
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q &&
            getSystemService(RoleManager::class.java).isRoleHeld(RoleManager.ROLE_CALL_SCREENING)

    fun roleRequestIntent(): Intent? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return null
        val rm = getSystemService(RoleManager::class.java)
        return if (rm.isRoleAvailable(RoleManager.ROLE_CALL_SCREENING))
            rm.createRequestRoleIntent(RoleManager.ROLE_CALL_SCREENING) else null
    }

    fun hasPermission(p: String) = checkSelfPermission(p) == PackageManager.PERMISSION_GRANTED

    /** Copies to the clipboard on the phone. Android 13+ also shows its own clipboard preview. */
    fun copyNumber(number: String) {
        val text = PhoneNumbers.pretty(number)
        getSystemService(ClipboardManager::class.java).setPrimaryClip(ClipData.newPlainText("Phone number", text))
        Toast.makeText(this, "Copied", Toast.LENGTH_SHORT).show()
    }

    /** Only https links to Google search or this repo on GitHub (see SafeUrls) ever leave the app. */
    fun openUrl(url: String) {
        if (!SafeUrls.isAllowed(url)) {
            Toast.makeText(this, "Link blocked", Toast.LENGTH_SHORT).show()
            return
        }
        try {
            startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)).addCategory(Intent.CATEGORY_BROWSABLE))
        } catch (e: ActivityNotFoundException) {
            Toast.makeText(this, "No browser found", Toast.LENGTH_SHORT).show()
        }
    }
}

@Composable
private fun App(vm: AppViewModel) {
    val activity = androidx.activity.compose.LocalActivity.current as MainActivity
    var tab by rememberSaveable { mutableStateOf(Tab.HOME) }
    var roleHeld by remember { mutableStateOf(activity.isScreeningRoleHeld()) }
    var callLogGranted by remember { mutableStateOf(activity.hasPermission(Manifest.permission.READ_CALL_LOG)) }
    var notifGranted by remember {
        mutableStateOf(Build.VERSION.SDK_INT < 33 || activity.hasPermission(Manifest.permission.POST_NOTIFICATIONS))
    }
    var ask by remember { mutableStateOf<Ask?>(null) }
    val snackbar = remember { SnackbarHostState() }
    val message by vm.message.collectAsStateWithLifecycle()
    val detail by vm.detail.collectAsStateWithLifecycle()

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        roleHeld = activity.isScreeningRoleHeld()
        callLogGranted = activity.hasPermission(Manifest.permission.READ_CALL_LOG)
        notifGranted = Build.VERSION.SDK_INT < 33 || activity.hasPermission(Manifest.permission.POST_NOTIFICATIONS)
    }
    LaunchedEffect(message) {
        message?.let { snackbar.showSnackbar(it); vm.messageShown() }
    }

    val notifLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { notifGranted = it }
    val roleLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        roleHeld = activity.isScreeningRoleHeld()
        if (roleHeld && !notifGranted && Build.VERSION.SDK_INT >= 33) {
            ask = Ask(
                "Allow notifications",
                "We need this to show caller name and spam warnings while your phone rings. $PRIVACY_LINE",
            ) { notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS) }
        }
    }
    val callLogLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        callLogGranted = it
        if (it) vm.loadRecents()
    }

    val requestProtection: () -> Unit = {
        val intent = activity.roleRequestIntent()
        if (intent == null) {
            ask = Ask(
                "Not supported on this phone",
                "Call screening apps need Android 10 or newer. You can still search numbers and keep a block list.",
            ) {}
        } else {
            ask = Ask(
                "Set OpenCaller as caller ID & spam app",
                "We need this to show caller name and block spam calls you choose. " +
                    "Android will ask you to confirm. $PRIVACY_LINE",
            ) { roleLauncher.launch(intent) }
        }
    }
    val requestCallLog: () -> Unit = {
        ask = Ask(
            "Allow call log access",
            "We need this to show your recent calls with caller names, and to recognise people you have " +
                "talked to before (so \"Silence unknown callers\" does not silence them). " +
                "It is read on your phone only. $PRIVACY_LINE",
        ) { callLogLauncher.launch(Manifest.permission.READ_CALL_LOG) }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbar) },
        bottomBar = {
            NavigationBar {
                Tab.entries.forEach { t ->
                    NavigationBarItem(
                        selected = t == tab,
                        onClick = { tab = t },
                        icon = { Icon(t.icon, contentDescription = null) },
                        label = { Text(t.label) },
                    )
                }
            }
        },
    ) { padding ->
        val m = Modifier.padding(padding)
        when (tab) {
            Tab.HOME -> HomeScreen(
                vm, m, protectionOn = roleHeld, notificationsOn = notifGranted, callLogGranted = callLogGranted,
                onEnableProtection = requestProtection,
                onEnableNotifications = {
                    ask = Ask("Allow notifications", "We need this to show caller name and spam warnings while your phone rings. $PRIVACY_LINE") {
                        notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                    }
                },
                onRequestCallLog = requestCallLog,
                onSearch = { q -> vm.search(q); tab = Tab.SEARCH },
                onCopy = activity::copyNumber,
                onSeeAllRecents = { tab = Tab.RECENTS },
            )
            Tab.RECENTS -> RecentsScreen(vm, m, callLogGranted, requestCallLog, onCopy = activity::copyNumber)
            Tab.SEARCH -> SearchScreen(vm, m)
            Tab.BLOCKED -> BlockListScreen(vm, m, onCopy = activity::copyNumber)
            Tab.SETTINGS -> SettingsScreen(vm, m, roleHeld, requestProtection)
        }
    }

    detail?.let { d ->
        NumberSheet(
            d, vm,
            onCopy = { activity.copyNumber(it) },
            onSearch = { n -> vm.closeDetail(); vm.search(PhoneNumbers.pretty(n)); tab = Tab.SEARCH },
            onOpenUrl = { url -> activity.openUrl(url) },
        )
    }

    ask?.let { a ->
        AlertDialog(
            onDismissRequest = { ask = null },
            title = { Text(a.title) },
            text = { Text(a.reason) },
            confirmButton = { TextButton(onClick = { ask = null; a.onAccept() }) { Text("Continue") } },
            dismissButton = { TextButton(onClick = { ask = null }) { Text("Not now") } },
        )
    }
}
