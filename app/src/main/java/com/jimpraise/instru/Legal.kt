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
    val licensesTitle get() = tr("Licences sy zon'ny mpamorona", "Licences et droits d'auteur", "Licenses and copyright")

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
Ny kaody sy ny endrika $APP dia zon'i $CREATOR (© 2026).

Fitaovana open source ampiasaina (licence Apache 2.0):
• AndroidX, Jetpack Compose, Material 3
• AndroidX Media3 (ExoPlayer, MediaSession)
• Google Guava
• Firebase Cloud Messaging (fepetra Google/Firebase)

Audio Baiboly – Frantsay sy Anglisy

Ny rakitsoratra audio ny Baiboly Louis Segond sy ny King James Version dia omen'i WordProject.

Nahazo valiny tsara tamin'ny fangatahana fahazoan-dalana izahay tamin'ny mailaka tamin'ny 9 desambra 2026, raha toa ka arahina ny fepetra fampiasana an'i WordProject.

Loharano ofisialy: https://www.wordproject.org/

An'ny tompony avy ny zo rehetra.

Mbola andrasana ny fanamarinana fanampiny momba ny streaming mivantana sy ny fampidinana hampiasaina tsy misy aterineto.

Audio Baiboly Malagasy sy Baiboly DIEM

Mbola eo am-pangatahana ny fahazoan-dalana avy amin'ny tompony.

Lahatsoratra Baiboly:
• Baiboly Malagasy 1865, Louis Segond, Bible de David Martin 1744, King James Version: rakitra ho an'ny daholobe (domaine public).
• World English Bible: domaine public.

Audio Baiboly (Malagasy, Frantsay, Anglisy):
• Loharano ny streaming: nybaiboly.net (Malagasy), wordfree.net (Frantsay: Louis Segond; Anglisy: King James Version).
• Fangatahana autorisation: Société Biblique Malgache sy Bible Brain.
• Ny audio sy ny lahatsoratra Baiboly dia an'ny tompony avy ary tsy an'i $CREATOR. Ny application ihany no an'i $CREATOR.
• Autorisation des ayants droit en cours de demande: mbola miandry valiny ny Société Biblique Malgache sy Bible Brain.
• Ny audio rehetra: mbola hamarinina ny tompon'ny zo sy ny licence (tsy voamarina ny fahazoan-dalana hampiasa azy ireo).
• Tsy nahazo autorisation voamarina ireo audio ireo mandra-pahazoana valiny.

Ny anaran'ny marika sy ny logo hafa (ohatra WhatsApp) dia an'ny tompony avy.
        """.trimIndent(),
        """
Le code et la conception de $APP appartiennent à $CREATOR (© 2026).

Composants open source utilisés (licence Apache 2.0) :
• AndroidX, Jetpack Compose, Material 3
• AndroidX Media3 (ExoPlayer, MediaSession)
• Google Guava
• Firebase Cloud Messaging (conditions Google/Firebase)

Audio bibliques – Français et Anglais

Les enregistrements audio de la Bible Louis Segond et de la King James Version sont fournis par WordProject.

Une réponse favorable à notre demande d'autorisation a été reçue par e-mail le 9 décembre 2026, sous réserve du respect des conditions d'utilisation de WordProject.

Source officielle : https://www.wordproject.org/

Tous les droits appartiennent à leurs ayants droit respectifs.

Une confirmation complémentaire concernant le streaming direct et le téléchargement hors connexion est en attente.

Audio biblique malgache et Bible DIEM

Autorisation des ayants droit en cours de demande.

Textes bibliques :
• Baiboly Malagasy 1865, Louis Segond, Bible de David Martin 1744, King James Version : domaine public.
• World English Bible : domaine public.

Audio de la Bible (malgache, français, anglais) :
• Sources du streaming : nybaiboly.net (malgache), wordfree.net (français : Louis Segond ; anglais : King James Version).
• Demandes d'autorisation : Société Biblique Malgache et Bible Brain.
• Les audios et textes bibliques appartiennent à leurs ayants droit respectifs et non à $CREATOR. Seule l'application appartient à $CREATOR.
• Autorisation des ayants droit en cours de demande : réponses de la Société Biblique Malgache et de Bible Brain en attente.
• Tous les audios : titulaires des droits et licences en cours de vérification (droit d'utilisation non confirmé).
• Aucune autorisation n'est considérée comme obtenue tant qu'elle n'a pas été confirmée.

Les autres marques et logos (par exemple WhatsApp) appartiennent à leurs propriétaires respectifs.
        """.trimIndent(),
        """
The code and design of $APP belong to $CREATOR (© 2026).

Open source components used (Apache 2.0 license):
• AndroidX, Jetpack Compose, Material 3
• AndroidX Media3 (ExoPlayer, MediaSession)
• Google Guava
• Firebase Cloud Messaging (Google/Firebase terms)

Audio Bibles – French and English

The audio recordings of the Louis Segond Bible and the King James Version are provided by WordProject.

A favorable reply to our permission request was received by e-mail on December 9, 2026, subject to compliance with WordProject's terms of use.

Official source: https://www.wordproject.org/

All rights belong to their respective rights holders.

Additional confirmation regarding direct streaming and offline download is pending.

Malagasy audio Bible and DIEM Bible

Permission from the rights holders has been requested and is pending.

Bible texts:
• Baiboly Malagasy 1865, Louis Segond, Bible de David Martin 1744, King James Version: public domain.
• World English Bible: public domain.

Bible audio (Malagasy, French, English):
• Streaming sources: nybaiboly.net (Malagasy), wordfree.net (French: Louis Segond; English: King James Version).
• Permission requests: Société Biblique Malgache and Bible Brain.
• Bible audio and texts belong to their respective rights holders, not to $CREATOR. Only the app belongs to $CREATOR.
• Rights holders' permission requested and pending: awaiting replies from the Société Biblique Malgache and Bible Brain.
• All audio: rights holders and licenses being verified (right to use not confirmed).
• No permission is considered granted until it has been confirmed.

Other trademarks and logos (for example WhatsApp) belong to their respective owners.
        """.trimIndent()
    )
}
