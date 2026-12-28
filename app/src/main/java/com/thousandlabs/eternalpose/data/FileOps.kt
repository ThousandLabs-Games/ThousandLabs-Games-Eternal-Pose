package com.thousandlabs.eternalpose.data

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.media.MediaScannerConnection
import android.net.Uri
import android.os.Environment
import android.os.StatFs
import android.webkit.MimeTypeMap
import androidx.core.content.FileProvider
import com.thousandlabs.eternalpose.shizuku.ShizukuBridge
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

/** Un élément affiché dans l'explorateur. */
data class Entry(
    val path: String,
    val name: String,
    val isDir: Boolean,
    val size: Long,
    val modified: Long,
    val childCount: Int = -1,
    val viaShizuku: Boolean = false,
    val emptyTree: Boolean = false,
) {
    val hidden get() = name.startsWith(".")
    val ext get() = if (isDir) "" else name.substringAfterLast('.', "").lowercase()
    val kind get() = if (isDir) Kind.FOLDER else FileOps.kindOf(name)
    val file get() = File(path)
}

enum class Kind(val label: String) {
    FOLDER("Dossier"), IMAGE("Image"), VIDEO("Vidéo"), AUDIO("Audio"), DOC("Document"),
    PDF("PDF"), APK("Appli (APK)"), ARCHIVE("Archive"), CODE("Texte"), OTHER("Autre")
}

object FileOps {
    val root: File get() = Environment.getExternalStorageDirectory()
    val rootPath: String get() = root.absolutePath

    fun hasAllFilesAccess(): Boolean =
        if (android.os.Build.VERSION.SDK_INT >= 30) Environment.isExternalStorageManager() else true

    fun relative(path: String): String = path.removePrefix(rootPath).trimStart('/')

    fun displayPath(path: String): String {
        val rel = relative(path)
        return if (path == rootPath) "Stockage interne" else if (path.startsWith(rootPath)) "Stockage interne/$rel" else path
    }

    private val images = setOf("jpg", "jpeg", "png", "gif", "webp", "bmp", "heic", "heif", "svg")
    private val videos = setOf("mp4", "mkv", "webm", "3gp", "avi", "mov", "m4v", "ts")
    private val audios = setOf("mp3", "m4a", "aac", "ogg", "opus", "wav", "flac", "amr", "wma")
    private val docs = setOf("doc", "docx", "xls", "xlsx", "ppt", "pptx", "odt", "ods", "odp", "rtf", "epub", "csv")
    private val archives = setOf("zip", "rar", "7z", "tar", "gz", "xz", "bz2", "xapk", "apks", "obb")
    private val texts = setOf("txt", "md", "json", "xml", "html", "htm", "log", "js", "css", "kt", "java", "py", "ini", "cfg", "conf", "ohara")

    fun kindOf(name: String): Kind {
        val e = name.substringAfterLast('.', "").lowercase()
        return when (e) {
            in images -> Kind.IMAGE
            in videos -> Kind.VIDEO
            in audios -> Kind.AUDIO
            "pdf" -> Kind.PDF
            in docs -> Kind.DOC
            "apk" -> Kind.APK
            in archives -> Kind.ARCHIVE
            in texts -> Kind.CODE
            else -> Kind.OTHER
        }
    }

    fun mimeOf(name: String): String {
        val e = name.substringAfterLast('.', "").lowercase()
        return MimeTypeMap.getSingleton().getMimeTypeFromExtension(e)
            ?: when (kindOf(name)) {
                Kind.IMAGE -> "image/*"; Kind.VIDEO -> "video/*"; Kind.AUDIO -> "audio/*"
                Kind.APK -> "application/vnd.android.package-archive"; Kind.CODE -> "text/plain"
                else -> "*/*"
            }
    }

    /** Dossiers dont dépend tout le téléphone : jamais supprimés, déplacés ni renommés. */
    fun isProtected(path: String): Boolean {
        val p = path.trimEnd('/')
        if (p == rootPath || !p.startsWith(rootPath)) return true
        return relative(p).lowercase() in setOf("android", "android/data", "android/media", "android/obb", ".eternalpose", ".eternalpose/corbeille")
    }

