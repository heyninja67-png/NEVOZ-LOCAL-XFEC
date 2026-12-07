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
        TextView library = text("BIBLIOTECA", 8, WHITE, true);
        library.setLetterSpacing(0.12f);
        library.setPadding(dp(10), dp(6), dp(10), dp(6));
        library.setBackground(glass(0x55344D6A, 30, 0x887CA8C9));
        header.addView(library);
        TextView info = text("ⓘ", 18, WHITE, true);
        info.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams infoParams = new LinearLayout.LayoutParams(dp(36), dp(32));
        infoParams.leftMargin = dp(4);
        header.addView(info, infoParams);
        info.setOnClickListener(v -> showInfo());

        // Title is deliberately short. The system cards are the focal point.
        LinearLayout intro = new LinearLayout(this);
        intro.setOrientation(LinearLayout.VERTICAL);
        intro.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams introParams = new LinearLayout.LayoutParams(-1, dp(compact ? 34 : 45));
        page.addView(intro, introParams);
        TextView heading = text("Escolha seu sistema", compact ? 17 : 21, WHITE, true);
        intro.addView(heading);
        TextView subheading = text("Seu próximo desktop começa aqui.", 8.5f, MUTED, false);
        intro.addView(subheading);

        LinearLayout cards = new LinearLayout(this);
        cards.setOrientation(LinearLayout.HORIZONTAL);
        cards.setGravity(Gravity.FILL);
        LinearLayout.LayoutParams cardsParams = new LinearLayout.LayoutParams(-1, 0, 1);
        cardsParams.topMargin = dp(compact ? 3 : 6);
        cardsParams.bottomMargin = dp(compact ? 5 : 8);
        page.addView(cards, cardsParams);

        archCard = buildSystemCard("arch", "Arch Linux", "XFCE + Firefox",
                "archlinux.png", BLUE);
        cards.addView(archCard, new LinearLayout.LayoutParams(0, -1, 1));
        debianCard = buildSystemCard("debian", "Debian 13", "XFCE + Firefox ESR",
                "debian.png", Color.rgb(229, 54, 112));
        LinearLayout.LayoutParams debianParams = new LinearLayout.LayoutParams(0, -1, 1);
        debianParams.leftMargin = dp(8);
        cards.addView(debianCard, debianParams);
        LinearLayout windowsCard = buildWindowsCard();
        LinearLayout.LayoutParams windowsParams = new LinearLayout.LayoutParams(0, -1, 1);
        windowsParams.leftMargin = dp(8);
        cards.addView(windowsCard, windowsParams);

        // Compact selected-system dock.
        LinearLayout dock = new LinearLayout(this);
        dock.setGravity(Gravity.CENTER_VERTICAL);
        dock.setPadding(dp(12), dp(4), dp(8), dp(4));
        dock.setBackground(glass(0xD90B1C33, 15, 0x9978BCE1));
        page.addView(dock, new LinearLayout.LayoutParams(-1, dp(compact ? 42 : 50)));

        LinearLayout summary = new LinearLayout(this);
        summary.setOrientation(LinearLayout.VERTICAL);
        summary.setGravity(Gravity.CENTER_VERTICAL);
        dock.addView(summary, new LinearLayout.LayoutParams(0, -1, 1.2f));
        selectedName = text("Arch Linux", 11, WHITE, true);
        summary.addView(selectedName);
        selectedState = text("Pronto para abrir", 7.5f, MUTED, false);
        summary.addView(selectedState);

        LinearLayout device = new LinearLayout(this);
        device.setGravity(Gravity.CENTER_VERTICAL);
        device.setOrientation(LinearLayout.VERTICAL);
        dock.addView(device, new LinearLayout.LayoutParams(0, -1, 0.92f));
        memoryValue = text("-- GB RAM", 7.5f, WHITE, true);
        device.addView(memoryValue);
        storageValue = text("-- GB livres", 7.5f, MUTED, false);
        device.addView(storageValue);

        launchButton = primaryButton("ABRIR", this::launchDesktop);
        LinearLayout.LayoutParams buttonParams = new LinearLayout.LayoutParams(
                dp(compact ? 132 : 158), dp(compact ? 32 : 38));
        buttonParams.leftMargin = dp(8);
        dock.addView(launchButton, buttonParams);

        setContentView(root);
    }

    private LinearLayout buildSystemCard(String id, String title, String detail,
                                         String iconAsset, int accent) {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(dp(compact ? 10 : 14), dp(compact ? 9 : 13),
                dp(compact ? 9 : 12), dp(compact ? 8 : 11));
        card.setBackground(glass(0xB809213D, 17, 0x995B88B2));
        card.setOnClickListener(v -> selectSystem(id));

        LinearLayout top = new LinearLayout(this);
        top.setGravity(Gravity.CENTER_VERTICAL);
        card.addView(top, new LinearLayout.LayoutParams(-1, dp(compact ? 20 : 24)));
        ImageView icon = assetImage(iconAsset);
        icon.setColorFilter(accent);
        top.addView(icon, new LinearLayout.LayoutParams(dp(compact ? 24 : 30),
                dp(compact ? 24 : 30)));
        View spacer = new View(this);
        top.addView(spacer, new LinearLayout.LayoutParams(0, 1, 1));
        TextView arrow = text("›", 20, 0xFFD8F1FF, false);
        arrow.setGravity(Gravity.CENTER);
        top.addView(arrow, new LinearLayout.LayoutParams(dp(20), dp(22)));

        View flexible = new View(this);
        card.addView(flexible, new LinearLayout.LayoutParams(1, 0, 1));

        TextView name = text(title, compact ? 13 : 16, WHITE, true);
        card.addView(name);
        TextView sub = text(detail, 8, 0xFFBED4E8, false);
        LinearLayout.LayoutParams subParams = new LinearLayout.LayoutParams(-1, dp(18));
        subParams.topMargin = dp(2);
        card.addView(sub, subParams);

        TextView state = text(isInstalled(id) ? "INSTALADO" : "SELECIONAR",
                7, isInstalled(id) ? GREEN : 0xFFDAF4FF, true);
        state.setLetterSpacing(0.09f);
        LinearLayout.LayoutParams stateParams = new LinearLayout.LayoutParams(-1, dp(18));
        stateParams.topMargin = dp(3);
        card.addView(state, stateParams);
        card.setTag(state);
        return card;
    }

    private LinearLayout buildWindowsCard() {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(dp(compact ? 10 : 14), dp(compact ? 9 : 13),
                dp(compact ? 9 : 12), dp(compact ? 8 : 11));
        card.setBackground(glass(0xA8091B35, 17, 0x777A98B6));
        card.setOnClickListener(v -> startActivity(new Intent(this, com.nevoz.app.windows.NevozWindowsVmActivity.class)));

        LinearLayout top = new LinearLayout(this);
        top.setGravity(Gravity.CENTER_VERTICAL);
        card.addView(top, new LinearLayout.LayoutParams(-1, dp(compact ? 20 : 24)));
        ImageView icon = assetImage("windows10.png");
        top.addView(icon, new LinearLayout.LayoutParams(dp(compact ? 25 : 31),
                dp(compact ? 25 : 31)));
        View spacer = new View(this);
        top.addView(spacer, new LinearLayout.LayoutParams(0, 1, 1));
        top.addView(text("›", 20, 0xFFD8F1FF, false));

        View flexible = new View(this);
        card.addView(flexible, new LinearLayout.LayoutParams(1, 0, 1));
        card.addView(text("Windows 10", compact ? 13 : 16, WHITE, true));
        TextView state = text("WINDOWS 10 · ISO x64", 7, 0xFFFFD89B, true);
        state.setLetterSpacing(0.05f);
        LinearLayout.LayoutParams stateParams = new LinearLayout.LayoutParams(-1, dp(18));
        stateParams.topMargin = dp(5);
        card.addView(state, stateParams);
        return card;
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
                : partial ? "CONTINUAR" : ("debian".equals(selectedDistro)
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
                .setMessage("Arch Linux e Debian 13 com XFCE, executados neste aparelho.")
                .setPositiveButton("OK", null).show();
    }

    private void showWindowsInfo() {
        new AlertDialog.Builder(this)
                .setTitle("Windows 10")
                .setMessage("O NEVOZ inicia uma máquina QEMU x86_64 e instala o Windows 10 real a partir da ISO selecionada no disco virtual de 40 GB. A aceleração KVM só é usada quando o Android disponibiliza /dev/kvm com permissão; sem ela, o sistema usa TCG por software e pode ficar extremamente lento, especialmente em aparelhos com 4 GB de RAM. A tela mostra o estado da conexão e permite abrir o diagnóstico do QEMU. O Firefox 64-bit é instalado dentro do Windows após o primeiro boot pelo disco. Para executar apenas programas Windows sem instalar o sistema inteiro, existe a alternativa Wine/Box64, mas ela não é um Windows 10 completo.")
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
