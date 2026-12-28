package com.thousandlabs.eternalpose.data

import android.content.Context
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.graphics.drawable.Drawable
import java.util.concurrent.ConcurrentHashMap

/** Applis installées : à qui appartient un dossier, et quelles applis ont disparu. */
object Apps {
    data class App(val pkg: String, val label: String, val system: Boolean)

    private lateinit var pm: PackageManager
    private val cache = ConcurrentHashMap<String, App>()
    @Volatile private var loaded = false

    fun init(context: Context) { pm = context.packageManager }

    @Synchronized
    fun load(force: Boolean = false) {
        if (loaded && !force) return
        cache.clear()
        @Suppress("DEPRECATION")
        val list = runCatching { pm.getInstalledApplications(PackageManager.GET_META_DATA) }.getOrDefault(emptyList())
        for (ai in list) {
            val label = runCatching { pm.getApplicationLabel(ai).toString() }.getOrDefault(ai.packageName)
            cache[ai.packageName] = App(ai.packageName, label, ai.flags and ApplicationInfo.FLAG_SYSTEM != 0)
        }
        loaded = true
    }

    /** Faux si Android n'a presque rien renvoyé : on ne parle alors jamais d'appli désinstallée. */
    fun reliable(): Boolean { load(); return cache.size >= 15 }

    fun all(): Collection<App> { load(); return cache.values }
    fun get(pkg: String): App? { load(); return cache[pkg] }
    fun isInstalled(pkg: String): Boolean { load(); return cache.containsKey(pkg) || cache.size < 15 }
    fun icon(pkg: String): Drawable? = runCatching { pm.getApplicationIcon(pkg) }.getOrNull()

    /** Nom lisible d'un identifiant d'appli, même désinstallée (ex. com.whatsapp → WhatsApp). */
    fun nameOf(pkg: String): String = get(pkg)?.label ?: Knowledge.knownPackages[pkg] ?: prettyPkg(pkg)

    fun prettyPkg(pkg: String): String {
        val parts = pkg.split('.').filter { it !in setOf("com", "org", "net", "android", "app", "apps", "mobile", "io", "co") }
        val last = parts.lastOrNull() ?: pkg
        return last.replaceFirstChar { it.uppercase() }
    }

    private fun norm(s: String) = s.lowercase().filter { it.isLetterOrDigit() }

    /** Cherche une appli installée dont le nom ressemble au nom du dossier. */
    fun matchByName(folder: String): App? {
        val n = norm(folder)
        if (n.length < 4) return null
        load()
        cache.values.firstOrNull { norm(it.label) == n }?.let { return it }
        return cache.values.firstOrNull { app ->
            val segs = app.pkg.split('.').map { norm(it) }.filter { it.length >= 4 }
            segs.any { it == n }
        }
    }

    /** Lit l'identifiant d'un fichier APK. */
    fun apkPackage(path: String): Pair<String, String>? = runCatching {
        @Suppress("DEPRECATION")
        val info = pm.getPackageArchiveInfo(path, 0) ?: return null
        val ai = info.applicationInfo ?: return info.packageName to info.packageName
        ai.sourceDir = path; ai.publicSourceDir = path
        info.packageName to pm.getApplicationLabel(ai).toString()
    }.getOrNull()

    fun installedVersionCode(pkg: String): Long? = runCatching {
        val pi = pm.getPackageInfo(pkg, 0)
        if (android.os.Build.VERSION.SDK_INT >= 28) pi.longVersionCode else @Suppress("DEPRECATION") pi.versionCode.toLong()
    }.getOrNull()
}
