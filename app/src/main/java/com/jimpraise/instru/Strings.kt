package com.jimpraise.instru

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/** Fiteny azon'ny mpampiasa isafidianana. Malagasy no par défaut. */
enum class Lang(val code: String, val flag: String, val nativeName: String) {
    MG("mg", "🇲🇬", "Malagasy"),
    FR("fr", "🇫🇷", "Français"),
    EN("en", "🇬🇧", "English");

    val display: String get() = "$flag  $nativeName"

    companion object {
        fun from(code: String?): Lang = values().firstOrNull { it.code == code } ?: MG
    }
}

/**
 * Langue ankehitriny. Satria state Compose izy, ny composable rehetra izay mamaky `tr(...)`
 * dia miova avy hatrany rehefa miova ny langue (tsy mila redémarrage).
 */
object I18n {
    var lang by mutableStateOf(Lang.MG)
}

fun tr(mg: String, fr: String, en: String): String = when (I18n.lang) {
    Lang.MG -> mg
    Lang.FR -> fr
    Lang.EN -> en
}

/** Andian-teny rehetra an'ny application (mg / fr / en). Ny anaran'ny hira sy ny mpamorona dia tsy adika. */
object T {
    // ---------- Navigation ----------
    val navHome get() = tr("Fandraisana", "Accueil", "Home")
    val navLibrary get() = tr("Bibliotheka", "Bibliothèque", "Library")
    val navPlayer get() = tr("Mpilalao", "Lecteur", "Player")
    val navFavorites get() = tr("Tiana", "Favoris", "Favorites")
    val navSettings get() = tr("Fanitsiana", "Réglages", "Settings")
    val about get() = tr("Momba ny application", "À propos", "About")
    val setlists get() = tr("Setlists", "Setlists", "Setlists")

    // ---------- Accueil ----------
    val welcomeTitle get() = tr(
        "Tongasoa eto amin'ny Jim Praise Instru !",
        "Bienvenue sur Jim Praise Instru !",
        "Welcome to Jim Praise Instru!"
    )
    val welcomeSub get() = tr(
        "Miderà an'Andriamanitra amin'ny mozika.",
        "Louons Dieu à travers la musique.",
        "Let's praise God through music."
    )
    val continueTitle get() = tr("Hanohy ny farany", "Reprendre le dernier playback", "Continue where you left off")
    val resume get() = tr("Hanohy", "Reprendre", "Resume")
    val nowPlayingShort get() = tr("Eo am-pihainoana", "En lecture", "Playing")
    val recentTitle get() = tr("Henoina vao haingana", "Dernières écoutes", "Recently played")
    val recentEmpty get() = tr("Mbola tsy nisy henoina.", "Aucune écoute récente.", "Nothing played yet.")
    fun playbacks(n: Int) = tr("$n playback", "$n playback" + if (n > 1) "s" else "", "$n playback" + if (n > 1) "s" else "")
    fun setlistCount(n: Int) = tr("$n setlist", "$n setlist" + if (n > 1) "s" else "", "$n setlist" + if (n > 1) "s" else "")

