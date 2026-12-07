package com.nevoz.app;

import android.app.Activity;
import android.app.ActivityManager;
import android.app.AlertDialog;
import android.app.NativeActivity;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.ActivityInfo;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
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
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.io.InputStream;
import java.util.Arrays;
import java.util.Locale;

public final class MainActivity extends Activity {
    private static final int BG = Color.rgb(7, 12, 24);
    private static final int PANEL = Color.rgb(15, 25, 43);
    private static final int PANEL_LIGHT = Color.rgb(21, 37, 60);
    private static final int BORDER = Color.rgb(37, 57, 83);
    private static final int TEXT = Color.rgb(239, 246, 255);
    private static final int MUTED = Color.rgb(151, 171, 198);
    private static final int ACCENT = Color.rgb(83, 207, 235);
    private static final int GREEN = Color.rgb(102, 218, 171);

    private SharedPreferences preferences;
    private LinearLayout pageContent;
    private TextView pageTitle;
    private String currentPage = "home";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setRequestedOrientation(ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE);
        preferences = getSharedPreferences("nevoz.native", MODE_PRIVATE);
        applyFullscreen();
        buildShell();
        renderPage();
    }

    private void applyFullscreen() {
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
        if (hasFocus) applyFullscreen();
    }

    @Override
    protected void onResume() {
        super.onResume();
        renderPage();
    }

    private void buildShell() {
        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(BG);

        LinearLayout shell = new LinearLayout(this);
        shell.setOrientation(LinearLayout.HORIZONTAL);
        shell.setPadding(dp(12), dp(10), dp(12), dp(10));
        root.addView(shell, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT));

        LinearLayout sidebar = new LinearLayout(this);
        sidebar.setOrientation(LinearLayout.VERTICAL);
        sidebar.setPadding(dp(12), dp(14), dp(12), dp(12));
        sidebar.setBackground(roundRect(PANEL, 22, BORDER));
        shell.addView(sidebar, new LinearLayout.LayoutParams(dp(174),
                LinearLayout.LayoutParams.MATCH_PARENT));

        LinearLayout brand = new LinearLayout(this);
        brand.setGravity(Gravity.CENTER_VERTICAL);
        brand.setOrientation(LinearLayout.HORIZONTAL);
        ImageView logo = assetImage("nevoz-icon.png");
        brand.addView(logo, new LinearLayout.LayoutParams(dp(44), dp(44)));
        LinearLayout brandWords = new LinearLayout(this);
        brandWords.setOrientation(LinearLayout.VERTICAL);
        brandWords.setPadding(dp(8), 0, 0, 0);
        brandWords.addView(label("NEVOZ", 17, TEXT, true));
        brandWords.addView(label("LOCAL DESKTOP", 8, ACCENT, true));
        brand.addView(brandWords, new LinearLayout.LayoutParams(0,
                LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        sidebar.addView(brand);

        addGap(sidebar, 28);
        sidebar.addView(label("MENU PRINCIPAL", 9, MUTED, true));
        addGap(sidebar, 8);
        addNavItem(sidebar, "⌂", "Visão geral", "home");
        addNavItem(sidebar, "▣", "Meu Linux", "linux");
        addNavItem(sidebar, "ⓘ", "Sobre o NEVOZ", "about");

        View spacer = new View(this);
        sidebar.addView(spacer, new LinearLayout.LayoutParams(1, 0, 1));
        View divider = new View(this);
        divider.setBackgroundColor(BORDER);
        sidebar.addView(divider, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(1)));
        addGap(sidebar, 12);
        LinearLayout localBadge = new LinearLayout(this);
        localBadge.setOrientation(LinearLayout.VERTICAL);
        localBadge.setPadding(dp(10), dp(9), dp(10), dp(9));
        localBadge.setBackground(roundRect(Color.rgb(12, 39, 49), 13,
                Color.rgb(25, 82, 91)));
        localBadge.addView(label("●  EXECUÇÃO LOCAL", 9, GREEN, true));
        addGap(localBadge, 3);
        localBadge.addView(label("Seu celular é o computador.", 9, MUTED, false));
        sidebar.addView(localBadge);

        LinearLayout main = new LinearLayout(this);
        main.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams mainParams = new LinearLayout.LayoutParams(0,
                LinearLayout.LayoutParams.MATCH_PARENT, 1);
        mainParams.leftMargin = dp(12);
        shell.addView(main, mainParams);

        LinearLayout top = new LinearLayout(this);
        top.setGravity(Gravity.CENTER_VERTICAL);
        top.setPadding(dp(4), 0, dp(4), dp(9));
        main.addView(top, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(42)));
        pageTitle = label("Visão geral", 17, TEXT, true);
        top.addView(pageTitle, new LinearLayout.LayoutParams(0,
                LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        TextView privacy = label("●  PRIVADO  ·  SEM SERVIDOR", 9, GREEN, true);
        privacy.setPadding(dp(10), dp(7), dp(10), dp(7));
        privacy.setBackground(roundRect(Color.rgb(12, 39, 49), 30,
                Color.rgb(25, 82, 91)));
        top.addView(privacy);

        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        scroll.setClipToPadding(false);
        scroll.setVerticalScrollBarEnabled(false);
        main.addView(scroll, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 0, 1));
        pageContent = new LinearLayout(this);
        pageContent.setOrientation(LinearLayout.VERTICAL);
        pageContent.setPadding(dp(2), dp(3), dp(3), dp(16));
        scroll.addView(pageContent, new ScrollView.LayoutParams(
                ScrollView.LayoutParams.MATCH_PARENT,
                ScrollView.LayoutParams.WRAP_CONTENT));

        TextView footer = label("NEVOZ  •  ARCH LINUX ARM64 + XFCE  •  FEITO PARA ANDROID",
                8, Color.rgb(91, 112, 140), true);
        footer.setGravity(Gravity.END | Gravity.CENTER_VERTICAL);
        footer.setPadding(0, dp(6), dp(3), 0);
        main.addView(footer, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(22)));

        setContentView(root);
    }

    private void addNavItem(LinearLayout parent, String symbol, String title, String page) {
        LinearLayout item = new LinearLayout(this);
        item.setGravity(Gravity.CENTER_VERTICAL);
        item.setOrientation(LinearLayout.HORIZONTAL);
        item.setPadding(dp(11), dp(10), dp(8), dp(10));
        item.setBackground(roundRect(page.equals(currentPage)
                ? Color.rgb(24, 53, 77) : PANEL, 12,
                page.equals(currentPage) ? Color.rgb(40, 102, 132) : PANEL));
        TextView icon = label(symbol, 18, page.equals(currentPage) ? ACCENT : MUTED, true);
        item.addView(icon, new LinearLayout.LayoutParams(dp(25),
                LinearLayout.LayoutParams.WRAP_CONTENT));
        TextView name = label(title, 11, page.equals(currentPage) ? TEXT : MUTED, true);
        item.addView(name, new LinearLayout.LayoutParams(0,
                LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(43));
        params.bottomMargin = dp(5);
        parent.addView(item, params);
        item.setOnClickListener(v -> showPage(page));
    }

    private void showPage(String page) {
        currentPage = page;
        renderPage();
        buildShellNavigationState();
    }

    private void buildShellNavigationState() {
        // Rebuild the compact shell so the selected native navigation item stays highlighted.
        buildShell();
        renderPage();
    }

    private void renderPage() {
        if (pageContent == null) return;
        pageContent.removeAllViews();
        if ("linux".equals(currentPage)) {
            pageTitle.setText("Meu Linux");
            showLinuxPage();
        } else if ("about".equals(currentPage)) {
            pageTitle.setText("Sobre o NEVOZ");
            showAboutPage();
        } else {
            currentPage = "home";
            pageTitle.setText("Visão geral");
            showHomePage();
        }
    }

    private void showHomePage() {
        DeviceSnapshot device = readDeviceSnapshot();
        String name = preferences.getString("pc_name", "Meu NEVOZ Linux");

        TextView headline = label("Seu desktop Linux. No seu celular.", 22, TEXT, true);
        pageContent.addView(headline);
        TextView subhead = label("Um ambiente local com interface nativa e controle simples.", 11, MUTED, false);
        addGap(pageContent, 4);
        pageContent.addView(subhead);
        addGap(pageContent, 12);

        LinearLayout hero = new LinearLayout(this);
        hero.setGravity(Gravity.CENTER_VERTICAL);
        hero.setOrientation(LinearLayout.HORIZONTAL);
        hero.setPadding(dp(18), dp(14), dp(16), dp(14));
        hero.setBackground(gradient(
                new int[]{Color.rgb(19, 57, 83), Color.rgb(14, 31, 56), Color.rgb(13, 25, 45)},
                20, Color.rgb(40, 100, 132)));
        pageContent.addView(hero, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(158)));

        LinearLayout copy = new LinearLayout(this);
        copy.setOrientation(LinearLayout.VERTICAL);
        hero.addView(copy, new LinearLayout.LayoutParams(0,
                LinearLayout.LayoutParams.MATCH_PARENT, 1));
        TextView eyebrow = label("NEVOZ LOCAL DESKTOP", 9, ACCENT, true);
        copy.addView(eyebrow);
        addGap(copy, 7);
        copy.addView(label("Seu espaço Linux,\npronto para usar.", 20, TEXT, true));
        addGap(copy, 5);
        copy.addView(label(device.installed
                ? "Seu ambiente está instalado neste aparelho."
                : "Configure o Arch Linux ARM64 com XFCE neste aparelho.",
                10, MUTED, false));
        addGap(copy, 10);
        Button launch = actionButton(device.installed ? "ABRIR MEU LINUX" : "INSTALAR E ABRIR",
                true, this::launchDesktop);
        copy.addView(launch, new LinearLayout.LayoutParams(dp(174), dp(39)));

        ImageView art = assetImage("nevoz-hero.png");
        art.setScaleType(ImageView.ScaleType.FIT_CENTER);
        LinearLayout.LayoutParams artParams = new LinearLayout.LayoutParams(dp(154),
                LinearLayout.LayoutParams.MATCH_PARENT);
        artParams.leftMargin = dp(8);
        hero.addView(art, artParams);

        addGap(pageContent, 12);
        LinearLayout metrics = new LinearLayout(this);
        metrics.setOrientation(LinearLayout.HORIZONTAL);
        pageContent.addView(metrics, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(75)));
        addMetric(metrics, "SISTEMA", "Arch Linux ARM64");
        addMetric(metrics, "DESKTOP", "XFCE");
        addMetric(metrics, "EXECUÇÃO", "No próprio celular");

        addGap(pageContent, 11);
        LinearLayout status = panel();
        status.setOrientation(LinearLayout.VERTICAL);
        status.setPadding(dp(13), dp(10), dp(13), dp(10));
        pageContent.addView(status);
        LinearLayout statusRow = new LinearLayout(this);
        statusRow.setGravity(Gravity.CENTER_VERTICAL);
        status.addView(statusRow);
        statusRow.addView(label("STATUS DO AMBIENTE", 9, MUTED, true),
                new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        TextView state = label(device.installed ? "● INSTALADO" : "● AINDA NÃO INSTALADO",
                9, device.installed ? GREEN : ACCENT, true);
        statusRow.addView(state);
        addGap(status, 5);
        status.addView(label(name + "  ·  " + device.summary(), 10, TEXT, false));
        if (!device.installed) {
            addGap(status, 3);
            status.addView(label("A primeira instalação precisa de internet e pelo menos 4 GB livres. "
                    + "O download é feito uma vez e o sistema fica salvo no armazenamento do app.",
                    9, MUTED, false));
        }

        if (!device.supported) {
            addGap(pageContent, 9);
            pageContent.addView(warningCard(
                    "Este aparelho pode não ser compatível. O NEVOZ requer Android 7 ou superior e processador ARM64."));
        }
    }

    private void showLinuxPage() {
        DeviceSnapshot device = readDeviceSnapshot();
        String name = preferences.getString("pc_name", "Meu NEVOZ Linux");
        pageContent.addView(label("Seu ambiente", 22, TEXT, true));
        addGap(pageContent, 5);
        pageContent.addView(label("Gerencie e abra a instalação Linux armazenada neste aparelho.", 11, MUTED, false));
        addGap(pageContent, 14);

        LinearLayout card = panel();
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(dp(18), dp(16), dp(18), dp(16));
        pageContent.addView(card);
        LinearLayout row = new LinearLayout(this);
        row.setGravity(Gravity.CENTER_VERTICAL);
        card.addView(row);
        ImageView logo = assetImage("nevoz-icon.png");
        row.addView(logo, new LinearLayout.LayoutParams(dp(48), dp(48)));
        LinearLayout details = new LinearLayout(this);
        details.setOrientation(LinearLayout.VERTICAL);
        details.setPadding(dp(10), 0, 0, 0);
        row.addView(details, new LinearLayout.LayoutParams(0,
                LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        details.addView(label(name, 17, TEXT, true));
        details.addView(label("Arch Linux ARM64  ·  XFCE  ·  Execução local", 10, MUTED, false));
        row.addView(label(device.installed ? "INSTALADO" : "NOVO",
                9, device.installed ? GREEN : ACCENT, true));
        addGap(card, 13);
        View divider = new View(this);
        divider.setBackgroundColor(BORDER);
        card.addView(divider, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(1)));
        addGap(card, 12);
        card.addView(label(device.installed
                ? "O ambiente já está no armazenamento privado do NEVOZ. Ele não precisa ser baixado novamente."
                : "Na primeira abertura, o NEVOZ baixa o sistema base e instala os componentes do desktop. "
                  + "Depois disso, as próximas aberturas usam os arquivos locais.",
                11, MUTED, false));
        addGap(card, 13);
        LinearLayout actions = new LinearLayout(this);
        actions.setGravity(Gravity.CENTER_VERTICAL);
        card.addView(actions);
        Button open = actionButton(device.installed ? "ABRIR DESKTOP" : "INSTALAR LINUX",
                true, this::launchDesktop);
        actions.addView(open, new LinearLayout.LayoutParams(dp(170), dp(42)));
        Button rename = actionButton("RENOMEAR", false, this::renameEnvironment);
        LinearLayout.LayoutParams renameParams = new LinearLayout.LayoutParams(dp(125), dp(42));
        renameParams.leftMargin = dp(8);
        actions.addView(rename, renameParams);

        addGap(pageContent, 12);
        LinearLayout facts = panel();
        facts.setOrientation(LinearLayout.VERTICAL);
        facts.setPadding(dp(15), dp(12), dp(15), dp(12));
        pageContent.addView(facts);
        facts.addView(label("RECURSOS DESTE APARELHO", 9, ACCENT, true));
        addGap(facts, 7);
        facts.addView(label(device.summary(), 11, TEXT, false));
        addGap(facts, 4);
        facts.addView(label("O Android e o desktop compartilham CPU, RAM, bateria e armazenamento.",
                10, MUTED, false));
    }

    private void showAboutPage() {
        pageContent.addView(label("O que é o NEVOZ Local?", 22, TEXT, true));
        addGap(pageContent, 5);
        pageContent.addView(label("Uma forma de abrir um ambiente Linux ARM64 diretamente no Android.",
                11, MUTED, false));
        addGap(pageContent, 14);

        addInfoCard("01", "Tudo acontece no aparelho",
                "O celular executa o ambiente Linux. Não há servidor remoto, conta de nuvem ou VPN.");
        addInfoCard("02", "Sistema disponível",
                "Arch Linux ARM64 com desktop XFCE, executado sem root por meio do PRoot.");
        addInfoCard("03", "Windows",
                "Nenhuma versão do Windows está incluída nesta edição. O sistema disponível agora é Linux.");
        addInfoCard("04", "Requisitos",
                "Android 7+, processador ARM64 e pelo menos 4 GB livres para a primeira instalação. "
                        + "O desempenho depende do hardware do aparelho.");
    }

    private void addInfoCard(String number, String title, String description) {
        LinearLayout card = panel();
        card.setOrientation(LinearLayout.HORIZONTAL);
        card.setGravity(Gravity.CENTER_VERTICAL);
        card.setPadding(dp(14), dp(11), dp(14), dp(11));
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        params.bottomMargin = dp(8);
        pageContent.addView(card, params);
        TextView badge = label(number, 13, ACCENT, true);
        badge.setGravity(Gravity.CENTER);
        badge.setBackground(roundRect(Color.rgb(17, 52, 72), 11, BORDER));
        card.addView(badge, new LinearLayout.LayoutParams(dp(38), dp(38)));
        LinearLayout words = new LinearLayout(this);
        words.setOrientation(LinearLayout.VERTICAL);
        words.setPadding(dp(12), 0, 0, 0);
        words.addView(label(title, 12, TEXT, true));
        addGap(words, 3);
        words.addView(label(description, 10, MUTED, false));
        card.addView(words, new LinearLayout.LayoutParams(0,
                LinearLayout.LayoutParams.WRAP_CONTENT, 1));
    }

    private void addMetric(LinearLayout parent, String title, String value) {
        LinearLayout card = panel();
        card.setOrientation(LinearLayout.VERTICAL);
        card.setGravity(Gravity.CENTER_VERTICAL);
        card.setPadding(dp(11), dp(8), dp(8), dp(8));
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(0,
                LinearLayout.LayoutParams.MATCH_PARENT, 1);
        params.rightMargin = dp(7);
        parent.addView(card, params);
        card.addView(label(title, 8, MUTED, true));
        addGap(card, 4);
        card.addView(label(value, 11, TEXT, true));
    }

    private View warningCard(String message) {
        TextView warning = label("!  " + message, 10, Color.rgb(255, 211, 145), false);
        warning.setPadding(dp(12), dp(10), dp(12), dp(10));
        warning.setBackground(roundRect(Color.rgb(54, 40, 23), 12,
                Color.rgb(116, 84, 42)));
        return warning;
    }

    private void renameEnvironment() {
        EditText input = new EditText(this);
        input.setSingleLine(true);
        input.setTextColor(TEXT);
        input.setHintTextColor(MUTED);
        input.setHint("Nome do ambiente");
        input.setText(preferences.getString("pc_name", "Meu NEVOZ Linux"));
        input.setPadding(dp(12), dp(9), dp(12), dp(9));
        input.setBackground(roundRect(PANEL_LIGHT, 12, BORDER));
        LinearLayout holder = new LinearLayout(this);
        holder.setPadding(dp(22), dp(8), dp(22), 0);
        holder.addView(input, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(48)));
        new AlertDialog.Builder(this)
                .setTitle("Renomear ambiente")
                .setView(holder)
                .setNegativeButton("Cancelar", null)
                .setPositiveButton("Salvar", (dialog, which) -> {
                    String name = input.getText().toString().trim();
                    if (name.isEmpty()) {
                        Toast.makeText(this, "Digite um nome válido.", Toast.LENGTH_SHORT).show();
                    } else {
                        preferences.edit().putString("pc_name", name.substring(0, Math.min(32, name.length()))).apply();
                        renderPage();
                    }
                })
                .show();
    }

    private void launchDesktop() {
        DeviceSnapshot device = readDeviceSnapshot();
        if (!device.supported) {
            new AlertDialog.Builder(this)
                    .setTitle("Aparelho incompatível")
                    .setMessage("O NEVOZ precisa de Android 7 ou superior e processador ARM64 (arm64-v8a).")
                    .setPositiveButton("Entendi", null)
                    .show();
            return;
        }
        if (!device.installed && device.freeBytes < 4L * 1024L * 1024L * 1024L) {
            String free = String.format(Locale.US, "%.1f GB", device.freeBytes / 1073741824.0);
            new AlertDialog.Builder(this)
                    .setTitle("Pouco espaço disponível")
                    .setMessage("A primeira instalação precisa de pelo menos 4 GB livres. "
                            + "Este aparelho tem aproximadamente " + free + " disponíveis.")
                    .setPositiveButton("OK", null)
                    .show();
            return;
        }
        try {
            startActivity(new Intent(this, NativeActivity.class));
        } catch (Exception error) {
            Toast.makeText(this, "Não foi possível abrir o ambiente Linux: "
                    + error.getMessage(), Toast.LENGTH_LONG).show();
        }
    }

    private DeviceSnapshot readDeviceSnapshot() {
        boolean arm64 = Arrays.asList(Build.SUPPORTED_ABIS).contains("arm64-v8a");
        ActivityManager manager = (ActivityManager) getSystemService(ACTIVITY_SERVICE);
        ActivityManager.MemoryInfo memory = new ActivityManager.MemoryInfo();
        if (manager != null) manager.getMemoryInfo(memory);
        StatFs storage = new StatFs(getFilesDir().getAbsolutePath());
        long freeBytes = storage.getAvailableBytes();
        FileCheck runtime = runtimeFiles();
        return new DeviceSnapshot(
                arm64 && Build.VERSION.SDK_INT >= 24,
                runtime.installed,
                freeBytes,
                memory.totalMem / (1024L * 1024L),
                memory.availMem / (1024L * 1024L),
                Build.VERSION.SDK_INT,
                Build.SUPPORTED_ABIS.length > 0 ? Build.SUPPORTED_ABIS[0] : "desconhecido");
    }

    private FileCheck runtimeFiles() {
        java.io.File xfce = new java.io.File(getFilesDir(), "arch/usr/bin/xfce4-session");
        java.io.File compositor = new java.io.File(getFilesDir(), "arch/usr/bin/labwc");
        return new FileCheck(xfce.isFile() && compositor.isFile());
    }

    private final class DeviceSnapshot {
        final boolean supported;
        final boolean installed;
        final long freeBytes;
        final long totalRamMb;
        final long availableRamMb;
        final int sdk;
        final String abi;

        DeviceSnapshot(boolean supported, boolean installed, long freeBytes,
                       long totalRamMb, long availableRamMb, int sdk, String abi) {
            this.supported = supported;
            this.installed = installed;
            this.freeBytes = freeBytes;
            this.totalRamMb = totalRamMb;
            this.availableRamMb = availableRamMb;
            this.sdk = sdk;
            this.abi = abi;
        }

        String summary() {
            return String.format(Locale.US, "%s  ·  Android %d  ·  %.1f GB RAM  ·  %.1f GB livres",
                    abi, sdk, totalRamMb / 1024.0, freeBytes / 1073741824.0);
        }
    }

    private static final class FileCheck {
        final boolean installed;
        FileCheck(boolean installed) { this.installed = installed; }
    }

    private ImageView assetImage(String path) {
        ImageView image = new ImageView(this);
        image.setScaleType(ImageView.ScaleType.FIT_CENTER);
        try (InputStream stream = getAssets().open(path)) {
            Bitmap bitmap = BitmapFactory.decodeStream(stream);
            image.setImageBitmap(bitmap);
        } catch (Exception ignored) {
            image.setImageResource(android.R.drawable.ic_menu_view);
        }
        return image;
    }

    private Button actionButton(String title, boolean primary, Runnable action) {
        Button button = new Button(this);
        button.setText(title);
        button.setTextSize(10);
        button.setTypeface(Typeface.DEFAULT_BOLD);
        button.setAllCaps(false);
        button.setTextColor(primary ? Color.rgb(7, 24, 36) : TEXT);
        button.setPadding(dp(9), 0, dp(9), 0);
        button.setMinHeight(dp(39));
        button.setBackground(primary
                ? gradient(new int[]{Color.rgb(108, 222, 236), Color.rgb(80, 196, 211)}, 12, ACCENT)
                : roundRect(PANEL_LIGHT, 12, BORDER));
        button.setOnClickListener(v -> action.run());
        return button;
    }

    private LinearLayout panel() {
        LinearLayout box = new LinearLayout(this);
        box.setBackground(roundRect(PANEL, 15, BORDER));
        return box;
    }

    private TextView label(String value, float size, int color, boolean bold) {
        TextView text = new TextView(this);
        text.setText(value);
        text.setTextSize(size);
        text.setTextColor(color);
        text.setGravity(Gravity.CENTER_VERTICAL);
        if (bold) text.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        text.setIncludeFontPadding(true);
        return text;
    }

    private void addGap(LinearLayout parent, int heightDp) {
        View gap = new View(this);
        parent.addView(gap, new LinearLayout.LayoutParams(1, dp(heightDp)));
    }

    private GradientDrawable roundRect(int color, int radiusDp, int strokeColor) {
        GradientDrawable drawable = new GradientDrawable();
        drawable.setColor(color);
        drawable.setCornerRadius(dp(radiusDp));
        if (strokeColor != color) drawable.setStroke(dp(1), strokeColor);
        return drawable;
    }

    private GradientDrawable gradient(int[] colors, int radiusDp, int strokeColor) {
        GradientDrawable drawable = new GradientDrawable(
                GradientDrawable.Orientation.LEFT_RIGHT, colors);
        drawable.setCornerRadius(dp(radiusDp));
        drawable.setStroke(dp(1), strokeColor);
        return drawable;
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }

    @Override
    public void onBackPressed() {
        if (!"home".equals(currentPage)) {
            showPage("home");
        } else {
            super.onBackPressed();
        }
    }
}
