package com.custom.fbfold

import android.annotation.SuppressLint
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.webkit.*
import androidx.activity.OnBackPressedCallback
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.swiperefreshlayout.widget.SwipeRefreshLayout
import com.google.android.material.navigationrail.NavigationRailView

class MainActivity : AppCompatActivity() {

    private lateinit var webView: WebView
    private lateinit var swipeRefresh: SwipeRefreshLayout
    private lateinit var navigationRail: NavigationRailView
    private var filePathCallback: ValueCallback<Array<Uri>>? = null

    private val desktopUserAgent =
        "Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/128.0.0.0 Safari/537.36"

    private val fileChooserLauncher =
        registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
            val uris = WebChromeClient.FileChooserParams.parseResult(result.resultCode, result.data)
            filePathCallback?.onReceiveValue(uris)
            filePathCallback = null
        }

    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        webView = findViewById(R.id.webView)
        swipeRefresh = findViewById(R.id.swipeRefresh)
        navigationRail = findViewById(R.id.navigationRail)

        setupWebView()
        setupNavigationRail()
        setupBackNavigation()

        swipeRefresh.setOnRefreshListener {
            webView.reload()
        }
        swipeRefresh.setOnChildScrollUpCallback { _, _ ->
            webView.scrollY > 0
        }

        if (savedInstanceState == null) {
            webView.loadUrl("https://www.facebook.com/")
        }
    }

    @SuppressLint("SetJavaScriptEnabled")
    private fun setupWebView() {
        val cookieManager = CookieManager.getInstance()
        cookieManager.setAcceptCookie(true)
        cookieManager.setAcceptThirdPartyCookies(webView, true)

        webView.settings.apply {
            javaScriptEnabled = true
            domStorageEnabled = true
            databaseEnabled = true
            allowFileAccess = true
            useWideViewPort = true
            loadWithOverviewMode = true
            mediaPlaybackRequiresUserGesture = false
            userAgentString = desktopUserAgent
            setSupportZoom(false)
        }

        webView.webViewClient = object : WebViewClient() {
            override fun onPageFinished(view: WebView?, url: String?) {
                super.onPageFinished(view, url)
                swipeRefresh.isRefreshing = false
                injectFoldStyleCSS()
            }

            override fun shouldOverrideUrlLoading(
                view: WebView?,
                request: WebResourceRequest?
            ): Boolean {
                val url = request?.url?.toString() ?: return false
                return if (url.contains("facebook.com") || url.contains("fb.com") || url.contains("messenger.com")) {
                    false
                } else {
                    startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                    true
                }
            }
        }

        webView.webChromeClient = object : WebChromeClient() {
            override fun onShowFileChooser(
                webView: WebView?,
                filePathCallback: ValueCallback<Array<Uri>>?,
                fileChooserParams: FileChooserParams?
            ): Boolean {
                this@MainActivity.filePathCallback?.onReceiveValue(null)
                this@MainActivity.filePathCallback = filePathCallback
                val intent = fileChooserParams?.createIntent() ?: return false
                fileChooserLauncher.launch(intent)
                return true
            }
        }
    }

    private fun injectFoldStyleCSS() {
        val css = """
            div[role="navigation"][aria-label*="Lối tắt"],
            div[role="navigation"][aria-label*="Shortcuts"] {
                display: none !important;
            }
            div[role="main"] {
                max-width: 100% !important;
                margin: 0 auto !important;
            }
            div[data-sigil="m-promo-banner"] {
                display: none !important;
            }
        """.trimIndent()

        val js = """
            (function() {
                var style = document.getElementById('zfold-custom-style');
                if (!style) {
                    style = document.createElement('style');
                    style.id = 'zfold-custom-style';
                    document.head.appendChild(style);
                }
                style.innerHTML = `$css`;
            })();
        """.trimIndent()

        webView.evaluateJavascript(js, null)
    }

    private fun setupNavigationRail() {
        navigationRail.setOnItemSelectedListener { item ->
            val targetUrl = when (item.itemId) {
                R.id.nav_home -> "https://www.facebook.com/"
                R.id.nav_friends -> "https://www.facebook.com/friends"
                R.id.nav_watch -> "https://www.facebook.com/watch"
                R.id.nav_marketplace -> "https://www.facebook.com/marketplace"
                R.id.nav_notifications -> "https://www.facebook.com/notifications"
                R.id.nav_messages -> "https://www.facebook.com/messages"
                R.id.nav_menu -> "https://www.facebook.com/bookmarks"
                else -> null
            }
            targetUrl?.let { webView.loadUrl(it) }
            true
        }
    }

    private fun setupBackNavigation() {
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                if (webView.canGoBack()) {
                    webView.goBack()
                } else {
                    isEnabled = false
                    onBackPressedDispatcher.onBackPressed()
                }
            }
        })
    }
}