    // ---------- Catégories / bibliothèque ----------
    val catComplets get() = tr("Playbacks complets", "Playbacks complets", "Full playbacks")
    val catConcert get() = tr("Playbacks concert", "Playbacks concert", "Concert playbacks")
    val subComplets get() = tr("Ny playbacks feno rehetra", "Tous les playbacks complets", "All your full playbacks")
    val subConcert get() = tr(
        "Ny playbacks voafantina ho an'ny concert",
        "Les playbacks sélectionnés pour le concert",
        "Playbacks selected for concerts"
    )
    val notSet get() = tr("Tsy voafaritra", "Non défini", "Not set")
    val major get() = tr("majeur", "majeur", "major")
    val minor get() = tr("mineur", "mineur", "minor")
    val analyzing get() = tr("Mandinika…", "Analyse en cours…", "Analyzing…")
    fun drawerCount(n: Int) = tr("$n audio ao anaty app", "$n audio dans l'application", "$n audio files in the app")
    val quickSettings get() = tr("Fanitsiana haingana", "Réglages rapides", "Quick settings")
    val fingerprintShort get() = tr("Rantsan-tanana", "Empreinte digitale", "Fingerprint")
    val blockShots get() = tr("Hanakana ny capture d'écran", "Bloquer les captures d'écran", "Block screenshots")
    val blockShotsShort get() = tr("Hanakana ny capture d'écran", "Bloquer captures d'écran", "Block screenshots")
    val theme get() = tr("Thème", "Thème", "Theme")
    val lockNow get() = tr("Hanidy ankehitriny", "Verrouiller maintenant", "Lock now")
    val back get() = tr("Hiverina", "Retour", "Back")
    val menu get() = tr("Menio", "Menu", "Menu")
    val addAudio get() = tr("Hampiditra MP3 / WAV", "Ajouter MP3 / WAV", "Add MP3 / WAV")
    val search get() = tr("Karohy", "Rechercher", "Search")
    val sort get() = tr("Alahatra", "Trier", "Sort")
    val sortAdded get() = tr("Filaharan'ny fampidirana", "Ordre d'ajout", "Order added")
    val sortAlpha get() = tr("Abidy (A → Z)", "Alphabétique (A → Z)", "Alphabetical (A → Z)")
    val sortDate get() = tr("Daty (vaovao aloha)", "Date (récents d'abord)", "Date (newest first)")
    val concertMode get() = tr("Mode Concert", "Mode Concert", "Concert mode")
    val selectAll get() = tr("Hofidina rehetra", "Tout sélectionner", "Select all")
    fun selectedCount(n: Int) = tr("$n voafantina", "$n sélectionné" + if (n > 1) "s" else "", "$n selected")
    val copyToConcert get() = tr(
        "Kopiao any amin'ny Playbacks concert",
        "Copier vers Playbacks concert",
        "Copy to Concert playbacks"
    )
    val noFavorites get() = tr("Mbola tsy misy favori.", "Aucun favori pour l'instant.", "No favorites yet.")
    val noResults get() = tr("Tsy misy valiny.", "Aucun résultat.", "No results.")
    fun emptyCategory(cat: String) = tr(
        "Mbola tsy misy audio ao amin'ny $cat.\nTsindrio ny « Hampiditra MP3 / WAV » hampidirana azy.",
        "Aucun audio dans $cat.\nAppuyez sur « Ajouter MP3 / WAV » pour en importer.",
        "No audio in $cat.\nTap “Add MP3 / WAV” to import some."
    )
    val rename get() = tr("Hanova anarana", "Renommer", "Rename")
    val delete get() = tr("Fafao", "Supprimer", "Delete")
    val deleteAudioTitle get() = tr("Hamafa ity audio ity?", "Supprimer cet audio ?", "Delete this audio?")
    val cancel get() = tr("Aoka ihany", "Annuler", "Cancel")
    val close get() = tr("Hidina", "Fermer", "Close")
    val ok get() = "OK"
    val more get() = tr("Hafa", "Plus", "More")
    val favorite get() = tr("Tiana", "Favori", "Favorite")
    val previous get() = tr("Teo aloha", "Précédent", "Previous")
    val next get() = tr("Manaraka", "Suivant", "Next")
    val play get() = tr("Alefaso", "Lecture", "Play")

