package com.thousandlabs.eternalpose.ui

import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Apps
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.thousandlabs.eternalpose.data.Entry
import com.thousandlabs.eternalpose.data.Explanation
import com.thousandlabs.eternalpose.data.FileOps
import com.thousandlabs.eternalpose.data.Knowledge
import com.thousandlabs.eternalpose.data.Verdict
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Fiche d'un dossier ou d'un fichier : ce que c'est, qui l'a créé, peut-on le supprimer. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun InfoSheet(e: Entry, onDismiss: () -> Unit, onOpen: (() -> Unit)?, onDelete: () -> Unit) {
    val ctx = LocalContext.current
    var info by remember(e.path) { mutableStateOf<Explanation?>(null) }
    LaunchedEffect(e.path) {
        info = withContext(Dispatchers.IO) { runCatching { Knowledge.explain(e.path, e.isDir, e.modified) }.getOrNull() }
            ?: Explanation(e.name, "Impossible de lire cet élément.", Verdict.UNKNOWN)
    }
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).navigationBarsPadding()) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                FileThumb(e, 48)
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f)) {
                    Text(e.name, style = MaterialTheme.typography.titleMedium)
                    Text(FileOps.displayPath(e.path.substringBeforeLast('/')), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            Spacer(Modifier.height(16.dp))
            val i = info
            if (i == null) {
                Text("Analyse en cours…", style = MaterialTheme.typography.bodyMedium)
                Spacer(Modifier.height(8.dp))
                LinearProgressIndicator(Modifier.fillMaxWidth())
                Spacer(Modifier.height(24.dp))
            } else {
            val c = verdictColor(i.verdict)
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(c.copy(alpha = 0.10f)).padding(14.dp),
            ) {
                Text(i.verdict.label, color = c, fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.bodyLarge)
            }
            Spacer(Modifier.height(16.dp))
            Text(i.title, style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(4.dp))
            Text(i.text, style = MaterialTheme.typography.bodyMedium)
            if (i.details.isNotEmpty()) {
                Spacer(Modifier.height(12.dp))
                i.details.forEach { d ->
                    Row(Modifier.padding(vertical = 3.dp)) {
                        Text("•", color = MaterialTheme.colorScheme.primary, modifier = Modifier.width(14.dp))
                        Text(d, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
            if (i.owners.isNotEmpty()) {
                Spacer(Modifier.height(16.dp))
                Text("APPLIS LIÉES", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                Text("D'après l'index d'Android, qui note quelle appli crée chaque fichier.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(6.dp))
                i.owners.forEach { o ->
                    Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Outlined.Apps, null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(10.dp))
                        Column(Modifier.weight(1f)) {
                            Text(o.name, style = MaterialTheme.typography.bodyLarge)
                            Text(o.pkg + (if (o.files > 0) " · ${o.files} fichier${if (o.files > 1) "s" else ""}" else ""), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        if (o.installed) {
                            TextButton(onClick = {
                                runCatching { ctx.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${o.pkg}"))) }
                            }) { Icon(Icons.Outlined.Settings, null, Modifier.size(16.dp)); Spacer(Modifier.width(4.dp)); Text("Appli") }
                        } else VerdictChip(Verdict.LEFTOVER, "Désinstallée")
                    }
                }
            }
            Spacer(Modifier.height(16.dp))
            HorizontalDivider()
            Spacer(Modifier.height(12.dp))
            Text("Modifié le ${FileOps.formatDate(e.modified)}" + (if (!e.isDir) " · ${FileOps.formatSize(e.size)}" else ""),
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                if (onOpen != null) OutlinedButton(onClick = { onDismiss(); onOpen() }) {
                    Icon(Icons.Outlined.FolderOpen, null, Modifier.size(18.dp)); Spacer(Modifier.width(6.dp)); Text("Ouvrir")
                }
                if (i.verdict != Verdict.KEEP) OutlinedButton(onClick = { onDismiss(); onDelete() }) {
                    Icon(Icons.Outlined.Delete, null, Modifier.size(18.dp), tint = MaterialTheme.colorScheme.error); Spacer(Modifier.width(6.dp))
                    Text("Supprimer", color = MaterialTheme.colorScheme.error)
                }
            }
            Spacer(Modifier.height(24.dp))
            }
        }
    }
}
