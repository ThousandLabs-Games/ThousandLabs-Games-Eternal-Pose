package com.thousandlabs.eternalpose.ui

import android.content.ActivityNotFoundException
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.DriveFileMove
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.automirrored.outlined.Sort
import androidx.compose.material.icons.outlined.Bookmark
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.ContentPaste
import androidx.compose.material.icons.outlined.CreateNewFolder
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.DriveFileRenameOutline
import androidx.compose.material.icons.outlined.FolderOff
import androidx.compose.material.icons.outlined.FolderZip
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.automirrored.outlined.ViewList
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.SelectAll
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.Unarchive
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.thousandlabs.eternalpose.data.Entry
import com.thousandlabs.eternalpose.data.FileOps
import com.thousandlabs.eternalpose.data.Knowledge
import com.thousandlabs.eternalpose.data.MediaIndex
import com.thousandlabs.eternalpose.data.Prefs
import com.thousandlabs.eternalpose.data.Trash
import com.thousandlabs.eternalpose.shizuku.ShizukuBridge
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

/** État de l'explorateur, gardé quand on change d'onglet. */
object Explorer {
    val path = mutableStateOf("")
    val clipboard = mutableStateOf<List<String>>(emptyList())
    val clipMove = mutableStateOf(false)
    val refresh = mutableIntStateOf(0)
    fun open(p: String) { path.value = p }
    fun reload() { refresh.intValue++ }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExplorerScreen(onOpenSettings: () -> Unit) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    if (Explorer.path.value.isEmpty()) Explorer.path.value = FileOps.rootPath
    val path = Explorer.path.value
    val showHidden = Prefs.showHidden.value

    var entries by remember { mutableStateOf<List<Entry>?>(null) }
    var unreadable by remember { mutableStateOf(false) }
    val sizes = remember { mutableStateMapOf<String, Long>() }
    val selection = remember { mutableStateMapOf<String, Entry>() }
    var busy by remember { mutableStateOf<String?>(null) }
    var actionFor by remember { mutableStateOf<Entry?>(null) }
    var infoFor by remember { mutableStateOf<Entry?>(null) }
    var renameFor by remember { mutableStateOf<Entry?>(null) }
    var newFolder by remember { mutableStateOf(false) }
    var zipFor by remember { mutableStateOf<List<String>?>(null) }
    var deleteFor by remember { mutableStateOf<List<Entry>?>(null) }
    var sortDialog by remember { mutableStateOf(false) }
    var menu by remember { mutableStateOf(false) }
    var searching by remember { mutableStateOf(false) }
    var query by remember { mutableStateOf("") }
    var results by remember { mutableStateOf<List<Entry>>(emptyList()) }
    var searchRunning by remember { mutableStateOf(false) }
    var searchJob by remember { mutableStateOf<Job?>(null) }
    val listState = rememberLazyListState()

    LaunchedEffect(path, showHidden, Explorer.refresh.intValue, ShizukuBridge.state.value) {
        val l = withContext(Dispatchers.IO) { FileOps.list(path, showHidden) }
        unreadable = l == null
        entries = l
        selection.clear()
        listState.scrollToItem(0)
    }
    LaunchedEffect(entries, Prefs.folderSizes.value) {
        if (!Prefs.folderSizes.value) return@LaunchedEffect
        entries?.filter { it.isDir && !it.viaShizuku && it.path !in sizes }?.forEach { e ->
            sizes[e.path] = withContext(Dispatchers.IO) { FileOps.sizeOf(File(e.path)) }
        }
    }
    val sorted = remember(entries, Prefs.sort.value, Prefs.sortDesc.value, Prefs.foldersFirst.value, sizes.size) {
        FileOps.sort(entries.orEmpty(), Prefs.sort.value, Prefs.sortDesc.value, Prefs.foldersFirst.value, sizes)
    }
    val selectionMode = selection.isNotEmpty()

    fun run(label: String, block: suspend () -> Unit) {
        scope.launch {
            busy = label
            try { withContext(Dispatchers.IO) { block() } } finally { busy = null; Explorer.reload() }
        }
    }

