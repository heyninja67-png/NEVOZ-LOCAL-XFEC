package com.nevoz.app.windows

import android.app.Activity
import android.app.AlertDialog
import android.app.Dialog
import android.app.DownloadManager
import android.content.Intent
import android.content.pm.ActivityInfo
import android.graphics.Color
import android.graphics.Typeface
import android.os.Bundle
import android.os.Environment
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.view.inputmethod.InputMethodManager
import android.content.Context
import android.widget.Button
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.TextView
import android.widget.Toast
import android.webkit.WebView
import android.webkit.WebViewClient
import android.webkit.WebChromeClient
import android.net.Uri
import android.util.TypedValue
import android.text.Editable
import android.text.TextWatcher
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.math.min

class NevozWindowsVmActivity : Activity(), NevozVncClient.Listener {
    companion object {
        private const val REQUEST_WINDOWS_ISO = 4102
        private const val BG = 0xff071a33.toInt()
        private const val PANEL = 0xe6102945.toInt()
        private const val WHITE = 0xfff3f8ff.toInt()
        private const val MUTED = 0xffb6cbe0.toInt()
        private const val CYAN = 0xff82e5f4.toInt()
        private const val GREEN = 0xff7ce4b7.toInt()
        private const val RED = 0xffff8795.toInt()
    }

    private val main = Handler(Looper.getMainLooper())
    private val worker = Executors.newSingleThreadExecutor()
    private val controller by lazy { NevozWindowsVmController(this) }
    private var vnc: NevozVncClient? = null
    private var isConnecting = AtomicBoolean(false)
    private var rightClick = false
    private var keyboardVisible = false
    private var retryCount = 0
    private var vncConnected = false
    private var windowsBootedFromDisk = false
    private var isoDownloadId: Long = -1L
    private var isoDownloadPoll: Runnable? = null
    private var microsoftPortal: Dialog? = null

