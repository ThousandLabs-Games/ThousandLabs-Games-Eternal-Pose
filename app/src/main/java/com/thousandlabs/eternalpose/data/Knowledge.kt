package com.thousandlabs.eternalpose.data

import java.io.File

/** Verdict affiché sur la fiche d'un dossier ou d'un fichier. */
enum class Verdict(val label: String, val short: String) {
    KEEP("À garder : utilisé par Android ou par une appli installée", "Système"),
    PERSONAL("Vos fichiers : à vous de décider", "Personnel"),
    CAUTION("Prudence : vérifiez avant de supprimer", "Prudence"),
    SAFE("Sans risque : peut être supprimé", "Supprimable"),
    LEFTOVER("Reste d'une appli désinstallée : peut être supprimé", "Reste d'appli"),
    EMPTY("Dossier vide : peut être supprimé", "Vide"),
    UNKNOWN("Origine inconnue : regardez son contenu avant de décider", "Inconnu"),
}

data class Known(val title: String, val text: String, val verdict: Verdict, val pkgs: List<String> = emptyList())

data class Owner(val pkg: String, val name: String, val installed: Boolean, val files: Int)

data class Explanation(
    val title: String,
    val text: String,
    val verdict: Verdict,
    val details: List<String> = emptyList(),
    val owners: List<Owner> = emptyList(),
    val counts: FileOps.Counts? = null,
    val appPkg: String? = null,
)

/** Base de connaissances : ce que sont les dossiers et fichiers qu'on trouve sur un téléphone Android. */
object Knowledge {

    /** Identifiants d'applis courantes (pour nommer une appli même désinstallée). */
    val knownPackages = mapOf(
        "com.whatsapp" to "WhatsApp", "com.whatsapp.w4b" to "WhatsApp Business",
        "org.telegram.messenger" to "Telegram", "org.telegram.messenger.web" to "Telegram",
        "com.instagram.android" to "Instagram", "com.instagram.barcelona" to "Threads",
        "com.facebook.katana" to "Facebook", "com.facebook.orca" to "Messenger", "com.facebook.lite" to "Facebook Lite",
        "com.zhiliaoapp.musically" to "TikTok", "com.ss.android.ugc.trill" to "TikTok", "com.zhiliaoapp.musically.go" to "TikTok Lite",
        "com.snapchat.android" to "Snapchat", "com.twitter.android" to "X (Twitter)", "com.pinterest" to "Pinterest",
        "com.google.android.youtube" to "YouTube", "com.android.chrome" to "Chrome", "com.brave.browser" to "Brave",
        "com.spotify.music" to "Spotify", "com.netflix.mediaclient" to "Netflix", "com.discord" to "Discord",
        "org.thoughtcrime.securesms" to "Signal", "com.truecaller" to "Truecaller", "com.shazam.android" to "Shazam",
        "com.canva.editor" to "Canva", "com.duolingo" to "Duolingo", "com.adobe.reader" to "Adobe Acrobat",
        "cn.wps.moffice_eng" to "WPS Office", "com.microsoft.office.word" to "Word", "com.microsoft.office.officehubrow" to "Microsoft 365",
        "com.picsart.studio" to "Picsart", "com.camerasideas.instashot" to "InShot", "com.lemon.lvoverseas" to "CapCut",
        "com.nexstreaming.app.kinemasterfree" to "KineMaster", "us.zoom.videomeetings" to "Zoom",
        "com.microsoft.teams" to "Teams", "com.google.android.apps.meetings" to "Google Meet",
        "com.epicgames.fortnite" to "Fortnite", "com.epicgames.portal" to "Epic Games",
        "com.lenovo.anyshare.gps" to "SHAREit", "cn.xender" to "Xender", "com.snaptube.premium" to "Snaptube",
        "com.nemo.vidmate" to "VidMate", "com.afmobi.boomplay" to "Boomplay", "com.transsion.phoenix" to "Phoenix",
        "com.transsnet.store" to "Palm Store", "com.transsion.carlcare" to "Carlcare",
        "com.google.android.apps.photos" to "Google Photos", "com.google.android.gm" to "Gmail",
        "com.google.android.apps.nbu.files" to "Files de Google", "com.google.android.documentsui" to "Fichiers (Android)",
        "com.android.providers.downloads" to "Téléchargements d'Android", "com.android.providers.media.module" to "Index des médias d'Android",
        "com.google.android.providers.media.module" to "Index des médias d'Android",
        "com.android.bluetooth" to "Bluetooth", "com.anthropic.claude" to "Claude",
        "com.google.android.apps.docs" to "Google Drive", "com.google.android.keep" to "Google Keep",
        "com.google.android.googlequicksearchbox" to "Google", "com.google.android.gms" to "Services Google Play",
        "com.android.vending" to "Play Store",
    )

