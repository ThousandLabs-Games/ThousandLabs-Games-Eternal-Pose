package com.thousandlabs.eternalpose.data

import android.content.ContentUris
import android.os.Build
import android.provider.MediaStore
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import java.io.File

/**
 * L'index des médias d'Android (MediaStore) : la liste que la galerie et les fenêtres « Enregistrer sous »
 * consultent. Il retient aussi quelle appli a créé chaque fichier. Quand il n'est pas mis à jour,
 * des dossiers supprimés continuent d'apparaître : ce sont les « dossiers fantômes ».
 */
object MediaIndex {
    private val filesUri get() = MediaStore.Files.getContentUri("external")
    private val resolver get() = FileOps.appContext!!.contentResolver

    /** Appli qui a créé un fichier, d'après Android (Android 10 et plus). */
    fun ownerOfFile(path: String): String? {
        if (Build.VERSION.SDK_INT < 29) return null
        return runCatching {
            resolver.query(filesUri, arrayOf(MediaStore.MediaColumns.OWNER_PACKAGE_NAME),
                "${MediaStore.MediaColumns.DATA} = ?", arrayOf(path), null)?.use { c ->
                if (c.moveToFirst()) c.getString(0) else null
            }
        }.getOrNull()
    }

    /** Applis qui ont créé les fichiers d'un dossier, de la plus présente à la moins présente. */
    fun ownersOfFolder(path: String): List<Owner> {
        if (Build.VERSION.SDK_INT < 29) return emptyList()
        val counts = HashMap<String, Int>()
        runCatching {
            resolver.query(filesUri, arrayOf(MediaStore.MediaColumns.OWNER_PACKAGE_NAME),
                "${MediaStore.MediaColumns.DATA} LIKE ?", arrayOf("$path/%"), null)?.use { c ->
                while (c.moveToNext()) {
                    val p = c.getString(0) ?: continue
                    counts[p] = (counts[p] ?: 0) + 1
                }
            }
        }
        return counts.entries.sortedByDescending { it.value }.take(6)
            .map { Owner(it.key, Apps.nameOf(it.key), Apps.isInstalled(it.key), it.value) }
    }

    data class Ghost(val folder: String, val entries: Int, val ids: List<Long>, val paths: List<String>)

    /** Dossiers et fichiers que l'index croit encore présents alors qu'ils ont disparu du disque. */
    suspend fun ghosts(): List<Ghost> {
        val byFolder = HashMap<String, MutableList<Pair<Long, String>>>()
        val existsCache = HashMap<String, Boolean>()
        resolver.query(filesUri, arrayOf(MediaStore.MediaColumns._ID, MediaStore.MediaColumns.DATA), null, null, null)?.use { c ->
            while (c.moveToNext()) {
                currentCoroutineContext().ensureActive()
                val id = c.getLong(0)
                val p = c.getString(1) ?: continue
                if (!p.startsWith(FileOps.rootPath)) continue
                if (FileOps.isRestricted(p)) continue
                val parent = p.substringBeforeLast('/')
                val parentExists = existsCache.getOrPut(parent) { File(parent).exists() }
                if (parentExists && File(p).exists()) continue
                // remonte jusqu'au premier dossier disparu, pour regrouper
                var top = if (parentExists) parent else parent
                if (!parentExists) {
                    var cur = parent
                    while (true) {
                        val up = cur.substringBeforeLast('/')
                        if (up.length < FileOps.rootPath.length || existsCache.getOrPut(up) { File(up).exists() }) break
                        cur = up
                    }
                    top = cur
                }
                byFolder.getOrPut(top) { ArrayList() }.add(id to p)
            }
        }
        return byFolder.map { (folder, list) -> Ghost(folder, list.size, list.map { it.first }, list.map { it.second }) }
            .sortedByDescending { it.entries }
    }

    /** Retire les entrées fantômes de l'index. Renvoie le nombre d'entrées nettoyées. */
    suspend fun clean(ghosts: List<Ghost>): Int {
        var n = 0
        val toScan = ArrayList<String>()
        for (g in ghosts) {
            for ((i, id) in g.ids.withIndex()) {
                currentCoroutineContext().ensureActive()
                val ok = runCatching { resolver.delete(ContentUris.withAppendedId(filesUri, id), null, null) > 0 }.getOrDefault(false)
                if (ok) n++ else toScan += g.paths[i]
            }
        }
        // ce qui n'a pas pu être retiré directement : un nouveau passage du scanner l'oublie
        n += toScan.size
        FileOps.scan(toScan + ghosts.map { it.folder })
        return n
    }

    /** Demande à Android de relire tout un dossier (utile après une copie depuis un ordinateur). */
    fun rescan(dir: File) {
        val list = ArrayList<String>()
        val stack = ArrayDeque<File>().apply { add(dir) }
        while (stack.isNotEmpty() && list.size < 20000) {
            val d = stack.removeLast()
            list += d.absolutePath
            d.listFiles()?.forEach { if (it.isDirectory) stack.add(it) else list += it.absolutePath }
        }
        FileOps.scan(list)
    }
}
