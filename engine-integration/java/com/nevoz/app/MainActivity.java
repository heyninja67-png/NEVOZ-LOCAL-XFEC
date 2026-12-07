package com.nevoz.app;

import android.app.Activity;
import android.app.ActivityManager;
import android.app.AlertDialog;
import android.app.NativeActivity;
import android.content.Intent;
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

import java.io.InputStream;
import java.io.File;
import java.util.Arrays;
import java.util.Locale;

public final class MainActivity extends Activity {
    private static final int BG = Color.rgb(5, 10, 20);
    private static final int SURFACE = Color.rgb(13, 24, 42);
    private static final int SURFACE_LIGHT = Color.rgb(20, 37, 60);
    private static final int TEXT = Color.rgb(241, 247, 255);
    private static final int MUTED = Color.rgb(151, 171, 194);
    private static final int CYAN = Color.rgb(80, 213, 238);
    private static final int GREEN = Color.rgb(94, 221, 174);
    private static final int BORDER = Color.rgb(43, 67, 93);

    private SharedPreferences preferences;
    private String selectedDistro;
    private TextView selectedLabel;
    private TextView stateLabel;
    private TextView storageLabel;
    private TextView memoryLabel;
    private Button launchButton;
    private LinearLayout archCard;
    private LinearLayout debianCard;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setRequestedOrientation(ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE);
        preferences = getSharedPreferences("nevoz.native", MODE_PRIVATE);
        selectedDistro = readDistro();
        enableImmersiveMode();
        buildDashboard();
        refreshDashboard();
    }

    private void enableImmersiveMode() {
        Window window = getWindow();
        window.setStatusBarColor(BG);
        window.setNavigationBarColor(BG);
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
        if (hasFocus) enableImmersiveMode();
    }

    @Override
    protected void onResume() {
        super.onResume();
        selectedDistro = readDistro();
        refreshDashboard();
    }

    private String readDistro() {
        String value = preferences.getString("linux_distro", null);
        if ("arch".equals(value) || "debian".equals(value)) return value;

        // New installations default to Debian's smaller ARM64 base archive.
        // Existing Arch users keep their original rootfs as the selected desktop.
        String initial = hasRootfs("arch") ? "arch" : "debian";
        preferences.edit().putString("linux_distro", initial).apply();
        return initial;
    }

    private File getSelectedRoot() {
        if ("debian".equals(selectedDistro)) {
            return new File(new File(getFilesDir(), "linux"), "debian");
        }
        // Keep the original Arch location so existing Arch installations survive updates.
        return new File(getFilesDir(), "arch");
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

    private void buildDashboard() {
        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(BG);

        LinearLayout shell = new LinearLayout(this);
        shell.setOrientation(LinearLayout.VERTICAL);
        shell.setPadding(dp(14), dp(7), dp(14), dp(7));
        root.addView(shell, new FrameLayout.LayoutParams(-1, -1));

        // Brand bar.
        LinearLayout header = new LinearLayout(this);
        header.setGravity(Gravity.CENTER_VERTICAL);
        shell.addView(header, new LinearLayout.LayoutParams(-1, dp(38)));

        ImageView logo = assetImage("nevoz-icon.png");
        header.addView(logo, new LinearLayout.LayoutParams(dp(34), dp(34)));

        LinearLayout brand = new LinearLayout(this);
        brand.setOrientation(LinearLayout.VERTICAL);
        brand.setPadding(dp(9), 0, 0, 0);
        brand.addView(label("NEVOZ", 15, TEXT, true));
        brand.addView(label("LOCAL DESKTOP", 7, CYAN, true));
        header.addView(brand);

        View spacer = new View(this);
        header.addView(spacer, new LinearLayout.LayoutParams(0, 1, 1));
        TextView localChip = chip("●  EXECUÇÃO NO APARELHO", GREEN,
                Color.rgb(10, 40, 38), Color.rgb(35, 100, 86));
        header.addView(localChip);
        TextView info = label("ⓘ", 18, MUTED, true);
        info.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams infoParams = new LinearLayout.LayoutParams(dp(36), dp(34));
        infoParams.leftMargin = dp(6);
        header.addView(info, infoParams);
        info.setOnClickListener(v -> showInfo());

        // Main area is fixed-height and never scrolls.
        LinearLayout content = new LinearLayout(this);
        content.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams contentParams = new LinearLayout.LayoutParams(-1, 0, 1);
        contentParams.topMargin = dp(5);
        contentParams.bottomMargin = dp(7);
        shell.addView(content, contentParams);

        LinearLayout left = new LinearLayout(this);
        left.setOrientation(LinearLayout.VERTICAL);
        left.setPadding(dp(15), dp(11), dp(14), dp(10));
        left.setBackground(roundRect(SURFACE, 19, BORDER));
        content.addView(left, new LinearLayout.LayoutParams(0, -1, 0.84f));

        LinearLayout right = new LinearLayout(this);
        right.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams rightParams = new LinearLayout.LayoutParams(0, -1, 1.45f);
        rightParams.leftMargin = dp(9);
        content.addView(right, rightParams);

        // Editorial left column.
        left.addView(chip("SEU AMBIENTE  ·  SEU CONTROLE", CYAN,
                Color.rgb(11, 39, 59), Color.rgb(38, 90, 122)));
        addGap(left, 10);
        left.addView(label("Seu Linux.\nSeu jeito de trabalhar.", 23, TEXT, true));
        addGap(left, 6);
        TextView intro = label("Desktops Linux ARM64 executados localmente, sem nuvem e sem root.",
                10, MUTED, false);
        intro.setLineSpacing(dp(2), 1f);
        left.addView(intro);

        addGap(left, 12);
        TextView selectedEyebrow = label("SISTEMA SELECIONADO", 7, MUTED, true);
        left.addView(selectedEyebrow);
        selectedLabel = label("Arch Linux ARM64", 13, TEXT, true);
        LinearLayout.LayoutParams selectedParams = new LinearLayout.LayoutParams(-1, dp(25));
        selectedParams.topMargin = dp(3);
        left.addView(selectedLabel, selectedParams);

        launchButton = primaryButton("INSTALAR E ABRIR", this::launchDesktop);
        LinearLayout.LayoutParams launchParams = new LinearLayout.LayoutParams(-1, dp(43));
        launchParams.topMargin = dp(8);
        left.addView(launchButton, launchParams);

        addGap(left, 7);
        stateLabel = label("●  PRIMEIRA INSTALAÇÃO", 8, CYAN, true);
        left.addView(stateLabel);

        View flexible = new View(this);
        left.addView(flexible, new LinearLayout.LayoutParams(1, 0, 1));

        LinearLayout badges = new LinearLayout(this);
        badges.setGravity(Gravity.CENTER_VERTICAL);
        left.addView(badges);
        badges.addView(smallPill("SEM ROOT"));
        badges.addView(smallPill("ARM64"));
        badges.addView(smallPill("PRIVADO"));

        // The main visual is a real image asset, not a Canvas mockup.
        FrameLayout hero = new FrameLayout(this);
        hero.setBackground(roundRect(SURFACE_LIGHT, 19, BORDER));
        hero.setClipToOutline(true);
        LinearLayout.LayoutParams heroParams = new LinearLayout.LayoutParams(-1, 0, 1);
        right.addView(hero, heroParams);

        ImageView artwork = assetImage("nevoz-hero.png");
        artwork.setScaleType(ImageView.ScaleType.CENTER_CROP);
        hero.addView(artwork, new FrameLayout.LayoutParams(-1, -1));

        LinearLayout heroCaption = new LinearLayout(this);
        heroCaption.setOrientation(LinearLayout.VERTICAL);
        heroCaption.setPadding(dp(12), dp(8), dp(12), dp(8));
        heroCaption.setBackground(roundRect(Color.rgb(5, 18, 34), 13,
                Color.rgb(44, 102, 135)));
        FrameLayout.LayoutParams captionParams = new FrameLayout.LayoutParams(
                -2, -2, Gravity.BOTTOM | Gravity.LEFT);
        captionParams.leftMargin = dp(12);
        captionParams.bottomMargin = dp(10);
        hero.addView(heroCaption, captionParams);
        heroCaption.addView(label("NEVOZ WORKSPACE", 8, CYAN, true));
        heroCaption.addView(label("Um desktop completo na tela do seu celular.", 9, TEXT, true));

        // Distro selector with separate logos and preserved installations.
        LinearLayout selectorHeader = new LinearLayout(this);
        selectorHeader.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams selectorHeaderParams = new LinearLayout.LayoutParams(-1, dp(26));
        selectorHeaderParams.topMargin = dp(5);
        right.addView(selectorHeader, selectorHeaderParams);
        selectorHeader.addView(label("ESCOLHA SUA DISTRIBUIÇÃO", 8, MUTED, true),
                new LinearLayout.LayoutParams(0, -2, 1));
        selectorHeader.addView(chip("2 SISTEMAS ARM64", CYAN,
                Color.rgb(10, 34, 52), Color.rgb(30, 82, 111)));

        LinearLayout distroRow = new LinearLayout(this);
        distroRow.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams distroParams = new LinearLayout.LayoutParams(-1, dp(84));
        distroParams.topMargin = dp(3);
        right.addView(distroRow, distroParams);

        archCard = buildDistroCard("arch", "Arch Linux", "ARM64  ·  Rolling",
                "archlinux.png");
        distroRow.addView(archCard, new LinearLayout.LayoutParams(0, -1, 1));
        debianCard = buildDistroCard("debian", "Debian 13", "Trixie  ·  Stable",
                "debian.png");
        LinearLayout.LayoutParams debianParams = new LinearLayout.LayoutParams(0, -1, 1);
        debianParams.leftMargin = dp(7);
        distroRow.addView(debianCard, debianParams);

        // Footer stays visible even on short landscape displays.
        LinearLayout footer = new LinearLayout(this);
        footer.setGravity(Gravity.CENTER_VERTICAL);
        footer.setPadding(dp(12), dp(3), dp(12), dp(3));
        footer.setBackground(roundRect(Color.rgb(9, 17, 31), 12, BORDER));
        shell.addView(footer, new LinearLayout.LayoutParams(-1, dp(34)));

        LinearLayout footerSystem = metric("AMBIENTE", "Arch + Debian");
        footer.addView(footerSystem, new LinearLayout.LayoutParams(0, -1, 1));
        memoryLabel = label("-- GB RAM", 8, TEXT, true);
        footer.addView(memoryLabel, new LinearLayout.LayoutParams(0, -1, 0.8f));
        storageLabel = label("-- GB LIVRES", 8, TEXT, true);
        footer.addView(storageLabel, new LinearLayout.LayoutParams(0, -1, 0.9f));
        TextView windows = label("WINDOWS 10  ·  EM ESTUDO", 7, MUTED, true);
        footer.addView(windows, new LinearLayout.LayoutParams(0, -1, 1));
        windows.setOnClickListener(v -> showWindowsInfo());

        setContentView(root);
    }

    private LinearLayout buildDistroCard(String id, String title, String detail, String iconName) {
        LinearLayout card = new LinearLayout(this);
        card.setGravity(Gravity.CENTER_VERTICAL);
        card.setOrientation(LinearLayout.HORIZONTAL);
        card.setPadding(dp(10), dp(7), dp(8), dp(7));
        card.setBackground(roundRect(SURFACE, 14, BORDER));
        card.setOnClickListener(v -> selectDistro(id));

        ImageView icon = assetImage(iconName);
        // Brand colors keep the monochrome Simple Icons marks visible on dark cards.
        icon.setColorFilter("debian".equals(id)
                ? Color.rgb(215, 10, 83)
                : Color.rgb(23, 147, 209));
        LinearLayout.LayoutParams iconParams = new LinearLayout.LayoutParams(dp(34), dp(34));
        iconParams.rightMargin = dp(8);
        card.addView(icon, iconParams);

        LinearLayout text = new LinearLayout(this);
        text.setOrientation(LinearLayout.VERTICAL);
        text.addView(label(title, 11, TEXT, true));
        addGap(text, 2);
        text.addView(label(detail, 7.5f, MUTED, true));
        TextView state = label(isInstalled(id) ? "● INSTALADO" : "● DISPONÍVEL",
                7, isInstalled(id) ? GREEN : CYAN, true);
        LinearLayout.LayoutParams stateParams = new LinearLayout.LayoutParams(
                -1, dp(14));
        stateParams.topMargin = dp(3);
        text.addView(state, stateParams);
        card.addView(text, new LinearLayout.LayoutParams(0, -2, 1));
        card.setTag(state);
        return card;
    }

    private void selectDistro(String distro) {
        selectedDistro = "debian".equals(distro) ? "debian" : "arch";
        preferences.edit().putString("linux_distro", selectedDistro).apply();
        refreshDashboard();
    }

    private void refreshDashboard() {
        if (selectedLabel == null) return;
        selectedDistro = readDistro();
        boolean installed = isInstalled(selectedDistro);
        boolean rootfsReady = hasRootfs(selectedDistro);
        selectedLabel.setText("debian".equals(selectedDistro)
                ? "Debian 13 Trixie ARM64"
                : "Arch Linux ARM64");
        stateLabel.setText(installed ? "●  JÁ INSTALADO NESTE CELULAR"
                : rootfsReady ? "●  CONTINUAR INSTALAÇÃO" : "●  PRONTO PARA INSTALAR");
        stateLabel.setTextColor(installed ? GREEN : CYAN);
        launchButton.setText(installed
                ? ("debian".equals(selectedDistro) ? "ABRIR DEBIAN" : "ABRIR ARCH LINUX")
                : rootfsReady ? "CONTINUAR INSTALAÇÃO"
                : ("debian".equals(selectedDistro) ? "INSTALAR DEBIAN E ABRIR" : "INSTALAR ARCH E ABRIR"));

        applyDistroCardState(archCard, "arch");
        applyDistroCardState(debianCard, "debian");

        ActivityManager manager = (ActivityManager) getSystemService(ACTIVITY_SERVICE);
        ActivityManager.MemoryInfo info = new ActivityManager.MemoryInfo();
        if (manager != null) manager.getMemoryInfo(info);
        long free = new StatFs(getFilesDir().getAbsolutePath()).getAvailableBytes();

        memoryLabel.setText(String.format(Locale.US, "%.1f GB RAM",
                info.totalMem / 1073741824.0));
        storageLabel.setText(String.format(Locale.US, "%.1f GB LIVRES",
                free / 1073741824.0));
    }

    private void applyDistroCardState(LinearLayout card, String id) {
        if (card == null) return;
        boolean selected = selectedDistro.equals(id);
        boolean installed = isInstalled(id);
        card.setBackground(roundRect(
                selected ? Color.rgb(15, 47, 67) : SURFACE,
                14,
                selected ? CYAN : BORDER));
        TextView state = (TextView) card.getTag();
        if (state != null) {
            state.setText(installed ? "● INSTALADO" : "● DISPONÍVEL");
            state.setTextColor(installed ? GREEN : (selected ? CYAN : MUTED));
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
                    .setTitle("Espaço insuficiente")
                    .setMessage(String.format(Locale.US,
                            "A primeira instalação do desktop precisa de pelo menos 4 GB livres. Há %.1f GB disponíveis.",
                            free / 1073741824.0))
                    .setPositiveButton("OK", null).show();
            return;
        }

        try {
            startActivity(new Intent(this, NativeActivity.class));
        } catch (Exception error) {
            Toast.makeText(this, "Não foi possível abrir o ambiente Linux: "
                    + error.getMessage(), Toast.LENGTH_LONG).show();
        }
    }

    private void showInfo() {
        new AlertDialog.Builder(this)
                .setTitle("NEVOZ Local Desktop")
                .setMessage("O NEVOZ executa o sistema no próprio celular, sem servidor remoto e sem root. "
                        + "Arch Linux ARM64 e Debian 13 Trixie ARM64 têm ambientes separados. "
                        + "A instalação inicial baixa o rootfs e instala os componentes XFCE; depois disso, "
                        + "os arquivos permanecem no armazenamento privado do aplicativo.")
                .setPositiveButton("Fechar", null).show();
    }

    private void showWindowsInfo() {
        new AlertDialog.Builder(this)
                .setTitle("Windows 10 em estudo")
                .setMessage("O Windows ainda não está disponível. O motor atual foi feito para Linux ARM64 em PRoot; "
                        + "Windows exige outra camada de virtualização, que não está integrada nesta versão.")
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
        button.setTextSize(9);
        button.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        button.setAllCaps(false);
        button.setTextColor(Color.rgb(4, 22, 31));
        button.setPadding(dp(9), 0, dp(9), 0);
        button.setMinHeight(dp(40));
        button.setBackground(gradient(
                new int[]{Color.rgb(125, 238, 241), Color.rgb(62, 185, 224)},
                12, Color.rgb(151, 246, 248)));
        button.setOnClickListener(v -> action.run());
        return button;
    }

    private TextView chip(String value, int color, int background, int stroke) {
        TextView view = label(value, 7, color, true);
        view.setGravity(Gravity.CENTER);
        view.setPadding(dp(8), dp(5), dp(8), dp(5));
        view.setBackground(roundRect(background, 30, stroke));
        return view;
    }

    private TextView smallPill(String value) {
        TextView pill = label(value, 6, Color.rgb(182, 212, 231), true);
        pill.setGravity(Gravity.CENTER);
        pill.setPadding(dp(5), dp(4), dp(5), dp(4));
        pill.setBackground(roundRect(Color.rgb(17, 34, 55), 7, BORDER));
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-2, dp(20));
        params.rightMargin = dp(5);
        pill.setLayoutParams(params);
        return pill;
    }

    private LinearLayout metric(String heading, String value) {
        LinearLayout box = new LinearLayout(this);
        box.setGravity(Gravity.CENTER_VERTICAL);
        box.setOrientation(LinearLayout.VERTICAL);
        box.addView(label(heading, 6, CYAN, true));
        box.addView(label(value, 8, TEXT, true));
        return box;
    }

    private TextView label(String value, float size, int color, boolean bold) {
        TextView view = new TextView(this);
        view.setText(value);
        view.setTextSize(size);
        view.setTextColor(color);
        view.setGravity(Gravity.CENTER_VERTICAL);
        view.setIncludeFontPadding(false);
        if (bold) view.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        return view;
    }

    private void addGap(LinearLayout parent, int value) {
        parent.addView(new View(this), new LinearLayout.LayoutParams(1, dp(value)));
    }

    private GradientDrawable roundRect(int color, int radius, int stroke) {
        GradientDrawable drawable = new GradientDrawable();
        drawable.setColor(color);
        drawable.setCornerRadius(dp(radius));
        if (stroke != color) drawable.setStroke(dp(1), stroke);
        return drawable;
    }

    private GradientDrawable gradient(int[] colors, int radius, int stroke) {
        GradientDrawable drawable = new GradientDrawable(
                GradientDrawable.Orientation.LEFT_RIGHT, colors);
        drawable.setCornerRadius(dp(radius));
        drawable.setStroke(dp(1), stroke);
        return drawable;
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }

    @Override
    public void onBackPressed() {
        super.onBackPressed();
    }
}
