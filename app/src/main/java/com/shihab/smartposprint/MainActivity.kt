package com.example.posprinter

import android.content.*
import android.os.Build
import android.os.Bundle
import android.os.IBinder
import android.os.RemoteException
import android.util.Log
import android.webkit.JavascriptInterface
import android.webkit.WebChromeClient
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.shihab.smartposprint.R


class MainActivity : AppCompatActivity() {
    private lateinit var webView: WebView
    private var woyouService: IWoyouService? = null
    private val TAG = "PosPrinterApp"

    private val connService = object : ServiceConnection {
        override fun onServiceConnected(name: ComponentName?, service: IBinder?) {
            woyouService = IWoyouService.Stub.asInterface(service)
            Log.i(TAG, "Printer service connected")
            try {
                woyouService?.printerInit()
                Log.i(TAG, "printerInit called")
            } catch (e: RemoteException) {
                Log.e(TAG, "printerInit error: ${e.message}")
            }
        }

        override fun onServiceDisconnected(name: ComponentName?) {
            woyouService = null
            Log.i(TAG, "Printer service disconnected")
        }
    }

    private val callback = object : ICallback.Stub() {
        override fun onRunResult(isSuccess: Boolean) {
            Log.i(TAG, "onRunResult: $isSuccess")
        }
        override fun onReturnString(result: String) {
            Log.i(TAG, "onReturnString: $result")
        }
        override fun onRaiseException(code: Int, msg: String) {
            Log.e(TAG, "onRaiseException: $code / $msg")
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        WebView.setWebContentsDebuggingEnabled(true)

        webView = findViewById(R.id.webview)
        val settings = webView.settings
        settings.javaScriptEnabled = true
        settings.domStorageEnabled = true
        settings.allowFileAccess = true
        settings.allowContentAccess = true
        settings.javaScriptCanOpenWindowsAutomatically = true
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
            settings.mixedContentMode = WebSettings.MIXED_CONTENT_ALWAYS_ALLOW
        }

        webView.webChromeClient = WebChromeClient()
        webView.webViewClient = WebViewClient()
        webView.addJavascriptInterface(AndroidPrinterBridge(), "AndroidPrinter")

        webView.loadUrl("https://your-pos-url.com")

        val intent = Intent()
        intent.setPackage("woyou.aidlservice.jiuiv5")
        intent.action = "woyou.aidlservice.jiuiv5.IWoyouService"
        try {
            startService(intent)
        } catch (e: Exception) {
            Log.w(TAG, "Could not start printer service: ${e.message}")
        }
        if (!bindService(intent, connService, Context.BIND_AUTO_CREATE)) {
            Log.w(TAG, "bindService returned false")
        } else {
            Log.i(TAG, "bindService requested")
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        try {
            unbindService(connService)
        } catch (e: Exception) {
            Log.w(TAG, "Error unbinding service: ${e.message}")
        }
    }

    inner class AndroidPrinterBridge {
        @JavascriptInterface
        fun printText(text: String) {
            runOnUiThread {
                try {
                    if (woyouService == null) {
                        Toast.makeText(this@MainActivity, "Printer service not connected", Toast.LENGTH_SHORT).show()
                        Log.e(TAG, "woyouService is null")
                        return@runOnUiThread
                    }
                    val data = if (text.endsWith("\n")) text else "$text\n"
                    woyouService?.setAlignment(0, callback)
                    woyouService?.printText(data, callback)
                    woyouService?.lineWrap(2, callback)
                    Log.i(TAG, "printText called with: $data")
                } catch (e: RemoteException) {
                    Log.e(TAG, "RemoteException in printText: ${e.message}")
                }
            }
        }

        @JavascriptInterface
        fun cutPaper() {
            runOnUiThread {
                try {
                    woyouService?.cutPaper(1, callback)
                    Log.i(TAG, "cutPaper called")
                } catch (e: RemoteException) {
                    Log.e(TAG, "RemoteException in cutPaper: ${e.message}")
                }
            }
        }
    }
}