    private fun k(title: String, text: String, v: Verdict, vararg pkgs: String) = Known(title, text, v, pkgs.toList())

    /** Chemins exacts, relatifs au stockage interne, en minuscules. */
    private val byPath = mapOf(
        "" to k("Stockage interne", "La racine de la mémoire de votre téléphone, celle que vous voyez depuis un ordinateur.", Verdict.KEEP),
        "android" to k("Android", "Dossier réservé au système. Il contient les données de chaque appli (data), leurs médias (media) et les gros fichiers des jeux (obb). Ne le supprimez pas : seuls ses sous-dossiers d'applis désinstallées peuvent partir.", Verdict.KEEP),
        "android/data" to k("Données privées des applis", "Un dossier par appli, nommé par son identifiant (ex. com.whatsapp). Android le vide lui-même quand l'appli est désinstallée. Depuis Android 11, il n'est lisible qu'avec Shizuku.", Verdict.KEEP),
        "android/obb" to k("Données des jeux", "Gros fichiers téléchargés par certains jeux (graphismes, sons). Un dossier par jeu. Sans lui, le jeu les retéléchargera.", Verdict.KEEP),
        "android/media" to k("Médias des applis", "Fichiers visibles des applis, un dossier par appli. C'est ici que WhatsApp range vos photos, vidéos et sauvegardes depuis 2021.", Verdict.KEEP),
        "dcim" to k("Appareil photo", "Photos et vidéos prises avec l'appareil photo (Camera) et souvent les captures d'écran.", Verdict.PERSONAL),
        "dcim/camera" to k("Photos de l'appareil photo", "Vos photos et vidéos prises avec le téléphone.", Verdict.PERSONAL),
        "dcim/screenshots" to k("Captures d'écran", "Les captures d'écran du téléphone.", Verdict.PERSONAL),
        "pictures" to k("Images", "Images enregistrées par vos applis : captures d'écran, images téléchargées, montages.", Verdict.PERSONAL),
        "pictures/screenshots" to k("Captures d'écran", "Les captures d'écran du téléphone.", Verdict.PERSONAL),
        "movies" to k("Vidéos", "Vidéos enregistrées par vos applis (montages, enregistrements d'écran).", Verdict.PERSONAL),
        "music" to k("Musique", "Fichiers audio et musique.", Verdict.PERSONAL),
        "download" to k("Téléchargements", "Tout ce que vous téléchargez avec le navigateur et la plupart des applis. Souvent rempli de vieux fichiers et d'APK.", Verdict.PERSONAL),
        "documents" to k("Documents", "Documents enregistrés par vos applis (PDF, Word, exports).", Verdict.PERSONAL),
        "podcasts" to k("Podcasts", "Dossier standard créé par Android pour les podcasts. Souvent vide ; Android peut le recréer.", Verdict.KEEP),
        "ringtones" to k("Sonneries", "Dossier standard d'Android pour vos sonneries personnalisées. Souvent vide ; Android le recrée.", Verdict.KEEP),
        "alarms" to k("Alarmes", "Dossier standard d'Android pour les sons d'alarme personnalisés. Souvent vide ; Android le recrée.", Verdict.KEEP),
        "notifications" to k("Notifications", "Dossier standard d'Android pour les sons de notification. Souvent vide ; Android le recrée.", Verdict.KEEP),
        "audiobooks" to k("Livres audio", "Dossier standard d'Android. Souvent vide ; Android le recrée.", Verdict.KEEP),
        "recordings" to k("Enregistrements", "Enregistrements audio (dictaphone, parfois appels).", Verdict.PERSONAL),
        ".eternalpose" to k("Eternal Pose", "Dossier de cette appli : la corbeille. Les éléments supprimés y restent pendant le délai choisi dans les réglages, puis disparaissent.", Verdict.KEEP),
        ".eternalpose/corbeille" to k("Corbeille d'Eternal Pose", "Les éléments supprimés avec Eternal Pose, en attente d'effacement définitif.", Verdict.KEEP),
        "whatsapp" to k("Ancien dossier WhatsApp", "Emplacement utilisé par WhatsApp avant 2021. Les versions récentes rangent tout dans Android/media/com.whatsapp. S'il est vide ou ancien, il peut partir.", Verdict.CAUTION, "com.whatsapp"),
        "telegram" to k("Telegram", "Fichiers téléchargés depuis Telegram (photos, vidéos, documents).", Verdict.PERSONAL, "org.telegram.messenger"),
        "bluetooth" to k("Bluetooth", "Fichiers reçus par Bluetooth.", Verdict.PERSONAL, "com.android.bluetooth"),
        "snaptube" to k("Snaptube", "Vidéos et musiques téléchargées avec Snaptube.", Verdict.PERSONAL, "com.snaptube.premium"),
        "vidmate" to k("VidMate", "Téléchargements de VidMate.", Verdict.PERSONAL, "com.nemo.vidmate"),
        "shareit" to k("SHAREit", "Fichiers reçus avec SHAREit.", Verdict.PERSONAL, "com.lenovo.anyshare.gps"),
        "xender" to k("Xender", "Fichiers reçus avec Xender.", Verdict.PERSONAL, "cn.xender"),
        "capcut" to k("CapCut", "Projets et exports de CapCut.", Verdict.PERSONAL, "com.lemon.lvoverseas"),
        "inshot" to k("InShot", "Montages enregistrés avec InShot.", Verdict.PERSONAL, "com.camerasideas.instashot"),
        "kinemaster" to k("KineMaster", "Projets et exports de KineMaster.", Verdict.PERSONAL, "com.nexstreaming.app.kinemasterfree"),
        "picsart" to k("Picsart", "Images enregistrées avec Picsart.", Verdict.PERSONAL, "com.picsart.studio"),
        "boomplay" to k("Boomplay", "Musique téléchargée avec Boomplay (appli préinstallée sur les Tecno).", Verdict.PERSONAL, "com.afmobi.boomplay"),
        "phoenix" to k("Phoenix", "Téléchargements du navigateur Phoenix (préinstallé sur les Tecno).", Verdict.PERSONAL, "com.transsion.phoenix"),
        "wps office" to k("WPS Office", "Documents et fichiers de WPS Office.", Verdict.PERSONAL, "cn.wps.moffice_eng"),
        "zoom" to k("Zoom", "Enregistrements de réunions Zoom.", Verdict.PERSONAL, "us.zoom.videomeetings"),
        "instagram" to k("Instagram", "Photos et vidéos enregistrées par Instagram.", Verdict.PERSONAL, "com.instagram.android"),
        "facebook" to k("Facebook", "Fichiers enregistrés par Facebook.", Verdict.PERSONAL, "com.facebook.katana"),
        "messenger" to k("Messenger", "Fichiers enregistrés par Messenger.", Verdict.PERSONAL, "com.facebook.orca"),
        "snapchat" to k("Snapchat", "Fichiers enregistrés par Snapchat.", Verdict.PERSONAL, "com.snapchat.android"),
        "tiktok" to k("TikTok", "Vidéos enregistrées par TikTok.", Verdict.PERSONAL, "com.zhiliaoapp.musically", "com.ss.android.ugc.trill"),
        "truecaller" to k("Truecaller", "Fichiers de Truecaller (sauvegardes, enregistrements).", Verdict.CAUTION, "com.truecaller"),
        ".utsystemconfig" to k("Identifiant publicitaire", "Créé par un kit publicitaire ou statistique (Alibaba, UC) intégré à certaines applis, pour reconnaître votre téléphone. Inutile pour vous ; il peut revenir.", Verdict.SAFE),
        ".datastorage" to k("Identifiant publicitaire", "Identifiant de l'appareil partagé entre plusieurs applis par des kits publicitaires. Inutile pour vous ; il peut revenir.", Verdict.SAFE),
        ".dlprovider" to k("Cache de téléchargement", "Cache laissé par un kit de téléchargement intégré à certaines applis. Sans risque.", Verdict.SAFE),
        "tencent" to k("Tencent", "Fichiers d'un kit Tencent intégré à certaines applis ou jeux (statistiques, mises à jour).", Verdict.CAUTION),
        "baidu" to k("Baidu", "Fichiers d'un kit Baidu intégré à certaines applis (statistiques, localisation).", Verdict.CAUTION),
        ".transsion" to k("Services Tecno (Transsion)", "Données des services du fabricant de votre téléphone (Transsion, maison mère de Tecno).", Verdict.CAUTION),
        "transsion" to k("Services Tecno (Transsion)", "Données des services du fabricant de votre téléphone (Transsion, maison mère de Tecno).", Verdict.CAUTION),
    )