    // ---------- Messages (snackbar) ----------
    val playerUnavailable get() = tr("Tsy azo ampiasaina ny lecteur", "Lecteur indisponible", "Player unavailable")
    val playerNotReady get() = tr("Tsy vonona ny lecteur", "Lecteur pas prêt", "Player not ready")
    fun imported(n: Int) = tr(
        "$n audio nampidirina",
        "$n audio importé" + (if (n > 1) "s" else ""),
        "$n audio file" + (if (n > 1) "s" else "") + " imported"
    )
    fun importedPartial(a: Int, b: Int) = tr(
        "$a/$b nampidirina (MP3 sy WAV ihany)",
        "$a/$b importés (MP3 et WAV uniquement)",
        "$a/$b imported (MP3 and WAV only)"
    )
    fun allDup(n: Int) = tr(
        "Efa ao amin'ny Playbacks concert rehetra ($n doublon)",
        "Déjà tous dans Playbacks concert ($n doublon" + (if (n > 1) "s" else "") + ")",
        "Already all in Concert playbacks ($n duplicate" + (if (n > 1) "s" else "") + ")"
    )
    fun copiedWithDup(a: Int, d: Int) = tr(
        "$a nakopia · $d efa ao (doublon tsy nampidirina)",
        "$a copié" + (if (a > 1) "s" else "") + " · $d déjà présent" + (if (d > 1) "s" else "") + " (doublon ignoré)",
        "$a copied · $d already there (duplicates skipped)"
    )
    fun copied(a: Int) = tr(
        "$a nakopia tany amin'ny Playbacks concert",
        "$a copié" + (if (a > 1) "s" else "") + " vers Playbacks concert",
        "$a copied to Concert playbacks"
    )
    val setPointAFirst get() = tr("Alaharo aloha ny point A", "Définissez d'abord le point A", "Set point A first")
    val sleepDone get() = tr(
        "Vita ny minuteur: nijanona ny lecture",
        "Minuteur terminé : lecture arrêtée",
        "Timer finished: playback stopped"
    )
    fun lockWait(sec: Long) = tr("Miandrasa $sec segondra", "Patientez $sec secondes", "Wait $sec seconds")
    val lockedOut get() = tr(
        "Diso indrindra. Miandrasa 30 segondra.",
        "Trop d'erreurs. Patientez 30 secondes.",
        "Too many attempts. Wait 30 seconds."
    )
    fun pinWrong(left: Int) = tr(
        "PIN diso ($left fanandramana sisa)",
        "PIN incorrect ($left essai" + (if (left > 1) "s" else "") + " restant" + (if (left > 1) "s" else "") + ")",
        "Wrong PIN ($left attempt" + (if (left > 1) "s" else "") + " left)"
    )
    val pinChanged get() = tr("PIN novaina", "PIN modifié", "PIN changed")

