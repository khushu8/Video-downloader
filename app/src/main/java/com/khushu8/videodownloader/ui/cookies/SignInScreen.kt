@file:OptIn(ExperimentalMaterial3Api::class)

package com.khushu8.videodownloader.ui.cookies

import android.annotation.SuppressLint
import android.graphics.Bitmap
import android.webkit.CookieManager
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.khushu8.videodownloader.data.CookieStore
import com.khushu8.videodownloader.data.LoginSite

/** A small browser to sign in to a site; its cookies are then shared with yt-dlp. */
@SuppressLint("SetJavaScriptEnabled")
@Composable
fun SignInScreen(site: LoginSite, onDone: () -> Unit) {
    val context = LocalContext.current
    var webView by remember { mutableStateOf<WebView?>(null) }
    var loading by remember { mutableStateOf(true) }

    fun finish() {
        val count = CookieStore.export(context)
        Toast.makeText(context, if (count > 0) "Saved sign-in for ${site.name}" else "No sign-in found", Toast.LENGTH_SHORT).show()
        onDone()
    }

    BackHandler {
        val wv = webView
        if (wv != null && wv.canGoBack()) wv.goBack() else finish()
    }

    Scaffold(
        topBar = {
            Column {
                TopAppBar(
                    title = {
                        Column {
                            Text("Sign in to ${site.name}", style = MaterialTheme.typography.titleMedium)
                            Text("Log in, then tap Done", style = MaterialTheme.typography.bodySmall)
                        }
                    },
                    navigationIcon = {
                        IconButton(onClick = onDone) { Icon(Icons.Rounded.Close, "Close") }
                    },
                    actions = {
                        Button(onClick = ::finish, modifier = Modifier.padding(end = 8.dp)) { Text("Done") }
                    },
                )
                if (loading) LinearProgressIndicator(Modifier.fillMaxWidth())
            }
        },
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding)) {
            AndroidView(
                modifier = Modifier.fillMaxSize(),
                factory = { ctx ->
                    WebView(ctx).apply {
                        settings.javaScriptEnabled = true
                        settings.domStorageEnabled = true
                        // Look like regular mobile Chrome so sites show their normal login page.
                        settings.userAgentString = settings.userAgentString.replace("; wv", "")
                        CookieManager.getInstance().setAcceptCookie(true)
                        CookieManager.getInstance().setAcceptThirdPartyCookies(this, true)
                        webViewClient = object : WebViewClient() {
                            override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) { loading = true }
                            override fun onPageFinished(view: WebView?, url: String?) { loading = false }
                        }
                        loadUrl(site.loginUrl)
                        webView = this
                    }
                },
                onRelease = { it.destroy() },
            )
        }
    }
}
