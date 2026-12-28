package com.thousandlabs.eternalpose.ui

import android.content.Intent
import android.net.Uri
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.thousandlabs.eternalpose.BuildConfig
import com.thousandlabs.eternalpose.data.Prefs
import com.thousandlabs.eternalpose.shizuku.ShizukuBridge
import com.thousandlabs.eternalpose.update.Updater

const val REPO_URL = "https://github.com/ThousandLabs-Games/ThousandLabs-Games-Eternal-Pose"
private const val SHIZUKU_PKG = "moe.shizuku.privileged.api"

@Composable
fun SettingsScreen() {
    val ctx = LocalContext.current
    val update by Updater.state.collectAsState()
    fun open(url: String) = runCatching { ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }
    var showIcon by remember { mutableStateOf(false) }
    if (showIcon) { IconScreen(onBack = { showIcon = false }); return }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        Text("Réglages", style = MaterialTheme.typography.titleLarge, modifier = Modifier.padding(start = 20.dp, top = 20.dp))

        SectionTitle("Affichage")
        Panel {
            Column {
                Text("Thème", style = MaterialTheme.typography.bodyLarge)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("Automatique", "Clair", "Sombre").forEachIndexed { i, t ->
                        FilterChip(Prefs.theme.value == i, { Prefs.updateInt(Prefs.theme, "theme", i) }, label = { Text(t) })
                    }
                }
                Spacer(Modifier.height(4.dp))
                SwitchRow("Fichiers cachés", Prefs.showHidden.value, "Affiche les éléments dont le nom commence par un point") { Prefs.update(Prefs.showHidden, "show_hidden", it) }
                SwitchRow("Taille des dossiers", Prefs.folderSizes.value, "Calcule la taille de chaque dossier dans la liste (un peu plus lent)") { Prefs.update(Prefs.folderSizes, "folder_sizes", it) }
                SwitchRow("Fiches explicatives", Prefs.explanations.value, "Étiquettes sous les dossiers et bouton de fiche « qu'est-ce que c'est ? »") { Prefs.update(Prefs.explanations, "explanations", it) }
            }
        }

        SectionTitle("Icône de l'appli")
        Panel(Modifier.clickable { showIcon = true }) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                com.thousandlabs.eternalpose.data.IconSwitcher.version.intValue
                IconPreview(com.thousandlabs.eternalpose.data.IconSwitcher.wanted(), 48.dp)
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f)) {
                    Text(if (com.thousandlabs.eternalpose.data.IconSwitcher.fixed < 0) "Selon l'heure" else "Icône fixe", style = MaterialTheme.typography.bodyLarge)
                    Text("Emploi du temps des quatre icônes, changement en arrière-plan", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Icon(Icons.Outlined.ChevronRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }

        SectionTitle("Suppression")
        Panel {
            Column {
                SwitchRow("Demander confirmation", Prefs.confirmDelete.value) { Prefs.update(Prefs.confirmDelete, "confirm_delete", it) }
                SwitchRow("Corbeille", Prefs.useTrash.value, "Garde les éléments supprimés avant de les effacer") { Prefs.update(Prefs.useTrash, "use_trash", it) }
                if (Prefs.useTrash.value) {
                    Text("Effacement automatique après", style = MaterialTheme.typography.bodyMedium)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(7, 30, 90).forEach { d ->
                            FilterChip(Prefs.trashDays.value == d, { Prefs.updateInt(Prefs.trashDays, "trash_days", d) }, label = { Text("$d jours") })
                        }
                    }
                }
            }
        }

        SectionTitle("Android/data et Android/obb (Shizuku)")
        Panel {
            Column {
                SwitchRow("Utiliser Shizuku", Prefs.shizuku.value, "Facultatif. Permet d'ouvrir et de nettoyer les dossiers qu'Android cache.") {
                    Prefs.update(Prefs.shizuku, "shizuku", it); ShizukuBridge.refresh()
                }
                if (Prefs.shizuku.value) {
                    Text("État : ${ShizukuBridge.state.value.label}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        when (ShizukuBridge.state.value) {
                            ShizukuBridge.State.NO_PERMISSION -> OutlinedButton(onClick = { ShizukuBridge.requestPermission() }) { Text("Autoriser") }
                            ShizukuBridge.State.NOT_RUNNING -> {
                                val launch = ctx.packageManager.getLaunchIntentForPackage(SHIZUKU_PKG)
                                if (launch != null) OutlinedButton(onClick = { runCatching { ctx.startActivity(launch) } }) { Text("Ouvrir Shizuku") }
                                else OutlinedButton(onClick = {
                                    if (open("market://details?id=$SHIZUKU_PKG").isFailure) open("https://play.google.com/store/apps/details?id=$SHIZUKU_PKG")
                                }) { Text("Installer Shizuku") }
                            }
                            else -> {}
                        }
                        TextButton(onClick = { ShizukuBridge.refresh() }) { Text("Vérifier") }
                    }
                }
            }
        }

        SectionTitle("Mises à jour")
        Panel {
            Column {
                var auto by remember { mutableStateOf(Updater.autoEnabled()) }
                SwitchRow("Vérifier au lancement", auto, "Cherche une nouvelle version sur GitHub (seul usage d'internet)") { auto = it; Updater.setAutoEnabled(it) }
                Text("Version installée : ${BuildConfig.VERSION_NAME}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                val msg = when (val u = update) {
                    Updater.State.Checking -> "Vérification…"
                    Updater.State.UpToDate -> "Vous avez la dernière version."
                    is Updater.State.Available -> "Version ${u.versionName} disponible."
                    is Updater.State.Downloading -> "Téléchargement : ${(u.progress * 100).toInt()} %"
                    is Updater.State.Installing -> "Installation…"
                    is Updater.State.Error -> u.message
                    else -> null
                }
                if (msg != null) Text(msg, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    val u = update
                    if (u is Updater.State.Available || (u is Updater.State.Error && u.release != null)) {
                        OutlinedButton(onClick = {
                            if (Updater.canInstall(ctx)) Updater.downloadAndInstall(ctx) else ctx.startActivity(Updater.installPermissionIntent(ctx))
                        }) { Text("Installer") }
                    } else OutlinedButton(onClick = { Updater.check() }) { Text("Vérifier maintenant") }
                }
            }
        }

        SectionTitle("Guide")
        Panel { Column { GUIDE.forEachIndexed { i, (t, body) -> GuideItem(t, body); if (i < GUIDE.lastIndex) HorizontalDivider() } } }

        SectionTitle("À propos")
        Panel {
            Column {
                Text("Eternal Pose ${BuildConfig.VERSION_NAME}", style = MaterialTheme.typography.titleMedium)
                Text("Une appli Thousand Labs. Sans publicité, sans compte, sans serveur : vos fichiers ne quittent jamais le téléphone.",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(8.dp))
                Row(Modifier.clickable { open(REPO_URL) }.padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.AutoMirrored.Outlined.OpenInNew, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Page officielle sur GitHub", color = MaterialTheme.colorScheme.primary)
                }
            }
        }
        Spacer(Modifier.height(32.dp))
    }
}