    // ---------- Fanitsiana / Réglages ----------
    val secSecurity get() = tr("Fiarovana", "Sécurité", "Security")
    val changePin get() = tr("Hanova ny code PIN", "Changer le code PIN", "Change PIN code")
    fun changePinSub(n: Int) = tr("Ovay ny PIN $n isa", "Modifier le PIN à $n chiffres", "Change the $n-digit PIN")
    val fingerprintSubOn get() = tr(
        "Hanokatra amin'ny rantsan-tanana",
        "Déverrouiller avec l'empreinte digitale",
        "Unlock with fingerprint"
    )
    val fingerprintSubOff get() = tr(
        "Tsy misy sensor na tsy voasoratra ao amin'ny finday",
        "Aucun capteur, ou aucune empreinte enregistrée sur le téléphone",
        "No sensor, or no fingerprint enrolled on this phone"
    )
    val lockDelay get() = tr("Fotoana alohan'ny hanidiana", "Délai de verrouillage", "Lock delay")
    fun lockDelaySub(v: String) = tr("Mihidy: $v", "Verrouillage : $v", "Locks: $v")
    val delayNow get() = tr("Avy hatrany", "Immédiatement", "Immediately")
    val delay30 get() = tr("30 segondra", "30 secondes", "30 seconds")
    val delay60 get() = tr("1 minitra", "1 minute", "1 minute")
    val delay300 get() = tr("5 minitra", "5 minutes", "5 minutes")
    val blockShotsSub get() = tr(
        "Manafina ny app ao amin'ny recents",
        "Masque l'app dans les applications récentes",
        "Hides the app in recent apps"
    )
    val secThemes get() = tr("Thème sy endrika", "Thèmes et apparence", "Themes and appearance")
    val modeTitle get() = tr("Mode (thème « Défaut »)", "Mode (thème « Défaut »)", "Mode (“Default” theme)")
    val modeSystem get() = tr("Rafitra", "Système", "System")
    val modeLight get() = tr("Mazava", "Clair", "Light")
    val modeDark get() = tr("Maizina", "Sombre", "Dark")
    val secPlayback get() = tr("Fihainoana", "Lecture", "Playback")
    val countdown get() = tr("Fanisana mihemotra", "Compte à rebours", "Countdown")
    val off get() = tr("Tsy mandeha", "Désactivé", "Off")
    fun seconds(n: Int) = tr("$n segondra", "$n seconde" + if (n > 1) "s" else "", "$n second" + if (n > 1) "s" else "")
    val fadeIn get() = tr("Fade In", "Fondu d'entrée", "Fade In")
    val fadeOut get() = tr("Fade Out", "Fondu de sortie", "Fade Out")
    val autoPlayComplets get() = tr(
        "Fihainoana ho azy · Playbacks complets",
        "Lecture automatique · Playbacks complets",
        "Auto-play · Full playbacks"
    )
    val autoPlayConcert get() = tr(
        "Fihainoana ho azy · Playbacks concert",
        "Lecture automatique · Playbacks concert",
        "Auto-play · Concert playbacks"
    )
    val autoNextPlays get() = tr(
        "Mandeha ho azy ny manaraka",
        "Le suivant démarre automatiquement",
        "Next track plays automatically"
    )
    val autoStop get() = tr("Mijanona ho azy", "Arrêt automatique", "Automatic stop")
    val autoStopDefault get() = tr("Mijanona ho azy (par défaut)", "Arrêt automatique (par défaut)", "Automatic stop (default)")
    val autoPlay get() = tr("Fihainoana ho azy", "Lecture automatique", "Auto-play")
    val autoWaitsPlay get() = tr(
        "Miandry ny Play aorian'ny hira tsirairay",
        "Attend Play après chaque morceau",
        "Waits for Play after each track"
    )
    val secStorage get() = tr("Fitahiry", "Stockage", "Storage")
    val storedAudio get() = tr("Audio voatahiry", "Audio enregistrés", "Stored audio")
    fun storedSub(n: Int, mb: String) = tr("$n rakitra · $mb Mo", "$n fichier(s) · $mb Mo", "$n file(s) · $mb MB")
    val wipeTitle get() = tr("Hamafa ny bibliothèque rehetra", "Supprimer toute la bibliothèque", "Delete the whole library")
    val wipeSub get() = tr(
        "Fafana tanteraka ny audio rehetra",
        "Tous les audio seront supprimés définitivement",
        "All audio will be permanently deleted"
    )
    val wipeDialogTitle get() = tr("Hamafa ny zava-drehetra?", "Tout supprimer ?", "Delete everything?")
    fun wipeDialogText(n: Int) = tr(
        "Ho fafana ny audio $n rehetra ao anatin'ny app. Tsy azo averina izany.",
        "Les $n audio de l'application seront supprimés. Cette action est irréversible.",
        "All $n audio files in the app will be deleted. This cannot be undone."
    )
    val deleteAll get() = tr("Fafao rehetra", "Tout supprimer", "Delete all")
    val changePinTitle get() = tr("Hanova ny PIN", "Changer le PIN", "Change PIN")
    val pinCurrent get() = tr("PIN ankehitriny", "PIN actuel", "Current PIN")
    val pinNew get() = tr("PIN vaovao", "Nouveau PIN", "New PIN")
    val pinRepeat get() = tr("Avereno ny PIN vaovao", "Confirmer le nouveau PIN", "Repeat the new PIN")
    fun pinLenErr(n: Int) = tr("Ny PIN vaovao dia $n isa", "Le nouveau PIN doit avoir $n chiffres", "The new PIN must be $n digits")
    val pinMismatch get() = tr("Tsy mitovy ny PIN vaovao roa", "Les deux PIN ne correspondent pas", "The two PINs don't match")
    val pinCurrentWrong get() = tr("PIN ankehitriny diso", "PIN actuel incorrect", "Current PIN is wrong")

    // ---------- Langue ----------
    val secLanguage get() = tr("Fiteny", "Langue", "Language")
    val language get() = tr("Fiteny", "Langue", "Language")
    val languageSub get() = tr(
        "Miova avy hatrany ny application manontolo",
        "L'application change immédiatement",
        "The whole app changes immediately"
    )

