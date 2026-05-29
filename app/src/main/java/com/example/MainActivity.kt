package com.example

import android.os.Bundle
import android.webkit.ConsoleMessage
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.activity.OnBackPressedCallback
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.AndroidView
import com.example.ui.theme.MyApplicationTheme

class FirebaseConfigInterface(private val context: android.content.Context) {
  @android.webkit.JavascriptInterface
  fun getFirebaseConfigJson(): String {
    val getResString = { name: String ->
      try {
        val resId = context.resources.getIdentifier(name, "string", context.packageName)
        if (resId != 0) context.getString(resId) else null
      } catch (e: Exception) {
        null
      }
    }
    val apiKey = getResString("google_api_key") ?: ""
    val dbUrl = getResString("firebase_database_url") ?: ""
    val appId = getResString("google_app_id") ?: ""
    val senderId = getResString("gcm_defaultSenderId") ?: ""
    val projectId = getResString("project_id") ?: ""
    val storageBucket = getResString("google_storage_bucket") ?: ""

    if (apiKey.isEmpty() || apiKey.startsWith("AIzaSyDummy")) {
      return "{}"
    }

    return """
      {
        "apiKey": "$apiKey",
        "authDomain": "${projectId}.firebaseapp.com",
        "databaseURL": "$dbUrl",
        "projectId": "$projectId",
        "storageBucket": "$storageBucket",
        "messagingSenderId": "$senderId",
        "appId": "$appId"
      }
    """.trimIndent()
  }
}

class MainActivity : ComponentActivity() {
  private var mainWebView: WebView? = null

  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    enableEdgeToEdge()

    val backPressedCallback = object : OnBackPressedCallback(true) {
      override fun handleOnBackPressed() {
        if (mainWebView?.canGoBack() == true) {
          mainWebView?.goBack()
        } else {
          isEnabled = false
          onBackPressedDispatcher.onBackPressed()
        }
      }
    }
    onBackPressedDispatcher.addCallback(this, backPressedCallback)

    setContent {
      MyApplicationTheme {
        Scaffold(modifier = Modifier.fillMaxSize()) { innerPadding ->
          AndroidView(
            factory = { context ->
              WebView(context).apply {
                mainWebView = this
                
                // Allow debugging for dynamic inspectability
                WebView.setWebContentsDebuggingEnabled(true)
                
                settings.javaScriptEnabled = true
                settings.domStorageEnabled = true
                settings.databaseEnabled = true
                settings.allowFileAccess = true
                settings.mixedContentMode = WebSettings.MIXED_CONTENT_ALWAYS_ALLOW
                
                // Crucial for allowing ES Module imports inside local assets loaded via file:///
                @Suppress("DEPRECATION")
                settings.allowFileAccessFromFileURLs = true
                @Suppress("DEPRECATION")
                settings.allowUniversalAccessFromFileURLs = true

                // Add the native Firebase config bridge
                addJavascriptInterface(FirebaseConfigInterface(context), "AndroidConfigBridge")

                webViewClient = object : WebViewClient() {
                  override fun onReceivedError(
                    view: WebView?,
                    request: WebResourceRequest?,
                    error: WebResourceError?
                  ) {
                    super.onReceivedError(view, request, error)
                    Log.e("RayChatWebView", "Error loading: ${request?.url}, code: ${error?.errorCode}, desc: ${error?.description}")
                  }
                }

                webChromeClient = object : WebChromeClient() {
                  override fun onConsoleMessage(consoleMessage: ConsoleMessage?): Boolean {
                    val level = consoleMessage?.messageLevel()?.name ?: "LOG"
                    val msg = consoleMessage?.message() ?: ""
                    val line = consoleMessage?.lineNumber() ?: 0
                    val source = consoleMessage?.sourceId() ?: ""
                    Log.d("RayChatJS", "[$level] $msg (line $line in $source)")
                    return true
                  }
                }

                loadUrl("file:///android_asset/index.html")
              }
            },
            modifier = Modifier.fillMaxSize().padding(innerPadding)
          )
        }
      }
    }
  }

  override fun onResume() {
    super.onResume()
    mainWebView?.onResume()
  }

  override fun onPause() {
    mainWebView?.onPause()
    super.onPause()
  }
}