    fun openEntry(e: Entry) {
        if (e.isDir) { Explorer.open(e.path); return }
        if (e.viaShizuku) { Toasts.show("Copiez d'abord ce fichier hors d'Android/data pour l'ouvrir."); return }
        try { ctx.startActivity(FileOps.openIntent(ctx, File(e.path))) }
        catch (_: ActivityNotFoundException) { Toasts.show("Aucune appli ne sait ouvrir ce type de fichier.") }
        catch (_: Exception) { Toasts.show("Impossible d'ouvrir ce fichier.") }
    }

    fun goUp(): Boolean {
        if (path == FileOps.rootPath || !path.startsWith(FileOps.rootPath)) return false
        Explorer.open(path.substringBeforeLast('/'))
        return true
    }

    BackHandler(enabled = selectionMode || searching || path != FileOps.rootPath) {
        when {
            selectionMode -> selection.clear()
            searching -> { searching = false; searchJob?.cancel(); query = ""; results = emptyList() }
            else -> goUp()
        }
    }

    fun startSearch() {
        searchJob?.cancel()
        val q = query.trim().lowercase()
        if (q.length < 2) { results = emptyList(); return }
        searchJob = scope.launch {
            searchRunning = true
            results = emptyList()
            val found = ArrayList<Entry>()
            withContext(Dispatchers.IO) {
                val stack = ArrayDeque<File>().apply { add(File(path)) }
                var lastPush = 0
                while (stack.isNotEmpty()) {
                    currentCoroutineContext().ensureActive()
                    val d = stack.removeLast()
                    val kids = d.listFiles() ?: continue
                    for (k in kids) {
                        if (!showHidden && k.name.startsWith(".")) continue
                        if (k.isDirectory) stack.add(k)
                        if (k.name.lowercase().contains(q)) {
                            found += Entry(k.absolutePath, k.name, k.isDirectory, if (k.isDirectory) 0 else k.length(), k.lastModified(),
                                if (k.isDirectory) (k.list()?.size ?: -1) else -1)
                        }
                    }
                    if (found.size != lastPush && found.size - lastPush >= 20) { lastPush = found.size; val snap = found.toList(); withContext(Dispatchers.Main) { results = snap } }
                    if (found.size > 2000) break
                }
            }
            results = found.toList()
            searchRunning = false
        }
    }

