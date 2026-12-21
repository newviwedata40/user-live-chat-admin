package com.newviwedata40.userlivechatadmin

import android.Manifest
import android.annotation.SuppressLint
import android.app.Activity
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.webkit.JavascriptInterface
import android.webkit.ValueCallback
import android.webkit.WebChromeClient
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import com.google.firebase.FirebaseApp
import com.google.firebase.messaging.FirebaseMessaging

class MainActivity : Activity() {
    private lateinit var webView: WebView
    private val adminUrl = "https://newviwedata40.github.io/user-live-chat-admin/"
    private val notificationPermissionRequest = 7104
    private val fileChooserRequestCode = 7105
    private var filePathCallback: ValueCallback<Array<Uri>>? = null
    private var pendingThreadId: String? = null
    private var pageLoaded = false

    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        webView = WebView(this)
        webView.settings.javaScriptEnabled = true
        webView.settings.domStorageEnabled = true
        webView.settings.allowFileAccess = false
        webView.settings.allowContentAccess = false
        webView.webChromeClient = object : WebChromeClient() {
            override fun onShowFileChooser(
                webView: WebView?,
                filePathCallback: ValueCallback<Array<Uri>>?,
                fileChooserParams: FileChooserParams?
            ): Boolean {
                // Finish any older picker request before starting a new one.
                this@MainActivity.filePathCallback?.onReceiveValue(null)
                this@MainActivity.filePathCallback = filePathCallback ?: return false

                val chooserIntent = try {
                    fileChooserParams?.createIntent()
                        ?: Intent(Intent.ACTION_GET_CONTENT).apply {
                            addCategory(Intent.CATEGORY_OPENABLE)
                            type = "*/*"
                        }
                } catch (_: Exception) {
                    Intent(Intent.ACTION_GET_CONTENT).apply {
                        addCategory(Intent.CATEGORY_OPENABLE)
                        type = "*/*"
                    }
                }

                return try {
                    startActivityForResult(
                        Intent.createChooser(chooserIntent, "فائل منتخب کریں"),
                        fileChooserRequestCode
                    )
                    true
                } catch (_: Exception) {
                    this@MainActivity.filePathCallback?.onReceiveValue(null)
                    this@MainActivity.filePathCallback = null
                    false
                }
            }
        }
        pendingThreadId = intent?.getStringExtra("thread_id")
        webView.webViewClient = object : WebViewClient() {
            override fun onPageStarted(view: WebView?, url: String?, favicon: android.graphics.Bitmap?) {
                super.onPageStarted(view, url, favicon)
                pageLoaded = false
            }

            override fun onPageFinished(view: WebView?, url: String?) {
                super.onPageFinished(view, url)
                pageLoaded = true
                sendCurrentFcmTokenToPage()
                dispatchPendingThread()
            }
        }
        webView.addJavascriptInterface(NativeBridge(), "AndroidChat")
        setContentView(webView)
        webView.loadUrl(adminUrl)
        createNotificationChannel()
        askNotificationPermission()
        // Firebase Messaging becomes available after google-services.json is added.
        if (FirebaseApp.initializeApp(this) != null) {
            FirebaseMessaging.getInstance().token.addOnSuccessListener { token ->
                getSharedPreferences("push", MODE_PRIVATE).edit().putString("fcm_token", token).apply()
                sendCurrentFcmTokenToPage()
            }
        }
    }


    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                "user_chat_messages",
                "چیٹ کے نئے پیغامات",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "صارفین کے نئے پیغامات کی اطلاع"
                enableVibration(true)
                setShowBadge(true)
            }
            val manager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            manager.createNotificationChannel(channel)
        }
    }

    private fun askNotificationPermission() {
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            ActivityCompat.requestPermissions(this, arrayOf(Manifest.permission.POST_NOTIFICATIONS), notificationPermissionRequest)
        }
    }

    private fun sendCurrentFcmTokenToPage() {
        if (!::webView.isInitialized) return
        val token = getSharedPreferences("push", MODE_PRIVATE).getString("fcm_token", null) ?: return
        val js = "window.dispatchEvent(new CustomEvent('native-fcm-token', {detail: " +
            org.json.JSONObject.quote(token) + "}));"
        runOnUiThread { webView.evaluateJavascript(js, null) }
    }

    private fun dispatchPendingThread() {
        val threadId = pendingThreadId ?: return
        if (threadId.isBlank() || !::webView.isInitialized || !pageLoaded) return
        pendingThreadId = null
        webView.evaluateJavascript(
            "window.dispatchEvent(new CustomEvent('open-chat-thread', {detail: " +
                org.json.JSONObject.quote(threadId) + "}));", null
        )
    }

    inner class NativeBridge {
        @JavascriptInterface
        fun getPlatform(): String = "android"
    }

    override fun onNewIntent(intent: Intent?) {
        super.onNewIntent(intent)
        if (intent != null) {
            setIntent(intent)
            pendingThreadId = intent.getStringExtra("thread_id")
        }
        if (::webView.isInitialized && pageLoaded) {
            webView.post { dispatchPendingThread() }
        }
    }

    @Deprecated("Deprecated in Android API; retained for WebView file chooser compatibility")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == fileChooserRequestCode) {
            val callback = filePathCallback ?: return
            val results = if (resultCode == Activity.RESULT_OK) {
                WebChromeClient.FileChooserParams.parseResult(resultCode, data)
            } else {
                null
            }
            callback.onReceiveValue(results)
            filePathCallback = null
        }
    }

    override fun onBackPressed() {
        if (::webView.isInitialized && webView.canGoBack()) webView.goBack() else super.onBackPressed()
    }
}
