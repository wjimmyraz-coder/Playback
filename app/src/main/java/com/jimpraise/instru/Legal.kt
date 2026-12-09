package com.jimpraise.instru

/**
 * Pejy legal: Politique de confidentialité, Conditions d'utilisation, Mentions légales,
 * Licences et droits d'auteur. Adika amin'ny Malagasy / Français / English (tr()).
 * Mila hamarinina ny daty sy ny sehatra faharoa (droit applicable) alohan'ny famoahana.
 */
object Legal {
    const val CREATOR = "RAZANADRAIBE Solonirina Jimmy"
    const val UPDATED = "09/12/2026"
    const val APP = "Jim Praise Instru"
    const val ID = "com.jimpraise.instru"

    val sectionTitle get() = tr("Fampahalalana ara-dalàna", "Informations légales", "Legal information")
    val close get() = tr("Akatona", "Fermer", "Close")
    val updatedLabel get() = tr("Havaozina farany", "Dernière mise à jour", "Last updated")

    val privacyTitle get() = tr("Politique de confidentialité", "Politique de confidentialité", "Privacy policy")
    val termsTitle get() = tr("Fepetra fampiasana", "Conditions d'utilisation", "Terms of use")
    val noticeTitle get() = tr("Mentions légales", "Mentions légales", "Legal notice")
    val licensesTitle get() = tr("Loharano sy licences", "Sources et licences", "Sources and licenses")

    val privacy get() = tr(
        """
1. Fampahalalana
$APP dia application ho an'ny mpihira sy mpitendry. Voarakitra ao amin'ny findainao ny ankamaroan'ny angona.

2. Angona tehirizina ao amin'ny findainao ihany
• Ny playbacks (fichiers audio) nampidirinao.
• Ny favoris, setlists ary historique Baiboly.
• Ny réglages (audio, thème, fond, langue).
• Ny PIN (tehirizina amin'ny endrika hash miaraka amin'ny salt, tsy soratana mazava) sy ny paramètres fiarovana.
• Ny enregistrements Dictaphone, raha ampiasainao.
Tsy alefa any amin'ny serveur ireo, ary tsy zarainay amin'ny hafa.

3. Microphone sy enregistrements
Ny autorisation microphone dia angatahina rehefa hampiasa Dictaphone ihany. Ny feo voarakitra dia tehirizina ao amin'ny findainao ihany, tsy alefa mandeha ho azy, ary azonao fafana na aiza na aiza.

4. Fifandraisana amin'ny aterineto
Ilaina ny aterineto ho an'ny: Baiboly audio streaming, fandraisana notifications (Firebase Cloud Messaging, izay mampiasa identifiant technique an'ny appareil), ary fampiharana mise à jour. Tsy misy compte, tsy misy dokam-barotra, tsy misy fanaraha-maso ara-barotra.

5. Fanafahana sy fanesorana
Mamafa ny angona rehetra ianao amin'ny fanesorana ny application na amin'ny fanafoanana ny angona ao amin'ny réglages Android.

6. Ankizy
Tsy tanjona ho an'ny ankizy latsaky ny 13 taona ny application, ary tsy mangoraka angona manokana avy aminy izahay.

7. Fifandraisana
Raha misy fanontaniana momba ny angona: WhatsApp +261 34 20 646 36 ($CREATOR).
        """.trimIndent(),
        """
1. Présentation
$APP est une application destinée aux chanteurs et musiciens. L'essentiel des données reste sur votre téléphone.

2. Données conservées uniquement sur votre appareil
• Les playbacks (fichiers audio) que vous importez.
• Les favoris, setlists et historiques Bible.
• Les réglages (audio, thème, fond, langue).
• Le code PIN (stocké sous forme de hash avec salt, jamais en clair) et les paramètres de sécurité.
• Les enregistrements du Dictaphone, si vous l'utilisez.
Ces données ne sont pas envoyées à un serveur et ne sont partagées avec personne.

3. Microphone et enregistrements
L'autorisation du microphone n'est demandée que lorsque vous utilisez le Dictaphone. Les enregistrements sont conservés uniquement sur votre appareil, ne sont jamais envoyés automatiquement et peuvent être supprimés à tout moment.

4. Connexion Internet
Internet est utilisé pour : la lecture audio de la Bible en streaming, la réception de notifications (Firebase Cloud Messaging, qui utilise un identifiant technique de l'appareil) et les mises à jour. Il n'y a ni compte, ni publicité, ni suivi commercial.

5. Suppression
Vous supprimez toutes vos données en désinstallant l'application ou en effaçant ses données dans les réglages Android.

6. Enfants
L'application ne s'adresse pas aux enfants de moins de 13 ans et ne collecte pas sciemment de données les concernant.

7. Contact
Pour toute question sur vos données : WhatsApp +261 34 20 646 36 ($CREATOR).
        """.trimIndent(),
        """
1. Overview
$APP is an app for singers and musicians. Most data stays on your phone.

2. Data stored only on your device
• Playbacks (audio files) you import.
• Favorites, setlists and Bible history.
• Settings (audio, theme, background, language).
• Your PIN (stored as a salted hash, never in plain text) and security settings.
• Dictaphone recordings, if you use it.
This data is not sent to any server and is not shared with anyone.

3. Microphone and recordings
Microphone permission is requested only when you use the Dictaphone. Recordings stay on your device only, are never uploaded automatically, and can be deleted at any time.

4. Internet connection
Internet is used for: streaming Bible audio, receiving notifications (Firebase Cloud Messaging, which uses a technical device identifier) and updates. There is no account, no advertising and no commercial tracking.

5. Deletion
You delete all your data by uninstalling the app or clearing its data in Android settings.

6. Children
The app is not aimed at children under 13 and does not knowingly collect their data.

7. Contact
For any question about your data: WhatsApp +261 34 20 646 36 ($CREATOR).
        """.trimIndent()
    )

