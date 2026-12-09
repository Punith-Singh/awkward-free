package com.punith.awkwardfree

import com.punith.awkwardfree.util.reportFailure

import android.os.Bundle
import android.content.Intent
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.enableEdgeToEdge
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.ui.Modifier
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.unit.dp
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import androidx.compose.ui.graphics.Color
import com.punith.awkwardfree.data.*
import com.punith.awkwardfree.navigation.*
import com.punith.awkwardfree.reminders.*
import com.punith.awkwardfree.ui.theme.*
import com.punith.awkwardfree.ui.screens.OnboardingScreen
import com.punith.awkwardfree.widget.updateBalanceWidgets

class MainActivity : ComponentActivity() {
    private var quickAddPending by mutableStateOf(false)
    private var pendingNotification by mutableStateOf<NotificationTarget?>(null)

    private fun handleShortcut(intent: Intent?) {
        if (intent?.action == ACTION_REVIEW_DUE) {
            val dueId = intent.getStringExtra(EXTRA_DUE_ID)
            val owner = intent.getStringExtra(EXTRA_OWNER_ID)
            if (!dueId.isNullOrBlank() && owner != null) {
                pendingNotification = NotificationTarget(dueId, owner, intent.getBooleanExtra(EXTRA_OPEN_NUDGE, false))
            }
            intent.action = null
        } else if (intent?.action == "com.punith.awkwardfree.action.QUICK_ADD") {
            quickAddPending = true
            intent.action = null
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleShortcut(intent)
    }
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        handleShortcut(intent)
        setContent {
            val prefs = remember { getSharedPreferences("appearance", MODE_PRIVATE) }
            var mode by remember { mutableStateOf(prefs.getString("theme", "System") ?: "System") }
            val dark = when (mode) { "Dark" -> true; "Light" -> false; else -> isSystemInDarkTheme() }
            val scheme = premiumScheme(dark)
            DisposableEffect(dark) {
                val transparent = android.graphics.Color.TRANSPARENT
                val style = if (dark) SystemBarStyle.dark(transparent) else SystemBarStyle.light(transparent, transparent)
                enableEdgeToEdge(statusBarStyle = style, navigationBarStyle = style)
                onDispose { }
            }
            MaterialTheme(colorScheme = scheme, typography = appTypography(), shapes = appShapes()) {
            Box(Modifier.fillMaxSize().background(scheme.background).safeDrawingPadding()) {
            val previousOwners = remember { previousLocalOwners(this@MainActivity) }
            var sourceSelected by remember { mutableStateOf(localDataSelected(this@MainActivity) || previousOwners.isEmpty()) }
            var uid by remember { mutableStateOf(localDataOwner(this@MainActivity)) }
            var chooserError by remember { mutableStateOf(false) }
            var choosing by remember { mutableStateOf(false) }
            val chooserScope = rememberCoroutineScope()
            if (!sourceSelected) {
                Surface(Modifier.fillMaxSize()) {
                    Column(Modifier.verticalScroll(rememberScrollState()).padding(24.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text("Keep your existing data", style = MaterialTheme.typography.headlineMedium)
                        Text("Sign-in is no longer needed. Choose which records stored on this device to continue using. Other records are not deleted or combined.")
                        if (chooserError) Text("Could not save your selection. Try again.", color = scheme.error)
                        (listOf<String?>(null) + previousOwners).forEachIndexed { index, owner ->
                            var summary by remember(owner) { mutableStateOf<Pair<String, Int>?>(null) }
                            var sourceError by remember(owner) { mutableStateOf(false) }
                            LaunchedEffect(owner) {
                                try {
                                    summary = withContext(Dispatchers.IO) {
                                        val old = Store(applicationContext, owner)
                                        old.displayName to old.read().size
                                    }
                                } catch (e: kotlinx.coroutines.CancellationException) { throw e }
                                catch (failure: Exception) { reportFailure("Load previous source", failure); sourceError = true }
                            }
                            val label = if (owner == null) "Device / guest data" else summary?.first.orEmpty().ifBlank { "Previous local data $index" }
                            OutlinedButton(onClick = {
                                choosing = true
                                chooserScope.launch {
                                    try {
                                        val saved = withContext(Dispatchers.IO) {
                                            if (!chooseLocalData(applicationContext, owner)) false
                                            else {
                                                val old = Store(applicationContext, owner)
                                                scheduleReminders(applicationContext, old.remindersEnabled, replace = true)
                                                updateBalanceWidgets(applicationContext)
                                                true
                                            }
                                        }
                                        if (saved) {
                                            chooserError = false
                                            uid = owner
                                            sourceSelected = true
                                        } else chooserError = true
                                    } catch (e: kotlinx.coroutines.CancellationException) { throw e }
                                    catch (failure: Exception) { reportFailure("Select local data source", failure); chooserError = true }
                                    finally { choosing = false }
                                }
                            }, enabled = summary != null && !choosing, modifier = Modifier.fillMaxWidth()) {
                                Text("$label · " + (summary?.second?.let { "$it records" } ?: if (sourceError) "Unable to read" else "Loading…"))
                            }
                        }
                    }
                }
            } else {
            var loadedStore by remember(uid) { mutableStateOf<Store?>(null) }
            var storeLoadFailed by remember(uid) { mutableStateOf(false) }
            var loadAttempt by remember(uid) { mutableIntStateOf(0) }
            LaunchedEffect(uid, loadAttempt) {
                storeLoadFailed = false
                try {
                    loadedStore = withContext(Dispatchers.IO) { Store(applicationContext, uid) }
                } catch (e: kotlinx.coroutines.CancellationException) {
                    throw e
                } catch (failure: Exception) { reportFailure("Open local data", failure);
                    storeLoadFailed = true
                }
            }
            val store = loadedStore
            if (store == null) {
                Box(Modifier.fillMaxSize(), contentAlignment = androidx.compose.ui.Alignment.Center) {
                    if (storeLoadFailed) {
                        Column(horizontalAlignment = androidx.compose.ui.Alignment.CenterHorizontally) {
                            Text("Could not open local data.")
                            TextButton(onClick = { loadAttempt++ }) { Text("Retry") }
                        }
                    } else CircularProgressIndicator()
                }
            } else {
            val onboardingPrefs = remember { getSharedPreferences("awkward_free_onboarding", MODE_PRIVATE) }
            var onboardingComplete by remember { mutableStateOf(onboardingPrefs.getBoolean("complete", false)) }
            if (onboardingComplete) {
                key(uid) { AwkwardApp(store, uid.orEmpty(), quickAddPending, { quickAddPending = false }, pendingNotification, themeMode = mode, onThemeMode = { mode = it; prefs.edit().putString("theme", it).apply() }, onChooseLocalData = if (previousOwners.isNotEmpty()) ({ sourceSelected = false }) else null) { pendingNotification = null } }
            } else {
                OnboardingScreen {
                    onboardingPrefs.edit().putBoolean("complete", true).apply()
                    onboardingComplete = true
                }
            }
            }
            }
            }
        } }
    }
}
