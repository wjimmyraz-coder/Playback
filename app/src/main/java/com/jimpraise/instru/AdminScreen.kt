package com.jimpraise.instru

import android.annotation.SuppressLint
import android.net.Uri
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.foundation.text.KeyboardOptions

/**
 * Espace administrateur: mampiseho ny pejy web an'ny serveur administrateur ao anaty application.
 * TSY misy clé secrète, tenimiafina na token ao amin'ny APK. Ny fidirana (tenimiafina + 2FA), ny session
 * ary ny fandefasana FCM dia atao ao amin'ny serveur ihany. Ny adiresy https ihany no ekena.
 */
object AdminUrl {
    /** Averina ny adiresy voadio raha https marina, raha tsy izany null. */
    fun clean(raw: String): String? {
        val s = raw.trim()
        if (s.length > 300 || s.contains(' ')) return null
        val u = try { Uri.parse(s) } catch (e: Exception) { return null }
        if (u.scheme != "https" || u.host.isNullOrBlank() || u.userInfo != null) return null
        return s
    }
}

@Composable
fun AdminScreen() {
    val ctx = LocalContext.current
    val prefs = remember { Prefs(ctx) }
    var url by remember { mutableStateOf(AdminUrl.clean(prefs.adminUrl)) }
    var editing by remember { mutableStateOf(url == null) }

    if (editing || url == null) {
        var input by remember { mutableStateOf(prefs.adminUrl) }
        var err by remember { mutableStateOf(false) }
        Column(Modifier.fillMaxSize().padding(16.dp)) {
            Text(tr("Adiresy an'ny Espace administrateur (https://...)", "Adresse de l'Espace administrateur (https://...)", "Admin area address (https://...)"))
            OutlinedTextField(
                value = input, onValueChange = { input = it; err = false }, singleLine = true,
                modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                isError = err
            )
            if (err) Text(tr("Tsy mety: https:// ihany no ekena.", "Invalide : https:// uniquement.", "Invalid: https:// only."), color = MaterialTheme.colorScheme.error)
            TextButton(onClick = {
                val c = AdminUrl.clean(input)
                if (c == null) err = true else { prefs.adminUrl = c; url = c; editing = false }
            }) { Text(tr("Tehirizo", "Enregistrer", "Save")) }
        }
        return
    }

    val base = Uri.parse(url!!)
    Column(Modifier.fillMaxSize()) {
        TextButton(onClick = { editing = true }) { Text(tr("Hanova adiresy", "Changer l'adresse", "Change address")) }
        AdminWebView(url!!, base.host!!)
    }
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
private fun AdminWebView(url: String, host: String) {
    var web by remember { mutableStateOf<WebView?>(null) }
    // Rehefa mivoaka ny pejy: fafana ny cookie/session sy ny cache eo an-toerana
    DisposableEffect(Unit) {
        onDispose {
            web?.apply { stopLoading(); clearCache(true); clearHistory(); destroy() }
            CookieManager.getInstance().removeAllCookies(null)
            CookieManager.getInstance().flush()
        }
    }
    AndroidView(
        modifier = Modifier.fillMaxSize(),
        factory = { c ->
            WebView(c).apply {
                layoutParams = ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
                settings.javaScriptEnabled = false           // tsy ilaina ny JS
                settings.allowFileAccess = false
                settings.allowContentAccess = false
                settings.domStorageEnabled = false
                settings.setSupportMultipleWindows(false)
                settings.mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
                settings.saveFormData = false
                settings.cacheMode = WebSettings.LOAD_NO_CACHE
                CookieManager.getInstance().setAcceptCookie(true)
                CookieManager.getInstance().setAcceptThirdPartyCookies(this, false)
                webViewClient = object : WebViewClient() {
                    override fun shouldOverrideUrlLoading(v: WebView, r: WebResourceRequest): Boolean {
                        val u = r.url
                        return !(u.scheme == "https" && u.host == host)   // manda ny hafa rehetra
                    }
                }
                web = this
                loadUrl(url)
            }
        }
    )
}