@Composable
private fun GuideItem(title: String, body: String) {
    var open by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxWidth().clickable { open = !open }.padding(vertical = 10.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(title, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
            Icon(if (open) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        AnimatedVisibility(open) {
            Text(body, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 6.dp))
        }
    }
}

/** Guide intégré : à mettre à jour à chaque changement visible. */
val GUIDE = listOf(
    "Comment savoir ce qu'est un dossier ?" to
        "Touchez le bouton « i » à droite d'un dossier ou d'un fichier. La fiche indique ce que c'est, quelle appli l'a créé (d'après l'index d'Android), si cette appli est encore installée, ce qu'il contient, et un verdict :\n\n" +
        "• Système : utilisé par Android ou une appli installée, à garder.\n• Personnel : vos photos, documents… à vous de décider.\n• Prudence : vérifiez avant de supprimer.\n" +
        "• Supprimable : caches et miniatures, ils se recréent.\n• Reste d'appli : l'appli a été désinstallée, le dossier peut partir.\n• Vide : ne contient rien.\n\n" +
        "Les petites étiquettes sous les noms donnent ce verdict d'un coup d'œil.",
    "Pourquoi des dossiers supprimés s'affichent encore ?" to
        "Quand vous enregistrez un fichier, Android affiche les dossiers d'après son index des médias, pas d'après le disque. Si l'index n'a pas été mis à jour, des dossiers supprimés y restent : ce sont les « dossiers fantômes ».\n\n" +
        "Nettoyer › Dossiers fantômes les retire de l'index sans toucher à aucun fichier. Si un dossier revient malgré tout, c'est qu'une appli le recrée : sa fiche indique laquelle.",
    "Faire le ménage" to
        "Onglet Nettoyer › Lancer l'analyse. Chaque catégorie s'ouvre d'un toucher ; cochez ce que vous voulez supprimer, puis Nettoyer. Les dossiers vides et les caches sont effacés directement (rien à perdre), le reste passe par la corbeille. Rien n'est jamais supprimé sans votre accord.",
    "Sauvegardes WhatsApp (msgstore)" to
        "WhatsApp copie vos discussions chaque nuit dans Android/media/com.whatsapp/WhatsApp/Databases. Le fichier « msgstore.db.crypt » sans date est la copie la plus récente : gardez-le. Les fichiers « msgstore-AAAA-MM-JJ » sont d'anciennes copies : ils peuvent partir. Le dossier Backups garde vos réglages, autocollants et fonds d'écran.",
    "Copier, déplacer, compresser" to
        "Appui long sur un élément pour en sélectionner plusieurs. Copier ou Déplacer, puis ouvrez le dossier de destination et touchez « Coller ici ». Les archives ZIP s'extraient depuis le menu d'un fichier.",
    "Ouvrir Android/data avec Shizuku" to
        "Depuis Android 11, aucun gestionnaire de fichiers ne peut voir Android/data et Android/obb. Shizuku contourne ce blocage, sans débloquer le téléphone :\n\n" +
        "1. Installez Shizuku depuis le Play Store.\n2. Activez les options pour développeurs : Paramètres › À propos du téléphone › touchez 7 fois « Numéro de build ».\n" +
        "3. Dans les options pour développeurs, activez « Débogage sans fil » (connecté au Wi-Fi).\n4. Ouvrez Shizuku › « Démarrer via le débogage sans fil » › Appairage, et suivez les étapes.\n" +
        "5. Revenez dans Eternal Pose › Réglages › Shizuku › Autoriser.\n\nAprès un redémarrage du téléphone, il faut relancer Shizuku (étape 4, sans refaire l'appairage).",
    "Corbeille" to
        "Ce que vous supprimez va d'abord dans la corbeille (dossier caché .EternalPose). Vous pouvez le restaurer à son emplacement d'origine. Il est effacé tout seul après le délai choisi. Les éléments d'Android/data sont toujours supprimés définitivement.",
    "Faire relire un dossier par Android" to
        "Si la galerie ou les fenêtres d'enregistrement ne montrent pas un dossier à jour, ouvrez-le puis menu › « Faire relire ce dossier par Android ».",
    "L'icône qui change avec l'heure" to
        "Quatre icônes se relaient toutes seules, même si vous n'ouvrez pas l'appli : matin dès 6 h, midi dès 12 h, soir dès 18 h, nuit dès 21 h. Dans Réglages › Icône de l'appli, vous pouvez changer les heures et l'ordre des icônes, ajouter des plages ou garder une seule icône. Le changement ne se fait jamais pendant que vous utilisez l'appli. Sur un Tecno, autorisez l'appli en arrière-plan (bouton dans le même écran) pour que l'icône change bien à l'heure.",
    "Pourquoi l'espace affiché correspond à Files" to
        "Eternal Pose compte comme Android et Files de Google : 1 Go = 1 000 000 000 octets, et la capacité inclut la partie réservée au système. Certaines applis comptent 1 Go = 1 073 741 824 octets, ce qui affiche environ 7 % de moins pour la même place.",
    "Confidentialité" to
        "Eternal Pose fonctionne entièrement sur le téléphone. Internet sert seulement à vérifier les mises à jour sur GitHub. Aucune publicité, aucune donnée envoyée.",
)