    /** Noms reconnus où qu'ils soient (minuscules). */
    private val byName = mapOf(
        ".thumbnails" to k("Miniatures", "Petites copies des photos et vidéos créées pour afficher la galerie plus vite. Sans risque : elles se recréent.", Verdict.SAFE),
        ".thumbs" to k("Miniatures", "Aperçus créés par une appli pour aller plus vite. Sans risque : ils se recréent.", Verdict.SAFE),
        ".statusthumbs" to k("Miniatures", "Aperçus de statuts. Sans risque.", Verdict.SAFE),
        ".stickerthumbs" to k("Miniatures d'autocollants", "Aperçus d'autocollants. Sans risque.", Verdict.SAFE),
        "cache" to k("Cache", "Fichiers temporaires gardés par une appli pour aller plus vite. Sans risque : ils se recréent.", Verdict.SAFE),
        ".cache" to k("Cache", "Fichiers temporaires gardés par une appli pour aller plus vite. Sans risque : ils se recréent.", Verdict.SAFE),
        "temp" to k("Fichiers temporaires", "Fichiers de travail d'une appli, normalement effacés après usage.", Verdict.SAFE),
        "tmp" to k("Fichiers temporaires", "Fichiers de travail d'une appli, normalement effacés après usage.", Verdict.SAFE),
        ".tmp" to k("Fichiers temporaires", "Fichiers de travail d'une appli, normalement effacés après usage.", Verdict.SAFE),
        "log" to k("Journaux", "Comptes rendus techniques écrits par une appli pour ses développeurs. Inutiles pour vous.", Verdict.SAFE),
        "logs" to k("Journaux", "Comptes rendus techniques écrits par une appli pour ses développeurs. Inutiles pour vous.", Verdict.SAFE),
        ".trash" to k("Corbeille d'une appli", "Éléments supprimés gardés par une appli avant effacement.", Verdict.SAFE),
        ".shared" to k("Fichiers partagés temporaires", "Copies créées quand vous partagez un fichier depuis l'appli. Sans risque.", Verdict.SAFE),
        "backup" to k("Sauvegardes", "Sauvegardes créées par une appli. Si l'appli indiquée plus bas n'est plus installée, c'est un reste.", Verdict.CAUTION),
        "backups" to k("Sauvegardes", "Sauvegardes créées par une appli. Si l'appli indiquée plus bas n'est plus installée, c'est un reste. Dans WhatsApp, ce dossier garde la sauvegarde des réglages, autocollants et fonds d'écran.", Verdict.CAUTION),
        ".backups" to k("Sauvegardes cachées", "Sauvegardes créées par une appli, cachées par le point au début du nom. Si l'appli indiquée plus bas n'est plus installée, c'est un reste.", Verdict.CAUTION),
        "databases" to k("Sauvegardes des discussions", "Dans WhatsApp : copies locales de vos discussions (msgstore). La plus récente sert à les récupérer sur un nouveau téléphone ; les copies datées sont d'anciennes versions.", Verdict.CAUTION),
        "media" to k("Médias", "Photos, vidéos, audios et documents d'une appli.", Verdict.PERSONAL),
        "sent" to k("Envoyés", "Les fichiers que vous avez envoyés depuis l'appli.", Verdict.PERSONAL),
        "private" to k("Privé", "Fichiers que l'appli ne montre pas dans la galerie.", Verdict.PERSONAL),
        ".statuses" to k("Statuts vus", "Statuts WhatsApp que vous avez regardés. WhatsApp les efface tout seul après 24 h.", Verdict.SAFE),
        "whatsapp images" to k("Images WhatsApp", "Photos reçues (et envoyées, dans Sent) sur WhatsApp.", Verdict.PERSONAL),
        "whatsapp video" to k("Vidéos WhatsApp", "Vidéos reçues (et envoyées, dans Sent) sur WhatsApp.", Verdict.PERSONAL),
        "whatsapp voice notes" to k("Notes vocales WhatsApp", "Vos notes vocales envoyées et reçues, rangées par semaine.", Verdict.PERSONAL),
        "whatsapp audio" to k("Audios WhatsApp", "Fichiers audio reçus sur WhatsApp.", Verdict.PERSONAL),
        "whatsapp documents" to k("Documents WhatsApp", "PDF, Word et autres documents reçus sur WhatsApp.", Verdict.PERSONAL),
        "whatsapp animated gifs" to k("GIF WhatsApp", "GIF reçus sur WhatsApp.", Verdict.PERSONAL),
        "whatsapp stickers" to k("Autocollants WhatsApp", "Autocollants reçus. Les supprimer les retire de vos récents.", Verdict.CAUTION),
        "whatsapp video notes" to k("Messages vidéo WhatsApp", "Petits messages vidéo ronds envoyés et reçus.", Verdict.PERSONAL),
        "whatsapp profile photos" to k("Photos de profil", "Photos de profil enregistrées par WhatsApp.", Verdict.SAFE),
        "screenshots" to k("Captures d'écran", "Captures d'écran.", Verdict.PERSONAL),
        "screenrecorder" to k("Enregistrements d'écran", "Vidéos de l'écran du téléphone.", Verdict.PERSONAL),
        "screen recordings" to k("Enregistrements d'écran", "Vidéos de l'écran du téléphone.", Verdict.PERSONAL),
        "camera" to k("Appareil photo", "Photos et vidéos de l'appareil photo.", Verdict.PERSONAL),
    )

