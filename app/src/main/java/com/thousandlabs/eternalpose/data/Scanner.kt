package com.thousandlabs.eternalpose.data

import androidx.compose.runtime.mutableStateOf
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import java.io.File
import java.io.RandomAccessFile
import java.security.MessageDigest

/** Analyse complète du stockage : place occupée et tout ce qui peut être nettoyé. */
object Scanner {

    enum class Category(val title: String, val text: String) {
        GHOSTS("Dossiers fantômes", "Dossiers et fichiers supprimés que l'index d'Android croit encore présents. Ce sont eux qui s'affichent encore quand vous enregistrez un fichier. Le nettoyage retire seulement ces entrées de l'index : aucun fichier n'est touché."),
        EMPTY("Dossiers vides", "Dossiers qui ne contiennent aucun fichier. Les dossiers standard d'Android sont exclus, car il les recrée."),
        LEFTOVERS("Restes d'applis désinstallées", "Dossiers créés par des applis qui ne sont plus sur votre téléphone. Ceux qui pèsent lourd ou qui sont dans Android/media peuvent contenir vos photos : ils ne sont pas présélectionnés."),
        JUNK("Miniatures, caches et fichiers temporaires", "Miniatures et corbeille de la galerie sont effacées directement ; le reste passe par la corbeille par précaution."),
        WHATSAPP("Anciennes sauvegardes WhatsApp", "Copies datées de vos discussions. La sauvegarde la plus récente n'est jamais proposée."),
        APK("Installateurs d'applis (APK)", "Fichiers d'installation. Ceux dont l'appli est déjà installée sont présélectionnés."),
        LARGE("Gros fichiers", "Fichiers de plus de 50 Mo, du plus gros au plus petit. Rien n'est présélectionné."),
        DUPLICATES("Doublons", "Fichiers strictement identiques. Le plus ancien de chaque groupe est gardé ; les copies sont présélectionnées."),
        OLD_DOWNLOADS("Vieux téléchargements", "Fichiers du dossier Téléchargements non modifiés depuis plus de 6 mois. Rien n'est présélectionné."),
    }

    data class Item(
        val path: String, val title: String, val subtitle: String, val size: Long,
        val isDir: Boolean, val preselected: Boolean, val group: Int = -1,
        /** Effacé sans passer par la corbeille : seulement ce qui se recrée tout seul (miniatures, corbeille de la galerie). */
        val direct: Boolean = false,
    )

    data class Result(
        val at: Long,
        val categories: Map<Category, List<Item>>,
        val ghosts: List<MediaIndex.Ghost>,
        val kindSizes: Map<Kind, Long>,
        val topFolders: List<Pair<String, Long>>,
        val files: Int,
        val scannedSize: Long,
    )

    val result = mutableStateOf<Result?>(null)
    val running = mutableStateOf(false)
    val progress = mutableStateOf("")

    private val standard = setOf(
        "android", "dcim", "pictures", "movies", "music", "download", "documents", "podcasts", "ringtones",
        "alarms", "notifications", "audiobooks", "recordings", ".eternalpose", "dcim/camera", "dcim/screenshots", "pictures/screenshots",
    )
    // dossiers cachés reconnus partout ; noms ordinaires (cache, logs…) seulement dans les dossiers d'applis,
    // pour ne jamais toucher un dossier « Logs » ou « Temp » créé par l'utilisateur
    private val thumbNames = setOf(".thumbnails", ".thumbs", ".statusthumbs", ".stickerthumbs")
    private val dottedJunk = thumbNames + setOf(".cache", ".tmp", ".shared", ".trash")
    private val plainJunk = setOf("cache", "temp", "tmp", "log", "logs")
    private val waOld = Regex("""msgstore-\d{4}-\d{2}-\d{2}\..*""")
    private const val LARGE = 50L * 1024 * 1024
    private const val MONTHS6 = 183L * 86_400_000L

    private class Acc {
        val empty = ArrayList<Item>()
        val junk = ArrayList<Item>()
        val wa = ArrayList<Item>()
        val apk = ArrayList<Item>()
        val large = ArrayList<Item>()
        val oldDl = ArrayList<Item>()
        val bySize = HashMap<Long, MutableList<File>>()
        val kind = HashMap<Kind, Long>()
        val top = HashMap<String, Long>()
        var files = 0
        var size = 0L
        val now = System.currentTimeMillis()
    }

