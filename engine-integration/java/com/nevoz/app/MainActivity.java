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
        root.setBackgroundColor(DARK);

        ImageView wallpaper = assetImage("nevoz-waterwall.png");
        wallpaper.setScaleType(ImageView.ScaleType.CENTER_CROP);
        root.addView(wallpaper, new FrameLayout.LayoutParams(-1, -1));

        View shade = new View(this);
        shade.setBackground(new GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{0x40204461, 0x70203655, 0xD0061935}));
        root.addView(shade, new FrameLayout.LayoutParams(-1, -1));

        LinearLayout page = new LinearLayout(this);
        page.setOrientation(LinearLayout.VERTICAL);
        int side = compact ? 12 : 19;
        page.setPadding(dp(side), dp(compact ? 5 : 8), dp(side), dp(compact ? 5 : 8));
        root.addView(page, new FrameLayout.LayoutParams(-1, -1));

        // Minimal brand strip.
        LinearLayout header = new LinearLayout(this);
        header.setGravity(Gravity.CENTER_VERTICAL);
        page.addView(header, new LinearLayout.LayoutParams(-1, dp(compact ? 30 : 36)));

        ImageView wordmark = assetImage("nevoz-wordmark.png");
        wordmark.setScaleType(ImageView.ScaleType.FIT_START);
        header.addView(wordmark, new LinearLayout.LayoutParams(dp(compact ? 92 : 116),
                dp(compact ? 26 : 32)));

        View spacer = new View(this);
        header.addView(spacer, new LinearLayout.LayoutParams(0, 1, 1));
        addNavigationTab(header, "DESKTOPS", true, null);
        addNavigationTab(header, "PC VIRTUAL", false,
                () -> openWindowsVm());
        addNavigationTab(header, "APPS WINDOWS", false, () -> showCompatibilityInfo());
        View navSpacer = new View(this);
        header.addView(navSpacer, new LinearLayout.LayoutParams(0, 1, 1));
        TextView info = text("ⓘ", 18, WHITE, true);
        info.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams infoParams = new LinearLayout.LayoutParams(dp(36), dp(32));
        infoParams.leftMargin = dp(4);
        header.addView(info, infoParams);
        info.setOnClickListener(v -> showInfo());

        // Console-style feature area: one large visual story and a row of system tiles.
        FrameLayout hero = new FrameLayout(this);
        hero.setBackground(glass(0xC4091B31, 22, 0x997CA9CA));
        hero.setClipToOutline(true);
        LinearLayout.LayoutParams heroParams = new LinearLayout.LayoutParams(-1, dp(compact ? 104 : 150));
        heroParams.topMargin = dp(compact ? 3 : 7);
        page.addView(hero, heroParams);

        ImageView heroArt = assetImage("windows-ambient.png");
        heroArt.setScaleType(ImageView.ScaleType.CENTER_CROP);
        hero.addView(heroArt, new FrameLayout.LayoutParams(-1, -1));

        View heroShade = new View(this);
        heroShade.setBackground(new GradientDrawable(
                GradientDrawable.Orientation.LEFT_RIGHT,
                new int[]{0xF0081428, 0xA20A1A32, 0x18051A35}));
        hero.addView(heroShade, new FrameLayout.LayoutParams(-1, -1));

        LinearLayout heroCopy = new LinearLayout(this);
        heroCopy.setOrientation(LinearLayout.VERTICAL);
        heroCopy.setGravity(Gravity.CENTER_VERTICAL);
        heroCopy.setPadding(dp(compact ? 15 : 24), dp(8), dp(8), dp(8));
        FrameLayout.LayoutParams heroCopyParams = new FrameLayout.LayoutParams(
                -1, -1, Gravity.LEFT | Gravity.CENTER_VERTICAL);
        hero.addView(heroCopy, heroCopyParams);

        TextView heroKicker = text("NEVOZ  /  EXPERIÊNCIA LOCAL", 7.5f, CYAN, true);
        heroKicker.setLetterSpacing(0.16f);
        heroCopy.addView(heroKicker);
        TextView heroTitle = text(compact ? "Seu desktop começa aqui." : "Seu próximo\ndesktop começa aqui.",
                compact ? 16 : 25, WHITE, true);
        LinearLayout.LayoutParams heroTitleParams = new LinearLayout.LayoutParams(
                dp(compact ? 290 : 440), dp(compact ? 26 : 62));
        heroTitleParams.topMargin = dp(3);
        heroCopy.addView(heroTitle, heroTitleParams);
        TextView heroDesc = text("Arch Linux  ·  Debian 13  ·  PC Windows", 8.5f, 0xFFD5E6F4, false);
        LinearLayout.LayoutParams heroDescParams = new LinearLayout.LayoutParams(-1, dp(18));
        heroDescParams.topMargin = dp(1);
        heroCopy.addView(heroDesc, heroDescParams);

        Button heroAction = primaryButton("ABRIR PC VIRTUAL", this::openWindowsVm);
        LinearLayout.LayoutParams heroActionParams = new LinearLayout.LayoutParams(
                dp(compact ? 144 : 170), dp(compact ? 27 : 32));
        heroActionParams.topMargin = dp(compact ? 2 : 8);
        heroCopy.addView(heroAction, heroActionParams);

        ImageView heroWindows = assetImage("windows10.png");
        heroWindows.setScaleType(ImageView.ScaleType.FIT_CENTER);
        heroWindows.setAlpha(0.94f);
        FrameLayout.LayoutParams heroWindowsParams = new FrameLayout.LayoutParams(
                dp(compact ? 76 : 112), dp(compact ? 76 : 112),
                Gravity.RIGHT | Gravity.CENTER_VERTICAL);
        heroWindowsParams.rightMargin = dp(compact ? 24 : 54);
        hero.addView(heroWindows, heroWindowsParams);

        LinearLayout section = new LinearLayout(this);
        section.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams sectionParams = new LinearLayout.LayoutParams(-1, dp(compact ? 22 : 28));
        sectionParams.topMargin = dp(compact ? 3 : 7);
        page.addView(section, sectionParams);
        TextView sectionTitle = text("SEUS AMBIENTES", 8.5f, WHITE, true);
        sectionTitle.setLetterSpacing(0.12f);
        section.addView(sectionTitle);
        View sectionSpacer = new View(this);
        section.addView(sectionSpacer, new LinearLayout.LayoutParams(0, 1, 1));
        section.addView(text("ESCOLHA UM CARD PARA CONTINUAR", 7, MUTED, true));

        LinearLayout cards = new LinearLayout(this);
        cards.setOrientation(LinearLayout.HORIZONTAL);
        cards.setGravity(Gravity.FILL);
        LinearLayout.LayoutParams cardsParams = new LinearLayout.LayoutParams(-1, 0, 1);
        cardsParams.topMargin = dp(compact ? 2 : 4);
        cardsParams.bottomMargin = dp(compact ? 4 : 7);
        page.addView(cards, cardsParams);

        archCard = buildSystemCard("arch", "Arch Linux", "XFCE  ·  FIREFOX",
                "archlinux.png", BLUE);
        cards.addView(archCard, new LinearLayout.LayoutParams(0, -1, 1));
        debianCard = buildSystemCard("debian", "Debian 13", "XFCE  ·  FIREFOX ESR",
                "debian.png", Color.rgb(229, 54, 112));
        LinearLayout.LayoutParams debianParams = new LinearLayout.LayoutParams(0, -1, 1);
        debianParams.leftMargin = dp(8);
        cards.addView(debianCard, debianParams);
        LinearLayout windowsCard = buildWindowsCard();
        LinearLayout.LayoutParams windowsParams = new LinearLayout.LayoutParams(0, -1, 1);
        windowsParams.leftMargin = dp(8);
        cards.addView(windowsCard, windowsParams);

        // Compact bottom dock keeps the current Linux selection and device status visible.
        LinearLayout dock = new LinearLayout(this);
        dock.setGravity(Gravity.CENTER_VERTICAL);
        dock.setPadding(dp(12), dp(4), dp(8), dp(4));
        dock.setBackground(glass(0xE609172A, 15, 0x9978BCE1));
        page.addView(dock, new LinearLayout.LayoutParams(-1, dp(compact ? 37 : 44)));

        LinearLayout summary = new LinearLayout(this);
        summary.setOrientation(LinearLayout.VERTICAL);
        summary.setGravity(Gravity.CENTER_VERTICAL);
        dock.addView(summary, new LinearLayout.LayoutParams(0, -1, 1.2f));
        selectedName = text("Arch Linux", 10, WHITE, true);
        summary.addView(selectedName);
        selectedState = text("Pronto para abrir", 7, MUTED, false);
        summary.addView(selectedState);

        LinearLayout device = new LinearLayout(this);
        device.setGravity(Gravity.CENTER_VERTICAL);
        device.setOrientation(LinearLayout.VERTICAL);
        dock.addView(device, new LinearLayout.LayoutParams(0, -1, 0.92f));
        memoryValue = text("-- GB RAM", 7, WHITE, true);
        device.addView(memoryValue);
        storageValue = text("-- GB livres", 7, MUTED, false);
        device.addView(storageValue);

        launchButton = primaryButton("ABRIR DESKTOP", this::launchDesktop);
        LinearLayout.LayoutParams buttonParams = new LinearLayout.LayoutParams(
                dp(compact ? 126 : 150), dp(compact ? 29 : 34));
        buttonParams.leftMargin = dp(8);
        dock.addView(launchButton, buttonParams);

        setContentView(root);
    }

    private LinearLayout buildSystemCard(String id, String title, String detail,
                                         String iconAsset, int accent) {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(dp(compact ? 9 : 13), dp(compact ? 7 : 10),
                dp(compact ? 9 : 13), dp(compact ? 6 : 9));
        card.setBackground(glass(0xD9081A30, 17, 0x887BA6C9));
        card.setOnClickListener(v -> selectSystem(id));

        FrameLayout artwork = new FrameLayout(this);
        artwork.setClipToOutline(true);
        artwork.setBackground(glass(0xff0a1c32, 13, 0x557ca7c8));
        card.addView(artwork, new LinearLayout.LayoutParams(-1, dp(compact ? 54 : 82)));

        String coverAsset = "arch".equals(id) ? "arch-landscape.png" : "debian-ambient.png";
        ImageView cover = assetImage(coverAsset);
        cover.setScaleType(ImageView.ScaleType.CENTER_CROP);
        artwork.addView(cover, new FrameLayout.LayoutParams(-1, -1));

        View shade = new View(this);
        shade.setBackground(new GradientDrawable(
                GradientDrawable.Orientation.LEFT_RIGHT,
                new int[]{0x8f07152a, 0x3908172c, 0x2608172c}));
        artwork.addView(shade, new FrameLayout.LayoutParams(-1, -1));

        TextView category = text("LOCAL  ·  ARM64", 6.5f, 0xffd9f2ff, true);
        category.setLetterSpacing(0.1f);
        FrameLayout.LayoutParams categoryParams = new FrameLayout.LayoutParams(
                -2, dp(18), Gravity.LEFT | Gravity.TOP);
        categoryParams.leftMargin = dp(8);
        categoryParams.topMargin = dp(6);
        artwork.addView(category, categoryParams);

        ImageView icon = assetImage(iconAsset);
        icon.setScaleType(ImageView.ScaleType.FIT_CENTER);
        icon.setAlpha(0.98f);
        FrameLayout.LayoutParams iconParams = new FrameLayout.LayoutParams(
                dp(compact ? 42 : 62), dp(compact ? 42 : 62),
                Gravity.RIGHT | Gravity.CENTER_VERTICAL);
        iconParams.rightMargin = dp(compact ? 9 : 16);
        artwork.addView(icon, iconParams);

        TextView arrow = text("›", 22, WHITE, true);
        arrow.setGravity(Gravity.CENTER);
        FrameLayout.LayoutParams arrowParams = new FrameLayout.LayoutParams(
                dp(24), dp(28), Gravity.RIGHT | Gravity.TOP);
        artwork.addView(arrow, arrowParams);

        TextView name = text(title, compact ? 11 : 14, WHITE, true);
        LinearLayout.LayoutParams nameParams = new LinearLayout.LayoutParams(-1, dp(19));
        nameParams.topMargin = dp(compact ? 3 : 5);
        card.addView(name, nameParams);
        TextView sub = text(detail, 7.2f, 0xFFD0E3F2, false);
        LinearLayout.LayoutParams subParams = new LinearLayout.LayoutParams(-1, dp(15));
        subParams.topMargin = dp(1);
        card.addView(sub, subParams);

        TextView state = text(isInstalled(id) ? "INSTALADO" : "SELECIONAR",
                6.8f, isInstalled(id) ? GREEN : 0xFFDAF4FF, true);
        state.setLetterSpacing(0.1f);
        LinearLayout.LayoutParams stateParams = new LinearLayout.LayoutParams(-1, dp(15));
        stateParams.topMargin = dp(1);
        card.addView(state, stateParams);
        card.setTag(state);
        return card;
    }

    private LinearLayout buildWindowsCard() {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(dp(compact ? 9 : 13), dp(compact ? 7 : 10),
                dp(compact ? 9 : 13), dp(compact ? 6 : 9));
        card.setBackground(glass(0xD90A1C32, 17, 0x887BA6C9));
        card.setOnClickListener(v -> openWindowsVm());

        FrameLayout artwork = new FrameLayout(this);
        artwork.setClipToOutline(true);
        card.addView(artwork, new LinearLayout.LayoutParams(-1, dp(compact ? 42 : 64)));
        ImageView scene = assetImage("windows-ambient.png");
        scene.setScaleType(ImageView.ScaleType.CENTER_CROP);
        artwork.addView(scene, new FrameLayout.LayoutParams(-1, -1));
        View tint = new View(this);
        tint.setBackground(new GradientDrawable(
                GradientDrawable.Orientation.LEFT_RIGHT,
                new int[]{0x803C8ACB, 0x30306090, 0x70071425}));
        artwork.addView(tint, new FrameLayout.LayoutParams(-1, -1));
        ImageView icon = assetImage("windows10.png");
        FrameLayout.LayoutParams iconParams = new FrameLayout.LayoutParams(
                dp(compact ? 32 : 46), dp(compact ? 32 : 46),
                Gravity.LEFT | Gravity.CENTER_VERTICAL);
        iconParams.leftMargin = dp(8);
        artwork.addView(icon, iconParams);
        TextView arrow = text("›", 22, WHITE, true);
        arrow.setGravity(Gravity.CENTER);
        FrameLayout.LayoutParams arrowParams = new FrameLayout.LayoutParams(
                dp(24), dp(28), Gravity.RIGHT | Gravity.TOP);
        artwork.addView(arrow, arrowParams);

        TextView name = text("Windows 10", compact ? 11 : 14, WHITE, true);
        LinearLayout.LayoutParams nameParams = new LinearLayout.LayoutParams(-1, dp(19));
        nameParams.topMargin = dp(compact ? 3 : 5);
        card.addView(name, nameParams);
        card.addView(text("PC VIRTUAL  ·  QEMU", 7.2f, 0xFFD0E3F2, false));
        TextView state = text("ABRIR EXPERIÊNCIA", 6.8f, 0xFFFFD89B, true);
        state.setLetterSpacing(0.08f);
        LinearLayout.LayoutParams stateParams = new LinearLayout.LayoutParams(-1, dp(15));
        stateParams.topMargin = dp(2);
        card.addView(state, stateParams);
        return card;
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
        launchButton.setText(installed
                ? ("debian".equals(selectedDistro) ? "ABRIR DEBIAN" : "ABRIR ARCH")
                : partial ? "CONTINUAR INSTALAÇÃO" : ("debian".equals(selectedDistro)
                    ? "INSTALAR DEBIAN" : "INSTALAR ARCH"));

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
        button.setTextSize(8.5f);
        button.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        button.setAllCaps(false);
        button.setTextColor(Color.rgb(5, 27, 44));
        button.setPadding(dp(8), 0, dp(8), 0);
        button.setMinHeight(dp(32));
        button.setBackground(new GradientDrawable(
                GradientDrawable.Orientation.LEFT_RIGHT,
                new int[]{Color.rgb(163, 243, 250), Color.rgb(89, 199, 245)}));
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