    private lateinit var status: TextView
    private lateinit var headerState: TextView
    private lateinit var details: TextView
    private lateinit var machineInfo: TextView
    private lateinit var progress: ProgressBar
    private lateinit var setupOverlay: FrameLayout
    private lateinit var setupPercent: TextView
    private lateinit var setupHeading: TextView
    private lateinit var setupMessage: TextView
    private lateinit var setupProgress: ProgressBar
    private lateinit var setupSteps: List<TextView>
    private lateinit var setupAction: Button
    private var setupStage: Int = 0
    private var setupChooseIsoAction: Boolean = false
    private var setupActionCallback: (() -> Unit)? = null
    private lateinit var installQemu: Button
    private lateinit var chooseIso: Button
    private lateinit var makeDisk: Button
    private lateinit var installWindows: Button
    private lateinit var openWindows: Button
    private lateinit var firefoxButton: Button
    private lateinit var stopWindows: Button
    private lateinit var rightMouse: Button
    private lateinit var keyboardToggle: Button
    private lateinit var ctrlAltDel: Button
    private lateinit var display: ImageView
    private lateinit var input: EditText
    private lateinit var displayPanel: FrameLayout
    private lateinit var controlPanel: LinearLayout
    private lateinit var placeholder: FrameLayout
    private lateinit var installWindowsAction: Button
    private lateinit var openWindowsAction: Button
    private lateinit var page: LinearLayout

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        enableFullscreen()
        buildScreen()
        refreshState()
    }

    private fun enableFullscreen() {
        window.statusBarColor = BG
        window.navigationBarColor = BG
        window.decorView.systemUiVisibility =
            View.SYSTEM_UI_FLAG_FULLSCREEN or
            View.SYSTEM_UI_FLAG_HIDE_NAVIGATION or
            View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY or
            View.SYSTEM_UI_FLAG_LAYOUT_STABLE or
            View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN or
            View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) enableFullscreen()
    }

    private fun buildScreen() {
        page = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(18), dp(10), dp(18), dp(10))
            background = android.graphics.drawable.GradientDrawable(
                android.graphics.drawable.GradientDrawable.Orientation.TL_BR,
                intArrayOf(0xff071326.toInt(), 0xff0b1e39.toInt(), 0xff102b49.toInt())
            )
        }

        val header = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val brand = assetImage("nevoz-wordmark.png").apply {
            contentDescription = "NEVOZ"
        }
        header.addView(brand, LinearLayout.LayoutParams(dp(112), dp(38)))
        header.addView(text("WINDOWS 10  /  PC VIRTUAL", 9f, MUTED, true),
            LinearLayout.LayoutParams(0, dp(34), 1f))
        headerState = text("●  CONFIGURAÇÃO", 8f, GREEN, true).apply {
            gravity = Gravity.CENTER
            setPadding(dp(12), dp(7), dp(12), dp(7))
            background = round(0x222bd49a, 30, 0x6659d7ae)
        }
        header.addView(headerState, LinearLayout.LayoutParams(-2, dp(30)))
        val back = button("VOLTAR").apply {
            textSize = 9f
            setCompoundDrawablesWithIntrinsicBounds(0, 0, 0, 0)
        }
        val backParams = LinearLayout.LayoutParams(dp(86), dp(34))
        backParams.leftMargin = dp(10)
        header.addView(back, backParams)
        back.setOnClickListener { finish() }
        page.addView(header, LinearLayout.LayoutParams(-1, dp(42)))

        val workingArea = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
        }
        val side = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(12), dp(8), dp(12), dp(8))
            background = round(0xdd102944.toInt(), 20, 0x557ba8ca)
        }
        workingArea.addView(side, LinearLayout.LayoutParams(dp(276), -1))

        side.addView(text("WINDOWS 10", 17f, WHITE, true),
            LinearLayout.LayoutParams(-1, dp(22)))
        side.addView(text("x64  ·  ISO REAL  ·  QEMU LOCAL", 8f, CYAN, true),
            LinearLayout.LayoutParams(-1, dp(16)))

        status = text("Tudo pronto para começar", 9f, CYAN, true).apply {
            setPadding(dp(9), dp(6), dp(9), dp(6))
            background = round(0x332a9bc5, 9, 0x6655b5d9)
        }
        val statusParams = LinearLayout.LayoutParams(-1, dp(25))
        statusParams.topMargin = dp(9)
        side.addView(status, statusParams)

        details = text(
            "Prepare o QEMU, selecione a ISO original e crie o disco virtual. O desempenho depende da aceleração disponível no aparelho.",
            8.5f, MUTED, false
        )
        details.setLineSpacing(dp(2).toFloat(), 1f)
        val detailParams = LinearLayout.LayoutParams(-1, dp(30))
        detailParams.topMargin = dp(6)
        side.addView(details, detailParams)

        progress = ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal).apply {
            max = 100
            progress = 0
            visibility = View.GONE
        }
        side.addView(progress, LinearLayout.LayoutParams(-1, dp(4)))

        side.addView(sectionLabel("CONFIGURAÇÃO"), LinearLayout.LayoutParams(-1, dp(18)))
        installQemu = Button(this)
        chooseIso = Button(this)
        makeDisk = Button(this)
        stepCard(side, "01", "Motor QEMU", "Preparar o emulador do PC", "BAIXAR QEMU", installQemu)
        stepCard(side, "02", "ISO do Windows", "Selecionar sua imagem original", "ESCOLHER ISO", chooseIso)
        stepCard(side, "03", "Disco virtual", "Espaço reservado de 40 GB", "CRIAR DISCO", makeDisk)

        val divider = View(this).apply { setBackgroundColor(0x337ca4c6) }
        val dividerParams = LinearLayout.LayoutParams(-1, dp(1))
        dividerParams.topMargin = dp(4)
        dividerParams.bottomMargin = dp(4)
        side.addView(divider, dividerParams)

        installWindowsAction = actionButton("INSTALAR WINDOWS", true)
        installWindows = installWindowsAction
        val installParams = LinearLayout.LayoutParams(-1, dp(32))
        side.addView(installWindowsAction, installParams)
        openWindowsAction = actionButton("INICIAR WINDOWS", false)
        openWindows = openWindowsAction
        val openParams = LinearLayout.LayoutParams(-1, dp(30))
        openParams.topMargin = dp(6)
        side.addView(openWindowsAction, openParams)

        val foot = text("EMULAÇÃO x64  ·  PODE SER LENTA SEM KVM", 7f, 0xffffd69b.toInt(), true)
        foot.gravity = Gravity.CENTER
        val footParams = LinearLayout.LayoutParams(-1, dp(18))
        footParams.topMargin = dp(2)
        side.addView(foot, footParams)
        machineInfo = text("VER DIAGNÓSTICO DO QEMU", 7f, CYAN, true).apply {
            gravity = Gravity.CENTER
            setOnClickListener { showDiagnostics() }
        }
        side.addView(machineInfo, LinearLayout.LayoutParams(-1, dp(18)))

        displayPanel = FrameLayout(this).apply {
            background = round(0xff071326.toInt(), 22, 0x667ba8ca)
            clipToOutline = true
        }
        val displayParams = LinearLayout.LayoutParams(0, -1, 1f)
        displayParams.leftMargin = dp(12)
        workingArea.addView(displayPanel, displayParams)

        display = ImageView(this).apply {
            scaleType = ImageView.ScaleType.FIT_CENTER
            setBackgroundColor(Color.BLACK)
            contentDescription = "Área de trabalho real do Windows 10"
        }
        displayPanel.addView(display, FrameLayout.LayoutParams(-1, -1))
        display.setOnTouchListener { view, event -> handleDisplayTouch(view, event) }

        placeholder = FrameLayout(this).apply {
            background = round(0xff071326.toInt(), 22, 0xff345a7d.toInt())
        }
        val wallpaper = ImageView(this).apply {
            scaleType = ImageView.ScaleType.CENTER_CROP
            contentDescription = "Arte de fundo da área Windows do NEVOZ"
            try {
                assets.open("windows-ambient.png").use { stream ->
                    setImageDrawable(android.graphics.drawable.Drawable.createFromStream(stream, null))
                }
            } catch (_: Exception) {
                setBackgroundColor(0xff071326.toInt())
            }
        }
        placeholder.addView(wallpaper, FrameLayout.LayoutParams(-1, -1))
        val shade = View(this).apply {
            background = android.graphics.drawable.GradientDrawable(
                android.graphics.drawable.GradientDrawable.Orientation.TL_BR,
                intArrayOf(0xc8041025.toInt(), 0x6206122a, 0xe6050d1b.toInt())
            )
        }
        placeholder.addView(shade, FrameLayout.LayoutParams(-1, -1))

        val welcome = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(dp(24), dp(20), dp(24), dp(54))
        }
        val eyebrow = text("NEVOZ  /  SEU PC LOCAL", 8f, CYAN, true).apply {
            gravity = Gravity.CENTER
            letterSpacing = 0.16f
        }
        welcome.addView(eyebrow, LinearLayout.LayoutParams(-1, dp(18)))
        val mark = assetImage("windows10.png").apply {
            scaleType = ImageView.ScaleType.FIT_CENTER
            contentDescription = "Windows 10"
        }
        welcome.addView(mark, LinearLayout.LayoutParams(dp(76), dp(70)))
        val welcomeTitle = text("Seu espaço Windows", 24f, WHITE, true).apply {
            gravity = Gravity.CENTER
            letterSpacing = -0.02f
        }
        val titleParams = LinearLayout.LayoutParams(-1, dp(40))
        titleParams.topMargin = dp(10)
        welcome.addView(welcomeTitle, titleParams)
        val welcomeSub = text(
            "Instale pela ISO original e volte a iniciar pelo disco virtual.",
            10f, 0xffd0e2f3.toInt(), false
        ).apply { gravity = Gravity.CENTER }
        welcome.addView(welcomeSub, LinearLayout.LayoutParams(-1, dp(25)))
        val chip = text("WINDOWS 10  ·  x64  ·  QEMU", 8f, CYAN, true).apply {
            gravity = Gravity.CENTER
            setPadding(dp(14), dp(8), dp(14), dp(8))
            background = round(0x3324a9d6, 30, 0x6654bce5)
        }
        val chipParams = LinearLayout.LayoutParams(-2, dp(31))
        chipParams.topMargin = dp(14)
        welcome.addView(chip, chipParams)
        val welcomeHint = text(
            "A tela real do Windows será exibida aqui quando a conexão estiver pronta.",
            8.5f, 0xffb9cde2.toInt(), false
        ).apply { gravity = Gravity.CENTER }
        val hintParams = LinearLayout.LayoutParams(-1, dp(24))
        hintParams.topMargin = dp(10)
        welcome.addView(welcomeHint, hintParams)
        placeholder.addView(welcome, FrameLayout.LayoutParams(-1, -1))
        displayPanel.addView(placeholder, FrameLayout.LayoutParams(-1, -1))

        controlPanel = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            setPadding(dp(8), dp(6), dp(8), dp(6))
            background = round(0xee0a1d32.toInt(), 16, 0x667ca9c9)
            visibility = View.GONE
        }
        val controlsParams = FrameLayout.LayoutParams(-2, dp(48), Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL)
        controlsParams.bottomMargin = dp(12)
        displayPanel.addView(controlPanel, controlsParams)

        keyboardToggle = smallButton("⌨  TECLADO")
        rightMouse = smallButton("◉  CLIQUE DIREITO")
        ctrlAltDel = smallButton("CTRL + ALT + DEL")
        stopWindows = smallButton("⏻  DESLIGAR")
        firefoxButton = smallButton("INSTALAR FIREFOX")
        firefoxButton.visibility = View.GONE
        listOf(keyboardToggle, rightMouse, ctrlAltDel, firefoxButton, stopWindows).forEachIndexed { index, item ->
            val p = LinearLayout.LayoutParams(-2, -1)
            if (index > 0) p.leftMargin = dp(6)
            controlPanel.addView(item, p)
        }
        keyboardToggle.setOnClickListener { toggleKeyboard() }
        rightMouse.setOnClickListener {
            rightClick = !rightClick
            rightMouse.text = if (rightClick) "◉  DIREITO ATIVO" else "◉  CLIQUE DIREITO"
        }
        ctrlAltDel.setOnClickListener { vnc?.sendCtrlAltDelete() }
        stopWindows.setOnClickListener { stopVm() }

        input = EditText(this).apply {
            setSingleLine(true)
            textSize = 12f
            setTextColor(WHITE)
            setHintTextColor(MUTED)
            hint = "Digite no Windows…"
            visibility = View.GONE
            setPadding(dp(12), 0, dp(12), 0)
            setBackground(round(0xff142c49.toInt(), 10, 0xff47769b.toInt()))
        }
        val keyboardParams = LinearLayout.LayoutParams(-1, dp(38))
        keyboardParams.topMargin = dp(6)

        page.addView(workingArea, LinearLayout.LayoutParams(-1, 0, 1f))
        page.addView(input, keyboardParams)

        input.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
            override fun afterTextChanged(editable: Editable?) {
                val value = editable?.toString().orEmpty()
                if (value.isNotEmpty()) {
                    value.forEach { vnc?.sendCharacter(it) }
                    input.removeTextChangedListener(this)
                    input.setText("")
                    input.setSelection(0)
                    input.addTextChangedListener(this)
                }
            }
        })
        input.setOnKeyListener { _, keyCode, event ->
            if (event.action != KeyEvent.ACTION_DOWN) return@setOnKeyListener false
            when (keyCode) {
                KeyEvent.KEYCODE_DEL -> { sendKey(0xff08); true }
                KeyEvent.KEYCODE_ENTER -> { sendKey(0xff0d); true }
                KeyEvent.KEYCODE_TAB -> { sendKey(0xff09); true }
                else -> false
            }
        }

        setupOverlay = buildSetupOverlay()
        val rootView = FrameLayout(this)
        rootView.addView(page, FrameLayout.LayoutParams(-1, -1))
        rootView.addView(setupOverlay, FrameLayout.LayoutParams(-1, -1))
        setContentView(rootView)

        installQemu.setOnClickListener { installQemu() }
        chooseIso.setOnClickListener { showIsoOptions() }
        makeDisk.setOnClickListener { createDisk() }
        installWindowsAction.setOnClickListener { startVm(true) }
        openWindowsAction.setOnClickListener { startVm(false) }
        firefoxButton.setOnClickListener { installFirefox() }
    }

    private fun buildSetupOverlay(): FrameLayout {
        val overlay = FrameLayout(this).apply {
            visibility = View.GONE
            background = round(0xff061326.toInt(), 0, 0xff244c70.toInt())
        }
        val art = assetImage("windows-ambient.png").apply {
            scaleType = ImageView.ScaleType.CENTER_CROP
            contentDescription = "Arte de preparação NEVOZ Windows"
        }
        overlay.addView(art, FrameLayout.LayoutParams(-1, -1))
        val shade = View(this).apply {
            background = android.graphics.drawable.GradientDrawable(
                android.graphics.drawable.GradientDrawable.Orientation.TL_BR,
                intArrayOf(0xd9071428.toInt(), 0x94071329.toInt(), 0xf0061021.toInt())
            )
        }
        overlay.addView(shade, FrameLayout.LayoutParams(-1, -1))

        val content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(28), dp(18), dp(28), dp(20))
        }
        overlay.addView(content, FrameLayout.LayoutParams(-1, -1))

        val header = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val logo = assetImage("nevoz-wordmark.png").apply {
            contentDescription = "NEVOZ"
        }
        header.addView(logo, LinearLayout.LayoutParams(dp(126), dp(38)))
        header.addView(text("WINDOWS 10  /  INSTALAÇÃO", 9f, MUTED, true),
            LinearLayout.LayoutParams(0, dp(32), 1f))
        val live = text("NEVOZ SETUP", 8f, CYAN, true).apply {
            gravity = Gravity.CENTER
            setPadding(dp(13), dp(7), dp(13), dp(7))
            background = round(0x3328bce2, 30, 0x8856d7f0.toInt())
        }
        header.addView(live, LinearLayout.LayoutParams(-2, dp(30)))
        content.addView(header, LinearLayout.LayoutParams(-1, dp(44)))

        val body = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val intro = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(0, dp(8), dp(22), dp(8))
        }
        intro.addView(text("SEU PC. SUA EXPERIÊNCIA.", 8f, CYAN, true),
            LinearLayout.LayoutParams(-1, dp(22)))
        intro.addView(text("Preparando seu\nWindows.", 27f, WHITE, true),
            LinearLayout.LayoutParams(-1, dp(78)))
        val introText = text(
            "O NEVOZ está preparando a máquina virtual e organizando os arquivos necessários.",
            10f, 0xffc0d2e8.toInt(), false
        )
        introText.setLineSpacing(dp(3).toFloat(), 1f)
        val introParams = LinearLayout.LayoutParams(-1, dp(52))
        introParams.topMargin = dp(5)
        intro.addView(introText, introParams)
        val note = text("A ISO do Windows é obtida na Microsoft. O NEVOZ acompanha a importação e a instalação local.", 8f, 0xff9eb9d4.toInt(), false)
        note.setLineSpacing(dp(2).toFloat(), 1f)
        val noteParams = LinearLayout.LayoutParams(-1, dp(42))
        noteParams.topMargin = dp(12)
        intro.addView(note, noteParams)
        body.addView(intro, LinearLayout.LayoutParams(0, -1, 0.88f))

        val panel = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(17), dp(20), dp(16))
            background = round(0xe90b1d34.toInt(), 20, 0x8865a2ce.toInt())
            elevation = dp(12).toFloat()
        }
        panel.addView(text("PROGRESSO DA PREPARAÇÃO", 8f, CYAN, true),
            LinearLayout.LayoutParams(-1, dp(20)))
        setupPercent = text("…", 37f, WHITE, true).apply {
            gravity = Gravity.CENTER_VERTICAL
            letterSpacing = -0.04f
        }
        val percentParams = LinearLayout.LayoutParams(-1, dp(52))
        percentParams.topMargin = dp(2)
        panel.addView(setupPercent, percentParams)
        setupProgress = ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal).apply {
            max = 100
            progress = 0
            progressTintList = android.content.res.ColorStateList.valueOf(0xff55d7f2.toInt())
            indeterminateTintList = android.content.res.ColorStateList.valueOf(0xff55d7f2.toInt())
        }
        val progressParams = LinearLayout.LayoutParams(-1, dp(7))
        progressParams.topMargin = dp(3)
        panel.addView(setupProgress, progressParams)
        setupHeading = text("Preparando o QEMU…", 15f, WHITE, true)
        val headingParams = LinearLayout.LayoutParams(-1, dp(29))
        headingParams.topMargin = dp(13)
        panel.addView(setupHeading, headingParams)
        setupMessage = text("Aguarde enquanto o NEVOZ prepara o ambiente.", 9f, MUTED, false)
        setupMessage.setLineSpacing(dp(2).toFloat(), 1f)
        val messageParams = LinearLayout.LayoutParams(-1, dp(38))
        panel.addView(setupMessage, messageParams)
        setupAction = actionButton("VER DIAGNÓSTICO", false).apply {
            textSize = 8f
            setOnClickListener {
                val nextAction = setupActionCallback
                if (nextAction != null) {
                    setupActionCallback = null
                    nextAction()
                } else if (setupChooseIsoAction) {
                    setupChooseIsoAction = false
                    hideSetupOverlay()
                    chooseIsoFile()
                } else {
                    showDiagnostics()
                }
            }
        }
        val logParams = LinearLayout.LayoutParams(-1, dp(32))
        logParams.topMargin = dp(8)
        panel.addView(setupAction, logParams)
        body.addView(panel, LinearLayout.LayoutParams(0, -1, 1.12f))
        content.addView(body, LinearLayout.LayoutParams(-1, 0, 1f))

        val steps = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
        }
        val labels = listOf("01  QEMU", "02  ISO", "03  DISCO", "04  WINDOWS")
        setupSteps = labels.mapIndexed { index, label ->
            text(label, 8f, MUTED, true).apply {
                gravity = Gravity.CENTER
                setPadding(dp(5), dp(7), dp(5), dp(7))
                background = round(0x33253d58, 10, 0x66506c8a.toInt())
                val lp = LinearLayout.LayoutParams(0, dp(34), 1f)
                if (index > 0) lp.leftMargin = dp(7)
                steps.addView(this, lp)
            }
        }
        val stepParams = LinearLayout.LayoutParams(-1, dp(36))
        stepParams.topMargin = dp(12)
        content.addView(steps, stepParams)

        val footer = text(
            "Mantenha o NEVOZ aberto. O progresso mostrado corresponde às etapas executadas pelo aplicativo.",
            7.5f, 0xff9bb4cf.toInt(), false
        ).apply { gravity = Gravity.CENTER }
        val footerParams = LinearLayout.LayoutParams(-1, dp(20))
        footerParams.topMargin = dp(4)
        content.addView(footer, footerParams)
        return overlay
    }

    private fun showSetupOverlay(
        stage: Int,
        heading: String,
        message: String,
        value: Int? = null
    ) {
        setupStage = stage.coerceIn(0, 3)
        setupOverlay.visibility = View.VISIBLE
        setupAction.text = when {
            setupActionCallback != null -> "CONTINUAR"
            setupChooseIsoAction -> "SELECIONAR ISO DO WINDOWS"
            else -> "VER DIAGNÓSTICO"
        }
        setupHeading.text = heading
        setupMessage.text = message
        setupProgress.isIndeterminate = value == null
        if (value == null) {
            setupPercent.text = "…"
        } else {
            setupProgress.progress = value.coerceIn(0, 100)
            setupPercent.text = "${value.coerceIn(0, 100)}%"
        }
        setupSteps.forEachIndexed { index, item ->
            val active = index == setupStage
            val complete = index < setupStage
            item.setTextColor(if (active) CYAN else if (complete) GREEN else MUTED)
            item.background = round(
                if (active) 0x4435b9e0 else if (complete) 0x3328b98a else 0x2228405a,
                10,
                if (active) 0xaa56d7f0.toInt() else if (complete) 0x8867deb1.toInt() else 0x66506c8a.toInt()
            )
        }
    }

    private fun hideSetupOverlay() {
        setupOverlay.visibility = View.GONE
        setupChooseIsoAction = false
        setupActionCallback = null
    }

    private fun sectionLabel(value: String): TextView = text(value, 7.5f, 0xff7f9db8.toInt(), true).apply {
        letterSpacing = 0.14f
    }

    private fun stepCard(parent: LinearLayout, number: String, title: String, subtitle: String,
                         action: String, target: Button) {
        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(8), dp(4), dp(8), dp(4))
            background = round(0x66304e6c, 12, 0x446b92b5)
        }
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val index = text(number, 9f, CYAN, true).apply {
            gravity = Gravity.CENTER
            background = round(0x332ab5df, 7, 0x6659b9dc)
        }
        row.addView(index, LinearLayout.LayoutParams(dp(28), dp(25)))
        val labels = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(8), 0, 0, 0)
        }
        labels.addView(text(title, 9.5f, WHITE, true))
        labels.addView(text(subtitle, 7f, MUTED, false))
        row.addView(labels, LinearLayout.LayoutParams(0, -2, 1f))
        card.addView(row, LinearLayout.LayoutParams(-1, dp(24)))
        target.text = action
        target.textSize = 7f
        target.minHeight = dp(25)
        target.setPadding(dp(5), 0, dp(5), 0)
        target.background = round(0x99385f80.toInt(), 8, 0x667aa5c7)
        val actionParams = LinearLayout.LayoutParams(-1, dp(20))
        actionParams.topMargin = dp(3)
        card.addView(target, actionParams)
        val params = LinearLayout.LayoutParams(-1, dp(52))
        params.topMargin = dp(3)
        parent.addView(card, params)
    }

    private fun actionButton(label: String, primary: Boolean): Button = Button(this).apply {
        text = label
        textSize = 8.5f
        isAllCaps = false
        setTypeface(Typeface.DEFAULT, Typeface.BOLD)
        setTextColor(if (primary) 0xff06182a.toInt() else WHITE)
        setPadding(dp(8), 0, dp(8), 0)
        minHeight = dp(34)
        background = if (primary) {
            android.graphics.drawable.GradientDrawable(
                android.graphics.drawable.GradientDrawable.Orientation.LEFT_RIGHT,
                intArrayOf(0xff7de4f5.toInt(), 0xff48b8ed.toInt())
            ).apply { cornerRadius = dp(11).toFloat() }
        } else round(0xff244866.toInt(), 10, 0xff5e88aa.toInt())
    }

    private fun assetImage(name: String): ImageView {
        return ImageView(this).apply {
            scaleType = ImageView.ScaleType.FIT_CENTER
            try {
                assets.open(name).use { stream ->
                    setImageDrawable(android.graphics.drawable.Drawable.createFromStream(stream, null))
                }
            } catch (_: Exception) {
                setImageResource(android.R.drawable.ic_menu_view)
            }
        }
    }

    private fun windowsMark(): LinearLayout = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        gravity = Gravity.CENTER
        val colors = intArrayOf(0xff28a8ef.toInt(), 0xff48b8f0.toInt(), 0xff1684d8.toInt(), 0xff2ca5e8.toInt())
        repeat(2) { row ->
            val line = LinearLayout(this@NevozWindowsVmActivity).apply { orientation = LinearLayout.HORIZONTAL }
            repeat(2) { col ->
                val pane = View(this@NevozWindowsVmActivity).apply {
                    background = android.graphics.drawable.GradientDrawable().apply {
                        cornerRadius = dp(3).toFloat()
                        setColor(colors[row * 2 + col])
                    }
                }
                val p = LinearLayout.LayoutParams(dp(32), dp(30))
                if (col == 1) p.leftMargin = dp(4)
                if (row == 1) p.topMargin = dp(4)
                line.addView(pane, p)
            }
            addView(line)
        }
        elevation = dp(12).toFloat()
    }

    private fun showDiagnostics() {
        val log = controller.readLogTail()
        val report = buildString {
            appendLine("Motor QEMU: ${if (controller.installer.isInstalled) "instalado" else "não instalado"}")
            appendLine("Aceleração: ${controller.acceleratorLabel()}")
            appendLine("Máquina virtual: ${if (controller.isRunning) "em execução" else "desligada"}")
            appendLine("Tela VNC: ${if (vncConnected) "conectada" else "sem conexão"}")
            appendLine("ISO: ${if (controller.isoFile.isFile) "selecionada" else "não selecionada"}")
            appendLine("Disco: ${if (controller.diskFile.isFile) "criado" else "não criado"}")
            appendLine()
            appendLine("ÚLTIMAS MENSAGENS DO QEMU")
            append(log.ifBlank { "Ainda não há mensagens no log." })
        }
        AlertDialog.Builder(this)
            .setTitle("Diagnóstico da máquina virtual")
            .setMessage(report)
            .setPositiveButton("FECHAR", null)
            .show()
    }

    private fun installFirefox() {
        val client = vnc
        if (!controller.isRunning || !vncConnected || !windowsBootedFromDisk || client == null) {
            toast("Conclua a instalação do Windows e abra pelo disco antes de instalar o Firefox")
            return
        }

        AlertDialog.Builder(this)
            .setTitle("Firefox 64-bit para Windows")
            .setMessage(
                "O NEVOZ vai baixar o instalador oficial da Mozilla pela internet do Windows " +
                    "e executar a instalação silenciosa dentro do Windows 10. Mantenha a máquina " +
                    "virtual conectada à internet."
            )
            .setNegativeButton("CANCELAR", null)
            .setPositiveButton("INSTALAR") { _, _ ->
                // Open Windows Run and execute the official Mozilla 64-bit installer.
                client.sendKey(0xffeb, true) // Super_L / Windows key
                client.sendCharacter('r')
                client.sendKey(0xffeb, false)
                details.text = "Solicitando a instalação do Firefox dentro do Windows…"
                main.postDelayed({
                    if (controller.isRunning && vncConnected && vnc === client) {
                        val command = "powershell -NoProfile -Command \"[Net.ServicePointManager]::SecurityProtocol=3072;\$p=\$env:TEMP+'\\NEVOZ-Firefox.exe';(New-Object Net.WebClient).DownloadFile('https://download.mozilla.org/?product=firefox-latest&os=win64&lang=pt-BR',\$p);Start-Process -FilePath \$p -ArgumentList '/S' -Wait\""
                        command.forEach { character -> client.sendCharacter(character) }
                        client.sendKey(0xff0d, true)
                        client.sendKey(0xff0d, false)
                        details.text = "Comando enviado ao Windows. O Firefox será baixado e instalado; aguarde o download terminar."
                    }
                }, 1000)
            }
            .show()
    }

    private fun installQemu() {
        if (controller.installer.isInstalled) {
            toast("QEMU já está instalado")
            refreshState()
            return
        }
        setBusy(true, "Baixando o motor QEMU…")
        worker.execute {
            val result = kotlinx.coroutines.runBlocking {
                controller.installer.installQemu { value, message ->
                    main.post {
                        progress.progress = value
                        details.text = message
                        showSetupOverlay(0, "Baixando o motor QEMU", message, value)
                    }
                }
            }
            main.post {
                setBusy(false, result.fold({ "QEMU pronto" }, { "Falha ao instalar QEMU" }))
                details.text = result.fold(
                    { "Motor instalado. Baixe a ISO oficial ou selecione uma já salva." },
                    { it.message ?: "Não foi possível instalar o motor." }
                )
                refreshState()
            }
        }
    }

    private fun showIsoOptions() {
        AlertDialog.Builder(this)
            .setTitle("Windows 10 oficial")
            .setMessage("O NEVOZ pode baixar a ISO diretamente da página oficial da Microsoft e importá-la automaticamente. Não será necessário procurar o arquivo no armazenamento.")
            .setPositiveButton("BAIXAR PELO NEVOZ") { _, _ -> showMicrosoftIsoPortal() }
            .setNeutralButton("USAR ISO JÁ BAIXADA") { _, _ -> chooseIsoFile() }
            .setNegativeButton("CANCELAR", null)
            .show()
    }

    private fun showMicrosoftIsoPortal() {
        val dialog = Dialog(this)
        val shell = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(0xff071629.toInt())
        }
        val toolbar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(12), dp(6), dp(8), dp(6))
            background = round(0xff0e2945.toInt(), 0, 0xff476d8f.toInt())
        }
        val title = text("MICROSOFT  /  WINDOWS 10 ISO", 8.5f, WHITE, true)
        toolbar.addView(title, LinearLayout.LayoutParams(0, dp(34), 1f))
        val external = smallButton("NAVEGADOR")
        external.setOnClickListener {
            setupChooseIsoAction = true
            showSetupOverlay(1, "Baixe a ISO oficial na Microsoft",
                "Depois do download no navegador, volte ao NEVOZ e toque em SELECIONAR ISO DO WINDOWS.")
            try {
                startActivity(Intent(Intent.ACTION_VIEW,
                    Uri.parse("https://www.microsoft.com/pt-br/software-download/windows10ISO")))
                dialog.dismiss()
            } catch (_: Exception) {
                setupChooseIsoAction = false
                hideSetupOverlay()
                toast("Não foi possível abrir o navegador")
            }
        }
        toolbar.addView(external, LinearLayout.LayoutParams(dp(92), dp(32)))
        val close = smallButton("FECHAR")
        val closeParams = LinearLayout.LayoutParams(dp(72), dp(32))
        closeParams.leftMargin = dp(6)
        toolbar.addView(close, closeParams)
        close.setOnClickListener { dialog.dismiss() }
        shell.addView(toolbar, LinearLayout.LayoutParams(-1, dp(46)))

        val web = WebView(this)
        web.settings.javaScriptEnabled = true
        web.settings.domStorageEnabled = true
        web.settings.loadsImagesAutomatically = true
        web.settings.javaScriptCanOpenWindowsAutomatically = true
        web.settings.setSupportMultipleWindows(false)
        web.webViewClient = WebViewClient()
        web.webChromeClient = WebChromeClient()
        android.webkit.CookieManager.getInstance().setAcceptCookie(true)
        android.webkit.CookieManager.getInstance().setAcceptThirdPartyCookies(web, true)
        web.setDownloadListener { url, userAgent, contentDisposition, mimeType, contentLength ->
            enqueueWindowsIsoDownload(url, userAgent, mimeType, contentLength)
            dialog.dismiss()
        }
        shell.addView(web, LinearLayout.LayoutParams(-1, 0, 1f))
        dialog.setContentView(shell)
        dialog.setOnDismissListener {
            try { web.stopLoading(); web.destroy() } catch (_: Exception) {}
            if (microsoftPortal === dialog) microsoftPortal = null
        }
        dialog.show()
        dialog.window?.setBackgroundDrawableResource(android.R.color.transparent)
        dialog.window?.setLayout(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT
        )
        microsoftPortal = dialog
        web.loadUrl("https://www.microsoft.com/pt-br/software-download/windows10ISO")
    }

    private fun enqueueWindowsIsoDownload(
        url: String,
        userAgent: String?,
        mimeType: String?,
        contentLength: Long
    ) {
        val sizeHint = if (contentLength > 0L) {
            String.format(java.util.Locale.US, " · %.1f GB", contentLength / 1073741824.0)
        } else ""
        val uri = try { Uri.parse(url) } catch (_: Exception) { null }
        val host = uri?.host?.lowercase().orEmpty()
        val isMicrosoftHost = host == "microsoft.com" ||
            host.endsWith(".microsoft.com") ||
            host == "windows.com" ||
            host.endsWith(".windows.com")
        if (uri == null || uri.scheme != "https" || !isMicrosoftHost) {
            toast("O endereço de download não parece ser da Microsoft. Abra o site oficial e tente novamente.")
            return
        }
        try {
            val manager = getSystemService(DOWNLOAD_SERVICE) as DownloadManager
            val directory = getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS)
            directory?.mkdirs()
            val target = java.io.File(directory, "NEVOZ-Windows10-x64.iso")
            if (target.exists()) target.delete()
            val request = DownloadManager.Request(uri)
                .setTitle("ISO oficial do Windows 10")
                .setDescription("Baixando da Microsoft pelo NEVOZ$sizeHint")
                .setMimeType(mimeType ?: "application/octet-stream")
                .setAllowedOverMetered(true)
                .setAllowedOverRoaming(false)
                .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE)
                .setDestinationInExternalFilesDir(this, Environment.DIRECTORY_DOWNLOADS,
                    "NEVOZ-Windows10-x64.iso")
            userAgent?.takeIf { it.isNotBlank() }?.let {
                request.addRequestHeader("User-Agent", it)
            }
            android.webkit.CookieManager.getInstance().getCookie(url)
                ?.takeIf { it.isNotBlank() }
                ?.let { request.addRequestHeader("Cookie", it) }
            request.addRequestHeader("Referer", "https://www.microsoft.com/")
            isoDownloadId = manager.enqueue(request)
            showSetupOverlay(1, "Baixando Windows 10 da Microsoft",
                "Download oficial iniciado. O NEVOZ acompanhará o progresso e importará a ISO automaticamente.")
            setupChooseIsoAction = false
            pollWindowsIsoDownload(isoDownloadId)
        } catch (error: Exception) {
            toast("Não foi possível iniciar o download: ${error.message ?: "erro desconhecido"}")
        }
    }

    private fun pollWindowsIsoDownload(downloadId: Long) {
        isoDownloadPoll?.let { main.removeCallbacks(it) }
        val manager = getSystemService(DOWNLOAD_SERVICE) as DownloadManager
        val poll = object : Runnable {
            override fun run() {
                if (isFinishing || downloadId != isoDownloadId) return
                val query = DownloadManager.Query().setFilterById(downloadId)
                val cursor = try { manager.query(query) } catch (_: Exception) { null }
                if (cursor == null) {
                    showSetupOverlay(1, "Verificando download",
                        "Aguarde enquanto o Android confirma o estado do arquivo.")
                    main.postDelayed(this, 900)
                    return
                }
                var finished = false
                var successful = false
                var reason = 0
                var percent: Int? = null
                cursor.use {
                    if (it.moveToFirst()) {
                        val statusIndex = it.getColumnIndex(DownloadManager.COLUMN_STATUS)
                        val totalIndex = it.getColumnIndex(DownloadManager.COLUMN_TOTAL_SIZE_BYTES)
                        val currentIndex = it.getColumnIndex(DownloadManager.COLUMN_BYTES_DOWNLOADED_SO_FAR)
                        val reasonIndex = it.getColumnIndex(DownloadManager.COLUMN_REASON)
                        val statusValue = if (statusIndex >= 0) it.getInt(statusIndex) else -1
                        val total = if (totalIndex >= 0) it.getLong(totalIndex) else -1L
                        val current = if (currentIndex >= 0) it.getLong(currentIndex) else 0L
                        if (total > 0) percent = (current * 100L / total).toInt().coerceIn(0, 100)
                        if (statusValue == DownloadManager.STATUS_SUCCESSFUL) {
                            finished = true
                            successful = true
                        } else if (statusValue == DownloadManager.STATUS_FAILED) {
                            finished = true
                            reason = if (reasonIndex >= 0) it.getInt(reasonIndex) else 0
                        }
                    } else {
                        finished = true
                        reason = -1
                    }
                }
                when {
                    successful -> importDownloadedWindowsIso(downloadId, manager)
                    finished -> {
                        isoDownloadId = -1L
                        showSetupOverlay(1, "Download não concluído",
                            "A Microsoft/Android informou o código $reason. Verifique a conexão e tente novamente.")
                        setupAction.text = "VER DIAGNÓSTICO"
                        toast("Falha ao baixar a ISO do Windows")
                    }
                    else -> {
                        showSetupOverlay(1, "Baixando Windows 10 da Microsoft",
                            "O arquivo está sendo baixado diretamente do servidor oficial.",
                            percent)
                        main.postDelayed(this, 650)
                    }
                }
            }
        }
        isoDownloadPoll = poll
        main.post(poll)
    }

    private fun importDownloadedWindowsIso(downloadId: Long, manager: DownloadManager) {
        isoDownloadId = -1L
        val uri = manager.getUriForDownloadedFile(downloadId)
        if (uri == null) {
            showSetupOverlay(1, "Download concluído, mas sem arquivo",
                "O Android não retornou o arquivo baixado. Abra o diagnóstico para verificar o armazenamento.")
            return
        }
        setBusy(true, "Importando a ISO baixada…")
        worker.execute {
            val result = controller.copyWindowsIso(uri) { value ->
                main.post {
                    showSetupOverlay(1, "Importando a ISO do Windows",
                        "Copiando e preparando a imagem oficial no armazenamento privado do NEVOZ.", value)
                }
            }
            main.post {
                if (result.isSuccess) manager.remove(downloadId)
                setBusy(false, result.fold({ "ISO pronta" }, { "Falha ao importar ISO" }))
                details.text = result.fold(
                    { "ISO oficial importada automaticamente. Agora crie o disco virtual e instale o Windows." },
                    { it.message ?: "Não foi possível importar a ISO baixada." }
                )
                if (result.isSuccess) {
                    setupChooseIsoAction = false
                    showSetupOverlay(2, "ISO pronta",
                        "A imagem foi importada. O próximo passo é criar o disco virtual de 40 GB.")
                    setupActionCallback = {
                        hideSetupOverlay()
                        createDisk()
                    }
                    setupAction.text = "CONTINUAR"
                }
                refreshState()
            }
        }
    }

    private fun chooseIsoFile() {
        val intent = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE)
            type = "*/*"
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        @Suppress("DEPRECATION")
        startActivityForResult(intent, REQUEST_WINDOWS_ISO)
    }

    @Deprecated("Deprecated by platform, retained for compatibility with the Android source scaffold")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode != REQUEST_WINDOWS_ISO || resultCode != RESULT_OK) return
        val uri = data?.data ?: return
        setupChooseIsoAction = false
        setBusy(true, "Copiando ISO para o armazenamento do NEVOZ…")
        worker.execute {
            val result = controller.copyWindowsIso(uri) { value ->
                main.post {
                    progress.progress = value
                    details.text = "Copiando ISO: " + value + "%"
                    showSetupOverlay(1, "Importando a ISO do Windows", "Copiando a imagem selecionada para o armazenamento privado do NEVOZ.", value)
                }
            }
            main.post {
                setBusy(false, if (result.isSuccess) "ISO pronta" else "Falha ao copiar ISO")
                details.text = result.fold(
                    { "ISO salva. Se o instalador pedir chave, escolha “Não tenho uma chave do produto” e ative depois." },
                    { it.message ?: "Não foi possível copiar a ISO." }
                )
                refreshState()
            }
        }
    }

    private fun createDisk() {
        setBusy(true, "Criando disco virtual de 40 GB…")
        worker.execute {
            val result = controller.createVirtualDisk()
            main.post {
                setBusy(false, if (result.isSuccess) "Disco pronto" else "Falha no disco")
                details.text = result.fold(
                    { "Disco virtual separado criado. Agora instale pela ISO." },
                    { it.message ?: "Não foi possível criar o disco." }
                )
                refreshState()
            }
        }
    }

    private fun startVm(bootIso: Boolean) {
        if (controller.isRunning) {
            connectVnc()
            return
        }
        if (!controller.installer.isInstalled || !controller.diskFile.isFile) {
            toast("Prepare primeiro o QEMU e o disco virtual")
            return
        }
        if (bootIso && !controller.isoFile.isFile) {
            toast("Escolha uma ISO do Windows 10 primeiro")
            return
        }
        setBusy(true, "Iniciando Windows 10…")
        worker.execute {
            val result = controller.startWindows(bootIso)
            main.post {
                if (result.isSuccess) windowsBootedFromDisk = !bootIso
                setBusy(false, result.fold({ "Conectando à tela do Windows…" }, { "Falha ao iniciar Windows" }))
                details.text = result.fold(
                    { if (bootIso) "Instalador iniciando. A chave pode ser pulada e informada depois." else "Windows iniciando pelo disco…" },
                    { it.message ?: "O QEMU não conseguiu iniciar." }
                )
                if (result.isSuccess) {
                    retryCount = 0
                    main.postDelayed({ connectVnc() }, 2500)
                }
                refreshState()
            }
        }
    }

    private fun connectVnc() {
        if (!controller.isRunning) {
            status.text = "O processo QEMU foi encerrado"
            details.text = "Verifique o log em files/windows10/qemu.log."
            refreshState()
            return
        }
        if (!isConnecting.compareAndSet(false, true)) return
        status.text = "Conectando à tela do Windows…"
        showSetupOverlay(3, "Conectando à tela do Windows", "O QEMU já iniciou. Aguarde a imagem real do instalador ou do Windows pelo VNC local.")
        headerState.text = "●  CONECTANDO TELA"
        headerState.setTextColor(CYAN)
        val client = NevozVncClient(
            NevozWindowsVmController.VNC_HOST,
            NevozWindowsVmController.VNC_PORT,
            this
        )
        vnc = client
        client.connect()
    }

    private fun stopVm() {
        vncConnected = false
        windowsBootedFromDisk = false
        firefoxButton.isEnabled = false
        vnc?.disconnect()
        vnc = null
        controller.stopWindows()
        isConnecting.set(false)
        display.setImageDrawable(null)
        display.setBackgroundColor(Color.BLACK)
        hideSetupOverlay()
        placeholder.visibility = View.VISIBLE
        controlPanel.visibility = View.GONE
        firefoxButton.visibility = View.GONE
        status.text = "Windows desligado"
        hideSetupOverlay()
        headerState.text = "●  WINDOWS DESLIGADO"
        headerState.setTextColor(MUTED)
        details.text = "O disco virtual e a ISO continuam salvos."
        refreshState()
    }

    private fun handleDisplayTouch(view: View, event: MotionEvent): Boolean {
        val bitmap = display.drawable ?: return false
        val frameWidth = bitmap.intrinsicWidth
        val frameHeight = bitmap.intrinsicHeight
        if (frameWidth <= 0 || frameHeight <= 0) return false

        val scale = min(view.width.toFloat() / frameWidth, view.height.toFloat() / frameHeight)
        val shownWidth = frameWidth * scale
        val shownHeight = frameHeight * scale
        val offsetX = (view.width - shownWidth) / 2f
        val offsetY = (view.height - shownHeight) / 2f
        val x = ((event.x - offsetX) / scale).toInt().coerceIn(0, frameWidth - 1)
        val y = ((event.y - offsetY) / scale).toInt().coerceIn(0, frameHeight - 1)
        val mask = when (event.action) {
            MotionEvent.ACTION_DOWN, MotionEvent.ACTION_MOVE -> if (rightClick) 4 else 1
            else -> 0
        }
        vnc?.sendPointer(x, y, mask)
        return true
    }

    private fun toggleKeyboard() {
        keyboardVisible = !keyboardVisible
        input.visibility = if (keyboardVisible) View.VISIBLE else View.GONE
        if (keyboardVisible) {
            input.requestFocus()
            (getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager)
                .showSoftInput(input, InputMethodManager.SHOW_IMPLICIT)
        } else {
            (getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager)
                .hideSoftInputFromWindow(input.windowToken, 0)
            display.requestFocus()
        }
    }

    private fun sendKey(keySym: Int) {
        vnc?.sendKey(keySym, true)
        vnc?.sendKey(keySym, false)
    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        if (keyboardVisible) return super.dispatchKeyEvent(event)
        if (event.action != KeyEvent.ACTION_DOWN) return super.dispatchKeyEvent(event)
        val symbol = when (event.keyCode) {
            KeyEvent.KEYCODE_DEL -> 0xff08
            KeyEvent.KEYCODE_ENTER -> 0xff0d
            KeyEvent.KEYCODE_TAB -> 0xff09
            KeyEvent.KEYCODE_ESCAPE -> 0xff1b
            KeyEvent.KEYCODE_DPAD_LEFT -> 0xff51
            KeyEvent.KEYCODE_DPAD_UP -> 0xff52
            KeyEvent.KEYCODE_DPAD_RIGHT -> 0xff53
            KeyEvent.KEYCODE_DPAD_DOWN -> 0xff54
            else -> event.unicodeChar.takeIf { it in 32..255 } ?: 0
        }
        if (symbol != 0) {
            sendKey(symbol)
            return true
        }
        return super.dispatchKeyEvent(event)
    }

    private fun refreshState() {
        headerState.text = when {
            vncConnected -> "●  TELA CONECTADA"
            controller.isRunning -> "●  QEMU ATIVO"
            controller.installer.isInstalled -> "●  MOTOR PRONTO"
            else -> "●  CONFIGURAÇÃO"
        }
        status.text = when {
            vncConnected -> "Windows conectado"
            controller.isRunning -> "QEMU ativo · aguardando imagem"
            controller.installer.isInstalled -> "Motor QEMU instalado"
            else -> "Pronto para configurar"
        }
        machineInfo.text = "QEMU  ·  ${controller.acceleratorLabel()}  ·  TOQUE PARA VER LOG"
        installQemu.isEnabled = !controller.installer.isInstalled
        chooseIso.isEnabled = controller.installer.isInstalled
        makeDisk.isEnabled = controller.installer.isInstalled
        installWindows.isEnabled = controller.installer.isInstalled &&
            controller.diskFile.isFile && controller.isoFile.isFile && !controller.isRunning
        openWindows.isEnabled = controller.installer.isInstalled &&
            controller.diskFile.isFile && !controller.isRunning
        stopWindows.isEnabled = controller.isRunning
        firefoxButton.isEnabled = controller.isRunning && vncConnected && windowsBootedFromDisk && !isConnecting.get()
        firefoxButton.visibility = if (vncConnected && windowsBootedFromDisk) View.VISIBLE else View.GONE
        controlPanel.visibility = if (vncConnected) View.VISIBLE else View.GONE
        if (controller.installer.isInstalled && status.text.toString().startsWith("Tudo pronto")) {
            status.text = "Motor QEMU instalado"
        }
    }

    private fun setupStageFor(label: String): Int = when {
        label.contains("QEMU", ignoreCase = true) || label.contains("motor", ignoreCase = true) -> 0
        label.contains("ISO", ignoreCase = true) || label.contains("copiando", ignoreCase = true) -> 1
        label.contains("disco", ignoreCase = true) -> 2
        else -> 3
    }

    private fun setBusy(busy: Boolean, label: String) {
        status.text = label
        headerState.text = if (busy) "●  EM PREPARAÇÃO" else "●  ATUALIZANDO"
        headerState.setTextColor(if (busy) CYAN else GREEN)
        progress.visibility = if (busy) View.VISIBLE else View.GONE
        if (busy) {
            val stage = setupStageFor(label)
            showSetupOverlay(stage, label, details.text?.toString().orEmpty().ifBlank {
                "O NEVOZ está executando esta etapa. Aguarde."
            })
        } else if (controller.isRunning && !vncConnected) {
            showSetupOverlay(3, "Iniciando o Windows", "O QEMU está ativo. Aguardando a primeira imagem real do instalador ou da área de trabalho.")
        } else {
            hideSetupOverlay()
        }
        installQemu.isEnabled = !busy && !controller.installer.isInstalled
        chooseIso.isEnabled = !busy && controller.installer.isInstalled
        makeDisk.isEnabled = !busy && controller.installer.isInstalled
        installWindows.isEnabled = !busy && controller.installer.isInstalled && controller.isoFile.isFile && controller.diskFile.isFile
        openWindows.isEnabled = !busy && controller.installer.isInstalled && controller.diskFile.isFile
        stopWindows.isEnabled = !busy && controller.isRunning
        firefoxButton.isEnabled = !busy && controller.isRunning && vncConnected && windowsBootedFromDisk && !isConnecting.get()
        firefoxButton.visibility = if (!busy && vncConnected && windowsBootedFromDisk) View.VISIBLE else View.GONE
        controlPanel.visibility = if (!busy && vncConnected) View.VISIBLE else View.GONE
    }

    override fun onConnected(width: Int, height: Int) {
        main.post {
            isConnecting.set(false)
            retryCount = 0
            vncConnected = true
            firefoxButton.isEnabled = windowsBootedFromDisk
            firefoxButton.visibility = if (windowsBootedFromDisk) View.VISIBLE else View.GONE
            controlPanel.visibility = View.VISIBLE
            status.text = "Windows conectado"
            headerState.text = "●  TELA CONECTADA"
            headerState.setTextColor(GREEN)
            details.text = "Toque na tela para controlar. Use o teclado quando precisar digitar."
            progress.visibility = View.GONE
            showSetupOverlay(3, "Tela conectada", "Recebendo a imagem real do Windows…")
        }
    }

    override fun onFrame(bitmap: android.graphics.Bitmap) {
        main.post {
            if (!isFinishing) {
                display.setImageBitmap(bitmap)
                placeholder.visibility = View.GONE
                hideSetupOverlay()
                displayPanel.invalidate()
            }
        }
    }

    override fun onError(message: String) {
        main.post {
            isConnecting.set(false)
            vncConnected = false
            firefoxButton.isEnabled = false
            firefoxButton.visibility = View.GONE
            controlPanel.visibility = View.GONE
            placeholder.visibility = View.VISIBLE
            status.text = "Tela do Windows indisponível"
            headerState.text = "●  SEM IMAGEM VNC"
            headerState.setTextColor(RED)
            details.text = message
            if (controller.isRunning) {
                showSetupOverlay(3, "Não foi possível receber a tela", message)
            }
            if (controller.isRunning && retryCount < 4) {
                retryCount++
                main.postDelayed({ connectVnc() }, 1500)
            }
        }
    }

    override fun onDisconnected() {
        main.post {
            isConnecting.set(false)
            vncConnected = false
            firefoxButton.isEnabled = false
            firefoxButton.visibility = View.GONE
            controlPanel.visibility = View.GONE
            if (!controller.isRunning) {
                placeholder.visibility = View.VISIBLE
                windowsBootedFromDisk = false
                status.text = "Windows desligado"
                headerState.text = "●  WINDOWS DESLIGADO"
                headerState.setTextColor(MUTED)
            } else {
                status.text = "QEMU ativo · VNC desconectado"
                headerState.text = "●  SEM CONEXÃO VNC"
                headerState.setTextColor(RED)
            }
        }
    }

    override fun onDestroy() {
        isoDownloadPoll?.let { main.removeCallbacks(it) }
        microsoftPortal?.dismiss()
        vnc?.disconnect()
        controller.stopWindows()
        worker.shutdownNow()
        super.onDestroy()
    }

    private fun text(value: String, size: Float, color: Int, bold: Boolean): TextView =
        TextView(this).apply {
            text = value
            textSize = size
            setTextColor(color)
            gravity = Gravity.CENTER_VERTICAL
            includeFontPadding = false
            if (bold) setTypeface(Typeface.DEFAULT, Typeface.BOLD)
        }

    private fun button(label: String): Button = Button(this).apply {
        text = label
        textSize = 8f
        isAllCaps = false
        setTextColor(WHITE)
        setPadding(dp(4), 0, dp(4), 0)
        minHeight = dp(32)
        background = round(0xff183a5a.toInt(), 9, 0xff48749a.toInt())
    }

    private fun smallButton(label: String): Button = button(label).apply {
        textSize = 7f
        setPadding(dp(3), 0, dp(3), 0)
    }

    private fun round(fill: Int, radius: Int, stroke: Int): android.graphics.drawable.GradientDrawable =
        android.graphics.drawable.GradientDrawable().apply {
            shape = android.graphics.drawable.GradientDrawable.RECTANGLE
            cornerRadius = dp(radius).toFloat()
            setColor(fill)
            setStroke(dp(1), stroke)
        }

    private fun dp(value: Int): Int =
        TypedValue.applyDimension(
            TypedValue.COMPLEX_UNIT_DIP, value.toFloat(),
            resources.displayMetrics
        ).toInt()

    private fun toast(message: String) {
        Toast.makeText(this, message, Toast.LENGTH_LONG).show()
    }
}
