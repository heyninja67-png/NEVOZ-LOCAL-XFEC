package com.nevoz.app.windows

import android.app.Activity
import android.app.AlertDialog
import android.app.DownloadManager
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
import android.content.Intent
import android.widget.Button
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.TextView
import android.widget.Toast
import android.net.Uri
import android.util.TypedValue
import android.text.Editable
import android.text.TextWatcher
import java.io.File
import java.io.FileOutputStream
import org.json.JSONObject
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.math.min

class NevozWindowsVmActivity : Activity(), NevozVncClient.Listener {
    companion object {
        private const val BG = 0xff071a33.toInt()
        private const val PANEL = 0xe6102945.toInt()
        private const val WHITE = 0xfff3f8ff.toInt()
        private const val MUTED = 0xffb6cbe0.toInt()
        private const val CYAN = 0xff82e5f4.toInt()
        private const val GREEN = 0xff7ce4b7.toInt()
        private const val RED = 0xffff8795.toInt()
        private const val REQUEST_IMPORT_ISO = 7418
        private const val MIN_WINDOWS_ISO_BYTES = 1024L * 1024L * 1024L
    }

    private val main = Handler(Looper.getMainLooper())
    private val worker = Executors.newSingleThreadExecutor()
    private val controller by lazy { NevozWindowsVmController(this) }
    private var vnc: NevozVncClient? = null
    private var isConnecting = AtomicBoolean(false)
    private var rightClick = false
    private var keyboardVisible = false
    private var autoKeyboardEnabled = true
    private var displayTouchStartX = 0f
    private var displayTouchStartY = 0f
    private var displayTouchMoved = false
    private var retryCount = 0
    private var vncConnected = false
    private var windowsBootedFromDisk = false
    private var pendingDiskBootConfirmation = false
    private var isoDownloadId: Long = -1L
    private var isoDownloadPoll: Runnable? = null
    private var isoResolveInProgress = false
    private val isoVerificationRunning = AtomicBoolean(false)
    private val isoPreferences by lazy { getSharedPreferences("nevoz.windows", MODE_PRIVATE) }
    private val isoStateFile by lazy { controller.isoStateFile }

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
    private var setupActionCallback: (() -> Unit)? = null
    private lateinit var installQemu: Button
    private lateinit var chooseIso: Button
    private lateinit var makeDisk: Button
    private lateinit var installWindows: Button
    private lateinit var openWindows: Button
    private lateinit var firefoxButton: Button
    private lateinit var googleDriveButton: Button
    private lateinit var stopWindows: Button
    private lateinit var rightMouse: Button
    private lateinit var keyboardToggle: Button
    private lateinit var ctrlAltDel: Button
    private lateinit var confirmDesktop: Button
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
        autoKeyboardEnabled = isoPreferences.getBoolean("auto_keyboard", true)
        window.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE)
        enableFullscreen()
        buildScreen()
        refreshState()
        restoreWindowsIsoState()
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
            "O NEVOZ mantém a ISO salva e retoma o download após reiniciar. O disco C: é privado e só cresce conforme o Windows usa espaço.",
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
        stepCard(side, "02", "ISO do Windows", "Download oficial salvo no app", "GERENCIAR ISO", chooseIso)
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
            isFocusableInTouchMode = true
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

        keyboardToggle = smallButton(if (autoKeyboardEnabled) "⌨  AUTO: ON" else "⌨  AUTO: OFF")
        rightMouse = smallButton("◉  CLIQUE DIREITO")
        ctrlAltDel = smallButton("CTRL + ALT + DEL")
        confirmDesktop = smallButton("CONFIRMAR ÁREA DE TRABALHO")
        confirmDesktop.visibility = View.GONE
        confirmDesktop.setOnClickListener {
            if (!vncConnected || !pendingDiskBootConfirmation) return@setOnClickListener
            AlertDialog.Builder(this)
                .setTitle("Confirmar inicialização do Windows")
                .setMessage("Você está vendo a área de trabalho do Windows 10 (e não uma tela preta, BIOS ou instalador)? Só confirme se a área de trabalho estiver realmente carregada.")
                .setNegativeButton("AINDA NÃO", null)
                .setPositiveButton("SIM, ÁREA DE TRABALHO ABERTA") { _, _ ->
                    windowsBootedFromDisk = true
                    // Persist only after explicit confirmation that the real desktop is visible.
                    // A QCOW2 file or VNC connection alone is not proof of installation.
                    isoPreferences.edit().putBoolean("windows_desktop_confirmed", true).apply()
                    pendingDiskBootConfirmation = false
                    confirmDesktop.visibility = View.GONE
                    firefoxButton.isEnabled = true
                    firefoxButton.visibility = View.VISIBLE
                    googleDriveButton.isEnabled = true
                    googleDriveButton.visibility = View.VISIBLE
                    details.text = "Área de trabalho confirmada manualmente. O NEVOZ liberou os atalhos adicionais."
                }
                .show()
        }
        stopWindows = smallButton("⏻  DESLIGAR")
        firefoxButton = smallButton("INSTALAR FIREFOX")
        googleDriveButton = smallButton("☁ DRIVE")
        firefoxButton.visibility = View.GONE
        googleDriveButton.visibility = View.GONE
        listOf(keyboardToggle, rightMouse, ctrlAltDel, confirmDesktop, firefoxButton, googleDriveButton, stopWindows).forEachIndexed { index, item ->
            val p = LinearLayout.LayoutParams(-2, -1)
            if (index > 0) p.leftMargin = dp(6)
            controlPanel.addView(item, p)
        }
        keyboardToggle.setOnClickListener { toggleAutoKeyboard() }
        keyboardToggle.setOnLongClickListener { toggleKeyboard(); true }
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
                    value.codePoints().forEach { codePoint -> vnc?.sendCharacter(codePoint) }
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
        googleDriveButton.setOnClickListener { installGoogleDrive() }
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
            else -> "VER DIAGNÓSTICO"
        }
        setupHeading.text = heading
        setupMessage.text = message
        setupProgress.isIndeterminate = value == null
        if (value == null) {
            setupProgress.progress = 0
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
            appendLine("ISO: ${isoStorageLabel()}")
            appendLine("Arquivo ISO: ${if (controller.isoFile.isFile) controller.isoFile.absolutePath else "não salvo"}")
            appendLine("Disco: ${if (controller.diskFile.isFile) controller.diskFormatLabel() else "não criado"}")
            appendLine("Espaço físico ocupado pelo C:: ${if (controller.diskFile.isFile) String.format(java.util.Locale.US, "%.2f GB", controller.diskFile.length() / 1073741824.0) else "0 GB"}")
            appendLine("Arquivo de estado da ISO: ${if (isoStateFile.isFile) "salvo" else "ainda não criado"}")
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

    private fun installGoogleDrive() {
        val client = vnc
        if (!controller.isRunning || !vncConnected || !windowsBootedFromDisk || client == null) {
            toast("Inicie o Windows pelo disco virtual antes de instalar a unidade de nuvem")
            return
        }
        AlertDialog.Builder(this)
            .setTitle("Google Drive dentro do Windows")
            .setMessage(
                "O NEVOZ baixa o instalador oficial dentro do próprio Windows. " +
                    "Depois da instalação, entre na sua conta Google para criar a unidade virtual no Explorador de Arquivos. " +
                    "Ela guarda arquivos na nuvem e não compartilha as pastas pessoais do Android."
            )
            .setNegativeButton("CANCELAR", null)
            .setPositiveButton("INSTALAR DRIVE") { _, _ ->
                client.sendKey(0xffeb, true)
                client.sendCharacter('r')
                client.sendKey(0xffeb, false)
                details.text = "Abrindo o instalador oficial do Google Drive dentro do Windows…"
                main.postDelayed({
                    if (controller.isRunning && vncConnected && vnc === client) {
                        val command =
                            "powershell -NoProfile -ExecutionPolicy Bypass -Command \"[Net.ServicePointManager]::SecurityProtocol=[Net.SecurityProtocolType]::Tls12;\$ProgressPreference='SilentlyContinue';\$p=Join-Path \$env:TEMP 'GoogleDriveSetup.exe';Invoke-WebRequest -UseBasicParsing -Uri 'https://dl.google.com/drive-file-stream/GoogleDriveSetup.exe' -OutFile \$p;Start-Process -FilePath \$p\""
                        command.forEach { character -> client.sendCharacter(character) }
                        client.sendKey(0xff0d, true)
                        client.sendKey(0xff0d, false)
                        details.text = "O instalador do Google Drive foi iniciado dentro do Windows. Conclua a instalação e entre na sua conta Google."
                    }
                }, 1200)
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
                    { "QEMU e qemu-img prontos. A ISO oficial será baixada e salva pelo NEVOZ." },
                    { it.message ?: "Não foi possível instalar o motor." }
                )
                refreshState()
            }
        }
    }

    private fun showIsoOptions() {
        if (isWindowsIsoReady()) {
            AlertDialog.Builder(this)
                .setTitle("ISO oficial salva no NEVOZ")
                .setMessage(
                    "A ISO está guardada no espaço do aplicativo e continua disponível offline, " +
                        "mesmo depois de desligar o celular. O arquivo de estado mantém o histórico do download. " +
                        "O Windows instalado no disco C: não depende da ISO para iniciar."
                )
                .setPositiveButton("MANTER ISO", null)
                .setNeutralButton("APAGAR ISO E LIBERAR ESPAÇO") { _, _ -> confirmDeleteWindowsIso() }
                .setNegativeButton("FECHAR", null)
                .show()
        } else {
            val active = isoDownloadId > 0L
            AlertDialog.Builder(this)
                .setTitle("Windows 10 22H2 · x64 · Português (Brasil)")
                .setMessage(
                    "O NEVOZ solicita o link temporário diretamente à Microsoft e baixa a ISO sem abrir navegador. " +
                        "O Android mantém a transferência em segundo plano e o NEVOZ salva o ID e o estado para recuperar após reiniciar. " +
                        "O download usa somente Wi-Fi."
                )
                .setPositiveButton(if (active) "VER DOWNLOAD" else "BAIXAR / RETOMAR") { _, _ ->
                    if (active) pollWindowsIsoDownload(isoDownloadId) else startOfficialIsoDownload()
                }
                .setNeutralButton("IMPORTAR ISO BAIXADA") { _, _ -> chooseWindowsIsoFile() }
                .setNegativeButton("FECHAR", null)
                .show()
        }
    }

    private fun isoStorageLabel(): String = when {
        isWindowsIsoReady() -> "salva e pronta"
        isoDownloadId > 0L -> "download ativo/pausado"
        isoResolveInProgress -> "obtendo link oficial"
        isoStateFile.isFile -> "estado salvo"
        else -> "ainda não baixada"
    }

    private fun writeIsoState(
        state: String,
        downloadedBytes: Long = 0L,
        totalBytes: Long = 0L,
        sha256: String = "",
        error: String = ""
    ) {
        try {
            isoStateFile.parentFile?.mkdirs()
            val json = JSONObject()
                .put("schemaVersion", 1)
                .put("product", "Windows 10 22H2 Home/Pro")
                .put("architecture", "x64")
                .put("language", "pt-BR")
                .put("source", "Microsoft official software-download connector")
                .put("isoFileName", controller.isoFile.name)
                .put("downloadManagerId", isoDownloadId)
                .put("state", state)
                .put("downloadedBytes", downloadedBytes)
                .put("totalBytes", totalBytes)
                .put("sha256", sha256)
                .put("isoPresent", controller.isoFile.isFile)
                .put("updatedAtEpochMs", System.currentTimeMillis())
                .put("lastError", error)
            val temporary = File(isoStateFile.parentFile, isoStateFile.name + ".tmp")
            temporary.writeText(json.toString(2), Charsets.UTF_8)
            if (isoStateFile.exists()) isoStateFile.delete()
            if (!temporary.renameTo(isoStateFile)) {
                isoStateFile.writeText(json.toString(2), Charsets.UTF_8)
                temporary.delete()
            }
        } catch (_: Exception) { }
    }

    private fun isWindowsIsoReady(): Boolean {
        val f = controller.isoFile
        if (!f.isFile || f.length() < 1024L * 1024L * 1024L) return false
        return controller.isoFileIsLegacy || isoPreferences.getBoolean("iso_verified", false)
    }

    private fun restoreWindowsIsoState() {
        val savedId = isoPreferences.getLong("iso_download_id", -1L)
        if (savedId > 0L) {
            isoDownloadId = savedId
            writeIsoState("recovering")
            pollWindowsIsoDownload(savedId)
            return
        }
        if (controller.isoFile.isFile && controller.isoFile.length() >= 1024L * 1024L * 1024L) {
            if (isWindowsIsoReady()) {
                details.text = "ISO encontrada e salva no NEVOZ. Ela permanece disponível mesmo quando o celular fica offline ou é desligado."
                refreshState()
            } else if (!controller.isoFileIsLegacy) {
                verifyCachedWindowsIso()
            }
            return
        }
        if (!isoPreferences.getBoolean("iso_user_deleted", false)) startOfficialIsoDownload()
        else {
            details.text = "A ISO foi removida por você. O Windows e o disco C: continuam salvos; use GERENCIAR ISO para baixar novamente."
            refreshState()
        }
    }

    private fun startOfficialIsoDownload() {
        if (isWindowsIsoReady()) {
            toast("A ISO do Windows já está salva")
            refreshState()
            return
        }
        if (isoResolveInProgress || isoVerificationRunning.get()) return
        if (isoDownloadId > 0L) {
            pollWindowsIsoDownload(isoDownloadId)
            return
        }
        if (!controller.usesDownloadManager) {
            showIsoDownloadFailure("O armazenamento privado externo do aplicativo está indisponível. Libere espaço e tente novamente.")
            return
        }
        val free = controller.freeIsoBytes()
        val minimumFree = 7L * 1024L * 1024L * 1024L
        if (free < minimumFree) {
            showIsoDownloadFailure(
                "Há apenas %.1f GB livres no espaço do NEVOZ. Libere pelo menos 7 GB antes de baixar a ISO.".format(
                    free / 1073741824.0
                )
            )
            return
        }
        isoResolveInProgress = true
        isoPreferences.edit().putBoolean("iso_user_deleted", false).apply()
        setBusy(true, "Consultando a Microsoft…")
        details.text = "Solicitando um link oficial e temporário da ISO Windows 10 22H2 em Português (Brasil)."
        writeIsoState("resolving")
        val resolver = NevozWindowsIsoDownloader()
        worker.execute {
            val result = resolver.resolveWindows10X64PtBr()
            main.post {
                isoResolveInProgress = false
                if (isFinishing || isDestroyed) return@post
                val url = result.getOrNull()?.url
                if (url == null) {
                    val error = result.exceptionOrNull()?.message ?: "A Microsoft não retornou um link para a ISO."
                    if (error.contains("Sentinel", ignoreCase = true) ||
                        error.contains("request as rejected", ignoreCase = true)) {
                        showMicrosoftIsoFallback(error)
                    } else {
                        showIsoDownloadFailure(error)
                    }
                } else {
                    enqueueOfficialWindowsIso(url)
                }
            }
        }
    }

    private fun enqueueOfficialWindowsIso(url: String) {
        try {
            val uri = Uri.parse(url)
            val host = uri.host?.lowercase().orEmpty()
            val approvedHost = host == "microsoft.com" || host.endsWith(".microsoft.com") ||
                host == "windows.com" || host.endsWith(".windows.com")
            if (uri.scheme != "https" || !approvedHost || !uri.path.orEmpty().contains(".iso", true)) {
                throw IllegalStateException("O endereço recebido não é um link ISO HTTPS oficial da Microsoft.")
            }
            if (controller.isoFile.exists() && !controller.isoFileIsLegacy) controller.isoFile.delete()
            val manager = getSystemService(DOWNLOAD_SERVICE) as DownloadManager
            val request = DownloadManager.Request(uri)
                .setTitle("Windows 10 22H2 · Português (Brasil) · x64")
                .setDescription("ISO oficial da Microsoft · NEVOZ · somente Wi-Fi")
                .setMimeType("application/octet-stream")
                .setAllowedOverMetered(false)
                .setAllowedOverRoaming(false)
                .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
                .setDestinationInExternalFilesDir(this, Environment.DIRECTORY_DOWNLOADS, "NEVOZ-Windows10-x64.iso")
            request.addRequestHeader("Referer", "https://www.microsoft.com/software-download/windows10")
            request.addRequestHeader("User-Agent", "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 Chrome/131.0.0.0 Safari/537.36")
            isoDownloadId = manager.enqueue(request)
            isoPreferences.edit().putLong("iso_download_id", isoDownloadId)
                .putBoolean("iso_verified", false).putBoolean("iso_user_deleted", false).commit()
            writeIsoState("queued")
            setBusy(false, "Download oficial iniciado")
            details.text = "O Android está baixando a ISO no espaço do NEVOZ. A transferência pode continuar em segundo plano e será recuperada quando o app abrir novamente."
            showSetupOverlay(1, "Baixando Windows 10 da Microsoft",
                "Download oficial pelo Android. Se ficar sem Wi-Fi ou desligar o aparelho, o estado fica salvo para recuperar a transferência.")
            pollWindowsIsoDownload(isoDownloadId)
            refreshState()
        } catch (error: Exception) {
            showIsoDownloadFailure("Não foi possível iniciar o download: " + (error.message ?: "erro desconhecido"))
        }
    }

    private fun pollWindowsIsoDownload(downloadId: Long) {
        isoDownloadPoll?.let { main.removeCallbacks(it) }
        val manager = getSystemService(DOWNLOAD_SERVICE) as DownloadManager
        val poll = object : Runnable {
            override fun run() {
                if (isFinishing || isDestroyed || downloadId != isoDownloadId) return
                val cursor = try { manager.query(DownloadManager.Query().setFilterById(downloadId)) } catch (_: Exception) { null }
                if (cursor == null) {
                    showSetupOverlay(1, "Recuperando download", "O NEVOZ está consultando o estado que o Android salvou.")
                    main.postDelayed(this, 1500)
                    return
                }
                var statusValue = -1
                var reason = 0
                var downloaded = 0L
                var total = 0L
                var finished = false
                var successful = false
                cursor.use {
                    if (it.moveToFirst()) {
                        val si = it.getColumnIndex(DownloadManager.COLUMN_STATUS)
                        val ti = it.getColumnIndex(DownloadManager.COLUMN_TOTAL_SIZE_BYTES)
                        val ci = it.getColumnIndex(DownloadManager.COLUMN_BYTES_DOWNLOADED_SO_FAR)
                        val ri = it.getColumnIndex(DownloadManager.COLUMN_REASON)
                        statusValue = if (si >= 0) it.getInt(si) else -1
                        total = if (ti >= 0) it.getLong(ti) else -1L
                        downloaded = if (ci >= 0) it.getLong(ci) else 0L
                        reason = if (ri >= 0) it.getInt(ri) else 0
                        if (statusValue == DownloadManager.STATUS_SUCCESSFUL) {
                            finished = true
                            successful = true
                        } else if (statusValue == DownloadManager.STATUS_FAILED) finished = true
                    } else {
                        finished = true
                        reason = -1
                    }
                }
                when {
                    successful -> {
                        writeIsoState("downloaded", downloaded, total)
                        isoDownloadPoll = null
                        verifyDownloadedWindowsIso(downloadId, manager)
                    }
                    finished -> {
                        manager.remove(downloadId)
                        showIsoDownloadFailure(
                            "O Android informou o código $reason. O link da Microsoft pode ter expirado. Tente novamente para obter um link oficial novo."
                        )
                    }
                    else -> {
                        val percent = if (total > 0L) (downloaded * 100L / total).toInt().coerceIn(0, 100) else null
                        val waitingForWifi = statusValue == DownloadManager.STATUS_PAUSED &&
                            (reason == DownloadManager.PAUSED_QUEUED_FOR_WIFI ||
                                reason == DownloadManager.PAUSED_WAITING_FOR_NETWORK)
                        val paused = statusValue == DownloadManager.STATUS_PAUSED
                        val heading = when {
                            waitingForWifi -> "Aguardando Wi-Fi"
                            paused -> "Download pausado · estado salvo"
                            statusValue == DownloadManager.STATUS_PENDING -> "Download na fila do Android"
                            else -> "Baixando Windows 10 da Microsoft"
                        }
                        val message = when {
                            waitingForWifi -> "O download usa apenas Wi-Fi. Conecte-se a uma rede para continuar."
                            paused -> "O Android pausou a transferência. O NEVOZ preserva o ID para recuperar quando possível."
                            else -> "A ISO está sendo salva diretamente no espaço do NEVOZ, sem criar uma segunda cópia."
                        }
                        writeIsoState(if (paused) "paused" else "downloading", downloaded, total)
                        details.text = message
                        showSetupOverlay(1, heading, message, percent)
                        main.postDelayed(this, 1000)
                    }
                }
            }
        }
        isoDownloadPoll = poll
        main.post(poll)
    }

    private fun verifyDownloadedWindowsIso(downloadId: Long, manager: DownloadManager) {
        if (!isoVerificationRunning.compareAndSet(false, true)) return
        setBusy(true, "Verificando a ISO oficial…")
        details.text = "Download concluído. Conferindo o SHA-256 publicado pela Microsoft."
        val resolver = NevozWindowsIsoDownloader()
        worker.execute {
            val result = resolver.verifyOfficialIso(controller.isoFile) { value ->
                main.post {
                    if (!isFinishing && !isDestroyed) showSetupOverlay(
                        1, "Verificando a ISO oficial", "Conferindo a integridade do arquivo baixado.", value
                    )
                }
            }
            main.post {
                isoVerificationRunning.set(false)
                if (isFinishing || isDestroyed) return@post
                val hash = result.getOrNull()
                if (hash != null) finishOfficialIsoReady(downloadId, hash)
                else {
                    manager.remove(downloadId)
                    if (controller.isoFile.exists()) controller.isoFile.delete()
                    showIsoDownloadFailure(result.exceptionOrNull()?.message ?: "A ISO não passou na verificação oficial.")
                }
            }
        }
    }

    private fun verifyCachedWindowsIso() {
        if (!isoVerificationRunning.compareAndSet(false, true)) return
        setBusy(true, "Verificando a ISO salva…")
        val resolver = NevozWindowsIsoDownloader()
        worker.execute {
            val result = resolver.verifyOfficialIso(controller.isoFile) { value ->
                main.post {
                    if (!isFinishing && !isDestroyed) showSetupOverlay(
                        1, "Verificando a ISO salva", "Conferindo a imagem já existente no espaço do NEVOZ.", value
                    )
                }
            }
            main.post {
                isoVerificationRunning.set(false)
                if (isFinishing || isDestroyed) return@post
                val hash = result.getOrNull()
                if (hash != null) finishOfficialIsoReady(-1L, hash)
                else showIsoDownloadFailure(result.exceptionOrNull()?.message ?: "A ISO salva não passou na verificação.")
            }
        }
    }

    private fun finishOfficialIsoReady(downloadId: Long, hash: String) {
        isoDownloadId = -1L
        val editor = isoPreferences.edit().putLong("iso_download_id", -1L)
            .putBoolean("iso_verified", true).putBoolean("iso_user_deleted", false).putString("iso_sha256", hash)
        if (downloadId > 0L) editor.putLong("iso_completed_download_id", downloadId)
        editor.apply()
        writeIsoState("ready", controller.isoFile.length(), controller.isoFile.length(), hash)
        setBusy(false, "ISO oficial pronta")
        details.text = "ISO oficial verificada e salva no NEVOZ. Se o instalador pedir chave, escolha “Não tenho uma chave do produto” e ative depois. A ISO permanece disponível offline."
        setupActionCallback = { hideSetupOverlay(); createDisk() }
        showSetupOverlay(2, "ISO oficial pronta",
            "Arquivo verificado e salvo sem cópia duplicada. Crie o disco C: expansível de até 40 GB.", 100)
        refreshState()
    }

    private fun showMicrosoftIsoFallback(message: String) {
        isoResolveInProgress = false
        isoVerificationRunning.set(false)
        isoDownloadId = -1L
        isoPreferences.edit().putLong("iso_download_id", -1L).apply()
        writeIsoState("browser_fallback", error = message)
        setBusy(false, "Validação adicional da Microsoft")
        details.text = "A Microsoft recusou a solicitação automatizada. Nenhum download foi iniciado. Use a página oficial no navegador e importe a ISO depois."
        setupActionCallback = { showMicrosoftIsoFallbackOptions() }
        showSetupOverlay(1, "A Microsoft pediu validação", "O sistema de proteção da Microsoft recusou a solicitação automática. Você pode abrir a página oficial ou importar uma ISO já baixada.")
        setupAction.text = "ABRIR OPÇÕES"
        refreshState()
    }

    private fun showMicrosoftIsoFallbackOptions() {
        AlertDialog.Builder(this)
            .setTitle("Download oficial do Windows 10")
            .setMessage("Na página oficial, selecione Windows 10 22H2, Português (Brasil) e 64 bits. Quando terminar, volte ao NEVOZ e importe a ISO. O aplicativo vai conferir o SHA-256 antes de aceitá-la.")
            .setPositiveButton("ABRIR MICROSOFT") { _, _ ->
                try {
                    startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://www.microsoft.com/pt-br/software-download/windows10ISO")))
                } catch (error: Exception) {
                    toast("Não foi possível abrir a página oficial da Microsoft.")
                }
            }
            .setNeutralButton("IMPORTAR ISO BAIXADA") { _, _ -> chooseWindowsIsoFile() }
            .setNegativeButton("FECHAR", null)
            .show()
    }

    private fun chooseWindowsIsoFile() {
        try {
            val picker = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
                addCategory(Intent.CATEGORY_OPENABLE)
                type = "application/octet-stream"
                putExtra(Intent.EXTRA_MIME_TYPES, arrayOf("application/x-iso9660-image", "application/octet-stream"))
            }
            startActivityForResult(picker, REQUEST_IMPORT_ISO)
        } catch (error: Exception) {
            showIsoDownloadFailure("Não foi possível abrir o seletor de arquivos do Android.")
        }
    }

    @Deprecated("Android document picker callback")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode != REQUEST_IMPORT_ISO || resultCode != RESULT_OK) return
        val uri = data?.data ?: return
        importWindowsIso(uri)
    }

    private fun importWindowsIso(uri: Uri) {
        if (isoVerificationRunning.get() || isoResolveInProgress) return
        if (controller.freeIsoBytes() < 7L * 1024L * 1024L * 1024L) {
            showIsoDownloadFailure("Libere pelo menos 7 GB de espaço livre antes de importar a ISO.")
            return
        }
        isoVerificationRunning.set(true)
        setBusy(true, "Importando ISO oficial…")
        showSetupOverlay(1, "Importando a ISO do Windows", "Copiando o arquivo para o armazenamento do NEVOZ.")
        worker.execute {
            val temporary = File(controller.isoFile.parentFile, controller.isoFile.name + ".importing")
            try {
                temporary.parentFile?.mkdirs()
                val source = contentResolver.openInputStream(uri)
                    ?: throw IllegalStateException("O Android não conseguiu abrir o arquivo selecionado.")
                source.use { input ->
                    FileOutputStream(temporary).use { output ->
                        val buffer = ByteArray(1024 * 1024)
                        var total = 0L
                        while (true) {
                            val count = input.read(buffer)
                            if (count < 0) break
                            output.write(buffer, 0, count)
                            total += count
                            if (total > 12L * 1024L * 1024L * 1024L) {
                                throw IllegalStateException("O arquivo selecionado ultrapassa 12 GB.")
                            }
                        }
                        output.fd.sync()
                    }
                }
                if (!temporary.isFile || temporary.length() < MIN_WINDOWS_ISO_BYTES) {
                    throw IllegalStateException("O arquivo está incompleto ou não parece uma ISO do Windows.")
                }
                val checked = NevozWindowsIsoDownloader().verifyOfficialIso(temporary) { value ->
                    main.post {
                        if (!isFinishing && !isDestroyed) {
                            showSetupOverlay(1, "Verificando a ISO importada", "Conferindo o SHA-256 oficial da Microsoft.", value)
                        }
                    }
                }
                val hash = checked.getOrNull()
                    ?: throw IllegalStateException(checked.exceptionOrNull()?.message ?: "A ISO não passou na verificação oficial.")
                main.post {
                    try {
                        val destination = controller.isoFile
                        val backup = File(destination.parentFile, destination.name + ".previous")
                        if (backup.exists()) backup.delete()
                        if (destination.exists() && !destination.renameTo(backup)) {
                            throw IllegalStateException("Não foi possível proteger a ISO anterior.")
                        }
                        if (!temporary.renameTo(destination)) {
                            if (backup.exists()) backup.renameTo(destination)
                            throw IllegalStateException("Não foi possível guardar a ISO importada.")
                        }
                        backup.delete()
                        isoVerificationRunning.set(false)
                        finishOfficialIsoReady(-1L, hash)
                    } catch (error: Exception) {
                        isoVerificationRunning.set(false)
                        temporary.delete()
                        showIsoDownloadFailure(error.message ?: "Falha ao finalizar a importação da ISO.")
                    }
                }
            } catch (error: Exception) {
                temporary.delete()
                main.post {
                    isoVerificationRunning.set(false)
                    showIsoDownloadFailure(error.message ?: "Falha ao importar a ISO.")
                }
            }
        }
    }

    private fun showIsoDownloadFailure(message: String) {
        isoResolveInProgress = false
        isoVerificationRunning.set(false)
        isoDownloadId = -1L
        isoPreferences.edit().putLong("iso_download_id", -1L).apply()
        writeIsoState("interrupted", error = message)
        setBusy(false, "Download da ISO não concluído")
        details.text = message
        setupActionCallback = { startOfficialIsoDownload() }
        showSetupOverlay(1, "Não foi possível preparar a ISO", message)
        setupAction.text = "TENTAR NOVAMENTE"
        refreshState()
    }

    private fun confirmDeleteWindowsIso() {
        if (controller.isRunning) {
            toast("Desligue o Windows antes de apagar a ISO")
            return
        }
        AlertDialog.Builder(this)
            .setTitle("Liberar armazenamento")
            .setMessage(
                "Isso remove somente a ISO de instalação e o registro do download. " +
                    "O Windows já instalado e o disco C: permanecem salvos. " +
                    "Para reinstalar, será preciso baixar a ISO novamente."
            )
            .setNegativeButton("CANCELAR", null)
            .setPositiveButton("APAGAR ISO") { _, _ -> deleteWindowsIso() }
            .show()
    }

    private fun deleteWindowsIso() {
        val manager = getSystemService(DOWNLOAD_SERVICE) as DownloadManager
        val activeId = isoPreferences.getLong("iso_download_id", -1L)
        val completedId = isoPreferences.getLong("iso_completed_download_id", -1L)
        listOf(activeId, completedId).filter { it > 0L }.distinct().forEach {
            try { manager.remove(it) } catch (_: Exception) {}
        }
        val deleted = !controller.isoFile.exists() || controller.isoFile.delete()
        if (!deleted) {
            toast("Não foi possível apagar a ISO")
            return
        }
        isoDownloadId = -1L
        isoPreferences.edit().putLong("iso_download_id", -1L).putLong("iso_completed_download_id", -1L)
            .putBoolean("iso_verified", false).putBoolean("iso_user_deleted", true).apply()
        writeIsoState("released_by_user")
        details.text = "ISO removida. O Windows instalado e o disco C: continuam salvos."
        toast("ISO apagada; espaço liberado")
        refreshState()
    }

    private fun createDisk() {
        setBusy(true, "Criando disco C: expansível de até 40 GB…")
        worker.execute {
            val result = controller.createVirtualDisk()
            main.post {
                setBusy(false, if (result.isSuccess) "Disco expansível pronto" else "Falha no disco")
                details.text = result.fold(
                    { "Disco C: QCOW2 criado. Capacidade virtual: 40 GB; o arquivo físico cresce conforme o Windows grava dados." },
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
        if (bootIso && !isWindowsIsoReady()) {
            toast("A ISO oficial ainda não está salva ou verificada")
            return
        }
        setBusy(true, "Iniciando Windows 10…")
        worker.execute {
            val result = controller.startWindows(bootIso)
            main.post {
                if (result.isSuccess) {
                    windowsBootedFromDisk = false
                    pendingDiskBootConfirmation = !bootIso
                }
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
        hideMobileKeyboard()
        vncConnected = false
        windowsBootedFromDisk = false
        pendingDiskBootConfirmation = false
        confirmDesktop.visibility = View.GONE
        firefoxButton.isEnabled = false
        googleDriveButton.isEnabled = false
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
        googleDriveButton.visibility = View.GONE
        status.text = "Windows desligado"
        hideSetupOverlay()
        headerState.text = "●  WINDOWS DESLIGADO"
        headerState.setTextColor(MUTED)
        details.text = "O disco C: e a ISO continuam salvos no armazenamento privado do NEVOZ."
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
        val action = event.actionMasked
        when (action) {
            MotionEvent.ACTION_DOWN -> {
                displayTouchStartX = event.x
                displayTouchStartY = event.y
                displayTouchMoved = false
            }
            MotionEvent.ACTION_MOVE -> {
                if (kotlin.math.hypot(
                        (event.x - displayTouchStartX).toDouble(),
                        (event.y - displayTouchStartY).toDouble()
                    ) > dp(10)) displayTouchMoved = true
            }
        }
        val mask = when (action) {
            MotionEvent.ACTION_DOWN, MotionEvent.ACTION_MOVE -> if (rightClick) 4 else 1
            else -> 0
        }
        vnc?.sendPointer(x, y, mask)

        // VNC only sends mouse events, not the guest's text-field focus. In automatic mode,
        // open Android's IME just after a tap so the focused Windows field can receive typing.
        if (action == MotionEvent.ACTION_UP && autoKeyboardEnabled && !displayTouchMoved) {
            main.postDelayed({
                if (autoKeyboardEnabled && vncConnected && controller.isRunning) {
                    showMobileKeyboard()
                }
            }, 220)
        }
        return true
    }

    private fun toggleAutoKeyboard() {
        autoKeyboardEnabled = !autoKeyboardEnabled
        isoPreferences.edit().putBoolean("auto_keyboard", autoKeyboardEnabled).apply()
        keyboardToggle.text = if (autoKeyboardEnabled) "⌨  AUTO: ON" else "⌨  AUTO: OFF"
        if (!autoKeyboardEnabled && keyboardVisible) hideMobileKeyboard()
        toast(
            if (autoKeyboardEnabled) "Teclado automático ativado"
            else "Automático desligado. Segure o botão para abrir o teclado manualmente."
        )
    }

    private fun toggleKeyboard() {
        if (keyboardVisible) hideMobileKeyboard() else showMobileKeyboard()
    }

    private fun showMobileKeyboard() {
        if (!vncConnected || isFinishing || isDestroyed) return
        keyboardVisible = true
        input.visibility = View.VISIBLE
        input.requestFocus()
        input.post {
            if (isFinishing || isDestroyed || !vncConnected) return@post
            val manager = getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager
            if (!manager.showSoftInput(input, InputMethodManager.SHOW_IMPLICIT)) {
                manager.showSoftInput(input, InputMethodManager.SHOW_FORCED)
            }
        }
    }

    private fun hideMobileKeyboard() {
        keyboardVisible = false
        val manager = getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager
        manager.hideSoftInputFromWindow(input.windowToken, 0)
        input.visibility = View.GONE
        display.requestFocus()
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
        chooseIso.text = when {
            isWindowsIsoReady() -> "ISO SALVA"
            isoDownloadId > 0L -> "DOWNLOAD ATIVO"
            isoResolveInProgress || isoVerificationRunning.get() -> "PREPARANDO…"
            else -> "BAIXAR / RETOMAR"
        }
        chooseIso.isEnabled = isoDownloadId <= 0L &&
            !isoResolveInProgress && !isoVerificationRunning.get()
        makeDisk.isEnabled = controller.installer.isInstalled
        installWindows.isEnabled = controller.installer.isInstalled &&
            controller.diskFile.isFile && isWindowsIsoReady() && !controller.isRunning
        openWindows.isEnabled = controller.installer.isInstalled &&
            controller.diskFile.isFile && !controller.isRunning
        stopWindows.isEnabled = controller.isRunning
        firefoxButton.isEnabled = controller.isRunning && vncConnected && windowsBootedFromDisk && !isConnecting.get()
        firefoxButton.visibility = if (vncConnected && windowsBootedFromDisk) View.VISIBLE else View.GONE
        googleDriveButton.isEnabled = controller.isRunning && vncConnected && windowsBootedFromDisk && !isConnecting.get()
        googleDriveButton.visibility = if (vncConnected && windowsBootedFromDisk) View.VISIBLE else View.GONE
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
        chooseIso.text = when {
            isWindowsIsoReady() -> "ISO SALVA"
            isoDownloadId > 0L -> "DOWNLOAD ATIVO"
            isoResolveInProgress || isoVerificationRunning.get() -> "PREPARANDO…"
            else -> "BAIXAR / RETOMAR"
        }
        chooseIso.isEnabled = !busy && isoDownloadId <= 0L &&
            !isoResolveInProgress && !isoVerificationRunning.get()
        makeDisk.isEnabled = !busy && controller.installer.isInstalled
        installWindows.isEnabled = !busy && controller.installer.isInstalled &&
            isWindowsIsoReady() && controller.diskFile.isFile
        openWindows.isEnabled = !busy && controller.installer.isInstalled && controller.diskFile.isFile
        stopWindows.isEnabled = !busy && controller.isRunning
        firefoxButton.isEnabled = !busy && controller.isRunning && vncConnected && windowsBootedFromDisk && !isConnecting.get()
        firefoxButton.visibility = if (!busy && vncConnected && windowsBootedFromDisk) View.VISIBLE else View.GONE
        googleDriveButton.isEnabled = !busy && controller.isRunning && vncConnected && windowsBootedFromDisk && !isConnecting.get()
        googleDriveButton.visibility = if (!busy && vncConnected && windowsBootedFromDisk) View.VISIBLE else View.GONE
        controlPanel.visibility = if (!busy && vncConnected) View.VISIBLE else View.GONE
    }

    override fun onConnected(width: Int, height: Int) {
        main.post {
            isConnecting.set(false)
            retryCount = 0
            vncConnected = true
            confirmDesktop.visibility = if (pendingDiskBootConfirmation) View.VISIBLE else View.GONE
            firefoxButton.isEnabled = windowsBootedFromDisk
            firefoxButton.visibility = if (windowsBootedFromDisk) View.VISIBLE else View.GONE
            googleDriveButton.isEnabled = windowsBootedFromDisk
            googleDriveButton.visibility = if (windowsBootedFromDisk) View.VISIBLE else View.GONE
            controlPanel.visibility = View.VISIBLE
            status.text = if (pendingDiskBootConfirmation) "Vídeo conectado · aguardando confirmação da área de trabalho" else "Vídeo da máquina virtual conectado"
            headerState.text = "●  TELA CONECTADA"
            headerState.setTextColor(GREEN)
            details.text = if (pendingDiskBootConfirmation) "O QEMU e o vídeo VNC estão ativos, mas isso não prova que o Windows iniciou. Confirme somente depois de visualizar a área de trabalho." else if (autoKeyboardEnabled) "Toque na tela: o teclado do celular abre automaticamente para digitar. O modo AUTO pode ser desligado no controle inferior." else "Toque para controlar. Segure o botão do teclado para abrir a digitação manualmente."
            progress.visibility = View.GONE
            showSetupOverlay(3, "Tela conectada", "Recebendo a imagem real do Windows…")
        }
    }

    override fun onFrame(bitmap: android.graphics.Bitmap) {
        main.post {
            if (!isFinishing) {
                display.setImageBitmap(bitmap)
                if (pendingDiskBootConfirmation) confirmDesktop.visibility = View.VISIBLE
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
            googleDriveButton.isEnabled = false
            googleDriveButton.visibility = View.GONE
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