    Column(Modifier.fillMaxSize()) {
        // Barre du haut
        Surface(color = MaterialTheme.colorScheme.background) {
            Column {
                when {
                    selectionMode -> Row(Modifier.fillMaxWidth().height(56.dp).padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = { selection.clear() }) { Icon(Icons.Outlined.Close, "Annuler la sélection") }
                        Text("${selection.size} sélectionné${if (selection.size > 1) "s" else ""}", style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                        IconButton(onClick = { sorted.forEach { selection[it.path] = it } }) { Icon(Icons.Outlined.SelectAll, "Tout sélectionner") }
                        IconButton(onClick = {
                            val files = selection.values.filter { !it.isDir && !it.viaShizuku }.map { File(it.path) }
                            if (files.isEmpty()) Toasts.show("Seuls les fichiers peuvent être partagés.")
                            else runCatching { ctx.startActivity(FileOps.shareIntent(ctx, files)) }
                        }) { Icon(Icons.Outlined.Share, "Partager") }
                        IconButton(onClick = { deleteFor = selection.values.toList() }) { Icon(Icons.Outlined.Delete, "Supprimer") }
                    }
                    searching -> Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = { searching = false; searchJob?.cancel(); query = ""; results = emptyList() }) { Icon(Icons.AutoMirrored.Outlined.ArrowBack, "Fermer la recherche") }
                        TextField(
                            query, { query = it }, singleLine = true, modifier = Modifier.weight(1f),
                            placeholder = { Text("Chercher dans ${File(path).name.ifEmpty { "le stockage" }}") },
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                            keyboardActions = KeyboardActions(onSearch = { startSearch() }),
                            colors = TextFieldDefaults.colors(focusedContainerColor = Color.Transparent, unfocusedContainerColor = Color.Transparent),
                        )
                        IconButton(onClick = { startSearch() }) { Icon(Icons.Outlined.Search, "Chercher") }
                    }
                    else -> Row(Modifier.fillMaxWidth().height(56.dp).padding(start = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                        if (path != FileOps.rootPath) IconButton(onClick = { goUp() }) { Icon(Icons.AutoMirrored.Outlined.ArrowBack, "Dossier parent") }
                        else Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(if (path == FileOps.rootPath) "Stockage interne" else File(path).name, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            entries?.let { Text("${it.size} élément${if (it.size > 1) "s" else ""}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                        }
                        IconButton(onClick = { searching = true }) { Icon(Icons.Outlined.Search, "Chercher") }
                        IconButton(onClick = { Prefs.update(Prefs.grid, "grid", !Prefs.grid.value) }) {
                            Icon(if (Prefs.grid.value) Icons.AutoMirrored.Outlined.ViewList else Icons.Outlined.GridView, if (Prefs.grid.value) "Afficher en liste" else "Afficher en grille")
                        }
                        IconButton(onClick = { sortDialog = true }) { Icon(Icons.AutoMirrored.Outlined.Sort, "Trier") }
                        Box {
                            IconButton(onClick = { menu = true }) { Icon(Icons.Outlined.MoreVert, "Plus") }
                            DropdownMenu(menu, { menu = false }) {
                                MenuItem(Icons.Outlined.CreateNewFolder, "Nouveau dossier") { menu = false; newFolder = true }
                                MenuItem(Icons.Outlined.Info, "Fiche de ce dossier") {
                                    menu = false; val f = File(path)
                                    infoFor = Entry(path, if (path == FileOps.rootPath) "Stockage interne" else f.name, true, 0, f.lastModified(), f.list()?.size ?: -1)
                                }
                                val fav = path in Prefs.favorites.value
                                MenuItem(if (fav) Icons.Outlined.Bookmark else Icons.Outlined.BookmarkBorder, if (fav) "Retirer des favoris" else "Ajouter aux favoris") {
                                    menu = false; Prefs.toggleFavorite(path)
                                }
                                MenuItem(if (showHidden) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility, if (showHidden) "Masquer les fichiers cachés" else "Afficher les fichiers cachés") {
                                    menu = false; Prefs.update(Prefs.showHidden, "show_hidden", !showHidden)
                                }
                                MenuItem(Icons.Outlined.Refresh, "Faire relire ce dossier par Android") {
                                    menu = false
                                    run("Mise à jour de l'index…") { MediaIndex.rescan(File(path)) }
                                    Toasts.show("Android relit ce dossier : la galerie et les fenêtres d'enregistrement seront à jour.")
                                }
                            }
                        }
                    }
                }
                if (!searching) Breadcrumbs(path)
                if (busy != null || searchRunning) LinearProgressIndicator(Modifier.fillMaxWidth().height(2.dp))
            }
        }

        // Contenu
        Box(Modifier.weight(1f)) {
            val list = if (searching) results else sorted
            when {
                !searching && entries == null && !unreadable -> {}
                !searching && FileOps.isRestricted(path) && list.isEmpty() && !ShizukuBridge.ready() -> RestrictedNotice(onOpenSettings)
                !searching && unreadable -> EmptyState(Icons.Outlined.Lock, "Dossier illisible", "Android ne laisse pas lire ce dossier.")
                list.isEmpty() -> if (searching) {
                    if (!searchRunning && query.length >= 2 && searchJob != null) EmptyState(Icons.Outlined.Search, "Aucun résultat", "Rien ne correspond à « $query » ici.")
                } else EmptyState(Icons.Outlined.FolderOff, "Dossier vide", "Ce dossier ne contient rien" + (if (!showHidden) " de visible. Des fichiers cachés peuvent exister." else "."))
                else -> {
                    val onClickE: (Entry) -> Unit = { e ->
                        if (selectionMode) { if (e.path in selection) selection.remove(e.path) else selection[e.path] = e }
                        else { if (searching && e.isDir) { searching = false; query = ""; results = emptyList() }; openEntry(e) }
                    }
                    val onLongE: (Entry) -> Unit = { e -> if (e.path in selection) selection.remove(e.path) else selection[e.path] = e }
                    fun subOf(e: Entry) = buildString {
                        if (searching) append(FileOps.displayPath(e.path.substringBeforeLast('/'))).append(" · ")
                        if (e.isDir) {
                            val s = sizes[e.path]
                            if (s != null) append(FileOps.formatSize(s)).append(" · ")
                            if (e.childCount >= 0) append("${e.childCount} élément${if (e.childCount > 1) "s" else ""}")
                        } else append(FileOps.formatSize(e.size)).append(" · ").append(FileOps.formatDay(e.modified))
                    }
                    if (Prefs.grid.value && !searching) LazyVerticalGrid(
                        columns = GridCells.Adaptive(104.dp), modifier = Modifier.fillMaxSize(),
                        contentPadding = androidx.compose.foundation.layout.PaddingValues(start = 8.dp, end = 8.dp, top = 4.dp, bottom = 96.dp),
                    ) {
                        items(list, key = { it.path }) { e ->
                            val label = if (Prefs.explanations.value) remember(e.path, e.childCount) { Knowledge.quickLabel(e) } else null
                            EntryTile(e, label, e.path in selection, selectionMode, onClick = { onClickE(e) }, onLongClick = { onLongE(e) })
                        }
                    } else LazyColumn(state = listState, modifier = Modifier.fillMaxSize()) {
                        items(list, key = { it.path }) { e ->
                            val label = if (Prefs.explanations.value) remember(e.path, e.childCount) { Knowledge.quickLabel(e) } else null
                            EntryRow(
                                e, subOf(e), label,
                                selected = e.path in selection,
                                selectionMode = selectionMode,
                                onClick = { onClickE(e) },
                                onLongClick = { onLongE(e) },
                                onMore = { actionFor = e },
                                onInfo = if (Prefs.explanations.value) ({ infoFor = e }) else null,
                            )
                        }
                        item { Spacer(Modifier.height(96.dp)) }
                    }
                }
            }
            if (!selectionMode && !searching && Explorer.clipboard.value.isEmpty() && !unreadable && !(FileOps.isRestricted(path) && !ShizukuBridge.ready())) {
                FloatingActionButton(
                    onClick = { newFolder = true },
                    containerColor = MaterialTheme.colorScheme.primary, contentColor = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.align(Alignment.BottomEnd).padding(18.dp),
                ) { Icon(Icons.Outlined.CreateNewFolder, "Nouveau dossier") }
            }
        }

        // Barre de collage / sélection
        val clip = Explorer.clipboard.value
        if (selectionMode) {
            Surface(tonalElevation = 3.dp) {
                Row(Modifier.fillMaxWidth().padding(8.dp), horizontalArrangement = Arrangement.SpaceEvenly) {
                    BarAction(Icons.Outlined.ContentCopy, "Copier") { Explorer.clipboard.value = selection.keys.toList(); Explorer.clipMove.value = false; selection.clear() }
                    BarAction(Icons.AutoMirrored.Outlined.DriveFileMove, "Déplacer") { Explorer.clipboard.value = selection.keys.toList(); Explorer.clipMove.value = true; selection.clear() }
                    BarAction(Icons.Outlined.FolderZip, "Compresser") { zipFor = selection.keys.toList() }
                    if (selection.size == 1) BarAction(Icons.Outlined.Info, "Fiche") { infoFor = selection.values.first() }
                }
            }
        } else if (clip.isNotEmpty() && !searching) {
            Surface(tonalElevation = 3.dp) {
                Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("${clip.size} élément${if (clip.size > 1) "s" else ""} à ${if (Explorer.clipMove.value) "déplacer" else "copier"}", style = MaterialTheme.typography.bodyLarge)
                        Text("Ouvrez le dossier de destination", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    TextButton(onClick = { Explorer.clipboard.value = emptyList() }) { Text("Annuler") }
                    TextButton(onClick = {
                        val move = Explorer.clipMove.value
                        Explorer.clipboard.value = emptyList()
                        run(if (move) "Déplacement…" else "Copie…") {
                            val n = FileOps.transfer(clip, path, move) { busy = (if (move) "Déplacement : " else "Copie : ") + it }
                            withContext(Dispatchers.Main) { Toasts.show("$n élément${if (n > 1) "s" else ""} ${if (move) "déplacé" else "copié"}${if (n > 1) "s" else ""}") }
                        }
                    }) { Icon(Icons.Outlined.ContentPaste, null, Modifier.size(18.dp)); Spacer(Modifier.width(6.dp)); Text("Coller ici", fontWeight = FontWeight.SemiBold) }
                }
            }
        }
    }

    // Fenêtres
    busy?.let { BusyDialog(it) }

    actionFor?.let { e ->
        ActionSheet(e,
            onDismiss = { actionFor = null },
            onOpen = { openEntry(e) },
            onInfo = { infoFor = e },
            onRename = { renameFor = e },
            onCopy = { Explorer.clipboard.value = listOf(e.path); Explorer.clipMove.value = false },
            onMove = { Explorer.clipboard.value = listOf(e.path); Explorer.clipMove.value = true },
            onZip = { zipFor = listOf(e.path) },
            onUnzip = {
                run("Extraction…") {
                    val d = FileOps.unzip(File(e.path)) { busy = "Extraction : $it" }
                    withContext(Dispatchers.Main) { Toasts.show(if (d != null) "Archive extraite dans « ${d.name} »" else "Extraction impossible (archive abîmée ou protégée).") }
                }
            },
            onShare = { runCatching { ctx.startActivity(FileOps.shareIntent(ctx, listOf(File(e.path)))) } },
            onFavorite = { Prefs.toggleFavorite(e.path) },
            onDelete = { deleteFor = listOf(e) },
        )
    }

    infoFor?.let { e ->
        InfoSheet(e, onDismiss = { infoFor = null },
            onOpen = if (e.path != path) ({ openEntry(e) }) else null,
            onDelete = { deleteFor = listOf(e) })
    }

    renameFor?.let { e ->
        TextInputDialog("Renommer", e.name, "Renommer", onConfirm = { name ->
            run("Renommage…") {
                val r = FileOps.rename(e.path, name)
                withContext(Dispatchers.Main) { if (r == null) Toasts.show("Nom impossible ou déjà utilisé.") }
            }
        }, onDismiss = { renameFor = null })
    }

    if (newFolder) TextInputDialog("Nouveau dossier", "", "Créer", onConfirm = { name ->
        run("Création…") {
            val ok = FileOps.mkdir(path, name)
            withContext(Dispatchers.Main) { if (!ok) Toasts.show("Nom impossible ou déjà utilisé.") }
        }
    }, onDismiss = { newFolder = false })

    zipFor?.let { paths ->
        val base = if (paths.size == 1) File(paths[0]).nameWithoutExtension else File(path).name.ifEmpty { "Archive" }
        TextInputDialog("Compresser en ZIP", "$base.zip", "Compresser", onConfirm = { name ->
            selection.clear()
            run("Compression…") {
                val target = FileOps.uniqueTarget(File(path), if (name.endsWith(".zip", true)) name else "$name.zip")
                val ok = FileOps.zip(paths, target) { busy = "Compression : $it" }
                withContext(Dispatchers.Main) { Toasts.show(if (ok) "Archive « ${target.name} » créée" else "Compression impossible.") }
            }
        }, onDismiss = { zipFor = null })
    }

    deleteFor?.let { list ->
        val forever = !Prefs.useTrash.value || list.any { FileOps.isRestricted(it.path) || it.path.startsWith(Trash.dir.absolutePath) }
        val doIt = {
            selection.clear()
            run("Suppression…") {
                val n = Trash.remove(list.map { it.path })
                val prot = list.count { FileOps.isProtected(it.path) }
                withContext(Dispatchers.Main) {
                    Toasts.show(if (prot > 0) "Dossier indispensable à Android : il n'a pas été supprimé."
                        else "$n élément${if (n > 1) "s" else ""} " + if (forever) "supprimé${if (n > 1) "s" else ""}" else "mis à la corbeille")
                }
            }
        }
        if (Prefs.confirmDelete.value || forever) {
            val what = if (list.size == 1) "« ${list[0].name} »" else "${list.size} éléments"
            ConfirmDialog(
                if (forever) "Supprimer définitivement ?" else "Mettre à la corbeille ?",
                if (forever) "$what sera effacé sans possibilité de retour." else "$what pourra être restauré depuis la corbeille pendant ${Prefs.trashDays.value} jours.",
                if (forever) "Supprimer" else "Mettre à la corbeille", danger = true,
                onConfirm = { doIt() }, onDismiss = { deleteFor = null },
            )
        } else LaunchedEffect(list) { deleteFor = null; doIt() }
    }

    if (sortDialog) SortDialog { sortDialog = false }
}

@Composable
private fun MenuItem(icon: ImageVector, text: String, onClick: () -> Unit) {
    DropdownMenuItem(text = { Text(text) }, leadingIcon = { Icon(icon, null) }, onClick = onClick)
}

@Composable
private fun BarAction(icon: ImageVector, label: String, onClick: () -> Unit) {
    Column(
        Modifier.clip(RoundedCornerShape(12.dp)).clickable(onClick = onClick).padding(horizontal = 12.dp, vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(icon, null, tint = MaterialTheme.colorScheme.primary)
        Text(label, style = MaterialTheme.typography.labelSmall)
    }
}

@Composable
private fun Breadcrumbs(path: String) {
    val root = FileOps.rootPath
    if (!path.startsWith(root)) return
    val parts = FileOps.relative(path).split('/').filter { it.isNotEmpty() }
    val scroll = rememberScrollState()
    LaunchedEffect(path) { scroll.animateScrollTo(scroll.maxValue) }
    Row(
        Modifier.fillMaxWidth().horizontalScroll(scroll).padding(horizontal = 12.dp).padding(bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Crumb("Stockage", parts.isEmpty()) { Explorer.open(root) }
        var acc = root
        parts.forEachIndexed { i, p ->
            acc = "$acc/$p"
            val target = acc
            Icon(Icons.Outlined.ChevronRight, null, tint = MaterialTheme.colorScheme.outline, modifier = Modifier.size(16.dp))
            Crumb(p, i == parts.lastIndex) { Explorer.open(target) }
        }
    }
}

@Composable
private fun Crumb(text: String, current: Boolean, onClick: () -> Unit) {
    Text(
        text, style = MaterialTheme.typography.bodySmall,
        color = if (current) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
        fontWeight = if (current) FontWeight.SemiBold else FontWeight.Normal,
        modifier = Modifier.clip(RoundedCornerShape(8.dp)).clickable(onClick = onClick).padding(horizontal = 6.dp, vertical = 4.dp),
    )
}

@Composable
private fun RestrictedNotice(onOpenSettings: () -> Unit) {
    Column(Modifier.fillMaxWidth().padding(24.dp)) {
        Icon(Icons.Outlined.Lock, null, tint = MaterialTheme.colorScheme.secondary, modifier = Modifier.size(40.dp))
        Spacer(Modifier.height(12.dp))
        Text("Dossier verrouillé par Android", style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.height(6.dp))
        Text(
            "Depuis Android 11, Android/data et Android/obb sont cachés à tous les gestionnaires de fichiers, y compris Files de Google. " +
                "Ce dossier n'est donc pas vide : il est seulement invisible.\n\nPour l'ouvrir, Eternal Pose peut passer par Shizuku, une petite appli gratuite " +
                "qui se démarre avec le débogage sans fil. Le guide des réglages explique comment faire.",
            style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(4.dp))
        Text("État de Shizuku : ${ShizukuBridge.state.value.label}.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (ShizukuBridge.state.value == ShizukuBridge.State.NO_PERMISSION) {
                TextButton(onClick = { ShizukuBridge.requestPermission() }) { Text("Autoriser Shizuku") }
            }
            TextButton(onClick = onOpenSettings) { Text("Ouvrir les réglages") }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ActionSheet(
    e: Entry, onDismiss: () -> Unit, onOpen: () -> Unit, onInfo: () -> Unit, onRename: () -> Unit, onCopy: () -> Unit,
    onMove: () -> Unit, onZip: () -> Unit, onUnzip: () -> Unit, onShare: () -> Unit, onFavorite: () -> Unit, onDelete: () -> Unit,
) {
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Row(Modifier.padding(horizontal = 20.dp).padding(bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            FileThumb(e, 36); Spacer(Modifier.width(12.dp))
            Text(e.name, style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
        val act: (() -> Unit) -> () -> Unit = { f -> { onDismiss(); f() } }
        SheetItem(Icons.AutoMirrored.Outlined.OpenInNew, if (e.isDir) "Ouvrir" else "Ouvrir avec…", act(onOpen))
        SheetItem(Icons.Outlined.Info, "Fiche : qu'est-ce que c'est ?", act(onInfo))
        if (!e.isDir && !e.viaShizuku) SheetItem(Icons.Outlined.Share, "Partager", act(onShare))
        SheetItem(Icons.Outlined.DriveFileRenameOutline, "Renommer", act(onRename))
        SheetItem(Icons.Outlined.ContentCopy, "Copier", act(onCopy))
        SheetItem(Icons.AutoMirrored.Outlined.DriveFileMove, "Déplacer", act(onMove))
        if (!e.viaShizuku) SheetItem(Icons.Outlined.FolderZip, "Compresser en ZIP", act(onZip))
        if (!e.isDir && e.ext == "zip") SheetItem(Icons.Outlined.Unarchive, "Extraire ici", act(onUnzip))
        if (e.isDir) {
            val fav = e.path in Prefs.favorites.value
            SheetItem(if (fav) Icons.Outlined.Bookmark else Icons.Outlined.BookmarkBorder, if (fav) "Retirer des favoris" else "Ajouter aux favoris", act(onFavorite))
        }
        SheetItem(Icons.Outlined.Delete, "Supprimer", act(onDelete), danger = true)
        Spacer(Modifier.height(24.dp))
    }
}

@Composable
private fun SheetItem(icon: ImageVector, text: String, onClick: () -> Unit, danger: Boolean = false) {
    val c = if (danger) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface
    ListItem(
        headlineContent = { Text(text, color = c) },
        leadingContent = { Icon(icon, null, tint = if (danger) c else MaterialTheme.colorScheme.onSurfaceVariant) },
        modifier = Modifier.clickable(onClick = onClick),
    )
}

@Composable
private fun SortDialog(onDismiss: () -> Unit) {
    val modes = listOf("Nom", "Date de modification", "Taille", "Type")
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Trier") },
        text = {
            Column {
                modes.forEachIndexed { i, m ->
                    Row(Modifier.fillMaxWidth().clickable { Prefs.updateInt(Prefs.sort, "sort", i) }, verticalAlignment = Alignment.CenterVertically) {
                        RadioButton(Prefs.sort.value == i, { Prefs.updateInt(Prefs.sort, "sort", i) }); Text(m)
                    }
                }
                Spacer(Modifier.height(8.dp))
                SwitchRow("Ordre inversé", Prefs.sortDesc.value) { Prefs.update(Prefs.sortDesc, "sort_desc", it) }
                SwitchRow("Dossiers en premier", Prefs.foldersFirst.value) { Prefs.update(Prefs.foldersFirst, "folders_first", it) }
                SwitchRow("Taille des dossiers", Prefs.folderSizes.value) { Prefs.update(Prefs.folderSizes, "folder_sizes", it) }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("OK") } },
    )
}

@Composable
fun SwitchRow(text: String, checked: Boolean, sub: String? = null, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().clickable { onChange(!checked) }.padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(text, style = MaterialTheme.typography.bodyLarge)
            if (sub != null) Text(sub, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Spacer(Modifier.width(12.dp))
        Switch(checked, onChange)
    }
}

/** Petite pastille colorée, utilisée dans l'analyse. */
@Composable
fun Dot(c: Color) { Box(Modifier.size(10.dp).clip(RoundedCornerShape(5.dp)).background(c)) }