    suspend fun run(): Result {
        running.value = true
        try {
            Apps.load(force = true)
            val root = FileOps.root
            val acc = Acc()
            progress.value = "Lecture des dossiers…"
            walk(root, acc, root.absolutePath, 0)

            progress.value = "Recherche des restes d'applis…"
            val leftovers = leftovers(root)

            progress.value = "Recherche des doublons…"
            val dups = duplicates(acc.bySize)

            progress.value = "Lecture de l'index d'Android…"
            val ghosts = runCatching { MediaIndex.ghosts() }.getOrDefault(emptyList())

            // la sauvegarde WhatsApp la plus récente n'est jamais proposée (déjà exclue par le nom sans date)
            val cats = linkedMapOf(
                Category.GHOSTS to ghosts.map { Item(it.folder, it.folder.substringAfterLast('/'), "${FileOps.displayPath(it.folder)} · ${it.entries} entrée${if (it.entries > 1) "s" else ""} dans l'index", 0, true, true) },
                Category.EMPTY to acc.empty,
                Category.LEFTOVERS to leftovers,
                Category.JUNK to acc.junk.sortedByDescending { it.size },
                Category.WHATSAPP to acc.wa.sortedByDescending { it.size },
                Category.APK to acc.apk.sortedByDescending { it.size },
                Category.LARGE to acc.large.sortedByDescending { it.size }.take(150),
                Category.DUPLICATES to dups,
                Category.OLD_DOWNLOADS to acc.oldDl.sortedByDescending { it.size },
            )
            val r = Result(System.currentTimeMillis(), cats, ghosts, acc.kind,
                acc.top.entries.sortedByDescending { it.value }.map { it.key to it.value }, acc.files, acc.size)
            result.value = r
            return r
        } finally {
            running.value = false
            progress.value = ""
        }
    }

    /** Parcourt un dossier ; renvoie vrai s'il contient au moins un vrai fichier. */
    private suspend fun walk(dir: File, acc: Acc, rootPath: String, depth: Int): Boolean {
        currentCoroutineContext().ensureActive()
        val kids = dir.listFiles() ?: return true // illisible : considéré comme non vide
        val rel = dir.absolutePath.removePrefix(rootPath).trimStart('/')
        val relLow = rel.lowercase()
        if (depth <= 2 && acc.files % 50 == 0) progress.value = if (rel.isEmpty()) "Stockage interne" else rel
        val inTrash = relLow.startsWith(".eternalpose")
        val dirNameLow = dir.name.lowercase()
        val inAppMedia = relLow.startsWith("android/media/")
        val isJunkDir = depth > 0 && !inTrash && (dirNameLow in dottedJunk || (dirNameLow in plainJunk && inAppMedia))
        var hasFile = false
        var junkSize = 0L
        val topKey = rel.substringBefore('/').ifEmpty { null }

        for (k in kids) {
            if (k.isDirectory) {
                if (depth == 0 && k.name.equals("Android", true)) {
                    // Android/media : parcouru ; Android/data et obb : inaccessibles sans Shizuku
                    hasFile = true
                    File(k, "media").takeIf { it.isDirectory }?.let { walk(it, acc, rootPath, depth + 2) }
                    continue
                }
                val sub = walk(k, acc, rootPath, depth + 1)
                if (sub) hasFile = true
            } else {
                val len = k.length()
                val nameLow = k.name.lowercase()
                if (nameLow == ".nomedia" && len == 0L) continue
                hasFile = true
                acc.files++; acc.size += len
                val kind = FileOps.kindOf(k.name)
                acc.kind[kind] = (acc.kind[kind] ?: 0L) + len
                if (topKey != null) acc.top[topKey] = (acc.top[topKey] ?: 0L) + len
                if (inTrash) continue
                if (isJunkDir) { junkSize += len; continue }
                val path = k.absolutePath
                val age = acc.now - k.lastModified()
                when {
                    nameLow.startsWith(".trashed-") -> acc.junk += Item(path, k.name.removePrefix(".trashed-").substringAfter('-'), "Corbeille de la galerie · ${FileOps.displayPath(dir.absolutePath)}", len, false, true, direct = true)
                    nameLow.startsWith(".pending-") && age > 86_400_000L -> acc.junk += Item(path, k.name, "Enregistrement resté bloqué · ${FileOps.displayPath(dir.absolutePath)}", len, false, true)
                    nameLow.startsWith("thumbdata") -> acc.junk += Item(path, k.name, "Miniatures de la galerie · ${FileOps.displayPath(dir.absolutePath)}", len, false, true, direct = true)
                    nameLow.endsWith(".tmp") || nameLow.endsWith(".part") || nameLow.endsWith(".crdownload") ->
                        acc.junk += Item(path, k.name, "Fichier temporaire · ${FileOps.displayPath(dir.absolutePath)}", len, false, true)
                    nameLow.endsWith(".log") -> acc.junk += Item(path, k.name, "Journal · ${FileOps.displayPath(dir.absolutePath)}", len, false, inAppMedia)
                    waOld.matches(nameLow) ->
                        acc.wa += Item(path, k.name, "Sauvegarde du ${FileOps.formatDay(k.lastModified())}", len, false, true)
                    nameLow.endsWith(".apk") -> {
                        val info = Apps.apkPackage(path)
                        val inst = info != null && Apps.isInstalled(info.first)
                        acc.apk += Item(path, info?.second ?: k.name,
                            (if (inst) "Appli déjà installée" else "Appli non installée") + " · ${k.name}", len, false, inst)
                    }
                }
                if (len >= LARGE) acc.large += Item(path, k.name, "${FileOps.displayPath(dir.absolutePath)} · ${FileOps.formatDay(k.lastModified())}", len, false, false)
                if (relLow == "download" || relLow.startsWith("download/")) {
                    if (age > MONTHS6) acc.oldDl += Item(path, k.name, "Modifié le ${FileOps.formatDay(k.lastModified())}", len, false, false)
                }
                if (len >= 512 * 1024) acc.bySize.getOrPut(len) { ArrayList(2) }.add(k)
            }
        }
        if (isJunkDir && junkSize > 0) {
            acc.junk += Item(dir.absolutePath, Knowledge.known(dir.absolutePath, true)?.title ?: dir.name,
                FileOps.displayPath(dir.absolutePath), junkSize, true, true, direct = dirNameLow in thumbNames)
        }
        if (!hasFile && depth > 0 && relLow !in standard && !inTrash && !relLow.startsWith("android")) {
            // seul le plus haut dossier vide est proposé : on retire ses sous-dossiers déjà ajoutés
            acc.empty.removeAll { it.path.startsWith(dir.absolutePath + "/") }
            acc.empty += Item(dir.absolutePath, dir.name, FileOps.displayPath(dir.parent ?: ""), 0, true, true)
        }
        return hasFile
    }

