package com.thousandlabs.eternalpose

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CleaningServices
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.CleaningServices
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.lifecycleScope
import com.thousandlabs.eternalpose.data.Apps
import com.thousandlabs.eternalpose.data.FileOps
import com.thousandlabs.eternalpose.data.Trash
import com.thousandlabs.eternalpose.shizuku.ShizukuBridge
import com.thousandlabs.eternalpose.ui.CleanupScreen
import com.thousandlabs.eternalpose.ui.EternalTheme
import com.thousandlabs.eternalpose.ui.Explorer
import com.thousandlabs.eternalpose.ui.ExplorerScreen
import com.thousandlabs.eternalpose.ui.HomeScreen
import com.thousandlabs.eternalpose.ui.SettingsScreen
import com.thousandlabs.eternalpose.ui.Toasts
import com.thousandlabs.eternalpose.ui.TrashScreen
import com.thousandlabs.eternalpose.ui.isDark
import com.thousandlabs.eternalpose.update.Updater
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

object Nav {
    val tab = mutableIntStateOf(0)
}

class MainActivity : ComponentActivity() {
    private val access = mutableStateOf(false)

    private val legacyPermission = registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        access.value = FileOps.hasAllFilesAccess() && legacyGranted()
    }

    private fun legacyGranted(): Boolean =
        Build.VERSION.SDK_INT >= 30 || checkSelfPermission(Manifest.permission.WRITE_EXTERNAL_STORAGE) == android.content.pm.PackageManager.PERMISSION_GRANTED

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        access.value = FileOps.hasAllFilesAccess() && legacyGranted()
        lifecycleScope.launch(Dispatchers.IO) {
            Apps.load()
            Trash.purge()
        }
        Updater.autoCheck()
        setContent { EternalTheme { Root() } }
    }

    override fun onResume() {
        super.onResume()
        com.thousandlabs.eternalpose.data.IconSwitcher.alive = true
        com.thousandlabs.eternalpose.data.IconSwitcher.foreground = true
        com.thousandlabs.eternalpose.data.IconSwitcher.backgroundSince = 0L
        access.value = FileOps.hasAllFilesAccess() && legacyGranted()
        ShizukuBridge.refresh()
        Updater.onAppResumed(this)
        if (access.value) Explorer.reload()
    }

    override fun onStop() {
        super.onStop()
        val ic = com.thousandlabs.eternalpose.data.IconSwitcher
        ic.foreground = false
        if (!isChangingConfigurations) {
            ic.backgroundSince = System.currentTimeMillis()
            if (ic.needsChange(this)) runCatching { ic.scheduleSoon(applicationContext) }
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        val ic = com.thousandlabs.eternalpose.data.IconSwitcher
        if (!isChangingConfigurations) ic.alive = false
        if (isFinishing && !isChangingConfigurations) runCatching { ic.apply(applicationContext) }
    }

    private fun askAccess() {
        if (Build.VERSION.SDK_INT >= 30) {
            val i = Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION, Uri.parse("package:$packageName"))
            runCatching { startActivity(i) }.onFailure { runCatching { startActivity(Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION)) } }
        } else legacyPermission.launch(arrayOf(Manifest.permission.READ_EXTERNAL_STORAGE, Manifest.permission.WRITE_EXTERNAL_STORAGE))
    }

    @Composable
    private fun Root() {
        val dark = isDark()
        LaunchedEffect(dark) {
            val style = if (dark) SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
            else SystemBarStyle.light(android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT)
            enableEdgeToEdge(statusBarStyle = style, navigationBarStyle = style)
        }
        if (!access.value) { AccessScreen { askAccess() }; return }
        val snack = remember { SnackbarHostState() }
        val msg = Toasts.message.value
        LaunchedEffect(msg) { if (msg != null) { snack.showSnackbar(msg); Toasts.message.value = null } }
        val tabs = listOf(
            Triple("Accueil", Icons.Outlined.Home to Icons.Filled.Home, 0), Triple("Fichiers", Icons.Outlined.Folder to Icons.Filled.Folder, 1),
            Triple("Nettoyer", Icons.Outlined.CleaningServices to Icons.Filled.CleaningServices, 2), Triple("Corbeille", Icons.Outlined.Delete to Icons.Filled.Delete, 3),
            Triple("Réglages", Icons.Outlined.Settings to Icons.Filled.Settings, 4),
        )
        Scaffold(
            snackbarHost = { SnackbarHost(snack) },
            bottomBar = {
                NavigationBar(containerColor = MaterialTheme.colorScheme.surface, tonalElevation = 0.dp) {
                    tabs.forEach { (label, icon, i) ->
                        val sel = Nav.tab.intValue == i
                        NavigationBarItem(selected = sel, onClick = { Nav.tab.intValue = i },
                            icon = { Icon(if (sel) icon.second else icon.first, null) }, label = { Text(label, maxLines = 1) })
                    }
                }
            },
        ) { pad ->
            Column(Modifier.fillMaxSize().padding(pad)) {
                val openFolder: (String) -> Unit = { p -> Explorer.open(p); Nav.tab.intValue = 1 }
                when (Nav.tab.intValue) {
                    0 -> HomeScreen(onOpenFolder = openFolder, onCleanup = { Nav.tab.intValue = 2 })
                    1 -> ExplorerScreen(onOpenSettings = { Nav.tab.intValue = 4 })
                    2 -> CleanupScreen(onOpenFolder = openFolder)
                    3 -> TrashScreen()
                    else -> SettingsScreen()
                }
            }
        }
        androidx.activity.compose.BackHandler(enabled = Nav.tab.intValue != 0 && Nav.tab.intValue != 1) { Nav.tab.intValue = 0 }
    }
}

@Composable
private fun AccessScreen(onAsk: () -> Unit) {
    Scaffold { pad ->
        Column(Modifier.fillMaxSize().padding(pad).padding(28.dp).verticalScroll(rememberScrollState())) {
            Spacer(Modifier.height(40.dp))
            Icon(Icons.Outlined.Shield, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(52.dp))
            Spacer(Modifier.height(16.dp))
            Text("Bienvenue dans Eternal Pose", style = MaterialTheme.typography.titleLarge)
            Spacer(Modifier.height(10.dp))
            Text(
                "Pour vous montrer tous vos dossiers, expliquer à quoi ils servent et faire le ménage, Eternal Pose a besoin de l'accès à tous les fichiers.\n\n" +
                    "Tout reste sur votre téléphone : aucun fichier n'est envoyé nulle part, et rien n'est supprimé sans votre accord.",
                style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(24.dp))
            Button(onClick = onAsk) { Text("Autoriser l'accès") }
            Spacer(Modifier.height(10.dp))
            Text("Dans la page qui s'ouvre, activez « Autoriser l'accès pour gérer tous les fichiers », puis revenez.",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
