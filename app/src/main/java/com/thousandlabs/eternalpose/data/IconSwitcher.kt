package com.thousandlabs.eternalpose.data

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.os.Build
import android.os.PowerManager
import androidx.compose.runtime.mutableIntStateOf
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.thousandlabs.eternalpose.R
import org.json.JSONArray
import org.json.JSONObject
import java.util.Calendar
import java.util.concurrent.TimeUnit

/** Les quatre icônes de l'appli. */
enum class AppIcon(val alias: String, val label: String, val moment: String, val fond: Int) {
    A("IconeA", "Aube sur la mer", "Matin", R.drawable.icon_fond_a),
    B("IconeB", "Plein soleil", "Midi", R.drawable.icon_fond_b),
    C("IconeC", "Coucher de soleil", "Soir", R.drawable.icon_fond_c),
    D("IconeD", "Nuit étoilée", "Nuit", R.drawable.icon_fond_d),
}

/**
 * Icône de l'appli : fixe, ou selon un emploi du temps (plages horaires) qu'on peut régler.
 * Le changement se fait tout seul, appli fermée ; jamais quand elle est à l'écran.
 */
object IconSwitcher {
    /** Une plage commence à [start] heures et dure jusqu'au début de la suivante. */
    data class Slot(val start: Int, val icon: AppIcon)

    private val DEFAULT = listOf(Slot(6, AppIcon.A), Slot(12, AppIcon.B), Slot(18, AppIcon.C), Slot(21, AppIcon.D))

    /** Incrémenté à chaque changement de réglage, pour rafraîchir l'écran. */
    val version = mutableIntStateOf(0)

    // État de l'écran principal (mis à jour par MainActivity)
    @Volatile var alive = false
    @Volatile var foreground = false
    @Volatile var backgroundSince = 0L

    /** -1 : selon l'heure ; sinon, numéro de l'icône gardée en permanence. Clé inchangée depuis la 1.7. */
    var fixed: Int
        get() = Prefs.getInt("icon_mode", -1)
        set(v) { Prefs.setInt("icon_mode", v); version.intValue++ }

    var slots: List<Slot>
        get() = runCatching {
            val a = JSONArray(Prefs.getString("icon_slots", ""))
            List(a.length()) { i ->
                val o = a.getJSONObject(i)
                Slot(o.getInt("h").coerceIn(0, 23), AppIcon.entries[o.getInt("i").coerceIn(0, 3)])
            }.distinctBy { it.start }.sortedBy { it.start }
        }.getOrNull()?.takeIf { it.isNotEmpty() } ?: DEFAULT
        set(v) {
            val a = JSONArray()
            v.distinctBy { it.start }.sortedBy { it.start }.forEach { a.put(JSONObject().put("h", it.start).put("i", it.icon.ordinal)) }
            Prefs.setString("icon_slots", a.toString()); version.intValue++
        }

    fun resetSlots() { Prefs.setString("icon_slots", ""); version.intValue++ }

    fun end(l: List<Slot>, i: Int): Int = l[(i + 1) % l.size].start

    fun forHour(hour: Int): AppIcon {
        val l = slots
        return (l.lastOrNull { it.start <= hour } ?: l.last()).icon
    }

    fun wanted(): AppIcon = AppIcon.entries.getOrNull(fixed) ?: forHour(Calendar.getInstance().get(Calendar.HOUR_OF_DAY))

    private fun component(context: Context, icon: AppIcon) = ComponentName(context.packageName, "${context.packageName}.${icon.alias}")

    fun current(context: Context): AppIcon? {
        val pm = context.packageManager
        return AppIcon.entries.firstOrNull { ic ->
            val s = pm.getComponentEnabledSetting(component(context, ic))
            s == PackageManager.COMPONENT_ENABLED_STATE_ENABLED || (s == PackageManager.COMPONENT_ENABLED_STATE_DEFAULT && ic == AppIcon.B)
        }
    }

    fun needsChange(context: Context): Boolean = runCatching { current(context) != wanted() }.getOrDefault(false)

    /** Active la bonne icône d'abord, puis éteint les autres : il en reste toujours une. */
    fun apply(context: Context) {
        val target = wanted()
        if (current(context) == target) return
        runCatching {
            val pm = context.packageManager
            pm.setComponentEnabledSetting(component(context, target), PackageManager.COMPONENT_ENABLED_STATE_ENABLED, PackageManager.DONT_KILL_APP)
            AppIcon.entries.filter { it != target }.forEach {
                pm.setComponentEnabledSetting(component(context, it), PackageManager.COMPONENT_ENABLED_STATE_DISABLED, PackageManager.DONT_KILL_APP)
            }
        }
    }