    // ---------- Thème ----------
    val skinDefault get() = tr("Défaut", "Défaut", "Default")
    val skinCustom get() = tr("Personnalisé", "Personnalisé", "Custom")
    val themeHint get() = tr(
        "Safidio ny thème. Miova miaraka amin'izany ny application manontolo, ary voatahiry ho azy.",
        "Choisissez un thème. Toute l'application change et le choix est enregistré automatiquement.",
        "Pick a theme. The whole app changes and your choice is saved automatically."
    )
    val customTitle get() = tr("Thème personnalisé", "Thème personnalisé", "Custom theme")
    val livePreview get() = tr("Topi-maso mivantana", "Aperçu en temps réel", "Live preview")
    val button get() = tr("Bokotra", "Bouton", "Button")
    val outline get() = tr("Sisiny", "Contour", "Outline")
    val textSample get() = tr("Soratra", "Texte", "Text")
    val palette get() = tr("Palette", "Palette", "Palette")
    val resetColors get() = tr("Averina ny loko", "Réinitialiser les couleurs", "Reset colors")
    val targets get() = listOf(
        tr("Fototra", "Fond", "Background"),
        tr("Bokotra", "Boutons", "Buttons"),
        tr("Sisiny", "Bordures", "Borders"),
        tr("Sary", "Icônes", "Icons"),
        tr("Soratra", "Texte", "Text")
    )

    // ---------- À propos ----------
    val aboutVersion get() = tr("Version", "Version", "Version")
    val aboutCreator get() = tr("Mpamorona sy mpanorina", "Créateur et fondateur", "Creator and founder")
    val aboutDescription get() = tr(
        "Application mozika kristiana natokana ho an'ny fiderana sy ny fiankohofana amin'Andriamanitra.",
        "Application musicale chrétienne dédiée à la louange et à l'adoration de Dieu.",
        "Christian music application dedicated to praising and worshipping God."
    )
    val aboutRights get() = tr("Zo rehetra voatokana.", "Tous droits réservés.", "All rights reserved.")
    val aboutFeaturesTitle get() = tr("Fitaovana ho an'ny mpihira sy mpitendry:", "Outils pour chanteurs et musiciens :", "Tools for singers and musicians:")
    val aboutF1 get() = tr(
        "• Hafainganana 0.5× – 1.5× tsy manova ny feo",
        "• Vitesse 0,5× – 1,5× sans changer la hauteur",
        "• Speed 0.5× – 1.5× without changing pitch"
    )
    val aboutF2 get() = tr(
        "• Tonalité ±12 demi-tons (hanamora ny feo amin'ny mpihira)",
        "• Tonalité ±12 demi-tons (pour adapter la voix du chanteur)",
        "• Key ±12 semitones (to suit the singer's voice)"
    )
    val aboutF3 get() = tr(
        "• Boucle A–B hiverenana amin'ny ampahany iray",
        "• Boucle A–B pour répéter un passage",
        "• A–B loop to repeat a section"
    )
    val aboutF4 get() = tr("• Minuteur ho an'ny torimaso", "• Minuteur de sommeil", "• Sleep timer")
    val aboutF5 get() = tr(
        "• Favoris, fikarohana, fanovana anarana",
        "• Favoris, recherche, renommage",
        "• Favorites, search, renaming"
    )
    val aboutF6 get() = tr(
        "• Mitohy mihaino rehefa mihidy ny écran (notification)",
        "• Lecture en arrière-plan, écran éteint (notification)",
        "• Keeps playing with the screen off (notification)"
    )