    /** Dossiers que seul Shizuku peut lire depuis Android 11. */
    fun isRestricted(path: String): Boolean {
        val rel = relative(path).lowercase()
        return rel == "android/data" || rel.startsWith("android/data/") || rel == "android/obb" || rel.startsWith("android/obb/")
    }

    fun list(dir: String, showHidden: Boolean): List<Entry>? {
        val f = File(dir)
        val children = f.listFiles()
        if ((children == null || children.isEmpty()) && isRestricted(dir) && ShizukuBridge.ready()) {
            return ShizukuBridge.list(dir)?.filter { showHidden || !it.hidden }
        }
        children ?: return null
        return children.asSequence()
            .filter { showHidden || !it.name.startsWith(".") }
            .map { c ->
                val isDir = c.isDirectory
                val count = if (isDir) (c.list()?.size ?: -1) else -1
                Entry(c.absolutePath, c.name, isDir, if (isDir) 0L else c.length(), c.lastModified(), count,
                    emptyTree = isDir && count in 1..6 && isEffectivelyEmpty(c, 34))
            }.toList()
    }

    fun sort(list: List<Entry>, mode: Int, desc: Boolean, foldersFirst: Boolean, sizes: Map<String, Long> = emptyMap()): List<Entry> {
        val cmp: Comparator<Entry> = when (mode) {
            1 -> compareBy { it.modified }
            2 -> compareBy { if (it.isDir) sizes[it.path] ?: 0L else it.size }
            3 -> compareBy<Entry> { it.ext }.thenBy { it.name.lowercase() }
            else -> compareBy { it.name.lowercase() }
        }
        val c = if (desc) cmp.reversed() else cmp
        return if (foldersFirst) list.sortedWith(compareBy<Entry> { !it.isDir }.then(c)) else list.sortedWith(c)
    }

    /** Taille totale d'un dossier (tous les sous-dossiers). */
    suspend fun sizeOf(f: File): Long {
        if (!f.isDirectory) return f.length()
        var total = 0L
        val stack = ArrayDeque<File>().apply { add(f) }
        while (stack.isNotEmpty()) {
            currentCoroutineContext().ensureActive()
            val d = stack.removeLast()
            val kids = d.listFiles() ?: continue
            for (k in kids) if (k.isDirectory) stack.add(k) else total += k.length()
        }
        return total
    }

    data class Counts(val files: Int, val folders: Int, val size: Long, val newest: Long, val byKind: Map<Kind, Long>)

    suspend fun countsOf(f: File): Counts {
        var files = 0; var folders = 0; var size = 0L; var newest = 0L
        val byKind = HashMap<Kind, Long>()
        val stack = ArrayDeque<File>().apply { add(f) }
        while (stack.isNotEmpty()) {
            currentCoroutineContext().ensureActive()
            val d = stack.removeLast()
            val kids = d.listFiles() ?: continue
            for (k in kids) {
                if (k.isDirectory) { folders++; stack.add(k) } else {
                    files++; val l = k.length(); size += l
                    if (k.lastModified() > newest) newest = k.lastModified()
                    val kd = kindOf(k.name); byKind[kd] = (byKind[kd] ?: 0L) + l
                }
            }
        }
        return Counts(files, folders, size, newest, byKind)
    }

    /** Vrai si le dossier ne contient aucun fichier utile (seulement des dossiers vides ou un .nomedia). */
    fun isEffectivelyEmpty(f: File, depth: Int = 0): Boolean {
        if (depth > 40) return false
        val kids = f.listFiles() ?: return false
        return kids.all { k ->
            if (k.isDirectory) isEffectivelyEmpty(k, depth + 1)
            else k.name == ".nomedia" && k.length() == 0L
        }
    }

    /**
     * Capacité et espace libre, comptés comme Android et Files de Google : la capacité totale de la mémoire
     * (système compris, arrondie comme sur la boîte du téléphone) et l'espace réellement libre.
     */
    fun storage(): Pair<Long, Long> {
        val ctx = appContext
        if (ctx != null) runCatching {
            val ssm = ctx.getSystemService(android.app.usage.StorageStatsManager::class.java)
            val uuid = android.os.storage.StorageManager.UUID_DEFAULT
            return ssm.getTotalBytes(uuid) to ssm.getFreeBytes(uuid)
        }
        return runCatching { val s = StatFs(rootPath); s.totalBytes to s.availableBytes }.getOrDefault(0L to 0L)
    }