    /**
     * Le changement peut fermer l'appli sur certains téléphones : on le fait seulement si elle est fermée,
     * ou en arrière-plan avec l'écran éteint, ou après 10 minutes sans y revenir. Jamais à l'écran.
     */
    fun goodMoment(context: Context): Boolean {
        if (!alive) return true
        if (foreground) return false
        val screenOff = runCatching { !(context.getSystemService(Context.POWER_SERVICE) as PowerManager).isInteractive }.getOrDefault(false)
        return screenOff || (backgroundSince > 0 && System.currentTimeMillis() - backgroundSince >= 10 * 60_000L)
    }

    fun tryApply(context: Context) {
        if (needsChange(context) && goodMoment(context)) apply(context)
    }

    private fun nextSlotAt(): Long {
        val c = Calendar.getInstance()
        val h = c.get(Calendar.HOUR_OF_DAY); val m = c.get(Calendar.MINUTE)
        val starts = slots.map { it.start }
        val next = starts.firstOrNull { it > h } ?: (starts.first() + 24)
        val minutes = ((next - h) * 60L - m).coerceAtLeast(1)
        c.set(Calendar.SECOND, 5); c.set(Calendar.MILLISECOND, 0)
        c.add(Calendar.MINUTE, minutes.toInt())
        return c.timeInMillis
    }

    /**
     * Trois filets de sécurité pour que l'icône change toute seule :
     * 1. un réveil Android à l'heure pile de chaque plage (il passe même en mode économie) ;
     * 2. une vérification toutes les 15 minutes en secours ;
     * 3. un contrôle à chaque extinction de l'écran.
     * Le réveil est reprogrammé après un redémarrage, une mise à jour ou un changement d'heure.
     */
    fun schedule(context: Context) {
        val app = context.applicationContext
        WorkManager.getInstance(app).enqueueUniquePeriodicWork("icone", ExistingPeriodicWorkPolicy.UPDATE,
            PeriodicWorkRequestBuilder<IconWorker>(15, TimeUnit.MINUTES).build())
        scheduleNextSlot(app)
        listenScreenOff(app)
    }

    fun scheduleNextSlot(context: Context) {
        val am = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val pi = PendingIntent.getBroadcast(
            context, 7601, Intent(context, IconReceiver::class.java).setAction(IconReceiver.ACTION_SLOT),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val at = nextSlotAt()
        runCatching {
            if (Build.VERSION.SDK_INT < 31 || am.canScheduleExactAlarms()) am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi)
            else am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi)
        }.onFailure { runCatching { am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi) } }
    }

    /** Après la sortie de l'appli : essai une minute plus tard, puis après 10 minutes d'absence. */
    fun scheduleSoon(context: Context) {
        val wm = WorkManager.getInstance(context.applicationContext)
        wm.enqueueUniqueWork("icone_bientot", ExistingWorkPolicy.REPLACE,
            OneTimeWorkRequestBuilder<IconWorker>().setInitialDelay(1, TimeUnit.MINUTES).build())
        wm.enqueueUniqueWork("icone_apres_pause", ExistingWorkPolicy.REPLACE,
            OneTimeWorkRequestBuilder<IconWorker>().setInitialDelay(11, TimeUnit.MINUTES).build())
    }

    private var screenReceiver: BroadcastReceiver? = null

    private fun listenScreenOff(context: Context) {
        if (screenReceiver != null) return
        val r = object : BroadcastReceiver() {
            override fun onReceive(c: Context, i: Intent) { runCatching { tryApply(c.applicationContext) } }
        }
        runCatching {
            androidx.core.content.ContextCompat.registerReceiver(
                context, r, IntentFilter(Intent.ACTION_SCREEN_OFF), androidx.core.content.ContextCompat.RECEIVER_NOT_EXPORTED,
            )
            screenReceiver = r
        }
    }

    /** Le téléphone laisse-t-il l'appli se réveiller en arrière-plan ? */
    fun unrestricted(context: Context): Boolean = runCatching {
        (context.getSystemService(Context.POWER_SERVICE) as PowerManager).isIgnoringBatteryOptimizations(context.packageName)
    }.getOrDefault(true)
}

class IconWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        IconSwitcher.tryApply(applicationContext)
        // le réveil de la prochaine plage est reposé à chaque passage (s'il a été annulé par le téléphone)
        runCatching { IconSwitcher.scheduleNextSlot(applicationContext) }
        return Result.success()
    }
}

/** Réveil de plage horaire, redémarrage du téléphone, mise à jour d'Eternal Pose, changement d'heure. */
class IconReceiver : BroadcastReceiver() {
    companion object { const val ACTION_SLOT = "com.thousandlabs.eternalpose.ICONE_TRANCHE" }

    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            ACTION_SLOT, Intent.ACTION_BOOT_COMPLETED, Intent.ACTION_MY_PACKAGE_REPLACED,
            Intent.ACTION_TIME_CHANGED, Intent.ACTION_TIMEZONE_CHANGED, "android.intent.action.QUICKBOOT_POWERON" -> {
                runCatching { IconSwitcher.tryApply(context.applicationContext) }
                runCatching { IconSwitcher.schedule(context.applicationContext) }
            }
        }
    }
}