    // ---------- Lecteur ----------
    val playerEmptyTitle get() = tr("Tsy misy playback mandeha", "Aucun playback en cours", "Nothing is playing")
    val playerEmptySub get() = tr(
        "Mifidiana hira ao amin'ny Bibliotheka na ny Setlists.",
        "Choisissez un morceau dans la Bibliothèque ou une Setlist.",
        "Pick a track from the Library or a Setlist."
    )
    val nowPlaying get() = tr("Eo am-pihainoana", "Lecture en cours", "Now playing")
    val keyLabel get() = tr("TONALITÉ", "TONALITÉ", "KEY")
    fun original(v: String) = tr("Voalohany: $v", "Original : $v", "Original: $v")
    val bpmUnit get() = tr("kapoka/min", "battements/min", "beats/min")
    val edit get() = tr("Hanova", "Modifier", "Edit")
    val reanalyze get() = tr("Hanadihady indray", "Réanalyser", "Re-analyze")
    val manuallyEdited get() = tr("Novaina tanana", "Modifié manuellement", "Edited manually")
    val shuffle get() = tr("Kisendrasendra", "Aléatoire", "Shuffle")
    val repeat get() = tr("Averina", "Répéter", "Repeat")
    val toolsTitle get() = tr("Fitaovana instrumental", "Outils instrumentaux", "Instrumental tools")
    val speed get() = tr("Hafainganana", "Vitesse", "Speed")
    val reset get() = tr("Reset", "Réinit.", "Reset")
    val keyTitle get() = tr("Tonalité", "Tonalité", "Key")
    val decrease get() = tr("Hampihenana", "Moins", "Decrease")
    val increase get() = tr("Hampitombo", "Plus", "Increase")
    val loopAB get() = tr("Boucle A–B", "Boucle A–B", "A–B loop")
    val pointA get() = "Point A"
    val pointB get() = "Point B"
    val clearLoop get() = tr("Fafao ny boucle", "Effacer la boucle", "Clear loop")
    val tapHint get() = tr(
        "Tsindrio araka ny rythme (3 farafahakeliny)",
        "Tapez en rythme (3 minimum)",
        "Tap to the beat (at least 3)"
    )
    val apply get() = tr("Ampiharo", "Appliquer", "Apply")
    val sleepTimer get() = tr("Minuteur ho an'ny torimaso", "Minuteur de sommeil", "Sleep timer")
    fun sleepTimerOn(t: String) = tr("Minuteur : $t", "Minuteur : $t", "Timer: $t")
    fun minutes(n: Int) = tr("$n minitra", "$n minutes", "$n minutes")
    val turnOff get() = tr("Ajanony", "Désactiver", "Turn off")
    val keyAndBpm get() = tr("Tonalité sy BPM", "Tonalité et BPM", "Key and BPM")

    // ---------- Concert ----------
    val concertTitle get() = tr("MODE CONCERT", "MODE CONCERT", "CONCERT MODE")
    val unlockHold get() = tr("Hanokatra (tazony)", "Déverrouiller (maintenir)", "Unlock (hold)")
    val lock get() = tr("Hanidy", "Verrouiller", "Lock")
    val lockedHint get() = tr(
        "Voasarona ny boutons. Tazony ny 🔒 hanokatra.",
        "Boutons verrouillés. Maintenez 🔒 pour déverrouiller.",
        "Buttons locked. Hold 🔒 to unlock."
    )
    fun nextUp(t: String) = tr("Manaraka: $t", "Suivant : $t", "Next: $t")
    val keyNotSet get() = tr("Tonalité: tsy voafaritra", "Tonalité : non définie", "Key: not set")
    val bpmNotSet get() = tr("BPM: tsy voafaritra", "BPM : non défini", "BPM: not set")

    // ---------- Setlists ----------
    val setlistNew get() = tr("Setlist vaovao", "Nouvelle setlist", "New setlist")
    val setlistName get() = tr("Anaran'ny setlist", "Nom de la setlist", "Setlist name")
    val setlistRenameTitle get() = tr("Hanova ny anaran'ny setlist", "Renommer la setlist", "Rename setlist")
    val setlistDeleteTitle get() = tr("Hamafa ity setlist ity?", "Supprimer cette setlist ?", "Delete this setlist?")
    val setlistDeleteNote get() = tr(
        "Ny lisitra ihany no fafana, tsy ny playbacks.",
        "Seule la liste est supprimée, pas les playbacks.",
        "Only the list is deleted, not the playbacks."
    )
    val setlistEmpty get() = tr(
        "Mbola tsy misy setlist. Manaova iray hanaovana lisitry ny hira ho an'ny fotoana iray.",
        "Aucune setlist pour l'instant. Créez-en une pour préparer l'ordre de vos morceaux.",
        "No setlists yet. Create one to prepare the order of your tracks."
    )
    val setlistNoTracks get() = tr(
        "Mbola tsy misy hira ao amin'ity setlist ity.",
        "Cette setlist est vide.",
        "This setlist is empty."
    )
    val setlistAddTracks get() = tr("Hanampy hira", "Ajouter des playbacks", "Add playbacks")
    val setlistPlay get() = tr("Alefaso", "Lire", "Play")
    val setlistRemove get() = tr("Esory", "Retirer", "Remove")
    val create get() = tr("Hamorona", "Créer", "Create")
    val save get() = tr("Tehirizo", "Enregistrer", "Save")
    val noAudioYet get() = tr("Mbola tsy misy audio ao amin'ny bibliotheka.", "Aucun audio dans la bibliothèque.", "No audio in the library yet.")

