package com.nevoz.app;

import android.app.Activity;
import android.app.ActivityManager;
import android.app.AlertDialog;
import android.app.NativeActivity;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.content.ComponentName;
import android.content.SharedPreferences;
import android.content.pm.ActivityInfo;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.os.Bundle;
import android.os.StatFs;
import android.view.Gravity;
import android.view.View;
import android.view.Window;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import java.io.File;
import java.io.FileOutputStream;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.io.InputStream;
import java.util.Arrays;
import java.util.Locale;

public final class MainActivity extends Activity {
    private static final int DARK = Color.rgb(5, 18, 37);
    private static final int WHITE = Color.rgb(246, 251, 255);
    private static final int MUTED = Color.rgb(190, 211, 229);
    private static final int BLUE = Color.rgb(68, 190, 247);
    private static final int CYAN = Color.rgb(119, 226, 246);
    private static final int GREEN = Color.rgb(105, 226, 180);
    private static final int EDGE = Color.rgb(115, 194, 232);

    private SharedPreferences preferences;
    private String selectedDistro;
    private boolean compact;
    private TextView archState;
    private TextView debianState;
    private TextView launchButton;
    private LinearLayout archCard;
    private LinearLayout debianCard;
    private LinearLayout ubuntuCard;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setRequestedOrientation(ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE);
        preferences = getSharedPreferences("nevoz.native", MODE_PRIVATE);
        selectedDistro = readDistro();
        compact = getResources().getDisplayMetrics().heightPixels
                / getResources().getDisplayMetrics().density < 380f;
        installCrashRecorder();
        enableFullscreen();
        buildHome();
        reportPreviousCrash();
    }

    /** Grava exceções Java não tratadas em files/nevoz-java-crash.log. */
    private void installCrashRecorder() {
        final Thread.UncaughtExceptionHandler previous = Thread.getDefaultUncaughtExceptionHandler();
        final File target = new File(getFilesDir(), "nevoz-java-crash.log");
        Thread.setDefaultUncaughtExceptionHandler((thread, error) -> {
            try {
                StringWriter trace = new StringWriter();
                error.printStackTrace(new PrintWriter(trace));
                String report = "NEVOZ falha Java\nthread: " + thread.getName()
                        + "\nandroid: " + Build.VERSION.RELEASE + " (API " + Build.VERSION.SDK_INT + ")"
                        + "\naparelho: " + Build.MANUFACTURER + " " + Build.MODEL + "\n\n" + trace;
                try (FileOutputStream out = new FileOutputStream(target)) {
                    out.write(report.getBytes("UTF-8"));
                }
            } catch (Throwable ignored) { }
            if (previous != null) previous.uncaughtException(thread, error);
        });
    }

    private String readSmallFile(File file) {
        try (InputStream in = new java.io.FileInputStream(file)) {
            byte[] data = new byte[(int) Math.min(file.length(), 16000)];
            int read = in.read(data);
            return new String(data, 0, Math.max(read, 0), "UTF-8");
        } catch (Exception e) {
            return "";
        }
    }

    /** Se o app caiu na última execução, mostra a causa gravada e permite copiá-la. */
    private void reportPreviousCrash() {
        final File rust = new File(getFilesDir(), "nevoz-crash.log");
        final File java = new File(getFilesDir(), "nevoz-java-crash.log");
        final File found = rust.isFile() ? rust : java.isFile() ? java : null;
        if (found == null) return;
        final String report = readSmallFile(found);
        if (report.trim().isEmpty()) { found.delete(); return; }
        String firstLines = report.length() > 900 ? report.substring(0, 900) + "…" : report;
        new AlertDialog.Builder(this)
                .setTitle("O NEVOZ encerrou por um erro")
                .setMessage("Na última vez o sistema parou de forma inesperada. Esta é a causa registrada:\n\n"
                        + firstLines)
                .setPositiveButton("COPIAR RELATÓRIO", (d, w) -> {
                    ClipboardManager clipboard = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
                    if (clipboard != null) clipboard.setPrimaryClip(ClipData.newPlainText("NEVOZ", report));
                    rust.delete(); java.delete();
                    Toast.makeText(this, "Relatório copiado", Toast.LENGTH_SHORT).show();
                })
                .setNegativeButton("DESCARTAR", (d, w) -> { rust.delete(); java.delete(); })
                .show();
    }

    private void enableFullscreen() {
        Window window = getWindow();
        window.setStatusBarColor(DARK);
        window.setNavigationBarColor(DARK);
        window.addFlags(WindowManager.LayoutParams.FLAG_DRAWS_SYSTEM_BAR_BACKGROUNDS);
        window.getDecorView().setSystemUiVisibility(
                View.SYSTEM_UI_FLAG_FULLSCREEN
                        | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                        | View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
                        | View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                        | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                        | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION);
    }

    @Override
    public void onWindowFocusChanged(boolean hasFocus) {
        super.onWindowFocusChanged(hasFocus);
        if (hasFocus) enableFullscreen();
    }

    @Override
    protected void onResume() {
        super.onResume();
        selectedDistro = readDistro();
        refreshHome();
    }

    private String readDistro() {
        String value = preferences.getString("linux_distro", null);
        if ("arch".equals(value) || "debian".equals(value) || "ubuntu".equals(value)) return value;
        // Retain an existing Arch rootfs when upgrading; Debian is the default for new installs.
        String initial = hasRootfs("arch") ? "arch" : "debian";
        preferences.edit().putString("linux_distro", initial).apply();
        return initial;
    }

    private File distroRoot(String distro) {
        return "debian".equals(distro) || "ubuntu".equals(distro)
                ? new File(new File(getFilesDir(), "linux"), distro)
                : new File(getFilesDir(), "arch");
    }

    private boolean hasRootfs(String distro) {
        File root = distroRoot(distro);
        String[] entries = root.list();
        return root.isDirectory() && entries != null && entries.length > 0;
    }

    private boolean isInstalled(String distro) {
        File root = distroRoot(distro);
        return new File(root, "usr/bin/xfce4-session").isFile()
                && new File(root, "usr/bin/labwc").isFile();
    }

    private int u(int value) {
        return Math.round(dp(value) * (compact ? 0.74f : 1f));
    }

    private static final class CardRefs {
        TextView state;
        View dot;
    }

    private TextView heroStatus;

    private void buildHome() {
        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(NevozUi.BG);
        NevozUi.addAmbientBackground(root);

        LinearLayout page = new LinearLayout(this);
        page.setOrientation(LinearLayout.VERTICAL);
        page.setPadding(u(26), u(14), u(compact ? 40 : 46), u(12));
        root.addView(page, new FrameLayout.LayoutParams(-1, -1));

        buildHeader(page);
        buildHero(page);
        buildShelf(page);
        setContentView(root);
        refreshHome();
    }

    private void buildHeader(LinearLayout page) {
        LinearLayout header = new LinearLayout(this);
        header.setGravity(Gravity.CENTER_VERTICAL);
        page.addView(header, new LinearLayout.LayoutParams(-1, u(40)));

        ImageView mark = assetImage("nevoz-icon.png");
        header.addView(mark, new LinearLayout.LayoutParams(u(30), u(30)));
        ImageView wordmark = assetImage("nevoz-wordmark.png");
        wordmark.setScaleType(ImageView.ScaleType.FIT_START);
        LinearLayout.LayoutParams wordmarkParams = new LinearLayout.LayoutParams(u(92), u(22));
        wordmarkParams.leftMargin = u(8);
        header.addView(wordmark, wordmarkParams);

        header.addView(new View(this), new LinearLayout.LayoutParams(0, 1, 1));

        LinearLayout nav = new LinearLayout(this);
        nav.setGravity(Gravity.CENTER_VERTICAL);
        nav.setPadding(u(4), u(3), u(4), u(3));
        nav.setBackground(NevozUi.pill(this, 0x8004101F, NevozUi.alpha(NevozUi.WHITE, 0.12f), 40));
        addNavTab(nav, "Início", true, null);
        addNavTab(nav, "Windows", false, this::openWindowsVm);
        addNavTab(nav, "Linux", false, this::launchDesktop);
        addNavTab(nav, "Apps", false, this::showCompatibilityInfo);
        addNavTab(nav, "Ajustes", false, this::showInfo);
        header.addView(nav, new LinearLayout.LayoutParams(-2, u(34)));

        header.addView(new View(this), new LinearLayout.LayoutParams(0, 1, 1));

        header.addView(NevozUi.statusChip(this, null, null, memoryLabel(), NevozUi.CYAN, compact ? 7f : 8.5f),
                new LinearLayout.LayoutParams(-2, u(26)));
        if (!compact) {
            LinearLayout.LayoutParams storageParams = new LinearLayout.LayoutParams(-2, u(26));
            storageParams.leftMargin = u(8);
            header.addView(NevozUi.statusChip(this, null, null, storageLabel(), NevozUi.AZURE, 8.5f), storageParams);
        }
    }

    private void addNavTab(LinearLayout nav, String label, boolean active, Runnable action) {
        TextView tab = NevozUi.text(this, label, compact ? 7.6f : 9f,
                active ? NevozUi.WHITE : NevozUi.MUTED, true);
        tab.setGravity(Gravity.CENTER);
        tab.setPadding(u(13), 0, u(13), 0);
        if (active) {
            tab.setBackground(NevozUi.pill(this, NevozUi.alpha(NevozUi.CYAN, 0.18f),
                    NevozUi.alpha(NevozUi.CYAN, 0.65f), 40));
        }
        nav.addView(tab, new LinearLayout.LayoutParams(-2, -1));
        if (action != null) {
            tab.setClickable(true);
            NevozUi.pressable(tab);
            tab.setOnClickListener(v -> action.run());
        }
    }

    private String memoryLabel() {
        try {
            ActivityManager.MemoryInfo info = new ActivityManager.MemoryInfo();
            ActivityManager manager = (ActivityManager) getSystemService(ACTIVITY_SERVICE);
            manager.getMemoryInfo(info);
            return String.format(Locale.forLanguageTag("pt-BR"), "RAM livre %.1f GB", info.availMem / 1073741824.0);
        } catch (Exception ignored) {
            return "ARM64";
        }
    }

    private String storageLabel() {
        try {
            long free = new StatFs(getFilesDir().getPath()).getAvailableBytes();
            return String.format(Locale.forLanguageTag("pt-BR"), "%.0f GB livres", free / 1073741824.0);
        } catch (Exception ignored) {
            return "Armazenamento";
        }
    }

    private void buildHero(LinearLayout page) {
        FrameLayout hero = new FrameLayout(this);
        hero.setBackground(NevozUi.glass(this, 26, NevozUi.CYAN, false));
        hero.setPadding(u(2), u(2), u(2), u(2));
        LinearLayout.LayoutParams heroParams = new LinearLayout.LayoutParams(-1, u(160));
        heroParams.topMargin = u(6);
        page.addView(hero, heroParams);

        FrameLayout inner = new FrameLayout(this);
        inner.setClipToOutline(true);
        inner.setBackground(NevozUi.pill(this, 0xFF030B16, 0, 24));
        hero.addView(inner, new FrameLayout.LayoutParams(-1, -1));

        ImageView art = assetImage("nevoz-console-hero.webp");
        art.setScaleType(ImageView.ScaleType.CENTER_CROP);
        inner.addView(art, new FrameLayout.LayoutParams(-1, -1));

        View shade = new View(this);
        shade.setBackground(new GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT,
                new int[]{0xF6020812, 0xDC041022, 0x55041022, 0x00041022}));
        inner.addView(shade, new FrameLayout.LayoutParams(-1, -1));

        LinearLayout copy = new LinearLayout(this);
        copy.setOrientation(LinearLayout.VERTICAL);
        copy.setGravity(Gravity.CENTER_VERTICAL);
        copy.setPadding(u(26), u(6), u(8), u(6));
        inner.addView(copy, new FrameLayout.LayoutParams(-1, -1));

        TextView kicker = NevozUi.chip(this, "SEU AMBIENTE DIGITAL", compact ? 6.2f : 7.4f,
                NevozUi.CYAN, NevozUi.alpha(NevozUi.CYAN, 0.12f), NevozUi.alpha(NevozUi.CYAN, 0.45f));
        copy.addView(kicker, new LinearLayout.LayoutParams(-2, -2));

        TextView title = NevozUi.text(this, "Seu PC.\nSeu espaço. NEVOZ.", compact ? 15f : 24f, NevozUi.WHITE, true);
        title.setLineSpacing(0, 1.04f);
        title.setGravity(Gravity.TOP);
        NevozUi.gradientText(title, NevozUi.WHITE, 0xFFD2F7FF, NevozUi.CYAN);
        LinearLayout.LayoutParams titleParams = new LinearLayout.LayoutParams(-2, -2);
        titleParams.topMargin = u(8);
        copy.addView(title, titleParams);

        heroStatus = NevozUi.text(this, "", compact ? 7.6f : 10f, 0xFFC9DDF0, false);
        LinearLayout.LayoutParams statusParams = new LinearLayout.LayoutParams(-2, -2);
        statusParams.topMargin = u(6);
        copy.addView(heroStatus, statusParams);

        launchButton = NevozUi.primaryButton(this, "Iniciar PC  ›", compact ? 9f : 11f, this::launchDesktop);
        LinearLayout.LayoutParams buttonParams = new LinearLayout.LayoutParams(u(168), u(34));
        buttonParams.topMargin = u(9);
        copy.addView(launchButton, buttonParams);
        NevozUi.reveal(hero, 0);
    }

    private void buildShelf(LinearLayout page) {
        LinearLayout section = new LinearLayout(this);
        section.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams sectionParams = new LinearLayout.LayoutParams(-1, u(24));
        sectionParams.topMargin = u(8);
        page.addView(section, sectionParams);

        View bar = new View(this);
        bar.setBackground(NevozUi.pill(this, NevozUi.CYAN, 0, 4));
        section.addView(bar, new LinearLayout.LayoutParams(u(3), u(13)));
        TextView sectionTitle = NevozUi.text(this, "SEUS AMBIENTES", compact ? 8f : 10f, NevozUi.WHITE, true);
        sectionTitle.setLetterSpacing(0.14f);
        LinearLayout.LayoutParams titleParams = new LinearLayout.LayoutParams(-2, -2);
        titleParams.leftMargin = u(8);
        section.addView(sectionTitle, titleParams);
        section.addView(new View(this), new LinearLayout.LayoutParams(0, 1, 1));
        section.addView(NevozUi.text(this, "Deslize para ver todos  ›", compact ? 6.8f : 8f, NevozUi.MUTED, false));

        LinearLayout cards = new LinearLayout(this);
        cards.setOrientation(LinearLayout.HORIZONTAL);
        cards.setClipChildren(false);
        cards.setClipToPadding(false);
        cards.setPadding(0, u(4), u(16), u(8));
        LinearLayout.LayoutParams cardsParams = new LinearLayout.LayoutParams(-1, 0, 1);
        cardsParams.topMargin = u(2);
        HorizontalScrollView scroll = new HorizontalScrollView(this);
        scroll.setHorizontalScrollBarEnabled(false);
        scroll.setOverScrollMode(View.OVER_SCROLL_NEVER);
        scroll.setFillViewport(true);
        scroll.setClipChildren(false);
        scroll.setClipToPadding(false);
        scroll.addView(cards, new FrameLayout.LayoutParams(-2, -1));
        page.addView(scroll, cardsParams);

        int cardWidth = (int) ((getResources().getDisplayMetrics().widthPixels - u(72)) / 3.4f);
        LinearLayout[] built = new LinearLayout[]{
                buildWindowsCard(),
                archCard = buildSystemCard("arch", "Arch Linux", "XFCE  ·  FIREFOX", "arch-console-tile.webp", 0xFF44BEF7),
                debianCard = buildSystemCard("debian", "Debian 13", "XFCE  ·  FIREFOX ESR", "debian-console-tile.webp", 0xFF6AA4FF),
                ubuntuCard = buildSystemCard("ubuntu", "Ubuntu 24.04 LTS", "XFCE  ·  FIREFOX ESR", "ubuntu-console-tile.webp", NevozUi.CYAN)
        };
        for (int i = 0; i < built.length; i++) {
            LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(cardWidth, -1);
            if (i > 0) params.leftMargin = u(12);
            cards.addView(built[i], params);
            NevozUi.reveal(built[i], i + 1);
        }
    }

    private LinearLayout buildSystemCard(final String id, String title, String detail,
                                         String coverAsset, int accent) {
        return buildCard(title, "LINUX  ·  ARM64", detail, coverAsset, accent,
                () -> { selectSystem(id); launchDesktop(); },
                () -> selectSystem(id));
    }

    private LinearLayout buildWindowsCard() {
        LinearLayout card = buildCard("Windows 10", "PC VIRTUAL  ·  QEMU", "ISO OFICIAL  ·  x64",
                "windows-console-tile.webp", NevozUi.AZURE, this::openWindowsVm, this::openWindowsVm);
        CardRefs refs = (CardRefs) card.getTag();
        refs.state.setText("x64  ·  QEMU");
        NevozUi.setDotColor(this, refs.dot, NevozUi.AZURE);
        return card;
    }

    private LinearLayout buildCard(String title, String category, String detail, String coverAsset,
                                   int accent, Runnable play, Runnable tap) {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(u(7), u(7), u(7), u(7));
        card.setBackground(NevozUi.glass(this, 22, accent, false));
        card.setClickable(true);
        NevozUi.pressable(card);
        card.setOnClickListener(v -> tap.run());

        FrameLayout art = new FrameLayout(this);
        art.setClipToOutline(true);
        art.setBackground(NevozUi.pill(this, 0xFF061326, 0, 16));
        card.addView(art, new LinearLayout.LayoutParams(-1, 0, 1));

        ImageView cover = assetImage(coverAsset);
        cover.setScaleType(ImageView.ScaleType.CENTER_CROP);
        art.addView(cover, new FrameLayout.LayoutParams(-1, -1));

        View shade = new View(this);
        shade.setBackground(new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{0x5A020812, 0x00020812, 0xEE020812}));
        art.addView(shade, new FrameLayout.LayoutParams(-1, -1));

        TextView chip = NevozUi.chip(this, category, compact ? 5.6f : 6.6f, NevozUi.WHITE,
                0x7A020B18, NevozUi.alpha(NevozUi.WHITE, 0.18f));
        FrameLayout.LayoutParams chipParams = new FrameLayout.LayoutParams(-2, -2, Gravity.LEFT | Gravity.TOP);
        chipParams.leftMargin = u(8);
        chipParams.topMargin = u(8);
        art.addView(chip, chipParams);

        TextView name = NevozUi.text(this, title, compact ? 11f : 15f, NevozUi.WHITE, true);
        FrameLayout.LayoutParams nameParams = new FrameLayout.LayoutParams(-2, -2, Gravity.LEFT | Gravity.BOTTOM);
        nameParams.leftMargin = u(10);
        nameParams.bottomMargin = u(21);
        art.addView(name, nameParams);

        TextView sub = NevozUi.text(this, detail, compact ? 6.2f : 7.6f, 0xFFB9D6EE, false);
        sub.setLetterSpacing(0.05f);
        FrameLayout.LayoutParams subParams = new FrameLayout.LayoutParams(-2, -2, Gravity.LEFT | Gravity.BOTTOM);
        subParams.leftMargin = u(10);
        subParams.bottomMargin = u(8);
        art.addView(sub, subParams);

        LinearLayout footer = new LinearLayout(this);
        footer.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams footerParams = new LinearLayout.LayoutParams(-1, u(36));
        footerParams.topMargin = u(5);
        card.addView(footer, footerParams);

        View[] dot = new View[1];
        TextView[] state = new TextView[1];
        LinearLayout status = NevozUi.statusChip(this, dot, state, "Disponível", NevozUi.MUTED, compact ? 6.8f : 8f);
        footer.addView(status, new LinearLayout.LayoutParams(-2, u(24)));
        footer.addView(new View(this), new LinearLayout.LayoutParams(0, 1, 1));
        footer.addView(NevozUi.playButton(this, 32, play), new LinearLayout.LayoutParams(u(32), u(32)));

        CardRefs refs = new CardRefs();
        refs.state = state[0];
        refs.dot = dot[0];
        card.setTag(refs);
        return card;
    }

    private LinearLayout quickAccessTile(String symbol, String label) {
        LinearLayout tile = new LinearLayout(this);
        tile.setGravity(Gravity.CENTER_VERTICAL);
        tile.setPadding(dp(compact ? 4 : 9), 0, dp(compact ? 3 : 7), 0);
        tile.setBackground(glass(0xB90D1D30, 8, 0x44517FA8));

        TextView icon = text(symbol, compact ? 9 : 15, BLUE, true);
        tile.addView(icon, new LinearLayout.LayoutParams(dp(compact ? 15 : 24), -1));

        TextView name = text(label, compact ? 5.8f : 8.5f, WHITE, true);
        LinearLayout.LayoutParams nameParams = new LinearLayout.LayoutParams(0, -1, 1);
        nameParams.leftMargin = dp(compact ? 3 : 7);
        tile.addView(name, nameParams);
        tile.setOnClickListener(v -> launchDesktop());
        return tile;
    }

    private Button outlinedButton(String title, Runnable action) {
        Button button = new Button(this);
        button.setText(title);
        button.setTextSize(compact ? 5.4f : 7.4f);
        button.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        button.setAllCaps(false);
        button.setTextColor(WHITE);
        button.setPadding(dp(2), 0, dp(2), 0);
        button.setMinHeight(0);
        button.setMinimumHeight(0);
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(0x99061120);
        bg.setCornerRadius(dp(7));
        bg.setStroke(dp(1), BLUE);
        button.setBackground(bg);
        button.setOnClickListener(v -> action.run());
        return button;
    }

    private void addNavigationTab(LinearLayout header, String label, boolean active, Runnable action) {
        TextView tab = text(label, 8, active ? WHITE : 0xFFB5CADF, true);
        tab.setGravity(Gravity.CENTER);
        tab.setLetterSpacing(active ? 0.12f : 0.08f);
        tab.setPadding(dp(10), dp(6), dp(10), dp(6));
        tab.setBackground(active ? glass(0x77325170, 24, 0x997BC9E9) : glass(0x22152943, 24, 0x335F83A4));
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-2, dp(28));
        params.leftMargin = dp(6);
        header.addView(tab, params);
        if (action != null) tab.setOnClickListener(v -> action.run());
    }

    private void openWindowsVm() {
        startActivity(new Intent(this, com.nevoz.app.windows.NevozWindowsVmActivity.class));
    }

    private void selectSystem(String distro) {
        selectedDistro = "debian".equals(distro) ? "debian" : "ubuntu".equals(distro) ? "ubuntu" : "arch";
        preferences.edit().putString("linux_distro", selectedDistro).apply();
        refreshHome();
    }

    private String displayName(String distro) {
        if ("debian".equals(distro)) return "Debian 13";
        if ("ubuntu".equals(distro)) return "Ubuntu 24.04 LTS";
        return "Arch Linux";
    }

    private int accentFor(String distro) {
        if ("debian".equals(distro)) return 0xFF6AA4FF;
        if ("ubuntu".equals(distro)) return NevozUi.CYAN;
        return 0xFF44BEF7;
    }

    private void refreshHome() {
        selectedDistro = readDistro();
        boolean installed = isInstalled(selectedDistro);
        boolean partial = hasRootfs(selectedDistro);
        if (launchButton != null) {
            launchButton.setText(installed ? "Iniciar PC  ›"
                    : partial ? "Continuar instalação  ›" : "Instalar PC  ›");
        }
        if (heroStatus != null) {
            heroStatus.setText(displayName(selectedDistro) + "  ·  " + (installed ? "pronto para iniciar"
                    : partial ? "instalação incompleta" : "ainda não instalado"));
        }
        updateCard(archCard, "arch");
        updateCard(debianCard, "debian");
        updateCard(ubuntuCard, "ubuntu");
    }

    private void updateCard(LinearLayout card, String distro) {
        if (card == null) return;
        boolean selected = selectedDistro.equals(distro);
        boolean installed = isInstalled(distro);
        card.setBackground(NevozUi.glass(this, 22, accentFor(distro), selected));
        NevozUi.select(card, selected);
        Object tag = card.getTag();
        if (tag instanceof CardRefs) {
            CardRefs refs = (CardRefs) tag;
            refs.state.setText(installed ? "Instalado" : selected ? "Selecionado" : "Disponível");
            NevozUi.setDotColor(this, refs.dot,
                    installed ? NevozUi.SUCCESS : selected ? NevozUi.CYAN : NevozUi.MUTED);
        }
    }

    private void launchDesktop() {
        boolean arm64 = Arrays.asList(Build.SUPPORTED_ABIS).contains("arm64-v8a");
        if (!arm64 || Build.VERSION.SDK_INT < 24) {
            new AlertDialog.Builder(this)
                    .setTitle("Dispositivo incompatível")
                    .setMessage("O NEVOZ requer Android 7 ou superior e processador ARM64.")
                    .setPositiveButton("OK", null).show();
            return;
        }

        long free = new StatFs(getFilesDir().getAbsolutePath()).getAvailableBytes();
        if (!hasRootfs(selectedDistro) && free < 4L * 1024L * 1024L * 1024L) {
            new AlertDialog.Builder(this)
                    .setTitle("Pouco espaço")
                    .setMessage(String.format(Locale.US,
                            "Libere pelo menos 4 GB. Há %.1f GB disponíveis.",
                            free / 1073741824.0))
                    .setPositiveButton("OK", null).show();
            return;
        }

        try {
            startActivity(new Intent(this, NativeActivity.class));
        } catch (Exception error) {
            Toast.makeText(this, "Falha ao abrir o desktop: " + error.getMessage(),
                    Toast.LENGTH_LONG).show();
        }
    }

    private void showInfo() {
        new AlertDialog.Builder(this)
                .setTitle("NEVOZ")
                .setMessage("NEVOZ é um desktop local com Arch Linux ARM64, Debian 13, Ubuntu 24.04 LTS e uma opção de PC virtual Windows 10 por QEMU. Os ambientes Linux rodam diretamente no Android; o Windows x64 depende de emulação e pode ficar lento sem KVM.")
                .setPositiveButton("OK", null).show();
    }

    private void showCompatibilityInfo() {
        new AlertDialog.Builder(this)
                .setTitle("APPS WINDOWS  /  MOBOX")
                .setMessage("Execute aplicativos Windows pelo Mobox usando Wine e Box64 no Termux. O NEVOZ pode enviar os comandos para o Termux depois que você autorizar o acesso. São necessários Termux, Termux:X11 e Input Bridge para controles por toque. O PC Virtual Windows 10 continua sendo um motor separado, executado por QEMU.")
                .setItems(new String[]{
                        "PREPARAR MOBOX NO TERMUX",
                        "INICIAR MOBOX",
                        "BAIXAR TERMOX:X11",
                        "BAIXAR INPUT BRIDGE",
                        "GUIA OFICIAL MOBOX"
                }, (dialog, which) -> {
                    switch (which) {
                        case 0:
                            confirmMoboxInstall();
                            break;
                        case 1:
                            runMoboxInTermux(false);
                            break;
                        case 2:
                            openExternalUrl("https://github.com/termux/termux-x11/releases/tag/nightly");
                            break;
                        case 3:
                            openExternalUrl("https://raw.githubusercontent.com/olegos2/mobox/main/components/inputbridge.apk");
                            break;
                        case 4:
                            openExternalUrl("https://github.com/LukasKurzy/mobox");
                            break;
                        default:
                            break;
                    }
                })
                .setNegativeButton("FECHAR", null)
                .show();
    }

    private void confirmMoboxInstall() {
        new AlertDialog.Builder(this)
                .setTitle("Preparar Mobox")
                .setMessage("O NEVOZ vai abrir o Termux e executar o instalador publicado pelo projeto Mobox. O script é de terceiros e será executado dentro do seu Termux. Antes, conceda ao NEVOZ a permissão “Executar comandos no Termux” e ative allow-external-apps=true em ~/.termux/termux.properties. O Termux também precisa estar instalado.")
                .setPositiveButton("EXECUTAR NO TERMUX", (dialog, which) -> runMoboxInTermux(true))
                .setNeutralButton("ABRIR GUIA", (dialog, which) -> openExternalUrl("https://github.com/LukasKurzy/mobox"))
                .setNegativeButton("CANCELAR", null)
                .show();
    }

    private void runMoboxInTermux(boolean install) {
        String command = install
                ? "pkg update -y && pkg install -y curl wget && curl -fLsS --retry 3 -o \"$HOME/nevoz-mobox-install\" https://raw.githubusercontent.com/olegos2/mobox/main/install && . \"$HOME/nevoz-mobox-install\""
                : "if command -v mobox >/dev/null 2>&1; then mobox; else echo 'Mobox ainda não está instalado. Volte ao NEVOZ e escolha PREPARAR MOBOX.'; fi";
        Intent intent = new Intent("com.termux.RUN_COMMAND");
        intent.setComponent(new ComponentName("com.termux", "com.termux.app.RunCommandService"));
        intent.putExtra("com.termux.RUN_COMMAND_PATH", "/data/data/com.termux/files/usr/bin/bash");
        intent.putExtra("com.termux.RUN_COMMAND_ARGUMENTS", new String[]{"-lc", command});
        intent.putExtra("com.termux.RUN_COMMAND_WORKDIR", "/data/data/com.termux/files/home");
        intent.putExtra("com.termux.RUN_COMMAND_BACKGROUND", false);
        try {
            startService(intent);
            Toast.makeText(this,
                    install ? "Instalador enviado ao Termux." : "Comando Mobox enviado ao Termux.",
                    Toast.LENGTH_LONG).show();
        } catch (SecurityException error) {
            new AlertDialog.Builder(this)
                    .setTitle("Permissão do Termux necessária")
                    .setMessage("No Android, abra Configurações → Apps → NEVOZ → Permissões → Permissões adicionais e permita “Executar comandos no Termux”. No Termux, edite ~/.termux/termux.properties, adicione allow-external-apps=true e reinicie o Termux. Depois tente novamente.")
                    .setPositiveButton("ABRIR TERMOX", (dialog, which) -> openTermux())
                    .setNegativeButton("FECHAR", null)
                    .show();
        } catch (Exception error) {
            new AlertDialog.Builder(this)
                    .setTitle("Termux não encontrado")
                    .setMessage("Instale o Termux e abra-o uma vez antes de preparar o Mobox. Use a mesma origem de assinatura para Termux e seus complementos.")
                    .setPositiveButton("BAIXAR TERMOX", (dialog, which) ->
                            openExternalUrl("https://f-droid.org/packages/com.termux/"))
                    .setNegativeButton("FECHAR", null)
                    .show();
        }
    }

    private void openTermux() {
        try {
            Intent intent = new Intent(Intent.ACTION_MAIN);
            intent.addCategory(Intent.CATEGORY_LAUNCHER);
            intent.setComponent(new ComponentName("com.termux", "com.termux.app.TermuxActivity"));
            startActivity(intent);
        } catch (Exception error) {
            openExternalUrl("https://f-droid.org/packages/com.termux/");
        }
    }

    private void openExternalUrl(String url) {
        try {
            startActivity(new Intent(Intent.ACTION_VIEW, android.net.Uri.parse(url)));
        } catch (Exception error) {
            Toast.makeText(this, "Não foi possível abrir o link.", Toast.LENGTH_LONG).show();
        }
    }

    private void showWindowsInfo() {
        new AlertDialog.Builder(this)
                .setTitle("Windows 10")
                .setMessage("O NEVOZ usa QEMU para tentar iniciar o Windows 10 x64 completo. A ISO pode ser baixada da página oficial da Microsoft dentro do próprio app e importada automaticamente; ela não vem embutida no APK. KVM só funciona quando o Android libera /dev/kvm; sem isso, o Windows roda por emulação TCG e pode ficar extremamente lento em celulares de 4 GB de RAM. Mobox é uma tecnologia separada para executar programas Windows com Wine/Box64 e ainda não é um motor integrado ao QEMU do NEVOZ.")
                .setPositiveButton("Entendi", null).show();
    }

    private ImageView assetImage(String name) {
        ImageView image = new ImageView(this);
        image.setScaleType(ImageView.ScaleType.FIT_CENTER);
        try (InputStream stream = getAssets().open(name)) {
            image.setImageDrawable(android.graphics.drawable.Drawable.createFromStream(stream, null));
        } catch (Exception ignored) {
            image.setImageResource(android.R.drawable.ic_menu_view);
        }
        return image;
    }

    private Button primaryButton(String title, Runnable action) {
        Button button = new Button(this);
        button.setText(title);
        button.setTextSize(compact ? 8 : 10);
        button.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        button.setAllCaps(false);
        button.setTextColor(WHITE);
        button.setPadding(dp(8), 0, dp(8), 0);
        button.setMinHeight(dp(28));
        GradientDrawable primary = new GradientDrawable(
                GradientDrawable.Orientation.LEFT_RIGHT,
                new int[]{Color.rgb(21, 145, 255), Color.rgb(5, 78, 235)});
        primary.setCornerRadius(dp(11));
        primary.setStroke(dp(1), Color.rgb(52, 192, 255));
        button.setBackground(primary);
        button.setOnClickListener(v -> action.run());
        return button;
    }

    private TextView text(String value, float size, int color, boolean bold) {
        TextView view = new TextView(this);
        view.setText(value);
        view.setTextSize(size);
        view.setTextColor(color);
        view.setGravity(Gravity.CENTER_VERTICAL);
        view.setIncludeFontPadding(false);
        if (bold) view.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        return view;
    }

    private GradientDrawable glass(int fill, int radius, int stroke) {
        GradientDrawable drawable = new GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{adjustAlpha(fill, 1f), adjustAlpha(fill, 0.93f)});
        drawable.setCornerRadius(dp(radius));
        drawable.setStroke(dp(1), stroke);
        return drawable;
    }

    private int adjustAlpha(int color, float factor) {
        return (color & 0x00FFFFFF) | (((int) (Color.alpha(color) * factor)) << 24);
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }
}