    val terms get() = tr(
        """
1. Fanekena
Rehefa mampiasa $APP ianao dia manaiky ireto fepetra ireto.

2. Fampiasana
Natao ho an'ny fampiasana manokana sy ny fiangonana ny application. Tsy azo atao ny mamerina mivarotra azy, ny manova ny code, na mampiasa azy amin'ny fomba tsy ara-dalàna.

3. Votoatinao
Ianao ihany no tompon'andraikitra amin'ny playbacks sy ny enregistrements ampidirinao. Tokony ho manana ny zo ilaina ianao hampiasana azy ireo (zon'ny mpamorona, mpamoaka).

4. Fahazoana
Omena araka ny misy ny application. Mikatsaka ho ara-dalàna sy mandeha tsara izahay, saingy tsy azo antoka fa tsy hisy diso na fiatoana mihitsy. Tsy tompon'andraikitra amin'ny fahavoazana tsy mivantana na fahaverezan'ny angona izay vokatry ny fampiasana azy, afa-tsy izay tsy azo hialana araka ny lalàna.

5. Fanovana
Mety ho hovana ireto fepetra ireto. Ny dikan-dalàna maneran-tany vaovao dia hita ao amin'ny À propos.

6. Lalàna
Fehezin'ny lalàna malagasy ireto fepetra ireto, raha tsy misy fepetra tsy azo ialana hafa araka ny firenenao.

7. Fifandraisana
WhatsApp +261 34 20 646 36.
        """.trimIndent(),
        """
1. Acceptation
En utilisant $APP, vous acceptez les présentes conditions.

2. Usage
L'application est destinée à un usage personnel et cultuel. Il est interdit de la revendre, de modifier son code ou de l'utiliser de façon illicite.

3. Votre contenu
Vous êtes seul responsable des playbacks et enregistrements que vous ajoutez. Vous devez disposer des droits nécessaires pour les utiliser (droits d'auteur, droits des producteurs).

4. Garantie
L'application est fournie « en l'état ». Nous cherchons à la maintenir fiable, sans garantir l'absence d'erreurs ou d'interruptions. Notre responsabilité ne peut être engagée pour des dommages indirects ou une perte de données résultant de son usage, sauf obligation légale contraire.

5. Modifications
Ces conditions peuvent évoluer. La version en vigueur est celle affichée dans « À propos ».

6. Droit applicable
Ces conditions sont régies par le droit malgache, sous réserve des dispositions impératives applicables dans votre pays de résidence.

7. Contact
WhatsApp +261 34 20 646 36.
        """.trimIndent(),
        """
1. Acceptance
By using $APP you agree to these terms.

2. Use
The app is intended for personal and church use. You may not resell it, modify its code or use it unlawfully.

3. Your content
You are solely responsible for the playbacks and recordings you add. You must hold the rights needed to use them (copyright, producers' rights).

4. Warranty
The app is provided "as is". We aim to keep it reliable but do not guarantee it is free of errors or interruptions. We are not liable for indirect damages or data loss resulting from its use, except where the law requires otherwise.

5. Changes
These terms may change. The version in force is the one shown in "About".

6. Governing law
These terms are governed by Malagasy law, subject to mandatory provisions applicable in your country of residence.

7. Contact
WhatsApp +261 34 20 646 36.
        """.trimIndent()
    )

