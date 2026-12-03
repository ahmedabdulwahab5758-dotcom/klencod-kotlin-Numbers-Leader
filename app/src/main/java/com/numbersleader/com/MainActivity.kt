package com.numbersinyou.mayapp

import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Color
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.webkit.CookieManager
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Button
import android.widget.TextView
import java.util.regex.Pattern

class MainActivity : Activity() {

    private lateinit var webView: WebView
    private lateinit var tvCode: TextView
    private lateinit var tvStatus: TextView
    private lateinit var tvCurrent: TextView
    private lateinit var btnAuto: Button

    private val handler = Handler(Looper.getMainLooper())
    private var polling = false
    private var lastCode: String? = null

    private val POLL_MS = 4000L

    private val pollRunnable = object : Runnable {
        override fun run() {
            if (!polling) return
            readPage()
            handler.postDelayed(this, POLL_MS)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        webView   = findViewById(R.id.webView)
        tvCode    = findViewById(R.id.tvCode)
        tvStatus  = findViewById(R.id.tvStatus)
        tvCurrent = findViewById(R.id.tvCurrent)
        btnAuto   = findViewById(R.id.btnAuto)

        // إعدادات WebView
        val s = webView.settings
        s.javaScriptEnabled = true
        s.domStorageEnabled = true
        s.databaseEnabled = true
        s.loadWithOverviewMode = true
        s.useWideViewPort = true
        s.builtInZoomControls = true
        s.displayZoomControls = false
        s.setSupportZoom(true)
        s.mediaPlaybackRequiresUserGesture = false
        s.userAgentString =
            "Mozilla/5.0 (Linux; Android 14; Pixel 7) AppleWebKit/537.36 " +
            "(KHTML, like Gecko) Chrome/120.0.0.0 Mobile Safari/537.36"

        CookieManager.getInstance().setAcceptCookie(true)
        CookieManager.getInstance().setAcceptThirdPartyCookies(webView, true)

        webView.webViewClient = object : WebViewClient() {
            override fun onPageFinished(view: WebView?, url: String?) {
                super.onPageFinished(view, url)
                log("تم تحميل الصفحة")
                tvCurrent.text = "الرقم الحالي: $url"
            }
        }

        findViewById<Button>(R.id.btnSite1).setOnClickListener {
            load("https://receive-smss.com")
        }
        findViewById<Button>(R.id.btnSite2).setOnClickListener {
            load("https://quackr.io/temporary-numbers")
        }
        findViewById<Button>(R.id.btnSite3).setOnClickListener {
            load("https://sms24.me/en")
        }
        findViewById<Button>(R.id.btnSite4).setOnClickListener {
            load("https://receive-sms-online.info")
        }

        findViewById<Button>(R.id.btnBack).setOnClickListener {
            if (webView.canGoBack()) webView.goBack()
        }
        findViewById<Button>(R.id.btnRefresh).setOnClickListener {
            webView.reload()
            log("إعادة تحميل")
        }
        findViewById<Button>(R.id.btnCopyCode).setOnClickListener {
            val c = tvCode.text.toString()
            if (c != "— — —") { copy(c); log("تم نسخ: $c") }
            else log("لا يوجد كود بعد")
        }
        btnAuto.setOnClickListener { toggleAuto() }
    }

    private fun toggleAuto() {
        polling = !polling
        if (polling) {
            btnAuto.text = "مراقبة: شغالة"
            btnAuto.backgroundTintList = ColorStateList.valueOf(Color.parseColor("#22C55E"))
            log("بدأت المراقبة كل 4 ثواني")
            handler.post(pollRunnable)
        } else {
            btnAuto.text = "مراقبة: متوقفة"
            btnAuto.backgroundTintList = ColorStateList.valueOf(Color.parseColor("#EF4444"))
            handler.removeCallbacks(pollRunnable)
            log("تم إيقاف المراقبة")
        }
    }

    private fun readPage() {
        webView.evaluateJavascript(
            "(function(){ try { return document.body.innerText || ''; } catch(e){ return ''; } })();"
        ) { raw ->
            if (raw.isNullOrEmpty()) return@evaluateJavascript
            val text = decodeJs(raw)
            val code = findOtp(text)
            if (code != null && code != lastCode) {
                lastCode = code
                tvCode.text = code
                copy(code)
                log("✅ وصل كود: $code (منسوخ)")

                polling = false
                btnAuto.text = "مراقبة: متوقفة"
                btnAuto.backgroundTintList = ColorStateList.valueOf(Color.parseColor("#EF4444"))
                handler.removeCallbacks(pollRunnable)
            }
        }
    }

    // يفك ترميز JSON string القادم من evaluateJavascript
    private fun decodeJs(raw: String): String {
        var s = raw
        if (s.startsWith("\"") && s.endsWith("\"")) {
            s = s.substring(1, s.length - 1)
        }
        return s
            .replace("\\n", "\n")
            .replace("\\r", "\r")
            .replace("\\t", "\t")
            .replace("\\\"", "\"")
            .replace("\\\\", "\\")
            .replace("\\u003c", "<")
            .replace("\\u003e", ">")
            .replace("\\u0026", "&")
    }

    private fun findOtp(text: String): String? {
        val patterns = listOf(
            Pattern.compile("(?i)(?:code|رمز|verification)[^0-9]{0,15}([0-9]{4,8})"),
            Pattern.compile("(?i)(?:telegram|whatsapp|واتساب|تلجرام)[^0-9]{0,80}([0-9]{4,8})"),
            Pattern.compile("\\b([0-9]{5,6})\\b")
        )
        for (p in patterns) {
            val m = p.matcher(text)
            if (m.find()) return m.group(1)
        }
        return null
    }

    private fun load(url: String) {
        lastCode = null
        tvCode.text = "— — —"
        webView.loadUrl(url)
        tvCurrent.text = "الرقم الحالي: $url"
        log("فتح: $url")
    }

    private fun copy(text: String) {
        val cm = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        cm.setPrimaryClip(ClipData.newPlainText("otp", text))
    }

    private fun log(s: String) {
        tvStatus.text = "› $s"
    }

    override fun onDestroy() {
        handler.removeCallbacks(pollRunnable)
        super.onDestroy()
    }

    @Deprecated("Deprecated in Java")
    override fun onBackPressed() {
        if (webView.canGoBack()) webView.goBack()
        else super.onBackPressed()
    }
}