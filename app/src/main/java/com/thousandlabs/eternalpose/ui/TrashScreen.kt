package com.thousandlabs.eternalpose.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DeleteForever
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Restore
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.thousandlabs.eternalpose.data.Entry
import com.thousandlabs.eternalpose.data.FileOps
import com.thousandlabs.eternalpose.data.Prefs
import com.thousandlabs.eternalpose.data.Trash
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun TrashScreen() {
    val scope = rememberCoroutineScope()
    val items = Trash.items.value.sortedByDescending { it.deletedAt }
    var confirmEmpty by remember { mutableStateOf(false) }
    var forever by remember { mutableStateOf<Trash.Item?>(null) }
    var busy by remember { mutableStateOf<String?>(null) }

    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().padding(start = 20.dp, end = 12.dp, top = 20.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Corbeille", style = MaterialTheme.typography.titleLarge)
                Text(
                    if (items.isEmpty()) "Vide" else "${items.size} élément${if (items.size > 1) "s" else ""} · ${FileOps.formatSize(Trash.totalSize())} · effacés après ${Prefs.trashDays.value} jours",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (items.isNotEmpty()) TextButton(onClick = { confirmEmpty = true }) { Text("Vider", color = MaterialTheme.colorScheme.error) }
        }
        if (items.isEmpty()) {
            EmptyState(Icons.Outlined.DeleteOutline, "La corbeille est vide",
                if (Prefs.useTrash.value) "Ce que vous supprimez avec Eternal Pose arrive ici, et peut être restauré pendant ${Prefs.trashDays.value} jours."
                else "La corbeille est désactivée dans les réglages : les suppressions sont définitives.")
        } else LazyColumn(Modifier.weight(1f)) {
            items(items, key = { it.id }) { t ->
                Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 4.dp, top = 6.dp, bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                    FileThumb(Entry(t.stored.absolutePath, t.name, t.isDir, t.size, t.deletedAt))
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(t.name, style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text("${FileOps.formatSize(t.size)} · supprimé le ${FileOps.formatDay(t.deletedAt)}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text("Venait de ${FileOps.displayPath(t.original.substringBeforeLast('/'))}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    IconButton(onClick = {
                        scope.launch {
                            val ok = withContext(Dispatchers.IO) { Trash.restore(t) }
                            Toasts.show(if (ok) "« ${t.name} » restauré" else "Restauration impossible.")
                            Explorer.reload()
                        }
                    }) { Icon(Icons.Outlined.Restore, "Restaurer", tint = MaterialTheme.colorScheme.primary) }
                    IconButton(onClick = { forever = t }) { Icon(Icons.Outlined.DeleteForever, "Supprimer définitivement", tint = MaterialTheme.colorScheme.error) }
                }
            }
            item { Spacer(Modifier.height(24.dp)) }
        }
    }

    busy?.let { BusyDialog(it) }
    if (confirmEmpty) ConfirmDialog("Vider la corbeille ?", "${items.size} élément${if (items.size > 1) "s" else ""} (${FileOps.formatSize(Trash.totalSize())}) seront effacés définitivement.", "Vider", danger = true,
        onConfirm = { scope.launch { busy = "Effacement…"; withContext(Dispatchers.IO) { Trash.empty() }; busy = null; Toasts.show("Corbeille vidée") } },
        onDismiss = { confirmEmpty = false })
    forever?.let { t ->
        ConfirmDialog("Supprimer définitivement ?", "« ${t.name} » sera effacé sans retour possible.", "Supprimer", danger = true,
            onConfirm = { scope.launch { withContext(Dispatchers.IO) { Trash.deleteForever(t) } } },
            onDismiss = { forever = null })
    }
}
