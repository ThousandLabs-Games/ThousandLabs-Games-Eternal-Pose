package com.thousandlabs.eternalpose.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Bluetooth
import androidx.compose.material.icons.outlined.Bookmark
import androidx.compose.material.icons.outlined.CameraAlt
import androidx.compose.material.icons.automirrored.outlined.Chat
import androidx.compose.material.icons.outlined.CleaningServices
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.Movie
import androidx.compose.material.icons.outlined.MusicNote
import androidx.compose.material.icons.outlined.SystemUpdate
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.thousandlabs.eternalpose.data.FileOps
import com.thousandlabs.eternalpose.data.Kind
import com.thousandlabs.eternalpose.data.Prefs
import com.thousandlabs.eternalpose.data.Scanner
import com.thousandlabs.eternalpose.update.Updater
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

@Composable
fun HomeScreen(onOpenFolder: (String) -> Unit, onCleanup: () -> Unit) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val (total, free) = remember(Scanner.result.value) { FileOps.storage() }
    val used = total - free
    val r = Scanner.result.value
    val update by Updater.state.collectAsState()
    val dismissed by Updater.bannerDismissed.collectAsState()

    fun analyse() {
        if (Scanner.running.value) return
        scope.launch { withContext(Dispatchers.IO) { runCatching { Scanner.run() } } }
    }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        Row(Modifier.padding(start = 20.dp, end = 20.dp, top = 20.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            com.thousandlabs.eternalpose.data.IconSwitcher.version.intValue
            IconPreview(com.thousandlabs.eternalpose.data.IconSwitcher.wanted(), 46.dp)
            Spacer(Modifier.width(14.dp))
            Column {
                Text("Eternal Pose", style = MaterialTheme.typography.titleLarge)
                Text("Savoir ce que contient votre téléphone, et faire le ménage.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }

        val u = update
        if (u is Updater.State.Available && !dismissed) {
            Panel {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Outlined.SystemUpdate, null, tint = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text("Nouvelle version ${u.versionName}", style = MaterialTheme.typography.titleMedium)
                        Text(u.notes.lineSequence().firstOrNull().orEmpty(), style = MaterialTheme.typography.bodySmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    }
                    TextButton(onClick = {
                        if (Updater.canInstall(ctx)) Updater.downloadAndInstall(ctx) else ctx.startActivity(Updater.installPermissionIntent(ctx))
                    }) { Text("Installer") }
                    IconButton(onClick = { Updater.dismissBanner() }) { Icon(Icons.Outlined.Close, "Plus tard") }
                }
            }
        }
        if (u is Updater.State.Downloading) Panel {
            Column { Text("Téléchargement de la mise à jour…"); Spacer(Modifier.height(8.dp)); LinearProgressIndicator(progress = { u.progress }, modifier = Modifier.fillMaxWidth()) }
        }

        // Stockage
        Panel {
            Column {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    StorageRing(r?.kindSizes, used, total)
                    Spacer(Modifier.width(18.dp))
                    Column(Modifier.weight(1f)) {
                        Text("STOCKAGE INTERNE", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.height(4.dp))
                        Text(FileOps.formatSize(used), style = MaterialTheme.typography.titleLarge)
                        Text("utilisés sur ${FileOps.formatSize(total)}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Spacer(Modifier.height(8.dp))
                        Text("${FileOps.formatSize(free)} libres", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold,
                            color = if (total > 0 && free.toFloat() / total < 0.1f) MaterialTheme.colorScheme.error else verdictColor(com.thousandlabs.eternalpose.data.Verdict.SAFE))
                    }
                }
                if (r != null) {
                    Spacer(Modifier.height(12.dp))
                    Kind.entries.filter { (r.kindSizes[it] ?: 0L) > 0 }.sortedByDescending { r.kindSizes[it] }.forEach { k ->
                        Row(Modifier.fillMaxWidth().padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
                            Dot(kindColor(k)); Spacer(Modifier.width(10.dp))
                            Text(k.label, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                            Text(FileOps.formatSize(r.kindSizes[k] ?: 0), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    val other = used - r.scannedSize
                    if (other > 0) Row(Modifier.fillMaxWidth().padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
                        Dot(MaterialTheme.colorScheme.outline); Spacer(Modifier.width(10.dp))
                        Text("Système et applis", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                        Text(FileOps.formatSize(other), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                Spacer(Modifier.height(12.dp))
                if (Scanner.running.value) {
                    Text(Scanner.progress.value, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Spacer(Modifier.height(6.dp)); LinearProgressIndicator(Modifier.fillMaxWidth())
                } else Button(onClick = { analyse() }) { Text(if (r == null) "Analyser le stockage" else "Analyser à nouveau") }
            }
        }

        // Nettoyage possible
        if (r != null) {
            val categories = r.categories.filterKeys { it != Scanner.Category.GHOSTS }
            val gain = categories.values.sumOf { l -> l.filter { it.preselected }.sumOf { it.size } }
            val ghosts = r.ghosts.size
            Panel(Modifier.clickable { onCleanup() }) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Outlined.CleaningServices, null, tint = MaterialTheme.colorScheme.secondary, modifier = Modifier.size(28.dp))
                    Spacer(Modifier.width(14.dp))
                    Column(Modifier.weight(1f)) {
                        Text("${FileOps.formatSize(gain)} à récupérer sans risque", style = MaterialTheme.typography.titleMedium)
                        val ne = r.categories[Scanner.Category.EMPTY]?.size ?: 0
                        val nl = r.categories[Scanner.Category.LEFTOVERS]?.size ?: 0
                        Text("$ne dossier${if (ne > 1) "s" else ""} vide${if (ne > 1) "s" else ""}, $nl reste${if (nl > 1) "s" else ""} d'applis, $ghosts fantôme${if (ghosts > 1) "s" else ""}",
                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    TextButton(onClick = onCleanup) { Text("Voir") }
                }
            }

            SectionTitle("Ce qui prend le plus de place")
            Panel {
                Column {
                    val max = r.topFolders.firstOrNull()?.second ?: 1L
                    r.topFolders.take(8).forEach { (name, size) ->
                        Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)).clickable { onOpenFolder(FileOps.rootPath + "/" + name) }.padding(vertical = 6.dp)) {
                            Row {
                                Text(name, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(FileOps.formatSize(size), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                            }
                            Spacer(Modifier.height(4.dp))
                            Box(Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp)).background(MaterialTheme.colorScheme.surfaceVariant)) {
                                Box(Modifier.fillMaxWidth((size.toFloat() / max).coerceIn(0.02f, 1f)).fillMaxHeight().clip(RoundedCornerShape(3.dp)).background(MaterialTheme.colorScheme.primary))
                            }
                        }
                    }
                }
            }
        }

        // Raccourcis
        SectionTitle("Raccourcis")
        val root = FileOps.rootPath
        val waNew = "$root/Android/media/com.whatsapp/WhatsApp/Media"
        data class Sc(val icon: ImageVector, val label: String, val path: String, val tint: androidx.compose.ui.graphics.Color)
        val shortcuts = listOf(
            Sc(Icons.Outlined.Download, "Téléchargements", "$root/Download", kindColor(Kind.DOC)),
            Sc(Icons.Outlined.CameraAlt, "Appareil photo", "$root/DCIM", kindColor(Kind.IMAGE)),
            Sc(Icons.Outlined.Image, "Images", "$root/Pictures", kindColor(Kind.IMAGE)),
            Sc(Icons.Outlined.Description, "Documents", "$root/Documents", kindColor(Kind.PDF)),
            Sc(Icons.AutoMirrored.Outlined.Chat, "WhatsApp", if (File(waNew).exists()) waNew else "$root/WhatsApp", kindColor(Kind.APK)),
            Sc(Icons.Outlined.MusicNote, "Musique", "$root/Music", kindColor(Kind.AUDIO)),
            Sc(Icons.Outlined.Movie, "Vidéos", "$root/Movies", kindColor(Kind.VIDEO)),
            Sc(Icons.Outlined.Bluetooth, "Bluetooth", "$root/Bluetooth", kindColor(Kind.CODE)),
        ).filter { File(it.path).exists() }
        shortcuts.chunked(4).forEach { row ->
            Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                row.forEach { sc -> Shortcut(sc.icon, sc.label, Modifier.weight(1f), sc.tint) { onOpenFolder(sc.path) } }
                repeat(4 - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }

        // Favoris
        val favs = Prefs.favorites.value
        if (favs.isNotEmpty()) {
            SectionTitle("Favoris")
            Panel {
                Column {
                    favs.forEach { p ->
                        Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)).clickable {
                            if (File(p).exists()) onOpenFolder(p) else { Prefs.removeFavorite(p); Toasts.show("Ce dossier n'existe plus : retiré des favoris.") }
                        }.padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Outlined.Bookmark, null, tint = MaterialTheme.colorScheme.secondary)
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                Text(File(p).name, style = MaterialTheme.typography.bodyLarge)
                                Text(FileOps.displayPath(p), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                }
            }
        }
        if (r == null && !Scanner.running.value) {
            Spacer(Modifier.height(8.dp))
            OutlinedButton(onClick = onCleanup, modifier = Modifier.padding(horizontal = 16.dp)) { Text("Ouvrir le nettoyage") }
        }
        Spacer(Modifier.height(24.dp))
    }
}

/** Anneau du stockage : une couleur par type de fichier, le pourcentage au centre. */
@Composable
private fun StorageRing(sizes: Map<Kind, Long>?, used: Long, total: Long) {
    val track = MaterialTheme.colorScheme.surfaceVariant
    val other = MaterialTheme.colorScheme.outline
    val primary = MaterialTheme.colorScheme.primary
    val t = total.coerceAtLeast(1).toFloat()
    Box(Modifier.size(112.dp), contentAlignment = Alignment.Center) {
        androidx.compose.foundation.Canvas(Modifier.size(112.dp)) {
            val stroke = 14.dp.toPx()
            val inset = stroke / 2
            val arcSize = androidx.compose.ui.geometry.Size(size.width - stroke, size.height - stroke)
            val tl = androidx.compose.ui.geometry.Offset(inset, inset)
            val st = androidx.compose.ui.graphics.drawscope.Stroke(stroke, cap = androidx.compose.ui.graphics.StrokeCap.Butt)
            drawArc(track, 0f, 360f, false, tl, arcSize, style = st)
            var start = -90f
            if (sizes != null && sizes.isNotEmpty()) {
                Kind.entries.filter { (sizes[it] ?: 0L) > 0 }.sortedByDescending { sizes[it] }.forEach { k ->
                    val sweep = (sizes[k] ?: 0L) / t * 360f
                    if (sweep > 0.5f) { drawArc(kindColor(k), start, sweep - 0.6f, false, tl, arcSize, style = st); start += sweep }
                }
                val rest = (used - sizes.values.sum()).coerceAtLeast(0) / t * 360f
                if (rest > 0.5f) drawArc(other, start, rest, false, tl, arcSize, style = st)
            } else drawArc(primary, start, used / t * 360f, false, tl, arcSize, style = st)
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text("${(used / t * 100).toInt()} %", style = MaterialTheme.typography.titleLarge)
            Text("utilisé", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Suppress("unused")
@Composable
private fun KindBar(sizes: Map<Kind, Long>, used: Long) {
    val total = used.coerceAtLeast(1)
    Row(Modifier.fillMaxWidth().height(10.dp).clip(RoundedCornerShape(5.dp)).background(MaterialTheme.colorScheme.outlineVariant)) {
        Kind.entries.filter { (sizes[it] ?: 0L) > 0 }.sortedByDescending { sizes[it] }.forEach { k ->
            val f = ((sizes[k] ?: 0L).toFloat() / total).coerceIn(0f, 1f)
            if (f > 0.003f) Box(Modifier.weight(f).fillMaxHeight().background(kindColor(k)))
        }
        val rest = 1f - Kind.entries.sumOf { (sizes[it] ?: 0L) }.toFloat() / total
        if (rest > 0.003f) Spacer(Modifier.weight(rest))
    }
}

@Composable
private fun Shortcut(icon: ImageVector, label: String, modifier: Modifier, tint: androidx.compose.ui.graphics.Color, onClick: () -> Unit) {
    Column(
        modifier.clip(RoundedCornerShape(14.dp)).clickable(onClick = onClick).padding(vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(Modifier.size(52.dp).clip(RoundedCornerShape(16.dp)).background(tint.copy(alpha = 0.14f)), contentAlignment = Alignment.Center) {
            Icon(icon, null, tint = tint)
        }
        Spacer(Modifier.height(6.dp))
        Text(label, style = MaterialTheme.typography.labelSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}