    private val wa = Regex("""msgstore-\d{4}-\d{2}-\d{2}\..*""")

    /** Fichiers reconnus. */
    fun knownFile(name: String, modified: Long): Known? {
        val n = name.lowercase()
        return when {
            n == ".nomedia" -> k("Fichier « .nomedia »", "Fichier vide qui demande à la galerie de ne pas afficher les images de ce dossier. Sans danger ; inutile si le dossier ne contient plus rien.", Verdict.KEEP)
            n.startsWith(".trashed-") -> k("Dans la corbeille de la galerie", "Fichier mis à la corbeille par la galerie ou Google Photos. Android l'efface tout seul après 30 jours.", Verdict.SAFE)
            n.startsWith(".pending-") -> k("Enregistrement en cours", "Fichier en cours d'écriture par une appli. S'il date de plus d'un jour, il est resté bloqué et peut partir.",
                if (System.currentTimeMillis() - modified > 86_400_000L) Verdict.SAFE else Verdict.CAUTION)
            wa.matches(n) -> k("Ancienne sauvegarde WhatsApp", "Copie datée de vos discussions WhatsApp. WhatsApp en garde une par jour pendant environ 7 jours. Seule la plus récente (msgstore.db.crypt sans date) est utile pour récupérer vos discussions.", Verdict.SAFE, "com.whatsapp")
            n.startsWith("msgstore.db.crypt") -> k("Sauvegarde WhatsApp la plus récente", "Copie locale de toutes vos discussions WhatsApp, refaite chaque nuit. Gardez-la : elle permet de les récupérer si vous réinstallez WhatsApp.", Verdict.KEEP, "com.whatsapp")
            n.startsWith("wa.db.crypt") -> k("Contacts WhatsApp", "Sauvegarde de la liste de contacts de WhatsApp.", Verdict.KEEP, "com.whatsapp")
            n.startsWith("chatsettingsbackup") -> k("Réglages WhatsApp", "Sauvegarde des réglages des discussions WhatsApp.", Verdict.KEEP, "com.whatsapp")
            n.startsWith("thumbdata") || n.startsWith(".thumbcache") -> k("Miniatures", "Grand fichier d'aperçus de la galerie. Sans risque : il se recrée.", Verdict.SAFE)
            n.endsWith(".tmp") || n.endsWith(".temp") || n.endsWith(".part") || n.endsWith(".crdownload") -> k("Fichier temporaire", "Fichier de travail ou téléchargement interrompu.", Verdict.SAFE)
            n.endsWith(".log") -> k("Journal", "Compte rendu technique d'une appli. Inutile pour vous.", Verdict.SAFE)
            n.endsWith(".apk") || n.endsWith(".xapk") || n.endsWith(".apks") -> k("Installateur d'appli", "Fichier qui sert à installer une appli. Une fois l'appli installée, il ne sert plus à rien.", Verdict.SAFE)
            else -> null
        }
    }