    fun uniqueTarget(dir: File, name: String): File {
        var t = File(dir, name)
        if (!t.exists()) return t
        val base = name.substringBeforeLast('.', name)
        val ext = if (name.contains('.') && !name.startsWith(".")) "." + name.substringAfterLast('.') else ""
        var i = 2
        while (t.exists()) { t = File(dir, "$base ($i)$ext"); i++ }
        return t
    }

    fun validName(name: String): Boolean =
        name.isNotBlank() && name != "." && name != ".." && name.none { it in "/\\:*?\"<>|\u0000" }

    fun mkdir(parent: String, name: String): Boolean {
        if (!validName(name)) return false
        val ok = File(parent, name.trim()).mkdirs()
        scan(listOf(File(parent, name.trim()).absolutePath))
        return ok
    }

    fun rename(path: String, newName: String): File? {
        if (!validName(newName) || isProtected(path)) return null
        val src = File(path)
        val dst = File(src.parentFile, newName.trim())
        if (dst.exists()) return null
        if (ShizukuBridge.ready() && isRestricted(path)) {
            return if (ShizukuBridge.rename(path, dst.absolutePath)) dst else null
        }
        return if (src.renameTo(dst)) { scan(listOf(path, dst.absolutePath)); dst } else null
    }

    /** Copie ou déplace des éléments dans un dossier. Renvoie le nombre d'éléments traités. */
    suspend fun transfer(paths: List<String>, destDir: String, move: Boolean, onProgress: (String) -> Unit): Int {
        val dest = File(destDir)
        var done = 0
        val scanned = ArrayList<String>()
        for (p in paths) {
            currentCoroutineContext().ensureActive()
            val src = File(p)
            if (move && isProtected(p)) continue
            if (dest.absolutePath == src.absolutePath || dest.absolutePath.startsWith(src.absolutePath + "/")) continue
            onProgress(src.name)
            val target = uniqueTarget(dest, src.name)
            if (isRestricted(p) && ShizukuBridge.ready()) {
                val ok = if (move) ShizukuBridge.rename(p, target.absolutePath) else ShizukuBridge.copyTo(p, target.absolutePath)
                if (ok) done++
                continue
            }
            val ok = if (move && src.renameTo(target)) true else {
                copyRecursive(src, target) && (!move || src.deleteRecursively())
            }
            if (ok) { done++; scanned += target.absolutePath; scanned += p }
        }
        scan(scanned)
        return done
    }

    private suspend fun copyRecursive(src: File, dst: File): Boolean {
        currentCoroutineContext().ensureActive()
        if (src.isDirectory) {
            if (!dst.exists() && !dst.mkdirs()) return false
            val kids = src.listFiles() ?: return true
            for (k in kids) if (!copyRecursive(k, File(dst, k.name))) return false
            return true
        }
        return runCatching {
            FileInputStream(src).use { i -> FileOutputStream(dst).use { o -> i.copyTo(o, 256 * 1024) } }
            dst.setLastModified(src.lastModified())
            true
        }.getOrDefault(false)
    }

    /** Suppression définitive. */
    fun deleteForever(path: String): Boolean {
        if (isProtected(path)) return false
        if (isRestricted(path) && ShizukuBridge.ready()) return ShizukuBridge.delete(path)
        val f = File(path)
        val ok = f.deleteRecursively() || !f.exists()
        scan(listOf(path))
        return ok
    }

    suspend fun zip(paths: List<String>, target: File, onProgress: (String) -> Unit): Boolean = runCatching {
        ZipOutputStream(FileOutputStream(target).buffered()).use { zos ->
            for (p in paths) {
                val f = File(p)
                addToZip(zos, f, f.name, onProgress)
            }
        }
        scan(listOf(target.absolutePath))
        true
    }.getOrElse { target.delete(); false }

