package com.jimpraise.instru

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Call
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** Assistance & Contact: conversation WhatsApp mivantana amin'ny administrateur (tsy API payante, tsy abonnement). */
object SupportInfo {
    const val PHONE_DISPLAY = "+261 34 20 646 36"
    private const val LINK = "https://wa.me/261342064636"
    val WHATSAPP_GREEN = Color(0xFF25D366)

    val title get() = tr("Fanampiana & Fifandraisana", "Assistance & Contact", "Support & Contact")

    val subtitle get() = tr(
        "Mila fanampiana? Soraty mivantana amin'ny administrateur amin'ny WhatsApp.",
        "Besoin d'aide ? Écrivez directement à l'administrateur sur WhatsApp.",
        "Need help? Message the administrator directly on WhatsApp."
    )

    val button get() = tr(
        "Hifandray amin'ny administrateur",
        "Contacter l'administrateur",
        "Contact the administrator"
    )

    /** Message efa voasoratra, araka ny langue voafidy (Malagasy / Français / English). */
    val message get() = tr(
        "Salama, mampiasa Jim Praise Instru aho ary mila fanampiana.",
        "Bonjour, j’utilise Jim Praise Instru et j’ai besoin d’assistance.",
        "Hello, I'm using Jim Praise Instru and I need assistance."
    )

    private val openError get() = tr(
        "Tsy afaka nanokatra ny WhatsApp",
        "Impossible d'ouvrir WhatsApp",
        "Unable to open WhatsApp"
    )

    fun open(ctx: Context) {
        val uri = Uri.parse("$LINK?text=" + Uri.encode(message))
        // 1) WhatsApp  2) WhatsApp Business  3) lien wa.me amin'ny app/navigateur mahatakatra azy
        for (pkg in listOf("com.whatsapp", "com.whatsapp.w4b", null)) {
            try {
                val i = Intent(Intent.ACTION_VIEW, uri).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                if (pkg != null) i.setPackage(pkg)
                ctx.startActivity(i)
                return
            } catch (e: ActivityNotFoundException) {
                // andramo ny manaraka
            } catch (e: SecurityException) {
                // andramo ny manaraka
            }
        }
        Toast.makeText(ctx, openError, Toast.LENGTH_LONG).show()
    }
}

/** Logo WhatsApp (vita amin'ny Canvas): boribory maitso + bulle + téléphone. */
@Composable
fun WhatsAppLogo(logoSize: Dp = 26.dp) {
    Box(Modifier.size(logoSize), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val w = size.width
            drawCircle(SupportInfo.WHATSAPP_GREEN, radius = w / 2f)
            drawCircle(
                Color.White,
                radius = w * 0.34f,
                center = Offset(w / 2f, w / 2f),
                style = Stroke(width = w * 0.075f)
            )
            val tail = Path().apply {
                moveTo(w * 0.17f, w * 0.86f)
                lineTo(w * 0.25f, w * 0.62f)
                lineTo(w * 0.40f, w * 0.77f)
                close()
            }
            drawPath(tail, Color.White)
        }
        JimIcon(Icons.Default.Call, null, Modifier.size(logoSize * 0.38f), tint = Color.White)
    }
}

/** Bokotra 3D maitso: logo WhatsApp + « Contacter l'administrateur ». */
@Composable
fun WhatsAppButton(modifier: Modifier = Modifier) {
    val ctx = LocalContext.current
    JimButton(
        onClick = { SupportInfo.open(ctx) },
        modifier = modifier,
        containerColor = SupportInfo.WHATSAPP_GREEN
    ) {
        WhatsAppLogo(26.dp)
        Spacer(Modifier.width(10.dp))
        Text(SupportInfo.button, fontWeight = FontWeight.Bold)
    }
}

/**
 * Bokotra mitsingevana (Accueil): logo WhatsApp boribory maitso 56 dp, tsy misy soratra na numéro.
 * Rehefa tsindrina dia misokatra mivantana ny WhatsApp (+261342064636).
 */
@Composable
fun WhatsAppFab(modifier: Modifier = Modifier) {
    val ctx = LocalContext.current
    Box(
        modifier
            .size(56.dp)
            .shadow(6.dp, CircleShape)
            .clip(CircleShape)
            .semantics { contentDescription = "WhatsApp" }
            .clickable(role = Role.Button) { SupportInfo.open(ctx) }
    ) {
        WhatsAppLogo(56.dp)
    }
}

/** Carte « Assistance & Contact » (À propos): logo WhatsApp boribory 56 dp eo afovoany + soratra kely eo ambany. */
@Composable
fun SupportCard(modifier: Modifier = Modifier) {
    val ctx = LocalContext.current
    JimCard(modifier.fillMaxWidth()) {
        Column(
            Modifier.fillMaxWidth().padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(SupportInfo.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            Text(
                SupportInfo.subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.size(4.dp))
            Box(
                Modifier
                    .size(56.dp)
                    .shadow(6.dp, CircleShape)
                    .clip(CircleShape)
                    .semantics { contentDescription = "WhatsApp" }
                    .clickable(role = Role.Button) { SupportInfo.open(ctx) }
            ) {
                WhatsAppLogo(56.dp)
            }
            Text(
                SupportInfo.button,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
        }
    }
}

/** Fizarana « Assistance & Contact » ao amin'ny Réglages (mitovy endrika amin'ny sections hafa). */
@Composable
fun SupportSettingsBlock() {
    Text(
        SupportInfo.title,
        modifier = Modifier.padding(start = 16.dp, top = 16.dp, bottom = 4.dp),
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.primary
    )
    Column(
        Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            SupportInfo.subtitle,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        WhatsAppButton(Modifier.fillMaxWidth())
        Text(
            "WhatsApp · ${SupportInfo.PHONE_DISPLAY}",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.size(8.dp))
    }
}
