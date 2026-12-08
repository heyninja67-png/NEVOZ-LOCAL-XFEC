package com.nevoz.app;

import android.app.Activity;
import android.app.ActivityManager;
import android.app.AlertDialog;
import android.app.NativeActivity;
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
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import java.io.File;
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
    private TextView selectedName;
    private TextView selectedState;
    private TextView storageValue;
    private TextView memoryValue;
    private TextView archState;
    private TextView debianState;
    private Button launchButton;
    private LinearLayout archCard;
    private LinearLayout debianCard;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setRequestedOrientation(ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE);
        preferences = getSharedPreferences("nevoz.native", MODE_PRIVATE);
        selectedDistro = readDistro();
        compact = getResources().getDisplayMetrics().heightPixels
                / getResources().getDisplayMetrics().density < 310f;
        enableFullscreen();
        buildHome();
        refreshHome();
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
        if ("arch".equals(value) || "debian".equals(value)) return value;
        // Retain an existing Arch rootfs when upgrading; Debian is the default for new installs.
        String initial = hasRootfs("arch") ? "arch" : "debian";
        preferences.edit().putString("linux_distro", initial).apply();
        return initial;
    }

    private File distroRoot(String distro) {
        return "debian".equals(distro)
                ? new File(new File(getFilesDir(), "linux"), "debian")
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

    private void buildHome() {
        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(Color.rgb(3, 9, 18));

        LinearLayout page = new LinearLayout(this);
        page.setOrientation(LinearLayout.VERTICAL);
        page.setPadding(dp(compact ? 10 : 24), dp(compact ? 4 : 9),
                dp(compact ? 10 : 24), dp(compact ? 4 : 8));
        root.addView(page, new FrameLayout.LayoutParams(-1, -1));

        LinearLayout header = new LinearLayout(this);
        header.setGravity(Gravity.CENTER_VERTICAL);
        page.addView(header, new LinearLayout.LayoutParams(-1, dp(compact ? 29 : 42)));

        ImageView wordmark = assetImage("nevoz-wordmark.png");
        wordmark.setScaleType(ImageView.ScaleType.FIT_START);
        header.addView(wordmark, new LinearLayout.LayoutParams(dp(compact ? 76 : 112),
                dp(compact ? 22 : 30)));

        addConsoleTab(header, "⌂", "Início", true, null);
        addConsoleTab(header, "▣", "Windows", false, this::openWindowsVm);
        addConsoleTab(header, ">_", "Linux", false, this::launchDesktop);
        addConsoleTab(header, "▦", "Aplicativos", false, this::showCompatibilityInfo);
        addConsoleTab(header, "⚙", "Configurações", false, this::showInfo);

        LinearLayout online = new LinearLayout(this);
        online.setGravity(Gravity.CENTER_VERTICAL);
        ImageView avatar = assetImage("nevoz-icon.png");
        avatar.setScaleType(ImageView.ScaleType.CENTER_INSIDE);
        online.addView(avatar, new LinearLayout.LayoutParams(dp(compact ? 24 : 34),
                dp(compact ? 24 : 34)));
        TextView onlineText = text("Online", compact ? 7 : 10, WHITE, true);
        LinearLayout.LayoutParams onlineTextParams = new LinearLayout.LayoutParams(-2, -1);
        onlineTextParams.leftMargin = dp(5);
        online.addView(onlineText, onlineTextParams);
        View onlineDot = new View(this);
        GradientDrawable dot = new GradientDrawable();
        dot.setShape(GradientDrawable.OVAL);
        dot.setColor(Color.rgb(0, 225, 207));
        onlineDot.setBackground(dot);
        LinearLayout.LayoutParams dotParams = new LinearLayout.LayoutParams(dp(6), dp(6));
        dotParams.leftMargin = dp(5);
        online.addView(onlineDot, dotParams);
        header.addView(online, new LinearLayout.LayoutParams(-2, -1));

        // A separate cropped hero image; native text and the primary action remain editable controls.
        FrameLayout hero = new FrameLayout(this);
        hero.setClipToOutline(true);
        hero.setBackground(glass(0xE7061425, 18, 0x773F9FD8));
        LinearLayout.LayoutParams heroParams = new LinearLayout.LayoutParams(-1, dp(compact ? 100 : 148));
        heroParams.topMargin = dp(compact ? 4 : 9);
        page.addView(hero, heroParams);

        ImageView heroArt = assetImage("nevoz-console-hero.webp");
        heroArt.setScaleType(ImageView.ScaleType.CENTER_CROP);
        hero.addView(heroArt, new FrameLayout.LayoutParams(-1, -1));

        View heroShade = new View(this);
        heroShade.setBackground(new GradientDrawable(
                GradientDrawable.Orientation.LEFT_RIGHT,
                new int[]{0xFA030A13, 0xE0071424, 0x45081728, 0x08081728}));
        hero.addView(heroShade, new FrameLayout.LayoutParams(-1, -1));

        LinearLayout heroCopy = new LinearLayout(this);
        heroCopy.setOrientation(LinearLayout.VERTICAL);
        heroCopy.setGravity(Gravity.CENTER_VERTICAL);
        heroCopy.setPadding(dp(compact ? 13 : 27), dp(5), dp(6), dp(5));
        hero.addView(heroCopy, new FrameLayout.LayoutParams(-1, -1));

        TextView heroKicker = text("SEU AMBIENTE DIGITAL", compact ? 6.5f : 8.5f, CYAN, true);
        heroKicker.setLetterSpacing(0.14f);
        heroCopy.addView(heroKicker);
        TextView heroTitle = text("Seu PC.\nSeu espaço.\nNEVOZ.", compact ? 18 : 32, WHITE, true);
        heroTitle.setLineSpacing(0, 1f);
        LinearLayout.LayoutParams titleParams = new LinearLayout.LayoutParams(
                dp(compact ? 220 : 380), dp(compact ? 58 : 104));
        titleParams.topMargin = dp(compact ? 2 : 7);
        heroCopy.addView(heroTitle, titleParams);

        TextView heroDesc = text("Seu ambiente virtual, pronto para iniciar.",
                compact ? 7 : 10.5f, 0xFFE0EBF6, false);
        LinearLayout.LayoutParams descParams = new LinearLayout.LayoutParams(-1, dp(compact ? 12 : 17));
        descParams.topMargin = dp(compact ? 1 : 3);
        heroCopy.addView(heroDesc, descParams);

        launchButton = primaryButton("›  Iniciar PC", this::launchDesktop);
        LinearLayout.LayoutParams heroActionParams = new LinearLayout.LayoutParams(
                dp(compact ? 112 : 156), dp(compact ? 25 : 36));
        heroActionParams.topMargin = dp(compact ? 3 : 9);
        heroCopy.addView(launchButton, heroActionParams);

        LinearLayout section = new LinearLayout(this);
        section.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams sectionParams = new LinearLayout.LayoutParams(-1, dp(compact ? 16 : 24));
        sectionParams.topMargin = dp(compact ? 3 : 8);
        page.addView(section, sectionParams);
        TextView sectionTitle = text("SEUS AMBIENTES", compact ? 7.5f : 10, WHITE, true);
        sectionTitle.setLetterSpacing(0.1f);
        section.addView(sectionTitle);
        View sectionSpacer = new View(this);
        section.addView(sectionSpacer, new LinearLayout.LayoutParams(0, 1, 1));
        section.addView(text("ESCOLHA SEU SISTEMA", compact ? 6 : 7.5f, MUTED, true));

        LinearLayout cards = new LinearLayout(this);
        cards.setOrientation(LinearLayout.HORIZONTAL);
        cards.setGravity(Gravity.FILL);
        LinearLayout.LayoutParams cardsParams = new LinearLayout.LayoutParams(-1, 0, 1);
        cardsParams.topMargin = dp(compact ? 2 : 4);
        cardsParams.bottomMargin = dp(compact ? 3 : 7);
        page.addView(cards, cardsParams);

        archCard = buildSystemCard("arch", "Arch Linux", "XFCE  ·  FIREFOX",
                "arch-console-tile.webp", BLUE);
        cards.addView(archCard, new LinearLayout.LayoutParams(0, -1, 1));

        debianCard = buildSystemCard("debian", "Debian 13", "XFCE  ·  FIREFOX ESR",
                "debian-console-tile.webp", Color.rgb(229, 54, 112));
        LinearLayout.LayoutParams debianParams = new LinearLayout.LayoutParams(0, -1, 1);
        debianParams.leftMargin = dp(compact ? 5 : 10);
        cards.addView(debianCard, debianParams);

        LinearLayout windowsCard = buildWindowsCard();
        LinearLayout.LayoutParams windowsParams = new LinearLayout.LayoutParams(0, -1, 1);
        windowsParams.leftMargin = dp(compact ? 5 : 10);
        cards.addView(windowsCard, windowsParams);

        LinearLayout quickRow = new LinearLayout(this);
        quickRow.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams quickParams = new LinearLayout.LayoutParams(-1, dp(compact ? 38 : 54));
        quickParams.bottomMargin = dp(compact ? 2 : 5);
        page.addView(quickRow, quickParams);
        TextView quickTitle = text("ACESSOS\nRÁPIDOS", compact ? 6.5f : 8.5f, WHITE, true);
        quickTitle.setGravity(Gravity.CENTER_VERTICAL | Gravity.LEFT);
        quickRow.addView(quickTitle, new LinearLayout.LayoutParams(dp(compact ? 58 : 92), -1));
        quickRow.addView(quickAccessTile("▰", "Arquivos"), new LinearLayout.LayoutParams(0, -1, 1));
        quickRow.addView(quickAccessTile(">_", "Terminal"), new LinearLayout.LayoutParams(0, -1, 1));
        quickRow.addView(quickAccessTile("</>", "VS Code"), new LinearLayout.LayoutParams(0, -1, 1));
        quickRow.addView(quickAccessTile("◎", "Navegador"), new LinearLayout.LayoutParams(0, -1, 1));

        LinearLayout statusBar = new LinearLayout(this);
        statusBar.setGravity(Gravity.CENTER_VERTICAL);
        statusBar.setPadding(dp(7), 0, dp(7), 0);
        statusBar.setBackground(glass(0xA9081B2E, 9, 0x44588EBA));
        page.addView(statusBar, new LinearLayout.LayoutParams(-1, dp(compact ? 17 : 23)));
        selectedName = text("Arch Linux", compact ? 6.2f : 8.5f, WHITE, true);
        statusBar.addView(selectedName);
        selectedState = text("Pronto para abrir", compact ? 5.8f : 7.5f, MUTED, false);
        LinearLayout.LayoutParams stateParams = new LinearLayout.LayoutParams(0, -1, 1);
        stateParams.leftMargin = dp(7);
        statusBar.addView(selectedState, stateParams);
        memoryValue = text("-- GB RAM", compact ? 5.8f : 7.2f, WHITE, true);
        statusBar.addView(memoryValue);
        storageValue = text("-- GB livres", compact ? 5.8f : 7.2f, MUTED, false);
        LinearLayout.LayoutParams storageParams = new LinearLayout.LayoutParams(-2, -1);
        storageParams.leftMargin = dp(9);
        statusBar.addView(storageValue, storageParams);

        setContentView(root);
    }

    private LinearLayout buildSystemCard(String id, String title, String detail,
                                         String coverAsset, int accent) {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(dp(compact ? 5 : 9), dp(compact ? 4 : 7),
                dp(compact ? 5 : 9), dp(compact ? 4 : 7));
        card.setBackground(glass(0xD9081A30, 13, accent));
        card.setOnClickListener(v -> selectSystem(id));

        FrameLayout artwork = new FrameLayout(this);
        artwork.setClipToOutline(true);
        artwork.setBackground(glass(0xff0a1c32, 10, 0x557ca7c8));
        card.addView(artwork, new LinearLayout.LayoutParams(-1, 0, 1));

        ImageView cover = assetImage(coverAsset);
        cover.setScaleType(ImageView.ScaleType.CENTER_CROP);
        artwork.addView(cover, new FrameLayout.LayoutParams(-1, -1));

        View shade = new View(this);
        shade.setBackground(new GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{0x60051223, 0x08051223, 0xA8051223}));
        artwork.addView(shade, new FrameLayout.LayoutParams(-1, -1));

        TextView category = text("LINUX  ·  ARM64", compact ? 5.5f : 6.8f, 0xffd9f2ff, true);
        FrameLayout.LayoutParams categoryParams = new FrameLayout.LayoutParams(
                -2, dp(compact ? 12 : 16), Gravity.LEFT | Gravity.TOP);
        categoryParams.leftMargin = dp(compact ? 5 : 8);
        categoryParams.topMargin = dp(compact ? 4 : 7);
        artwork.addView(category, categoryParams);

        TextView name = text(title, compact ? 8 : 12, WHITE, true);
        FrameLayout.LayoutParams nameParams = new FrameLayout.LayoutParams(
                -1, dp(compact ? 17 : 23), Gravity.LEFT | Gravity.BOTTOM);
        nameParams.leftMargin = dp(compact ? 5 : 9);
        nameParams.bottomMargin = dp(compact ? 3 : 7);
        artwork.addView(name, nameParams);

        LinearLayout footer = new LinearLayout(this);
        footer.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams footerParams = new LinearLayout.LayoutParams(-1, dp(compact ? 20 : 29));
        footerParams.topMargin = dp(compact ? 2 : 4);
        card.addView(footer, footerParams);

        TextView state = text(isInstalled(id) ? "PRONTO" : "DISPONÍVEL",
                compact ? 5.5f : 7.2f, GREEN, true);
        state.setLetterSpacing(0.04f);
        footer.addView(state, new LinearLayout.LayoutParams(0, -1, 1));

        Button start = outlinedButton("▷  Iniciar", () -> {
            selectSystem(id);
            launchDesktop();
        });
        footer.addView(start, new LinearLayout.LayoutParams(dp(compact ? 54 : 78), dp(compact ? 18 : 25)));
        card.setTag(state);
        return card;
    }

    private LinearLayout buildWindowsCard() {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(dp(compact ? 5 : 9), dp(compact ? 4 : 7),
                dp(compact ? 5 : 9), dp(compact ? 4 : 7));
        card.setBackground(glass(0xD90A1025, 13, 0xA34D78E8));
        card.setOnClickListener(v -> openWindowsVm());

        FrameLayout artwork = new FrameLayout(this);
        artwork.setClipToOutline(true);
        card.addView(artwork, new LinearLayout.LayoutParams(-1, 0, 1));
        ImageView scene = assetImage("windows-console-tile.webp");
        scene.setScaleType(ImageView.ScaleType.CENTER_CROP);
        artwork.addView(scene, new FrameLayout.LayoutParams(-1, -1));

        View tint = new View(this);
        tint.setBackground(new GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{0x40051A35, 0x08051A35, 0xB0051023}));
        artwork.addView(tint, new FrameLayout.LayoutParams(-1, -1));

        TextView category = text("PC VIRTUAL  ·  QEMU", compact ? 5.4f : 6.8f, 0xffdceeff, true);
        FrameLayout.LayoutParams categoryParams = new FrameLayout.LayoutParams(
                -2, dp(compact ? 12 : 16), Gravity.LEFT | Gravity.TOP);
        categoryParams.leftMargin = dp(compact ? 5 : 8);
        categoryParams.topMargin = dp(compact ? 4 : 7);
        artwork.addView(category, categoryParams);

        TextView name = text("Windows 10", compact ? 8 : 12, WHITE, true);
        FrameLayout.LayoutParams nameParams = new FrameLayout.LayoutParams(
                -1, dp(compact ? 17 : 23), Gravity.LEFT | Gravity.BOTTOM);
        nameParams.leftMargin = dp(compact ? 5 : 9);
        nameParams.bottomMargin = dp(compact ? 3 : 7);
        artwork.addView(name, nameParams);

        LinearLayout footer = new LinearLayout(this);
        footer.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams footerParams = new LinearLayout.LayoutParams(-1, dp(compact ? 20 : 29));
        footerParams.topMargin = dp(compact ? 2 : 4);
        card.addView(footer, footerParams);
        TextView state = text("QEMU  ·  x64", compact ? 5.4f : 7.2f, 0xffd7e5ff, true);
        footer.addView(state, new LinearLayout.LayoutParams(0, -1, 1));
        footer.addView(outlinedButton("▷  Iniciar", this::openWindowsVm),
                new LinearLayout.LayoutParams(dp(compact ? 54 : 78), dp(compact ? 18 : 25)));
        return card;
    }

    private void addConsoleTab(LinearLayout header, String symbol, String label,
                               boolean active, Runnable action) {
        LinearLayout tab = new LinearLayout(this);
        tab.setOrientation(LinearLayout.VERTICAL);
        tab.setGravity(Gravity.CENTER);
        tab.setPadding(dp(compact ? 2 : 5), 0, dp(compact ? 2 : 5), 0);
        TextView title = text(symbol + "  " + label, compact ? 6.3f : 8.8f,
                active ? WHITE : 0xffC4D2E4, true);
        title.setGravity(Gravity.CENTER);
        tab.addView(title, new LinearLayout.LayoutParams(-1, 0, 1));

        View indicator = new View(this);
        indicator.setBackgroundColor(active ? BLUE : Color.TRANSPARENT);
        tab.addView(indicator, new LinearLayout.LayoutParams(dp(active ? 24 : 9), dp(2)));

        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(0, -1, 1);
        header.addView(tab, params);
        if (action != null) tab.setOnClickListener(v -> action.run());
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
        selectedDistro = "debian".equals(distro) ? "debian" : "arch";
        preferences.edit().putString("linux_distro", selectedDistro).apply();
        refreshHome();
    }

    private void refreshHome() {
        if (selectedName == null) return;
        selectedDistro = readDistro();
        boolean installed = isInstalled(selectedDistro);
        boolean partial = hasRootfs(selectedDistro);

        String displayName = "debian".equals(selectedDistro) ? "Debian 13 Trixie" : "Arch Linux";
        selectedName.setText(displayName);
        selectedState.setText(installed ? "Pronto para abrir"
                : partial ? "Continuar instalação" : "Nova instalação");
        launchButton.setText("›  Iniciar PC");

        updateCard(archCard, "arch");
        updateCard(debianCard, "debian");

        ActivityManager manager = (ActivityManager) getSystemService(ACTIVITY_SERVICE);
        ActivityManager.MemoryInfo info = new ActivityManager.MemoryInfo();
        if (manager != null) manager.getMemoryInfo(info);
        long free = new StatFs(getFilesDir().getAbsolutePath()).getAvailableBytes();
        memoryValue.setText(String.format(Locale.US, "%.1f GB RAM", info.totalMem / 1073741824.0));
        storageValue.setText(String.format(Locale.US, "%.1f GB livres", free / 1073741824.0));
    }

    private void updateCard(LinearLayout card, String distro) {
        if (card == null) return;
        boolean selected = selectedDistro.equals(distro);
        boolean installed = isInstalled(distro);
        card.setBackground(glass(
                selected ? 0xDD0B3456 : 0xB809213D,
                17,
                selected ? 0xFFE2F7FF : 0x995B88B2));
        TextView state = (TextView) card.getTag();
        if (state != null) {
            state.setText(installed ? "INSTALADO" : selected ? "SELECIONADO" : "SELECIONAR");
            state.setTextColor(installed ? GREEN : selected ? CYAN : 0xFFBED4E8);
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
                .setMessage("NEVOZ é um desktop local com Arch Linux ARM64, Debian 13 e uma opção de PC virtual Windows 10 por QEMU. Os ambientes Linux rodam diretamente no Android; o Windows x64 depende de emulação e pode ficar lento sem KVM.")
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