    val notice get() = tr(
        """
Application: $APP
Identifiant: $ID
Mpamorona sy mpanorina: $CREATOR
Administrateur ofisialy: $CREATOR
Fifandraisana: WhatsApp +261 34 20 646 36
Hosting: tsy misy serveur manokana; mizara amin'ny Google Play sy GitHub Releases ny application.
Copyright © 2026 $CREATOR. Zo rehetra voatokana.
        """.trimIndent(),
        """
Application : $APP
Identifiant : $ID
Créateur et fondateur : $CREATOR
Administrateur officiel : $CREATOR
Contact : WhatsApp +261 34 20 646 36
Hébergement : aucun serveur propre ; l'application est distribuée via Google Play et GitHub Releases.
Copyright © 2026 $CREATOR. Tous droits réservés.
        """.trimIndent(),
        """
Application: $APP
Identifier: $ID
Creator and founder: $CREATOR
Official administrator: $CREATOR
Contact: WhatsApp +261 34 20 646 36
Hosting: no dedicated server; the app is distributed via Google Play and GitHub Releases.
Copyright © 2026 $CREATOR. All rights reserved.
        """.trimIndent()
    )

    val licenses get() = tr(
        """
Copyright © 2026 $CREATOR. Ny kaody sy ny endrika $APP dia an'i $CREATOR.

Baiboly
• Lahatsoratra: Baiboly Malagasy 1865, Louis Segond, David Martin 1744, King James Version, World English Bible (domaine public).
• Audio Frantsay sy Anglisy: WordProject, https://www.wordproject.org/ ; streaming: wordfree.net
• Audio Malagasy: nybaiboly.net

Fihirana FFPM
• Loharano: rakitra original FFPM.
• FF 17 (Ho avy ny maraina): fihirana.org

Open source (Apache 2.0)
AndroidX, Jetpack Compose, Material 3, Media3 (ExoPlayer), Google Guava. Firebase Cloud Messaging: fepetra Google/Firebase.

Ny audio, lahatsoratra Baiboly ary hira dia an'ny tompony avy. Ny marika sy logo hafa (ohatra WhatsApp) dia an'ny tompony avy.
        """.trimIndent(),
        """
Copyright © 2026 $CREATOR. Le code et la conception de $APP appartiennent à $CREATOR.

Bible
• Textes : Baiboly Malagasy 1865, Louis Segond, David Martin 1744, King James Version, World English Bible (domaine public).
• Audio français et anglais : WordProject, https://www.wordproject.org/ ; streaming : wordfree.net
• Audio malgache : nybaiboly.net

Hymnes FFPM
• Source : fichier d'origine FFPM.
• FF 17 (Ho avy ny maraina) : fihirana.org

Open source (Apache 2.0)
AndroidX, Jetpack Compose, Material 3, Media3 (ExoPlayer), Google Guava. Firebase Cloud Messaging : conditions Google/Firebase.

Les audios, textes bibliques et chants appartiennent à leurs ayants droit. Les autres marques et logos (par exemple WhatsApp) appartiennent à leurs propriétaires respectifs.
        """.trimIndent(),
        """
Copyright © 2026 $CREATOR. The code and design of $APP belong to $CREATOR.

Bible
• Texts: Baiboly Malagasy 1865, Louis Segond, David Martin 1744, King James Version, World English Bible (public domain).
• French and English audio: WordProject, https://www.wordproject.org/ ; streaming: wordfree.net
• Malagasy audio: nybaiboly.net

FFPM Hymns
• Source: original FFPM file.
• FF 17 (Ho avy ny maraina): fihirana.org

Open source (Apache 2.0)
AndroidX, Jetpack Compose, Material 3, Media3 (ExoPlayer), Google Guava. Firebase Cloud Messaging: Google/Firebase terms.

Audio, Bible texts and hymns belong to their respective rights holders. Other trademarks and logos (for example WhatsApp) belong to their respective owners.
        """.trimIndent()
    )
}