    /** Reconnaissance rapide, sans lire le disque (pour la liste). */
    fun known(path: String, isDir: Boolean): Known? {
        val rel = FileOps.relative(path).lowercase()
        if (!isDir) return null
        byPath[rel]?.let { return it }
        val name = rel.substringAfterLast('/')
        // dossiers d'applis : Android/data/<id>, Android/media/<id>, Android/obb/<id>
        val m = Regex("""^android/(data|media|obb)/([^/]+)$""").find(rel)
        if (m != null) {
            val pkg = FileOps.relative(path).split('/')[2]
            val app = Apps.get(pkg)
            val name2 = Apps.nameOf(pkg)
            val where = when (m.groupValues[1]) { "data" -> "données privées"; "media" -> "médias"; else -> "données de jeu" }
            return if (app != null) k(name2, "Dossier de $where de l'appli $name2, installée sur ce téléphone.", if (m.groupValues[1] == "media") Verdict.PERSONAL else Verdict.KEEP, pkg)
            else k(name2, "Dossier de $where de l'appli $name2 ($pkg), qui n'est plus installée sur ce téléphone.", Verdict.LEFTOVER, pkg)
        }
        byName[name]?.let { return it }
        return null
    }

    /** Étiquette courte sous le nom, dans la liste. */
    fun quickLabel(e: Entry): Pair<String, Verdict>? {
        if (e.isDir) {
            val kn = known(e.path, true)
            if (e.childCount == 0 || e.emptyTree) {
                if (kn?.verdict == Verdict.KEEP) return "Standard" to Verdict.KEEP
                return (if (e.childCount == 0) "Vide" else "Que des dossiers vides") to Verdict.EMPTY
            }
            if (kn == null) return null
            return when (kn.verdict) {
                Verdict.LEFTOVER -> "Reste de ${kn.title}" to kn.verdict
                Verdict.SAFE -> kn.title to kn.verdict
                else -> kn.title.takeIf { !it.equals(e.name, true) }?.let { it to kn.verdict }
                    ?: (kn.verdict.short to kn.verdict)
            }
        }
        val kf = knownFile(e.name, e.modified) ?: return null
        return kf.title to kf.verdict
    }

