package com.thousandlabs.eternalpose.shizuku

import android.content.ComponentName
import android.content.Context
import android.content.ServiceConnection
import android.content.pm.PackageManager
import android.os.IBinder
import androidx.compose.runtime.mutableStateOf
import com.thousandlabs.eternalpose.BuildConfig
import com.thousandlabs.eternalpose.data.Entry
import com.thousandlabs.eternalpose.data.Prefs
import org.json.JSONArray
import rikka.shizuku.Shizuku

/**
 * Shizuku (facultatif) : une petite appli gratuite qui prête à Eternal Pose les droits du débogage Android.
 * Sans elle, Android/data et Android/obb restent invisibles depuis Android 11.
 */
object ShizukuBridge {
    enum class State(val label: String) {
        DISABLED("Désactivé dans les réglages"),
        NOT_RUNNING("Shizuku n'est pas installé ou pas démarré"),
        NO_PERMISSION("Autorisation à donner"),
        CONNECTING("Connexion…"),
        READY("Prêt : Android/data et Android/obb sont accessibles"),
    }

    val state = mutableStateOf(State.NOT_RUNNING)
    @Volatile private var service: IFileService? = null
    private var appContext: Context? = null
    private const val REQUEST = 4242

    private val args by lazy {
        Shizuku.UserServiceArgs(ComponentName(BuildConfig.APPLICATION_ID, FileService::class.java.name))
            .daemon(false)
            .processNameSuffix("fichiers")
            .debuggable(BuildConfig.DEBUG)
            .version(BuildConfig.VERSION_CODE)
    }

    private val conn = object : ServiceConnection {
        override fun onServiceConnected(name: ComponentName?, binder: IBinder?) {
            if (binder != null && binder.pingBinder()) {
                service = IFileService.Stub.asInterface(binder)
                state.value = State.READY
            }
        }
        override fun onServiceDisconnected(name: ComponentName?) {
            service = null
            refresh()
        }
    }

    fun init(context: Context) {
        appContext = context.applicationContext
        runCatching {
            Shizuku.addBinderReceivedListenerSticky { refresh() }
            Shizuku.addBinderDeadListener { service = null; refresh() }
            Shizuku.addRequestPermissionResultListener { code, result ->
                if (code == REQUEST && result == PackageManager.PERMISSION_GRANTED) refresh()
                else if (code == REQUEST) state.value = State.NO_PERMISSION
            }
        }
        refresh()
    }

    fun refresh() {
        if (!Prefs.shizuku.value) { state.value = State.DISABLED; unbind(); return }
        val alive = runCatching { Shizuku.pingBinder() }.getOrDefault(false)
        if (!alive || runCatching { Shizuku.isPreV11() }.getOrDefault(true)) { state.value = State.NOT_RUNNING; service = null; return }
        val granted = runCatching { Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED }.getOrDefault(false)
        if (!granted) { state.value = State.NO_PERMISSION; return }
        if (service != null) { state.value = State.READY; return }
        state.value = State.CONNECTING
        runCatching { Shizuku.bindUserService(args, conn) }.onFailure { state.value = State.NOT_RUNNING }
    }

    fun requestPermission() {
        runCatching {
            if (Shizuku.pingBinder()) Shizuku.requestPermission(REQUEST) else state.value = State.NOT_RUNNING
        }
    }

    private fun unbind() {
        runCatching { if (service != null) Shizuku.unbindUserService(args, conn, true) }
        service = null
    }

    fun ready() = service != null && state.value == State.READY

    fun list(path: String): List<Entry>? = runCatching {
        val a = JSONArray(service!!.list(path))
        List(a.length()) {
            val o = a.getJSONObject(it)
            val n = o.getString("n")
            Entry("$path/$n", n, o.getBoolean("d"), o.getLong("s"), o.getLong("m"), o.optInt("c", -1), viaShizuku = true)
        }
    }.getOrNull()

    fun delete(path: String) = runCatching { service!!.delete(path) }.getOrDefault(false)
    fun rename(from: String, to: String) = runCatching { service!!.rename(from, to) }.getOrDefault(false)
    fun copyTo(from: String, to: String) = runCatching { service!!.copyTo(from, to) }.getOrDefault(false)
    fun size(path: String) = runCatching { service!!.size(path) }.getOrDefault(0L)
}
