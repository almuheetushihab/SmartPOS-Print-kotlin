package com.shihab.smartposprint

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.ServiceConnection
import android.os.Bundle
import android.os.IBinder
import android.os.RemoteException
import android.util.Log
import android.webkit.JavascriptInterface
import android.webkit.WebChromeClient
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import woyou.aidlservice.jiuiv5.ICallback
import woyou.aidlservice.jiuiv5.IWoyouService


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

        webView = findViewById(R.id.webview)
        val settings = webView.settings
        settings.javaScriptEnabled = true
        settings.domStorageEnabled = true
        settings.allowFileAccess = true

        webView.webChromeClient = WebChromeClient()
        webView.webViewClient = WebViewClient()
        webView.addJavascriptInterface(AndroidPrinterBridge(), "AndroidPrinter")

        webView.loadUrl("https://theposapps.com")

        // Printer সার্ভিস bind করার Intent
        val intent = Intent()
        intent.setPackage("woyou.aidlservice.jiuiv5")
        intent.action = "woyou.aidlservice.jiuiv5.IWoyouService"
        try {
            startService(intent)
        } catch (e: Exception) {
            Log.w(TAG, "Could not start printer service: ${e.message}")
        }
        bindService(intent, connService, Context.BIND_AUTO_CREATE)
    }

    override fun onDestroy() {
        super.onDestroy()
        try {
            unbindService(connService)
        } catch (e: Exception) {
            // ignore
        }
    }

    inner class AndroidPrinterBridge {
        @JavascriptInterface
        fun printText(text: String) {
            runOnUiThread {
                try {
                    if (woyouService == null) {
                        Toast.makeText(this@MainActivity, "Printer service not connected", Toast.LENGTH_SHORT).show()
                        return@runOnUiThread
                    }
                    val data = if (text.endsWith("\n")) text else "$text\n"
                    woyouService?.setAlignment(0, callback)  // 0 = left align
                    woyouService?.printText(data, callback)
                    woyouService?.lineWrap(2, callback)
                } catch (e: RemoteException) {
                    Log.e(TAG, "RemoteException in printText: ${e.message}")
                }
            }
        }

        @JavascriptInterface
        fun cutPaper() {
            runOnUiThread {
                try {
                    woyouService?.cutPaper(1, callback)  // 1 = cut
                } catch (e: RemoteException) {
                    Log.e(TAG, "RemoteException in cutPaper: ${e.message}")
                }
            }
        }
    }
}