    /** Fiche complète : connaissance, propriétaires d'après l'index d'Android, contenu. */
    suspend fun explain(path: String, isDir: Boolean, modified: Long): Explanation {
        val f = File(path)
        val details = ArrayList<String>()
        if (!isDir) {
            val kf = knownFile(f.name, modified)
            val owner = MediaIndex.ownerOfFile(path)
            val owners = listOfNotNull(owner?.let { Owner(it, Apps.nameOf(it), Apps.isInstalled(it), 1) })
            if (f.name.endsWith(".apk", true)) {
                Apps.apkPackage(path)?.let { (pkg, label) ->
                    val inst = Apps.isInstalled(pkg)
                    details += if (inst) "Installe l'appli $label, qui est déjà installée : ce fichier ne sert plus."
                    else "Installe l'appli $label ($pkg), qui n'est pas installée."
                }
            }
            val kind = FileOps.kindOf(f.name)
            val title = kf?.title ?: kind.label
            val text = kf?.text ?: when (kind) {
                Kind.OTHER -> "Fichier « .${f.extension.ifEmpty { "?" }} ». Son rôle n'est pas connu : l'appli qui l'a créé est indiquée plus bas quand Android le sait."
                else -> "Fichier de type ${kind.label.lowercase()}."
            }
            var verdict = kf?.verdict ?: if (kind == Kind.OTHER) Verdict.UNKNOWN else Verdict.PERSONAL
            if (owners.any { !it.installed } && verdict != Verdict.KEEP) verdict = Verdict.LEFTOVER
            return Explanation(title, text, verdict, details, owners)
        }

        val counts = FileOps.countsOf(f)
        val kn = known(path, true)
        val owners = MediaIndex.ownersOfFolder(path)
        val pkgOwners = kn?.pkgs.orEmpty().map { Owner(it, Apps.nameOf(it), Apps.isInstalled(it), 0) }
        val allOwners = (owners + pkgOwners.filter { p -> owners.none { it.pkg == p.pkg } })
        val nameMatch = if (kn == null && owners.isEmpty()) Apps.matchByName(f.name) else null

        val empty = counts.files == 0
        var verdict: Verdict
        var title: String
        var text: String
        when {
            kn != null -> { verdict = kn.verdict; title = kn.title; text = kn.text }
            nameMatch != null -> {
                verdict = Verdict.CAUTION; title = nameMatch.label
                text = "Ce dossier porte le nom de l'appli ${nameMatch.label}, installée sur ce téléphone : il lui appartient très probablement."
            }
            owners.isNotEmpty() -> {
                val main = owners.first()
                title = f.name
                text = "Créé par ${main.name}" + (if (main.installed) "." else ", une appli qui n'est plus installée.")
                verdict = if (owners.all { !it.installed }) Verdict.LEFTOVER else Verdict.PERSONAL
            }
            else -> { verdict = Verdict.UNKNOWN; title = f.name; text = "Android ne sait pas quelle appli a créé ce dossier, et il ne fait pas partie des dossiers connus." }
        }
        if (allOwners.isNotEmpty() && allOwners.all { !it.installed } && verdict in setOf(Verdict.CAUTION, Verdict.PERSONAL, Verdict.UNKNOWN)) {
            verdict = Verdict.LEFTOVER
            details += "Toutes les applis liées à ce dossier ont été désinstallées."
        }
        if (empty && verdict != Verdict.KEEP) {
            verdict = Verdict.EMPTY
            details += if (counts.folders > 0) "Il ne contient que des dossiers vides (${counts.folders})." else "Il ne contient rien."
            details += "S'il revient après suppression, une appli le recrée : regardez la liste des applis liées."
        }
        if (!empty) {
            details += "${counts.files} fichier${if (counts.files > 1) "s" else ""}, ${counts.folders} dossier${if (counts.folders > 1) "s" else ""}, ${FileOps.formatSize(counts.size)}."
            details += "Dernière modification : ${FileOps.formatDay(counts.newest)}."
            val top = counts.byKind.entries.sortedByDescending { it.value }.take(3)
                .joinToString(", ") { "${it.key.label.lowercase()} ${FileOps.formatSize(it.value)}" }
            if (top.isNotEmpty()) details += "Contenu principal : $top."
        }
        if (FileOps.isRestricted(path) && counts.files == 0 && counts.folders == 0) {
            details += "Android 11 et plus cachent ce dossier aux gestionnaires de fichiers. Activez Shizuku dans les réglages pour le voir."
        }
        return Explanation(title, text, verdict, details, allOwners, counts, kn?.pkgs?.firstOrNull())
    }
}
