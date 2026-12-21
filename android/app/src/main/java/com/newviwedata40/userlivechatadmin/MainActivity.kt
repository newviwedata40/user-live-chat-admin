package com.newviwedata40.userlivechatadmin

import android.Manifest
import android.annotation.SuppressLint
import android.app.Activity
import android.app.DownloadManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.webkit.JavascriptInterface
import android.webkit.ValueCallback
import android.webkit.WebChromeClient
import android.webkit.WebView
import android.webkit.WebViewClient
import android.webkit.URLUtil
import android.widget.Toast
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import com.google.firebase.FirebaseApp
import com.google.firebase.messaging.FirebaseMessaging

class MainActivity : Activity() {
    private data class PendingDownload(
        val url: String,
        val userAgent: String?,
        val contentDisposition: String?,
        val mimeType: String?
    )

    private lateinit var webView: WebView
    private val adminUrl = "https://newviwedata40.github.io/user-live-chat-admin/"
    private val notificationPermissionRequest = 7104
    private val fileChooserRequestCode = 7105
    private val downloadPermissionRequestCode = 7106
    private var pendingDownload: PendingDownload? = null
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
        webView.setDownloadListener { url, userAgent, contentDisposition, mimeType, _ ->
            startAttachmentDownload(url, userAgent, contentDisposition, mimeType)
        }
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


    private fun startAttachmentDownload(
        url: String,
        userAgent: String?,
        contentDisposition: String?,
        mimeType: String?
    ) {
        val download = PendingDownload(url, userAgent, contentDisposition, mimeType)
        if (Build.VERSION.SDK_INT <= Build.VERSION_CODES.P &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.WRITE_EXTERNAL_STORAGE) != PackageManager.PERMISSION_GRANTED
        ) {
            pendingDownload = download
            ActivityCompat.requestPermissions(
                this,
                arrayOf(Manifest.permission.WRITE_EXTERNAL_STORAGE),
                downloadPermissionRequestCode
            )
            return
        }
        enqueueAttachmentDownload(download)
    }

    private fun enqueueAttachmentDownload(download: PendingDownload) {
        try {
            val fileName = URLUtil.guessFileName(
                download.url,
                download.contentDisposition,
                download.mimeType
            )
            val request = DownloadManager.Request(Uri.parse(download.url)).apply {
                setTitle(fileName)
                setDescription("چیٹ کی منسلک فائل ڈاؤن لوڈ ہو رہی ہے")
                download.mimeType?.let { setMimeType(it) }
                download.userAgent?.takeIf { it.isNotBlank() }?.let {
                    addRequestHeader("User-Agent", it)
                }
                setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
                setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, fileName)
            }
            val manager = getSystemService(DOWNLOAD_SERVICE) as DownloadManager
            manager.enqueue(request)
            Toast.makeText(this, "ڈاؤن لوڈ شروع ہو گیا: $fileName", Toast.LENGTH_SHORT).show()
        } catch (error: Exception) {
            Toast.makeText(this, "فائل ڈاؤن لوڈ شروع نہیں ہو سکا۔", Toast.LENGTH_LONG).show()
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

    @Deprecated("Deprecated in Android API; retained for legacy storage permission handling")
    override fun onRequestPermissionsResult(
        requestCode: Int,
        permissions: Array<out String>,
        grantResults: IntArray
    ) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == downloadPermissionRequestCode) {
            val download = pendingDownload
            pendingDownload = null
            if (download != null && grantResults.isNotEmpty() &&
                grantResults[0] == PackageManager.PERMISSION_GRANTED
            ) {
                enqueueAttachmentDownload(download)
            } else {
                Toast.makeText(this, "فائل ڈاؤن لوڈ کرنے کی اجازت نہیں ملی۔", Toast.LENGTH_SHORT).show()
            }
        }
    }

    override fun onBackPressed() {
        if (::webView.isInitialized && webView.canGoBack()) webView.goBack() else super.onBackPressed()
    }
}
