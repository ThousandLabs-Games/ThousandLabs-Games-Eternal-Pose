package com.thousandlabs.eternalpose.shizuku

import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import kotlin.system.exitProcess

/**
 * Service lancé par Shizuku avec les droits du « shell » d'Android :
 * il peut lire et modifier Android/data et Android/obb, que les applis ordinaires ne voient plus.
 */
class FileService : IFileService.Stub() {

    override fun destroy() { exitProcess(0) }

    override fun list(path: String): String {
        val a = JSONArray()
        File(path).listFiles()?.forEach { f ->
            val isDir = f.isDirectory
            a.put(JSONObject().put("n", f.name).put("d", isDir).put("s", if (isDir) 0L else f.length())
                .put("m", f.lastModified()).put("c", if (isDir) (f.list()?.size ?: -1) else -1))
        }
        return a.toString()
    }

    override fun delete(path: String): Boolean {
        val f = File(path)
        return f.deleteRecursively() || !f.exists()
    }

    override fun size(path: String): Long {
        val f = File(path)
        if (!f.isDirectory) return f.length()
        return f.walkTopDown().filter { it.isFile }.sumOf { it.length() }
    }

    override fun rename(from: String, to: String): Boolean {
        val src = File(from); val dst = File(to)
        if (src.renameTo(dst)) return true
        return runCatching { src.copyRecursively(dst, overwrite = false) && src.deleteRecursively() }.getOrDefault(false)
    }

    override fun copyTo(from: String, to: String): Boolean =
        runCatching { File(from).copyRecursively(File(to), overwrite = false) }.getOrDefault(false)
}
