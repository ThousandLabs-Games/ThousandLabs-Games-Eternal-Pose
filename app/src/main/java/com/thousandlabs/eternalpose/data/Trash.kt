package com.thousandlabs.eternalpose.data

import android.content.Context
import androidx.compose.runtime.mutableStateOf
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/**
 * Corbeille : un élément supprimé est d'abord déplacé dans le dossier caché « .EternalPose/Corbeille »
 * du stockage interne (déplacement instantané, sur le même disque), puis effacé après le délai choisi.
 */
object Trash {
    data class Item(val id: String, val name: String, val original: String, val deletedAt: Long, val size: Long, val isDir: Boolean) {
        val stored get() = File(dir, id)
    }

    private lateinit var index: File
    val items = mutableStateOf(listOf<Item>())

    val dir: File get() = File(FileOps.root, ".EternalPose/Corbeille")

    fun init(context: Context) {
        index = File(context.filesDir, "corbeille.json")
        load()
    }

    private fun load() {
        items.value = runCatching {
            val a = JSONArray(index.readText())
            List(a.length()) {
                val o = a.getJSONObject(it)
                Item(o.getString("id"), o.getString("name"), o.getString("original"), o.getLong("at"), o.optLong("size"), o.optBoolean("dir"))
            }
        }.getOrDefault(emptyList())
    }

    private fun save() {
        val a = JSONArray()
        items.value.forEach {
            a.put(JSONObject().put("id", it.id).put("name", it.name).put("original", it.original)
                .put("at", it.deletedAt).put("size", it.size).put("dir", it.isDir))
        }
        runCatching { index.writeText(a.toString()) }
    }

    private fun ensureDir() {
        if (!dir.exists()) dir.mkdirs()
        val nomedia = File(dir, ".nomedia")
        if (!nomedia.exists()) runCatching { nomedia.createNewFile() }
    }

    /** Supprime (corbeille ou définitif selon les réglages). Renvoie le nombre d'éléments supprimés. */
    suspend fun remove(paths: List<String>, forceForever: Boolean = false): Int {
        var n = 0
        for (p in paths) {
            if (FileOps.isProtected(p)) continue
            val ok = if (Prefs.useTrash.value && !forceForever && !FileOps.isRestricted(p) && !p.startsWith(dir.absolutePath)) {
                moveToTrash(p)
            } else FileOps.deleteForever(p)
            if (ok) n++
        }
        return n
    }

    private suspend fun moveToTrash(path: String): Boolean {
        val f = File(path)
        if (!f.exists()) return true
        ensureDir()
        val id = "${System.currentTimeMillis()}_${(1000..9999).random()}_${f.name}"
        val target = File(dir, id)
        val size = if (f.isDirectory) FileOps.sizeOf(f) else f.length()
        val isDir = f.isDirectory
        val moved = f.renameTo(target) || (runCatching { f.copyRecursively(target, overwrite = true) }.getOrDefault(false) && f.deleteRecursively())
        if (!moved) return false
        synchronized(this) {
            items.value = items.value + Item(id, f.name, path, System.currentTimeMillis(), size, isDir)
            save()
        }
        FileOps.scan(listOf(path))
        return true
    }

    fun restore(item: Item): Boolean {
        val orig = File(item.original)
        val parent = orig.parentFile ?: return false
        parent.mkdirs()
        val target = if (orig.exists()) FileOps.uniqueTarget(parent, orig.name) else orig
        val ok = item.stored.renameTo(target)
        if (ok || !item.stored.exists()) {
            synchronized(this) { items.value = items.value.filter { it.id != item.id }; save() }
            FileOps.scan(listOf(target.absolutePath))
        }
        return ok
    }

    fun deleteForever(item: Item) {
        item.stored.deleteRecursively()
        synchronized(this) { items.value = items.value.filter { it.id != item.id }; save() }
    }

    fun empty() {
        items.value.forEach { it.stored.deleteRecursively() }
        // restes éventuels non répertoriés
        dir.listFiles()?.filter { it.name != ".nomedia" }?.forEach { it.deleteRecursively() }
        items.value = emptyList(); save()
    }

    /** Efface ce qui a dépassé le délai, et oublie ce qui a disparu. */
    fun purge() {
        val limit = System.currentTimeMillis() - Prefs.trashDays.value * 86_400_000L
        val keep = items.value.filter { item ->
            if (!item.stored.exists()) false
            else if (item.deletedAt < limit) { item.stored.deleteRecursively(); false } else true
        }
        if (keep.size != items.value.size) { items.value = keep; save() }
    }

    fun totalSize() = items.value.sumOf { it.size }
}
