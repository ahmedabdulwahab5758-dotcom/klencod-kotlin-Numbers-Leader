package com.numbersleader.com

import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.Typeface
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.util.TypedValue
import android.view.Gravity
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Button
import android.widget.HorizontalScrollView
import android.widget.LinearLayout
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
        buildUI()
        setupWebView()
        load("https://receive-smss.com")
    }

    private fun dp(v: Int): Int = TypedValue.applyDimension(
        TypedValue.COMPLEX_UNIT_DIP, v.toFloat(), resources.displayMetrics
    ).toInt()

    private fun buildUI() {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.parseColor("#0D0B14"))
        }

        val header = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(10), dp(10), dp(10), dp(10))
        }
        header.addView(TextView(this).apply {
            text = "◈ Number Tool"
            setTextColor(Color.parseColor("#A78BFA"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 18f)
            setTypeface(typeface, Typeface.BOLD)
        })
        tvCurrent = TextView(this).apply {
            text = "الرقم الحالي: —"
            setTextColor(Color.parseColor("#9D94B8"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f)
        }
        header.addView(tvCurrent)
        root.addView(header)

        tvCode = TextView(this).apply {
            text = "— — —"
            setTextColor(Color.parseColor("#22C55E"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 28f)
            setTypeface(typeface, Typeface.BOLD)
            gravity = Gravity.CENTER
            setBackgroundColor(Color.parseColor("#15321F"))
            setPadding(dp(12), dp(12), dp(12), dp(12))
        }
        val codeP = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
        )
        codeP.setMargins(dp(10), 0, dp(10), 0)
        root.addView(tvCode, codeP)

        tvStatus = TextView(this).apply {
            text = "› جاهز"
            setTextColor(Color.parseColor("#9D94B8"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 10f)
            setBackgroundColor(Color.parseColor("#0A0812"))
            setPadding(dp(8), dp(6), dp(8), dp(6))
        }
        val stP = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
        )
        stP.setMargins(dp(10), dp(4), dp(10), 0)
        root.addView(tvStatus, stP)

        val siteScroll = HorizontalScrollView(this).apply {
            setPadding(dp(10), dp(4), dp(10), dp(4))
        }
        val siteRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        val sites = listOf(
            "receive-smss" to "https://receive-smss.com",
            "quackr" to "https://quackr.io/temporary-numbers",
            "sms24" to "https://sms24.me/en",
            "receive-sms-online" to "https://receive-sms-online.info"
        )
        for ((name, url) in sites) {
            val b = Button(this).apply {
                text = name
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 10f)
                setTextColor(Color.WHITE)
                backgroundTintList = ColorStateList.valueOf(Color.parseColor("#6D28D9"))
                setOnClickListener { load(url) }
            }
            val p = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT
            )
            p.setMargins(0, 0, dp(4), 0)
            siteRow.addView(b, p)
        }
        siteScroll.addView(siteRow)
        root.addView(siteScroll)

        webView = WebView(this)
        root.addView(webView, LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f
        ))

        val bottom = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setBackgroundColor(Color.parseColor("#16121F"))
            setPadding(dp(6), dp(6), dp(6), dp(6))
        }

        val btnBack = Button(this).apply {
            text = "◀"
            setTextColor(Color.parseColor("#A78BFA"))
            backgroundTintList = ColorStateList.valueOf(Color.parseColor("#1E1930"))
            setOnClickListener { if (webView.canGoBack()) webView.goBack() }
        }
        val btnRefresh = Button(this).apply {
            text = "⟳"
            setTextColor(Color.WHITE)
            backgroundTintList = ColorStateList.valueOf(Color.parseColor("#7C3AED"))
            setOnClickListener { webView.reload(); log("إعادة تحميل") }
        }
        btnAuto = Button(this).apply {
            text = "مراقبة: متوقفة"
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 10f)
            setTextColor(Color.WHITE)
            backgroundTintList = ColorStateList.valueOf(Color.parseColor("#EF4444"))
            setOnClickListener { toggleAuto() }
        }
        val btnCopy = Button(this).apply {
            text = "نسخ"
            setTextColor(Color.WHITE)
            backgroundTintList = ColorStateList.valueOf(Color.parseColor("#22C55E"))
            setOnClickListener {
                val c = tvCode.text.toString()
                if (c != "— — —") { copy(c); log("تم نسخ: $c") }
                else log("لا يوجد كود بعد")
            }
        }

        val lp1 = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        lp1.setMargins(0, 0, dp(3), 0)
        val lp2 = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 2f)
        lp2.setMargins(0, 0, dp(3), 0)

        bottom.addView(btnBack, lp1)
        bottom.addView(btnRefresh, lp1)
        bottom.addView(btnAuto, lp2)
        bottom.addView(btnCopy, lp2)

        root.addView(bottom)

        setContentView(root)
    }

    private fun setupWebView() {
        val s = webView.settings
        s.javaScriptEnabled = true
        s.domStorageEnabled = true
        s.databaseEnabled = true
        s.loadWithOverviewMode = true
        s.useWideViewPort = true
        s.builtInZoomControls = true
        s.displayZoomControls = false
        s.setSupportZoom(true)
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

    private fun decodeJs(raw: String): String {
        var s = raw
        if (s.startsWith("\"") && s.endsWith("\"")) s = s.substring(1, s.length - 1)
        return s.replace("\\n", "\n").replace("\\r", "\r").replace("\\t", "\t")
            .replace("\\\"", "\"").replace("\\\\", "\\")
            .replace("\\u003c", "<").replace("\\u003e", ">").replace("\\u0026", "&")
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

    private fun log(s: String) { tvStatus.text = "› $s" }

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