    private suspend fun leftovers(root: File): List<Item> {
        val out = ArrayList<Item>()
        val candidates = ArrayList<File>()
        root.listFiles()?.filter { it.isDirectory && it.name.lowercase() !in standard }?.let { candidates += it }
        File(root, "Android/media").listFiles()?.filter { it.isDirectory }?.let { candidates += it }
        for (d in candidates) {
            currentCoroutineContext().ensureActive()
            val rel = FileOps.relative(d.absolutePath).lowercase()
            val kn = Knowledge.known(d.absolutePath, true)
            val reason: String? = when {
                rel.startsWith("android/media/") -> if (!Apps.isInstalled(d.name)) "Appli ${Apps.nameOf(d.name)} désinstallée" else null
                kn != null && kn.pkgs.isNotEmpty() -> if (kn.pkgs.none { Apps.isInstalled(it) }) "Appli ${Apps.nameOf(kn.pkgs.first())} désinstallée" else null
                kn != null -> null
                else -> {
                    val owners = MediaIndex.ownersOfFolder(d.absolutePath)
                    if (owners.isNotEmpty() && owners.none { it.installed }) "Créé par ${owners.first().name}, désinstallée" else null
                }
            }
            if (reason != null) {
                val size = FileOps.sizeOf(d)
                // Android/media garde souvent des photos et vidéos : jamais présélectionné, comme les gros restes
                val pre = !rel.startsWith("android/media/") && size < 20L * 1024 * 1024
                out += Item(d.absolutePath, d.name, "$reason · ${FileOps.formatSize(size)}", size, true, pre)
            }
        }
        return out.sortedByDescending { it.size }
    }

    private suspend fun duplicates(bySize: Map<Long, MutableList<File>>): List<Item> {
        val out = ArrayList<Item>()
        var group = 0
        for ((size, files) in bySize) {
            if (files.size < 2) continue
            currentCoroutineContext().ensureActive()
            val byQuick = files.groupBy { runCatching { quickHash(it) }.getOrNull() }.filterKeys { it != null }
            for (same in byQuick.values) {
                if (same.size < 2) continue
                val byFull = if (size < 1L shl 31) same.groupBy { runCatching { fullHash(it) }.getOrNull() }.filterKeys { it != null }.values else listOf(same)
                for (g in byFull) {
                    if (g.size < 2) continue
                    val sorted = g.sortedBy { it.lastModified() }
                    sorted.forEachIndexed { i, f ->
                        out += Item(f.absolutePath, f.name,
                            (if (i == 0) "Original (le plus ancien) · " else "Copie · ") + FileOps.displayPath(f.parent ?: ""),
                            size, false, i != 0, group)
                    }
                    group++
                }
            }
        }
        return out.sortedWith(compareByDescending<Item> { it.size }.thenBy { it.group })
    }

    private fun quickHash(f: File): String {
        val md = MessageDigest.getInstance("MD5")
        RandomAccessFile(f, "r").use { raf ->
            val buf = ByteArray(64 * 1024)
            val n1 = raf.read(buf); if (n1 > 0) md.update(buf, 0, n1)
            if (raf.length() > buf.size * 2) {
                raf.seek(raf.length() - buf.size)
                val n2 = raf.read(buf); if (n2 > 0) md.update(buf, 0, n2)
            }
        }
        return md.digest().joinToString("") { "%02x".format(it) }
    }

    private suspend fun fullHash(f: File): String {
        val md = MessageDigest.getInstance("MD5")
        f.inputStream().use { input ->
            val buf = ByteArray(256 * 1024)
            while (true) {
                currentCoroutineContext().ensureActive()
                val n = input.read(buf); if (n < 0) break
                md.update(buf, 0, n)
            }
        }
        return md.digest().joinToString("") { "%02x".format(it) }
    }

    /** Retire de l'analyse les éléments supprimés, sans tout recompter. */
    fun forget(paths: Set<String>) {
        val r = result.value ?: return
        result.value = r.copy(categories = r.categories.mapValues { (_, l) -> l.filter { it.path !in paths } },
            ghosts = r.ghosts.filter { it.folder !in paths })
    }
}