    // ---------- Notifications ----------
    val notifications get() = tr("Fampandrenesana", "Notifications", "Notifications")
    val notifReceive get() = tr("Handray fampandrenesana", "Recevoir les notifications", "Receive notifications")
    val notifConsentInfo get() = tr(
        "Mba hahazoana vaovao momba ny mise à jour sy hafatra manan-danja avy amin'ny administrateur. Tsy mila compte, ary tsy misy data manokana alefa any amin'ny serveur.",
        "Pour recevoir les annonces de mise à jour et les messages importants de l'administrateur. Aucun compte requis, aucune donnée personnelle envoyée.",
        "To receive update announcements and important messages from the administrator. No account needed, no personal data sent."
    )
    val notifNeedInternet get() = tr("Mila connexion internet ny fandraisana hafatra vaovao.", "Une connexion internet est nécessaire pour recevoir de nouveaux messages.", "An internet connection is needed to receive new messages.")
    val notifEmpty get() = tr("Mbola tsy misy hafatra.", "Aucun message pour le moment.", "No messages yet.")
    val notifMarkAll get() = tr("Hamaky rehetra", "Tout marquer comme lu", "Mark all as read")
    val notifClear get() = tr("Hamafa ny tantara", "Vider l'historique", "Clear history")
    val notifClearTitle get() = tr("Hamafa ny tantaran'ny hafatra?", "Vider l'historique des messages ?", "Clear message history?")
    val notifOpenLink get() = tr("Sokafy ny rohy", "Ouvrir le lien", "Open link")
    val notifOpenLinkTitle get() = tr("Hanokatra rohy ivelan'ny application?", "Ouvrir un lien externe ?", "Open an external link?")
    val notifUnread get() = tr("tsy voavaky", "non lus", "unread")
    val notifTypeUpdate get() = tr("Mise à jour", "Mise à jour", "Update")
    val notifTypeImportant get() = tr("Manan-danja", "Important", "Important")
    val notifTypeNews get() = tr("Vaovao", "Nouveautés", "News")
    val notifTypeAdmin get() = tr("Administrateur", "Administrateur", "Administrator")
    val aboutAdmin get() = tr("Administrateur ofisialy", "Administrateur officiel", "Official administrator")
    val aboutApp get() = tr("Application", "Application", "Application")