    private suspend fun addToZip(zos: ZipOutputStream, f: File, name: String, onProgress: (String) -> Unit) {
        currentCoroutineContext().ensureActive()
        if (f.isDirectory) {
            zos.putNextEntry(ZipEntry("$name/")); zos.closeEntry()
            f.listFiles()?.forEach { addToZip(zos, it, "$name/${it.name}", onProgress) }
        } else {
            onProgress(f.name)
            zos.putNextEntry(ZipEntry(name).apply { time = f.lastModified() })
            FileInputStream(f).use { it.copyTo(zos, 256 * 1024) }
            zos.closeEntry()
        }
    }

    /** Extrait une archive ZIP dans un nouveau dossier (protégé contre les chemins piégés). */
    suspend fun unzip(zip: File, onProgress: (String) -> Unit): File? = runCatching {
        val dest = uniqueTarget(zip.parentFile!!, zip.name.substringBeforeLast('.'))
        dest.mkdirs()
        val base = dest.canonicalPath + File.separator
        ZipInputStream(FileInputStream(zip).buffered()).use { zis ->
            while (true) {
                currentCoroutineContext().ensureActive()
                val e = zis.nextEntry ?: break
                val out = File(dest, e.name)
                if (!out.canonicalPath.startsWith(base)) continue
                if (e.isDirectory) out.mkdirs() else {
                    onProgress(out.name)
                    out.parentFile?.mkdirs()
                    FileOutputStream(out).use { zis.copyTo(it, 256 * 1024) }
                }
            }
        }
        scan(listOf(dest.absolutePath))
        dest
    }.getOrNull()

    fun uriFor(context: Context, f: File): Uri =
        FileProvider.getUriForFile(context, context.packageName + ".fichiers", f)

    fun openIntent(context: Context, f: File): Intent {
        val uri = uriFor(context, f)
        return Intent(Intent.ACTION_VIEW).setDataAndType(uri, mimeOf(f.name))
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }

    fun shareIntent(context: Context, files: List<File>): Intent {
        val uris = files.filter { it.isFile }.map { uriFor(context, it) }
        val i = if (uris.size == 1) Intent(Intent.ACTION_SEND).putExtra(Intent.EXTRA_STREAM, uris[0])
        else Intent(Intent.ACTION_SEND_MULTIPLE).putParcelableArrayListExtra(Intent.EXTRA_STREAM, ArrayList(uris))
        i.type = if (files.size == 1) mimeOf(files[0].name) else "*/*"
        if (uris.isNotEmpty()) {
            val clip = ClipData.newRawUri("", uris[0])
            uris.drop(1).forEach { clip.addItem(ClipData.Item(it)) }
            i.clipData = clip
        }
        return Intent.createChooser(i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION), "Partager")
    }

    /** Signale les changements à l'index des médias d'Android (galerie, sélecteurs de fichiers). */
    fun scan(paths: List<String>) {
        if (paths.isEmpty()) return
        val ctx = appContext ?: return
        runCatching { MediaScannerConnection.scanFile(ctx, paths.distinct().toTypedArray(), null, null) }
    }

    var appContext: Context? = null

    /** Tailles en unités décimales (1 Go = 1 000 000 000 octets), comme Android, Files de Google et les fabricants. */
    fun formatSize(b: Long): String {
        if (b < 1000) return "$b o"
        val units = listOf("Ko", "Mo", "Go", "To")
        var v = b / 1000.0; var i = 0
        while (v >= 1000 && i < units.lastIndex) { v /= 1000; i++ }
        return if (v >= 100) "%.0f %s".format(v, units[i]) else "%.1f %s".format(v, units[i]).replace('.', ',')
    }

    fun formatDate(ms: Long): String {
        if (ms <= 0) return ""
        val f = java.text.SimpleDateFormat("d MMM yyyy, HH:mm", java.util.Locale.FRANCE)
        return f.format(java.util.Date(ms))
    }

    fun formatDay(ms: Long): String {
        if (ms <= 0) return "—"
        return java.text.SimpleDateFormat("d MMM yyyy", java.util.Locale.FRANCE).format(java.util.Date(ms))
    }
}
