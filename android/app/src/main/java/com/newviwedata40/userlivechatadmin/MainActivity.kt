package com.newviwedata40.userlivechatadmin

import android.Manifest
import android.annotation.SuppressLint
import android.app.Activity
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.webkit.JavascriptInterface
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

    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        webView = WebView(this)
        webView.settings.javaScriptEnabled = true
        webView.settings.domStorageEnabled = true
        webView.settings.allowFileAccess = false
        webView.settings.allowContentAccess = false
        webView.webChromeClient = WebChromeClient()
        webView.webViewClient = object : WebViewClient() {
            override fun onPageFinished(view: WebView?, url: String?) {
                super.onPageFinished(view, url)
                sendCurrentFcmTokenToPage()
                val threadId = intent?.getStringExtra("thread_id")
                if (!threadId.isNullOrBlank()) {
                    view?.evaluateJavascript(
                        "window.dispatchEvent(new CustomEvent('open-chat-thread', {detail: " +
                            org.json.JSONObject.quote(threadId) + "}));", null
                    )
                }
            }
        }
        webView.addJavascriptInterface(NativeBridge(), "AndroidChat")
        setContentView(webView)
        webView.loadUrl(adminUrl)
        createNotificationChannel()\n        askNotificationPermission()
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

    inner class NativeBridge {
        @JavascriptInterface
        fun getPlatform(): String = "android"
    }

    override fun onNewIntent(intent: android.content.Intent?) {
        super.onNewIntent(intent)
        val threadId = intent?.getStringExtra("thread_id")
        if (!threadId.isNullOrBlank() && ::webView.isInitialized) {
            webView.post {
                webView.evaluateJavascript(
                    "window.dispatchEvent(new CustomEvent('open-chat-thread', {detail: " +
                        org.json.JSONObject.quote(threadId) + "}));", null
                )
            }
        }
    }

    override fun onBackPressed() {
        if (::webView.isInitialized && webView.canGoBack()) webView.goBack() else super.onBackPressed()
    }
}