    // ---------- Baiboly / Fihirana ----------
    val navBible get() = tr("Baiboly", "Bible", "Bible")
    val navHymns get() = tr("Fihirana FFPM", "Cantiques FFPM", "FFPM Hymns")
    val navHymnsShort get() = tr("Fihirana", "Cantiques", "Hymns")
    val tileBibleSub get() = tr("Boky 66 · offline", "66 livres · hors ligne", "66 books · offline")
    val tileHymnsSub get() = tr("Tononkira · offline", "Paroles · hors ligne", "Lyrics · offline")
    val bibleOld get() = tr("Testamenta Taloha", "Ancien Testament", "Old Testament")
    val bibleNew get() = tr("Testamenta Vaovao", "Nouveau Testament", "New Testament")
    val bibleSearchHint get() = tr(
        "Karohy teny na andininy (oh: Jaona 3:16)",
        "Rechercher un mot ou un verset (ex. Jean 3:16)",
        "Search a word or verse (e.g. John 3:16)"
    )
    val bibleContinue get() = tr("Hanohy ny novakiana farany", "Reprendre la dernière lecture", "Continue reading")
    val bibleMarks get() = tr("Andininy tiana", "Versets favoris", "Favorite verses")
    val bibleNoMarks get() = tr(
        "Mbola tsy misy andininy tiana. Tsindrio ny andininy iray, dia safidio ny kintana.",
        "Aucun verset favori. Touchez un verset, puis l'étoile.",
        "No favorite verses yet. Tap a verse, then the star."
    )
    val bibleNoResults get() = tr("Tsy nahita valiny.", "Aucun résultat.", "No results.")
    val bibleSearching get() = tr("Mikaroka...", "Recherche...", "Searching...")
    fun bibleResults(n: Int) = tr("$n valiny", "$n résultat(s)", "$n result(s)")
    val bibleChapter get() = tr("Toko", "Chapitre", "Chapter")
    val bibleOpenRef get() = tr("Hanokatra", "Ouvrir", "Open")
    val bibleCopy get() = tr("Adika", "Copier", "Copy")
    val bibleShare get() = tr("Zarao", "Partager", "Share")
    val bibleFav get() = tr("Tiana", "Favori", "Favorite")
    val bibleCopied get() = tr("Voadika", "Copié", "Copied")
    val bibleLoadError get() = tr("Tsy afaka namaky ity boky ity.", "Impossible de lire ce livre.", "Cannot read this book.")
    val textSmaller get() = tr("Hamaly ny soratra", "Réduire le texte", "Smaller text")
    val textBigger get() = tr("Hanatsara ny soratra", "Agrandir le texte", "Bigger text")
    val hymnSearchHint get() = tr("Karohy laharana na lohateny", "Rechercher numéro ou titre", "Search number or title")
    val hymnAll get() = tr("Rehetra", "Tous", "All")
    val hymnFavs get() = tr("Tiana", "Favoris", "Favorites")
    val hymnChorus get() = tr("Fiverenana", "Refrain", "Chorus")
    val hymnWord get() = tr("Hira", "Cantique", "Hymn")
    val hymnEmpty get() = tr("Tsy misy hira.", "Aucun cantique.", "No hymns.")
    val hymnSampleNotice get() = tr(
        "Santionany ihany ireto hira ireto. Miandry ny rakitra FFPM ofisialy sy ny alalana.",
        "Ces cantiques ne sont que des exemples. En attente du fichier FFPM officiel et de l'autorisation.",
        "These hymns are samples only. Waiting for the official FFPM file and permission."
    )
    val hymnDownload get() = tr("Alaivo (offline)", "Télécharger (hors ligne)", "Download (offline)")
    val hymnDownloading get() = tr("Mandray...", "Téléchargement...", "Downloading...")
    val hymnDownloadAll get() = tr("Alaivo daholo", "Tout télécharger", "Download all")
    val hymnCancel get() = tr("Atsaharo", "Annuler", "Cancel")
    val hymnPlay get() = tr("Henoy", "Écouter", "Play")
    val hymnStop get() = tr("Ajanony", "Arrêter", "Stop")
    val hymnDeleteAudio get() = tr("Fafao ny audio", "Supprimer l'audio", "Delete audio")
    val hymnDownloadFail get() = tr("Tsy vita ny fakana. Hamarino ny internet.", "Échec du téléchargement. Vérifiez la connexion.", "Download failed. Check your connection.")
    val hymnAudioError get() = tr("Tsy afaka namaky ny audio.", "Impossible de lire l'audio.", "Cannot play the audio.")
    fun hymnAudioStatus(have: Int, total: Int) = tr("Audio: $have/$total voaray", "Audio : $have/$total téléchargés", "Audio: $have/$total downloaded")
    fun hymnDownloadingN(i: Int, n: Int) = tr("Mandray $i/$n...", "Téléchargement $i/$n...", "Downloading $i/$n...")
    fun hymnDownloadedN(ok: Int, n: Int) = tr("Voaray $ok/$n", "$ok/$n téléchargés", "$ok/$n downloaded")
    val hymnImport get() = tr("Hampiditra rakitra FFPM (JSON)", "Importer un fichier FFPM (JSON)", "Import FFPM file (JSON)")
    fun hymnImported(n: Int) = tr("Voampiditra ny hira $n", "$n cantiques importés", "$n hymns imported")
    val hymnImportError get() = tr("Tsy mety ny rakitra.", "Fichier invalide.", "Invalid file.")
}
