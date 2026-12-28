#!/bin/bash
# Parcours de contrôle dans un téléphone virtuel : chaque étape laisse une capture dans captures/.
P=com.thousandlabs.eternalpose
mkdir -p captures
adb install -r -g app/build/outputs/apk/release/app-release.apk || exit 1
adb shell appops set --uid $P MANAGE_EXTERNAL_STORAGE allow
adb shell appops set $P MANAGE_EXTERNAL_STORAGE allow
adb shell appops get $P MANAGE_EXTERNAL_STORAGE
# Décor : dossiers vides, reste d'appli, sauvegardes WhatsApp, doublons, APK, cache
adb shell "mkdir -p '/sdcard/Générateur de clés/Clés/Vieilles'"
adb shell mkdir -p /sdcard/.backups/mgstore /sdcard/Documents/Projet/Logs /sdcard/Documents/Projet/Temp
adb shell "echo important > /sdcard/Documents/Projet/Logs/rapport.txt; echo important > /sdcard/Documents/Projet/Temp/brouillon.txt; echo journal > /sdcard/Documents/Projet/notes.log" /sdcard/Snaptube/Videos /sdcard/Download/Cours /sdcard/Pictures/.thumbnails
adb shell mkdir -p /sdcard/Android/media/com.whatsapp/WhatsApp/Databases /sdcard/Android/media/com.whatsapp/WhatsApp/Backups
adb shell "dd if=/dev/urandom of=/sdcard/Android/media/com.whatsapp/WhatsApp/Databases/msgstore.db.crypt14 bs=1024 count=900 2>/dev/null"
adb shell "dd if=/dev/urandom of=/sdcard/Android/media/com.whatsapp/WhatsApp/Databases/msgstore-2026-12-24.1.db.crypt14 bs=1024 count=880 2>/dev/null"
adb shell "dd if=/dev/urandom of=/sdcard/Android/media/com.whatsapp/WhatsApp/Databases/msgstore-2026-12-25.1.db.crypt14 bs=1024 count=890 2>/dev/null"
adb shell "dd if=/dev/urandom of=/sdcard/Download/Cours/cours.pdf bs=1024 count=700 2>/dev/null"
adb shell cp /sdcard/Download/Cours/cours.pdf "/sdcard/Download/cours (1).pdf"
adb shell "dd if=/dev/urandom of=/sdcard/Snaptube/Videos/clip.mp4 bs=1024 count=300 2>/dev/null"
adb shell "dd if=/dev/urandom of=/sdcard/Pictures/.thumbnails/1.jpg bs=1024 count=120 2>/dev/null"
adb shell "echo x > /sdcard/.backups/mgstore/sauvegarde.bak"
adb push app/build/outputs/apk/release/app-release.apk /sdcard/Download/EternalPose.apk >/dev/null
# Dossier fantôme : fichier indexé puis supprimé sans prévenir l'index
adb shell mkdir -p /sdcard/Pictures/Fantome
adb shell "dd if=/dev/urandom of=/sdcard/Pictures/Fantome/photo.jpg bs=1024 count=50 2>/dev/null"
adb shell content call --uri content://media/external/file --method scan_volume --arg external_primary >/dev/null 2>&1
adb shell am broadcast -a android.intent.action.MEDIA_SCANNER_SCAN_FILE -d file:///sdcard/Pictures/Fantome/photo.jpg >/dev/null 2>&1
sleep 6
adb shell rm -rf /sdcard/Pictures/Fantome
adb shell settings put global window_animation_scale 0
adb shell settings put global hide_error_dialogs 1
adb logcat -c
n=0
cap() { n=$((n+1)); adb exec-out screencap -p > "captures/$(printf %02d $n)_$1.png"; }
tap() { # tap "texte ou description" [rang]
  adb shell uiautomator dump /sdcard/u.xml >/dev/null 2>&1; adb pull /sdcard/u.xml /tmp/u.xml >/dev/null 2>&1
  local xy=$(python3 - "$1" "${2:-0}" <<'PY'
import re,sys,html
s=open('/tmp/u.xml',encoding='utf8').read(); r=[]
for m in re.finditer(r'<node [^>]*>',s):
    t=html.unescape(m.group(0))
    a=re.search(r' text="([^"]*)"',t); d=re.search(r'content-desc="([^"]*)"',t); b=re.search(r'bounds="\[(-?\d+),(-?\d+)\]\[(-?\d+),(-?\d+)\]"',t)
    if b and sys.argv[1] in ((a and a.group(1)) or '',(d and d.group(1)) or ''):
        x=list(map(int,b.groups())); r.append(((x[0]+x[2])//2,(x[1]+x[3])//2))
print(*r[int(sys.argv[2])] if len(r)>int(sys.argv[2]) else '')
PY
)
  if [ -z "$xy" ]; then echo "INTROUVABLE : $1"; return 1; fi
  adb shell input tap $xy; sleep 1.2
}
retour() { adb shell input keyevent 4; sleep 1.5; }

adb shell am start -W -n $P/.MainActivity; sleep 4; cap accueil
tap "Analyser le stockage"; sleep 25; cap accueil_analyse
adb shell input swipe 540 1800 540 600 400; sleep 1; cap accueil_bas
tap "Fichiers"; sleep 2; cap fichiers
tap "Fiche" 6; sleep 3; cap fiche_generateur; retour
tap "Fiche" 0; sleep 3; cap fiche_1; retour
adb shell input swipe 540 1800 540 700 400; sleep 1; cap fichiers_bas
tap "Générateur de clés"; sleep 1; tap "Stockage"; sleep 1
tap "Fiche de ce dossier" || true
tap "Plus"; tap "Fiche de ce dossier"; sleep 3; cap fiche_racine; retour
tap "Android"; tap "media"; tap "com.whatsapp"; tap "WhatsApp"; tap "Databases"; sleep 1; cap whatsapp
tap "Fiche" 1; sleep 3; cap fiche_msgstore; retour
tap "Android"; tap "data"; sleep 1; cap android_data
tap "Nettoyer"; sleep 2; cap nettoyer
tap "Dossiers fantômes"; sleep 1; cap fantomes
tap "Dossiers vides"; sleep 1; cap vides
adb shell input swipe 540 1800 540 700 400; sleep 1; cap nettoyer_bas
tap "Nettoyer" 0; sleep 1; cap confirmer
tap "Nettoyer" -1; sleep 6; cap nettoye
tap "Fichiers"; sleep 1; tap "Stockage"; sleep 1; cap apres_nettoyage
tap "Corbeille"; sleep 1; cap corbeille
tap "Réglages"; sleep 1; cap reglages
tap "Selon l'heure"; sleep 1; cap icone
adb shell input swipe 540 1800 540 600 400; sleep 1; cap icone_bas; retour
tap "Fichiers"; sleep 1; tap "Afficher en grille"; sleep 2; cap grille; tap "Afficher en liste"; sleep 1
tap "Réglages"; sleep 1
tap "Sombre"; sleep 1; tap "Accueil"; sleep 1; cap accueil_sombre
tap "Fichiers"; sleep 1; cap fichiers_sombre
adb logcat -d -v brief AndroidRuntime:E *:S | tail -200 > captures/journal.txt
adb shell pidof $P >> captures/journal.txt
adb shell ls -la /sdcard/ >> captures/journal.txt
echo "--- fichiers de l'utilisateur après nettoyage (doivent rester) ---" >> captures/journal.txt
adb shell ls -R /sdcard/Documents/Projet >> captures/journal.txt 2>&1
adb shell ls -d /sdcard/Android /sdcard/Android/media >> captures/journal.txt 2>&1
true
