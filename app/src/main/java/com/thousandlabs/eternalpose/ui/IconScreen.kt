package com.thousandlabs.eternalpose.ui

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.BatteryChargingFull
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.RestartAlt
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.thousandlabs.eternalpose.R
import com.thousandlabs.eternalpose.data.AppIcon
import com.thousandlabs.eternalpose.data.IconSwitcher
import com.thousandlabs.eternalpose.data.IconSwitcher.Slot

/** Aperçu d'une des quatre icônes (fond + Eternal Pose). */
@Composable
fun IconPreview(icon: AppIcon, size: Dp, selected: Boolean = false) {
    val shape = RoundedCornerShape(size * 0.28f)
    Box(
        Modifier.size(size).clip(shape)
            .border(if (selected) 2.5.dp else 0.dp, if (selected) MaterialTheme.colorScheme.primary else Color.Transparent, shape),
        contentAlignment = Alignment.Center,
    ) {
        Image(painterResource(icon.fond), null, Modifier.requiredSize(size * 1.5f))
        Image(painterResource(R.drawable.icon_pose), null, Modifier.requiredSize(size * 1.5f))
    }
}

private fun h(x: Int) = "$x h"

/** Icône de l'appli : fixe, ou selon un emploi du temps réglé plage par plage. */
@Composable
fun IconScreen(onBack: () -> Unit) {
    val ctx = LocalContext.current
    BackHandler(onBack = onBack)
    IconSwitcher.version.intValue
    val slots = IconSwitcher.slots
    val fixed = IconSwitcher.fixed
    var pickHour by remember { mutableStateOf<Int?>(null) }
    var pickIcon by remember { mutableStateOf<Int?>(null) }
    var confirm by remember { mutableStateOf(false) }
    var free by remember { mutableStateOf(IconSwitcher.unrestricted(ctx)) }
    LaunchedEffect(Unit) { free = IconSwitcher.unrestricted(ctx) }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(bottom = 32.dp)) {
        Row(Modifier.fillMaxWidth().height(56.dp).padding(start = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Outlined.ArrowBack, "Retour") }
            Text("Icône de l'appli", style = MaterialTheme.typography.titleMedium)
        }
        Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 8.dp), horizontalArrangement = Arrangement.SpaceEvenly) {
            AppIcon.entries.forEach { ic ->
                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.width(80.dp)) {
                    IconPreview(ic, 62.dp, selected = ic == IconSwitcher.wanted())
                    Spacer(Modifier.height(6.dp))
                    Text(ic.label, style = MaterialTheme.typography.labelSmall, textAlign = TextAlign.Center)
                }
            }
        }

        SectionTitle("Affichage")
        Panel {
            Column {
                ChoiceRow(fixed < 0, "Selon l'heure", "D'après l'emploi du temps ci-dessous") { IconSwitcher.fixed = -1 }
                AppIcon.entries.forEach { ic -> ChoiceRow(fixed == ic.ordinal, "Toujours : ${ic.label}", null) { IconSwitcher.fixed = ic.ordinal } }
            }
        }

        if (fixed < 0) {
            SectionTitle("Emploi du temps")
            Panel {
                Column {
                    Text("Choisissez l'heure de début de chaque plage et l'icône affichée : elles se succèdent dans cet ordre au fil de la journée.",
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    slots.forEachIndexed { i, s ->
                        Row(Modifier.fillMaxWidth().padding(top = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                            OutlinedButton(onClick = { pickHour = i }) {
                                Icon(Icons.Outlined.Schedule, null, Modifier.size(16.dp)); Spacer(Modifier.width(6.dp))
                                Text("${h(s.start)} – ${h(IconSwitcher.end(slots, i))}")
                            }
                            Spacer(Modifier.width(10.dp))
                            Row(Modifier.weight(1f).clip(RoundedCornerShape(10.dp)).clickable { pickIcon = i }.padding(4.dp), verticalAlignment = Alignment.CenterVertically) {
                                IconPreview(s.icon, 38.dp); Spacer(Modifier.width(8.dp))
                                Text(s.icon.moment, style = MaterialTheme.typography.bodySmall)
                            }
                            if (slots.size > 1) IconButton(onClick = { IconSwitcher.slots = slots.filterIndexed { j, _ -> j != i } }) {
                                Icon(Icons.Outlined.Close, "Retirer cette plage")
                            }
                        }
                    }
                    Row(Modifier.padding(top = 8.dp)) {
                        if (slots.size < 8) TextButton(onClick = {
                            val freeHours = (0..23).filter { x -> slots.none { it.start == x } }
                            val after = freeHours.firstOrNull { it > slots.last().start } ?: freeHours.firstOrNull()
                            if (after != null) IconSwitcher.slots = slots + Slot(after, AppIcon.entries[slots.size % 4])
                        }) { Icon(Icons.Outlined.Add, null, Modifier.size(18.dp)); Spacer(Modifier.width(6.dp)); Text("Ajouter une plage") }
                        TextButton(onClick = { IconSwitcher.resetSlots() }) {
                            Icon(Icons.Outlined.RestartAlt, null, Modifier.size(18.dp)); Spacer(Modifier.width(6.dp)); Text("Par défaut")
                        }
                    }
                }
            }
        }

        SectionTitle("Changement automatique")
        Panel {
            Column {
                Row(verticalAlignment = Alignment.Top) {
                    Icon(Icons.Outlined.Schedule, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(10.dp))
                    Text("L'icône change toute seule à l'heure de chaque plage, sans ouvrir l'appli. Si Eternal Pose est restée ouverte en arrière-plan, elle change à la prochaine extinction de l'écran ou après 10 minutes, jamais pendant que vous l'utilisez.",
                        style = MaterialTheme.typography.bodySmall)
                }
                Spacer(Modifier.height(12.dp))
                Row(verticalAlignment = Alignment.Top) {
                    Icon(Icons.Outlined.BatteryChargingFull, null, tint = if (free) verdictColor(com.thousandlabs.eternalpose.data.Verdict.SAFE) else verdictColor(com.thousandlabs.eternalpose.data.Verdict.CAUTION), modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(10.dp))
                    Text(if (free) "Eternal Pose peut se réveiller en arrière-plan : l'icône changera à l'heure."
                        else "Le téléphone limite Eternal Pose en arrière-plan : l'icône risque de ne changer qu'à l'ouverture. Autorisez-la ci-dessous.",
                        style = MaterialTheme.typography.bodySmall, fontWeight = if (free) FontWeight.Normal else FontWeight.SemiBold)
                }
                Spacer(Modifier.height(10.dp))
                if (!free) OutlinedButton(onClick = {
                    runCatching { ctx.startActivity(Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, Uri.parse("package:" + ctx.packageName))) }
                        .onFailure { runCatching { ctx.startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)) } }
                    free = true
                }, modifier = Modifier.fillMaxWidth()) { Text("Autoriser en arrière-plan") }
                OutlinedButton(onClick = {
                    runCatching { ctx.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + ctx.packageName))) }
                }, modifier = Modifier.fillMaxWidth()) { Text("Ouvrir les réglages d'Eternal Pose") }
                Text("Sur un téléphone Tecno : dans les réglages d'Eternal Pose, activez « Démarrage automatique » (ou Phone Master › Gestion du démarrage automatique) et réglez la batterie sur « Aucune restriction ».",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 8.dp))
            }
        }
        if (IconSwitcher.needsChange(ctx)) {
            Button(onClick = { confirm = true }, modifier = Modifier.padding(16.dp).fillMaxWidth()) { Text("Appliquer maintenant") }
        }
    }

    pickHour?.let { i ->
        val s = slots.getOrNull(i)
        if (s == null) { pickHour = null; return@let }
        AlertDialog(
            onDismissRequest = { pickHour = null },
            title = { Text("Début de la plage") },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    (0..23).forEach { x ->
                        val taken = slots.any { it.start == x && it !== s }
                        Row(Modifier.fillMaxWidth().clickable(enabled = !taken) {
                            IconSwitcher.slots = slots.map { if (it === s) it.copy(start = x) else it }; pickHour = null
                        }.padding(vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                            RadioButton(selected = x == s.start, enabled = !taken, onClick = null)
                            Spacer(Modifier.width(8.dp))
                            Text(h(x) + if (taken) " (déjà utilisée)" else "", color = if (taken) MaterialTheme.colorScheme.onSurfaceVariant else Color.Unspecified)
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { pickHour = null }) { Text("Fermer") } },
        )
    }

    pickIcon?.let { i ->
        val s = slots.getOrNull(i)
        if (s == null) { pickIcon = null; return@let }
        AlertDialog(
            onDismissRequest = { pickIcon = null },
            title = { Text("Icône de ${h(s.start)} à ${h(IconSwitcher.end(slots, i))}") },
            text = {
                Column {
                    AppIcon.entries.forEach { ic ->
                        Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).clickable {
                            IconSwitcher.slots = slots.map { if (it === s) it.copy(icon = ic) else it }; pickIcon = null
                        }.padding(6.dp), verticalAlignment = Alignment.CenterVertically) {
                            IconPreview(ic, 44.dp, selected = ic == s.icon); Spacer(Modifier.width(12.dp)); Text(ic.label)
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { pickIcon = null }) { Text("Fermer") } },
        )
    }

    if (confirm) ConfirmDialog("Changer l'icône maintenant ?", "Android ferme l'appli pendant le changement d'icône. Rouvrez-la ensuite depuis la nouvelle icône.", "Appliquer",
        onConfirm = { IconSwitcher.apply(ctx.applicationContext); (ctx as? Activity)?.finishAndRemoveTask() },
        onDismiss = { confirm = false })
}

@Composable
private fun ChoiceRow(selected: Boolean, title: String, sub: String?, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).clickable(onClick = onClick).padding(vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
        RadioButton(selected = selected, onClick = onClick)
        Column {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            if (sub != null) Text(sub, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
