package com.thousandlabs.eternalpose.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CleaningServices
import androidx.compose.material.icons.outlined.Layers
import androidx.compose.material.icons.outlined.FolderOff
import androidx.compose.material.icons.outlined.Apps
import androidx.compose.material.icons.automirrored.outlined.Chat
import androidx.compose.material.icons.outlined.Android
import androidx.compose.material.icons.outlined.Storage
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Download
import androidx.compose.foundation.background
import androidx.compose.ui.draw.clip
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.thousandlabs.eternalpose.data.Entry
import com.thousandlabs.eternalpose.data.FileOps
import com.thousandlabs.eternalpose.data.MediaIndex
import com.thousandlabs.eternalpose.data.Prefs
import com.thousandlabs.eternalpose.data.Scanner
import com.thousandlabs.eternalpose.data.Scanner.Category
import com.thousandlabs.eternalpose.data.Trash
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

/** Effacés directement : dossiers vides et éléments marqués « direct » (miniatures), rien à perdre. */
private val direct = setOf(Category.EMPTY)

@Composable
fun CleanupScreen(onOpenFolder: (String) -> Unit) {
    val scope = rememberCoroutineScope()
    val r = Scanner.result.value
    val checked = remember { mutableStateMapOf<String, Boolean>() }
    val expanded = remember { mutableStateMapOf<Category, Boolean>() }
    var busy by remember { mutableStateOf<String?>(null) }
    var confirm by remember { mutableStateOf(false) }
    var infoFor by remember { mutableStateOf<Entry?>(null) }

    LaunchedEffect(r?.at) {
        checked.clear()
        r?.categories?.values?.flatten()?.forEach { checked[it.path] = it.preselected }
    }

    fun analyse() {
        if (Scanner.running.value) return
        scope.launch { withContext(Dispatchers.IO) { runCatching { Scanner.run() } } }
    }

    if (r == null) {
        Column(Modifier.fillMaxSize().padding(24.dp)) {
            Text("Nettoyage", style = MaterialTheme.typography.titleLarge)
            Spacer(Modifier.height(8.dp))
            Text(
                "Eternal Pose parcourt tout le stockage pour trouver les dossiers vides, les restes d'applis désinstallées, " +
                    "les dossiers fantômes encore affichés par Android, les caches, les vieilles sauvegardes, les doublons et les gros fichiers. " +
                    "Rien n'est supprimé sans votre accord.",
                style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(20.dp))
            if (Scanner.running.value) {
                Text(Scanner.progress.value, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Spacer(Modifier.height(8.dp)); LinearProgressIndicator(Modifier.fillMaxWidth())
            } else Button(onClick = { analyse() }) { Text("Lancer l'analyse") }
        }
        return
    }

    val all = r.categories.values.flatten()
    val sel = all.filter { checked[it.path] == true }.distinctBy { it.path }
    val selSize = sel.sumOf { it.size }

    Column(Modifier.fillMaxSize()) {
        LazyColumn(Modifier.weight(1f)) {
            item {
                Row(Modifier.fillMaxWidth().padding(start = 20.dp, end = 12.dp, top = 20.dp, bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Nettoyage", style = MaterialTheme.typography.titleLarge)
                        Text("Analyse du ${FileOps.formatDate(r.at)}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    TextButton(onClick = { analyse() }, enabled = !Scanner.running.value) { Text("Relancer") }
                }
                val pre = r.categories.filterKeys { it != Category.GHOSTS }.values.flatten().filter { it.preselected }.distinctBy { it.path }.sumOf { it.size }
                Panel {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("À RÉCUPÉRER SANS RISQUE", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                            Text(FileOps.formatSize(pre), style = MaterialTheme.typography.titleLarge)
                            Text("${r.files} fichiers analysés · ${r.ghosts.size} dossier${if (r.ghosts.size > 1) "s" else ""} fantôme${if (r.ghosts.size > 1) "s" else ""}",
                                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Icon(Icons.Outlined.CleaningServices, null, tint = MaterialTheme.colorScheme.secondary, modifier = Modifier.size(34.dp))
                    }
                }
                if (Scanner.running.value) {
                    Text(Scanner.progress.value, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(horizontal = 20.dp), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    LinearProgressIndicator(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 6.dp))
                }
            }
            r.categories.forEach { (cat, items) ->
                item(key = "cat_" + cat.name) {
                    val catSel = items.filter { checked[it.path] == true }
                    val open = expanded[cat] == true
                    Panel(Modifier.clickable(enabled = items.isNotEmpty()) { expanded[cat] = !open }) {
                        Column {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                val (ic, col) = catLook(cat)
                                androidx.compose.foundation.layout.Box(
                                    Modifier.size(42.dp).clip(androidx.compose.foundation.shape.RoundedCornerShape(12.dp)).background(col.copy(alpha = 0.14f)),
                                    contentAlignment = Alignment.Center,
                                ) { Icon(ic, null, tint = col) }
                                Spacer(Modifier.width(12.dp))
                                Column(Modifier.weight(1f)) {
                                    Text(cat.title, style = MaterialTheme.typography.titleMedium)
                                    Text(
                                        if (items.isEmpty()) "Rien trouvé"
                                        else "${items.size} élément${if (items.size > 1) "s" else ""}" +
                                            (if (cat != Category.GHOSTS) " · ${FileOps.formatSize(items.sumOf { it.size })}" else "") +
                                            " · ${catSel.size} coché${if (catSel.size > 1) "s" else ""}",
                                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                if (items.isNotEmpty()) Icon(if (open) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore, null)
                            }
                            AnimatedVisibility(open) {
                                Column {
                                    Spacer(Modifier.height(8.dp))
                                    Text(cat.text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    Text(
                                        when {
                                            cat == Category.GHOSTS -> "Effet : entrées retirées de l'index, aucun fichier touché."
                                            cat in direct -> "Effet : supprimés directement (rien à perdre)."
                                            cat == Category.JUNK -> "Effet : miniatures effacées directement, le reste mis à la corbeille."
                                            Prefs.useTrash.value -> "Effet : mis à la corbeille."
                                            else -> "Effet : supprimés définitivement (corbeille désactivée)."
                                        },
                                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary,
                                    )
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        TextButton(onClick = { items.forEach { checked[it.path] = true } }) { Text("Tout cocher") }
                                        TextButton(onClick = { items.forEach { checked[it.path] = false } }) { Text("Tout décocher") }
                                    }
                                    HorizontalDivider()
                                }
                            }
                        }
                    }
                }
                if (expanded[cat] == true) {
                    items(items.take(400), key = { cat.name + it.path }) { it2 ->
                        CleanRow(it2, checked[it2.path] == true,
                            onToggle = { checked[it2.path] = !(checked[it2.path] ?: false) },
                            onInfo = if (cat == Category.GHOSTS) null else ({
                                val f = File(it2.path)
                                infoFor = Entry(f.absolutePath, f.name, f.isDirectory, f.length(), f.lastModified(), if (f.isDirectory) f.list()?.size ?: -1 else -1)
                            }),
                            onOpen = if (cat == Category.GHOSTS) null else ({ onOpenFolder(if (it2.isDir) it2.path else File(it2.path).parent ?: FileOps.rootPath) }))
                    }
                    if (items.size > 400) item { Text("… et ${items.size - 400} autres", modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp), style = MaterialTheme.typography.bodySmall) }
                }
            }
            item { Spacer(Modifier.height(24.dp)) }
        }

        Surface(tonalElevation = 3.dp) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("${sel.size} élément${if (sel.size > 1) "s" else ""} coché${if (sel.size > 1) "s" else ""}", style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold)
                    Text("${FileOps.formatSize(selSize)} libérés", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Button(onClick = { confirm = true }, enabled = sel.isNotEmpty() && busy == null) {
                    Icon(Icons.Outlined.CleaningServices, null, Modifier.size(18.dp)); Spacer(Modifier.width(6.dp)); Text("Nettoyer")
                }
            }
        }
    }

    busy?.let { BusyDialog(it) }
    infoFor?.let { e ->
        InfoSheet(e, onDismiss = { infoFor = null }, onOpen = { onOpenFolder(if (e.isDir) e.path else File(e.path).parent ?: FileOps.rootPath) },
            onDelete = { checked[e.path] = true; confirm = true })
    }
    if (confirm) {
        ConfirmDialog(
            "Nettoyer ${sel.size} élément${if (sel.size > 1) "s" else ""} ?",
            "Les dossiers vides et les miniatures sont effacés directement. " +
                (if (Prefs.useTrash.value) "Le reste va à la corbeille, où vous pourrez le restaurer pendant ${Prefs.trashDays.value} jours." else "Le reste est supprimé définitivement (corbeille désactivée).") +
                " Les dossiers fantômes sont seulement retirés de l'index d'Android.",
            "Nettoyer", danger = true,
            onConfirm = {
                scope.launch {
                    busy = "Nettoyage…"
                    val done = HashSet<String>()
                    withContext(Dispatchers.IO) {
                        val byCat = r.categories.mapValues { (_, l) -> l.filter { checked[it.path] == true } }
                        // 1. index fantôme
                        val ghostSel = byCat[Category.GHOSTS].orEmpty().map { it.path }.toSet()
                        val ghosts = r.ghosts.filter { it.folder in ghostSel }
                        if (ghosts.isNotEmpty()) { busy = "Nettoyage de l'index d'Android…"; MediaIndex.clean(ghosts); done += ghostSel }
                        // 2. sans perte : effacement direct
                        busy = "Suppression des dossiers vides et caches…"
                        val directPaths = (direct.flatMap { byCat[it].orEmpty() } + byCat.values.flatten().filter { it.direct }).map { it.path }.distinct()
                        directPaths.forEach { if (FileOps.deleteForever(it)) done += it }
                        // 3. le reste : corbeille
                        busy = "Mise à la corbeille…"
                        val rest = byCat.filterKeys { it != Category.GHOSTS && it !in direct }.values.flatten().map { it.path }.distinct()
                            .filter { p -> p !in done && done.none { p.startsWith("$it/") } }
                        rest.forEach { if (Trash.remove(listOf(it)) > 0) done += it }
                    }
                    Scanner.forget(done)
                    Explorer.reload()
                    busy = null
                    Toasts.show("Nettoyage terminé : ${done.size} élément${if (done.size > 1) "s" else ""} traité${if (done.size > 1) "s" else ""}")
                }
            },
            onDismiss = { confirm = false },
        )
    }
}

@Composable
private fun CleanRow(it: Scanner.Item, checked: Boolean, onToggle: () -> Unit, onInfo: (() -> Unit)?, onOpen: (() -> Unit)?) {
    Row(Modifier.fillMaxWidth().clickable(onClick = onToggle).padding(start = 20.dp, end = 8.dp, top = 2.dp, bottom = 2.dp), verticalAlignment = Alignment.CenterVertically) {
        Checkbox(checked, { onToggle() })
        Column(Modifier.weight(1f).clickable(enabled = onOpen != null) { onOpen?.invoke() }) {
            Text(it.title, style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(it.subtitle + if (it.size > 0 && !it.subtitle.contains(FileOps.formatSize(it.size))) " · ${FileOps.formatSize(it.size)}" else "",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
        if (onInfo != null) IconButton(onClick = onInfo) { Icon(Icons.Outlined.Info, "Fiche", tint = MaterialTheme.colorScheme.onSurfaceVariant) }
    }
}

@Composable
private fun catLook(c: Category): Pair<androidx.compose.ui.graphics.vector.ImageVector, androidx.compose.ui.graphics.Color> = when (c) {
    Category.GHOSTS -> Icons.Outlined.Layers to verdictColor(com.thousandlabs.eternalpose.data.Verdict.UNKNOWN)
    Category.EMPTY -> Icons.Outlined.FolderOff to verdictColor(com.thousandlabs.eternalpose.data.Verdict.EMPTY)
    Category.LEFTOVERS -> Icons.Outlined.Apps to verdictColor(com.thousandlabs.eternalpose.data.Verdict.LEFTOVER)
    Category.JUNK -> Icons.Outlined.CleaningServices to verdictColor(com.thousandlabs.eternalpose.data.Verdict.SAFE)
    Category.WHATSAPP -> Icons.AutoMirrored.Outlined.Chat to kindColor(com.thousandlabs.eternalpose.data.Kind.APK)
    Category.APK -> Icons.Outlined.Android to kindColor(com.thousandlabs.eternalpose.data.Kind.APK)
    Category.LARGE -> Icons.Outlined.Storage to kindColor(com.thousandlabs.eternalpose.data.Kind.VIDEO)
    Category.DUPLICATES -> Icons.Outlined.ContentCopy to kindColor(com.thousandlabs.eternalpose.data.Kind.DOC)
    Category.OLD_DOWNLOADS -> Icons.Outlined.Download to kindColor(com.thousandlabs.eternalpose.data.Kind.ARCHIVE)
}
