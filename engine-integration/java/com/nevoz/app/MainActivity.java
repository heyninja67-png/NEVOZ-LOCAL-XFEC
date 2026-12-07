package com.nevoz.app;

import android.app.Activity;
import android.app.ActivityManager;
import android.app.AlertDialog;
import android.app.NativeActivity;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.ActivityInfo;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RadialGradient;
import android.graphics.Shader;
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
    private static final int BG = Color.rgb(5, 10, 22);
    private static final int CARD = Color.rgb(13, 24, 43);
    private static final int TEXT = Color.rgb(241, 247, 255);
    private static final int MUTED = Color.rgb(143, 163, 190);
    private static final int CYAN = Color.rgb(78, 216, 239);
    private static final int GREEN = Color.rgb(92, 224, 174);
    private static final int BORDER = Color.rgb(35, 62, 91);

    private SharedPreferences preferences;
    private TextView installState;
    private TextView storageValue;
    private TextView ramValue;
    private Button linuxButton;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setRequestedOrientation(ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE);
        preferences = getSharedPreferences("nevoz.native", MODE_PRIVATE);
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
        refreshDashboard();
    }

    private void buildDashboard() {
        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(BG);
        root.addView(new AmbientBackground(this),
                new FrameLayout.LayoutParams(-1, -1));

        LinearLayout page = new LinearLayout(this);
        page.setOrientation(LinearLayout.VERTICAL);
        page.setPadding(dp(13), dp(8), dp(13), dp(8));
        root.addView(page, new FrameLayout.LayoutParams(-1, -1));

        // Compact header: brand, system badge and a single settings shortcut.
        LinearLayout header = new LinearLayout(this);
        header.setGravity(Gravity.CENTER_VERTICAL);
        page.addView(header, new LinearLayout.LayoutParams(-1, dp(38)));

        ImageView logo = assetImage("nevoz-icon.png");
        header.addView(logo, new LinearLayout.LayoutParams(dp(32), dp(32)));

        LinearLayout brand = new LinearLayout(this);
        brand.setOrientation(LinearLayout.VERTICAL);
        brand.setPadding(dp(8), 0, 0, 0);
        brand.addView(text("NEVOZ", 15, TEXT, true));
        brand.addView(text("LOCAL DESKTOP", 7.5f, CYAN, true));
        header.addView(brand);

        View headerSpacer = new View(this);
        header.addView(headerSpacer, new LinearLayout.LayoutParams(0, 1, 1));

        TextView local = chip("●  EXECUÇÃO LOCAL", GREEN,
                Color.rgb(10, 45, 43), Color.rgb(30, 104, 89));
        header.addView(local);
        TextView info = text("  ⓘ  ", 18, MUTED, true);
        info.setGravity(Gravity.CENTER);
        header.addView(info, new LinearLayout.LayoutParams(dp(42), dp(36)));
        info.setOnClickListener(v -> showInfo());

        // Hero heading uses one line on phones in landscape.
        LinearLayout intro = new LinearLayout(this);
        intro.setGravity(Gravity.CENTER_VERTICAL);
        intro.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams introParams = new LinearLayout.LayoutParams(-1, dp(51));
        introParams.topMargin = dp(2);
        page.addView(intro, introParams);

        LinearLayout introCopy = new LinearLayout(this);
        introCopy.setOrientation(LinearLayout.VERTICAL);
        intro.addView(introCopy, new LinearLayout.LayoutParams(0, -2, 1));
        introCopy.addView(text("Seu PC. Seu jeito.", 21, TEXT, true));
        introCopy.addView(text("Escolha o ambiente local para abrir no seu Android.",
                9.5f, MUTED, false));

        TextView deviceBadge = chip("ANDROID  ·  ARM64", CYAN,
                Color.rgb(10, 34, 52), Color.rgb(26, 83, 112));
        intro.addView(deviceBadge);

        // Two compact OS cards share the available height; no ScrollView is used.
        LinearLayout cards = new LinearLayout(this);
        cards.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams cardsParams = new LinearLayout.LayoutParams(-1, 0, 1);
        cardsParams.topMargin = dp(5);
        cardsParams.bottomMargin = dp(7);
        page.addView(cards, cardsParams);

        cards.addView(buildLinuxCard(), new LinearLayout.LayoutParams(0, -1, 1.22f));
        View gap = new View(this);
        cards.addView(gap, new LinearLayout.LayoutParams(dp(8), 1));
        cards.addView(buildWindowsCard(), new LinearLayout.LayoutParams(0, -1, 0.88f));

        // Bottom status strip has three compact facts and never expands the page.
        LinearLayout bottom = new LinearLayout(this);
        bottom.setGravity(Gravity.CENTER_VERTICAL);
        bottom.setPadding(dp(12), dp(4), dp(12), dp(4));
        bottom.setBackground(roundRect(Color.rgb(10, 19, 35), 13, BORDER));
        page.addView(bottom, new LinearLayout.LayoutParams(-1, dp(40)));

        LinearLayout status = miniStatus("LINUX", "Arch + XFCE", CYAN);
        bottom.addView(status, new LinearLayout.LayoutParams(0, -1, 1));
        ramValue = text("-- GB RAM", 9, TEXT, true);
        bottom.addView(ramValue, new LinearLayout.LayoutParams(0, -1, 0.8f));
        storageValue = text("-- GB LIVRES", 9, TEXT, true);
        bottom.addView(storageValue, new LinearLayout.LayoutParams(0, -1, 0.9f));
        installState = text("●  VERIFICANDO", 8.5f, MUTED, true);
        installState.setGravity(Gravity.CENTER_VERTICAL | Gravity.RIGHT);
        bottom.addView(installState, new LinearLayout.LayoutParams(0, -1, 1.1f));

        setContentView(root);
    }

    private View buildLinuxCard() {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.HORIZONTAL);
        card.setGravity(Gravity.CENTER_VERTICAL);
        card.setPadding(dp(14), dp(11), dp(9), dp(10));
        card.setBackground(gradient(
                new int[]{Color.rgb(17, 65, 91), Color.rgb(13, 39, 65), Color.rgb(11, 24, 45)},
                19, Color.rgb(53, 137, 164)));

        LinearLayout copy = new LinearLayout(this);
        copy.setOrientation(LinearLayout.VERTICAL);
        card.addView(copy, new LinearLayout.LayoutParams(0, -1, 1));

        copy.addView(chip("●  DISPONÍVEL", GREEN,
                Color.rgb(10, 45, 43), Color.rgb(30, 104, 89)));
        addGap(copy, 7);
        copy.addView(text("LINUX XFCE", 18, TEXT, true));
        addGap(copy, 2);
        copy.addView(text("Arch Linux ARM64", 9, CYAN, true));
        copy.addView(text("Leve, local e sem root.\nSeus arquivos ficam no celular.",
                9, MUTED, false));

        View spacer = new View(this);
        copy.addView(spacer, new LinearLayout.LayoutParams(1, 0, 1));

        linuxButton = actionButton("INSTALAR E ABRIR", true, this::launchDesktop);
        copy.addView(linuxButton, new LinearLayout.LayoutParams(-1, dp(37)));
        addGap(copy, 3);
        copy.addView(text("XFCE  ·  WAYLAND  ·  PRoot", 7.5f, MUTED, true));

        FrameLayout artFrame = new FrameLayout(this);
        LinearLayout.LayoutParams artParams = new LinearLayout.LayoutParams(dp(145), -1);
        artParams.leftMargin = dp(7);
        card.addView(artFrame, artParams);
        ImageView art = assetImage("nevoz-hero.png");
        art.setScaleType(ImageView.ScaleType.FIT_CENTER);
        art.setAdjustViewBounds(true);
        artFrame.addView(art, new FrameLayout.LayoutParams(-1, -1));
        TextView badge = chip("ARM64", CYAN,
                Color.rgb(8, 30, 49), Color.rgb(28, 91, 125));
        FrameLayout.LayoutParams badgeParams = new FrameLayout.LayoutParams(-2, dp(22),
                Gravity.BOTTOM | Gravity.RIGHT);
        artFrame.addView(badge, badgeParams);

        card.setOnClickListener(v -> launchDesktop());
        return card;
    }

    private View buildWindowsCard() {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(dp(13), dp(11), dp(13), dp(10));
        card.setBackground(gradient(
                new int[]{Color.rgb(26, 35, 59), Color.rgb(18, 25, 44), Color.rgb(12, 18, 34)},
                19, Color.rgb(58, 73, 104)));

        LinearLayout top = new LinearLayout(this);
        top.setGravity(Gravity.CENTER_VERTICAL);
        top.addView(text("SISTEMA ALTERNATIVO", 7.5f, MUTED, true),
                new LinearLayout.LayoutParams(0, -2, 1));
        top.addView(chip("EXPERIMENTAL", Color.rgb(255, 203, 129),
                Color.rgb(54, 41, 27), Color.rgb(112, 82, 47)));
        card.addView(top);

        LinearLayout center = new LinearLayout(this);
        center.setGravity(Gravity.CENTER_VERTICAL);
        center.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams centerParams = new LinearLayout.LayoutParams(-1, 0, 1);
        centerParams.topMargin = dp(4);
        card.addView(center, centerParams);

        WindowsMark mark = new WindowsMark(this);
        center.addView(mark, new LinearLayout.LayoutParams(dp(53), dp(53)));
        LinearLayout description = new LinearLayout(this);
        description.setOrientation(LinearLayout.VERTICAL);
        description.setPadding(dp(9), 0, 0, 0);
        center.addView(description, new LinearLayout.LayoutParams(0, -2, 1));
        description.addView(text("WINDOWS 10", 15, TEXT, true));
        description.addView(text("ARM64 / QEMU", 8, MUTED, true));
        description.addView(text("Ainda não disponível\nnesta versão do NEVOZ.",
                8.5f, MUTED, false));

        TextView unavailable = actionButton("NÃO DISPONÍVEL", false, this::showWindowsNotice);
        unavailable.setTextColor(Color.rgb(183, 194, 211));
        unavailable.setBackground(roundRect(Color.rgb(34, 43, 63), 11,
                Color.rgb(69, 83, 111)));
        card.addView(unavailable, new LinearLayout.LayoutParams(-1, dp(36)));
        card.setOnClickListener(v -> showWindowsNotice());
        return card;
    }

    private LinearLayout miniStatus(String heading, String value, int accent) {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setGravity(Gravity.CENTER_VERTICAL);
        box.addView(text(heading, 7, accent, true));
        box.addView(text(value, 9, TEXT, true));
        return box;
    }

    private void refreshDashboard() {
        if (installState == null) return;
        boolean arm64 = Arrays.asList(Build.SUPPORTED_ABIS).contains("arm64-v8a");
        ActivityManager manager = (ActivityManager) getSystemService(ACTIVITY_SERVICE);
        ActivityManager.MemoryInfo memory = new ActivityManager.MemoryInfo();
        if (manager != null) manager.getMemoryInfo(memory);
        StatFs storage = new StatFs(getFilesDir().getAbsolutePath());
        long free = storage.getAvailableBytes();
        boolean installed = new File(getFilesDir(), "arch/usr/bin/xfce4-session").isFile()
                && new File(getFilesDir(), "arch/usr/bin/labwc").isFile();

        if (ramValue != null) {
            ramValue.setText(String.format(Locale.US, "%.1f GB RAM",
                    memory.totalMem / 1073741824.0));
        }
        if (storageValue != null) {
            storageValue.setText(String.format(Locale.US, "%.1f GB LIVRES",
                    free / 1073741824.0));
        }
        installState.setText(installed ? "●  LINUX INSTALADO" : "●  PRIMEIRA INSTALAÇÃO");
        installState.setTextColor(installed ? GREEN : CYAN);
        if (linuxButton != null) {
            linuxButton.setText(installed ? "ABRIR MEU LINUX" : "INSTALAR E ABRIR");
        }
        if (!arm64 && linuxButton != null) {
            linuxButton.setText("DISPOSITIVO INCOMPATÍVEL");
            linuxButton.setEnabled(false);
        }
    }

    private void launchDesktop() {
        boolean arm64 = Arrays.asList(Build.SUPPORTED_ABIS).contains("arm64-v8a");
        if (!arm64 || Build.VERSION.SDK_INT < 24) {
            new AlertDialog.Builder(this)
                    .setTitle("Aparelho incompatível")
                    .setMessage("O NEVOZ Linux requer Android 7 ou superior e processador ARM64.")
                    .setPositiveButton("OK", null).show();
            return;
        }

        boolean installed = new File(getFilesDir(), "arch/usr/bin/xfce4-session").isFile()
                && new File(getFilesDir(), "arch/usr/bin/labwc").isFile();
        long free = new StatFs(getFilesDir().getAbsolutePath()).getAvailableBytes();
        if (!installed && free < 4L * 1024L * 1024L * 1024L) {
            new AlertDialog.Builder(this)
                    .setTitle("Espaço insuficiente")
                    .setMessage(String.format(Locale.US,
                            "A primeira instalação precisa de pelo menos 4 GB livres. Há %.1f GB disponíveis.",
                            free / 1073741824.0))
                    .setPositiveButton("OK", null).show();
            return;
        }
        try {
            startActivity(new Intent(this, NativeActivity.class));
        } catch (Exception error) {
            Toast.makeText(this, "Não foi possível abrir o Linux: " + error.getMessage(),
                    Toast.LENGTH_LONG).show();
        }
    }

    private void showWindowsNotice() {
        new AlertDialog.Builder(this)
                .setTitle("Windows 10 ainda não está disponível")
                .setMessage("O motor atual do NEVOZ usa Linux ARM64 em PRoot, sem root. "
                        + "Executar Windows 10 dentro do Android exige outra arquitetura de virtualização. "
                        + "A aceleração QEMU/KVM depende de suporte KVM no kernel, acesso a /dev/kvm "
                        + "e permissões elevadas, que não são garantidos em aparelhos comuns. "
                        + "O suporte padrão do Windows 10 terminou em 14 de outubro de 2025. "
                        + "Por isso este cartão é apenas informativo e não inicia uma instalação falsa.")
                .setPositiveButton("Entendi", null)
                .show();
    }

    private void showInfo() {
        new AlertDialog.Builder(this)
                .setTitle("Sobre o NEVOZ")
                .setMessage("O Linux é executado no próprio telefone: Arch Linux ARM64 + XFCE, "
                        + "sem servidor remoto e sem root. A primeira instalação usa internet e espaço interno. "
                        + "Depois de instalado, o ambiente permanece no armazenamento privado do aplicativo.")
                .setPositiveButton("Fechar", null)
                .show();
    }

    private ImageView assetImage(String path) {
        ImageView image = new ImageView(this);
        image.setScaleType(ImageView.ScaleType.FIT_CENTER);
        try (InputStream stream = getAssets().open(path)) {
            image.setImageDrawable(android.graphics.drawable.Drawable.createFromStream(stream, null));
        } catch (Exception ignored) {
            image.setImageResource(android.R.drawable.ic_menu_view);
        }
        return image;
    }

    private Button actionButton(String title, boolean primary, Runnable action) {
        Button button = new Button(this);
        button.setText(title);
        button.setTextSize(9);
        button.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        button.setAllCaps(false);
        button.setTextColor(primary ? Color.rgb(4, 24, 33) : TEXT);
        button.setPadding(dp(8), 0, dp(8), 0);
        button.setMinHeight(dp(34));
        button.setBackground(primary
                ? gradient(new int[]{Color.rgb(108, 231, 241), Color.rgb(69, 190, 223)},
                        11, Color.rgb(133, 241, 247))
                : roundRect(Color.rgb(29, 43, 66), 11, BORDER));
        button.setOnClickListener(v -> action.run());
        return button;
    }

    private TextView chip(String value, int color, int background, int stroke) {
        TextView view = text(value, 7.5f, color, true);
        view.setGravity(Gravity.CENTER);
        view.setPadding(dp(8), dp(5), dp(8), dp(5));
        view.setBackground(roundRect(background, 30, stroke));
        return view;
    }

    private TextView text(String value, float size, int color, boolean bold) {
        TextView view = new TextView(this);
        view.setText(value);
        view.setTextSize(size);
        view.setTextColor(color);
        view.setGravity(Gravity.CENTER_VERTICAL);
        view.setIncludeFontPadding(false);
        view.setMaxLines(2);
        if (bold) view.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        return view;
    }

    private void addGap(LinearLayout parent, int height) {
        parent.addView(new View(this), new LinearLayout.LayoutParams(1, dp(height)));
    }

    private GradientDrawable roundRect(int color, int radius, int stroke) {
        GradientDrawable drawable = new GradientDrawable();
        drawable.setColor(color);
        drawable.setCornerRadius(dp(radius));
        if (stroke != color) drawable.setStroke(dp(1), stroke);
        return drawable;
    }

    private GradientDrawable gradient(int[] colors, int radius, int stroke) {
        GradientDrawable drawable = new GradientDrawable(GradientDrawable.Orientation.TL_BR, colors);
        drawable.setCornerRadius(dp(radius));
        drawable.setStroke(dp(1), stroke);
        return drawable;
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }

    private final class AmbientBackground extends View {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);

        AmbientBackground(Activity activity) {
            super(activity);
        }

        @Override
        protected void onDraw(Canvas canvas) {
            super.onDraw(canvas);
            float w = getWidth();
            float h = getHeight();
            paint.setShader(new RadialGradient(w * .18f, h * .05f, w * .42f,
                    new int[]{0x3022BDEB, 0x10216D9B, 0x00050A16},
                    null, Shader.TileMode.CLAMP));
            canvas.drawRect(0, 0, w, h, paint);
            paint.setShader(new RadialGradient(w * .92f, h * .78f, w * .30f,
                    new int[]{0x202F7BF0, 0x002F7BF0},
                    null, Shader.TileMode.CLAMP));
            canvas.drawRect(0, 0, w, h, paint);
            paint.setShader(null);
            paint.setColor(0x143F82A8);
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(dp(1));
            for (int i = 0; i < 6; i++) {
                float radius = dp(95 + i * 23);
                canvas.drawCircle(w * .87f, h * .05f, radius, paint);
            }
            paint.setStyle(Paint.Style.FILL);
        }
    }

    private final class WindowsMark extends View {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        WindowsMark(Activity activity) { super(activity); }

        @Override
        protected void onDraw(Canvas canvas) {
            super.onDraw(canvas);
            float w = getWidth();
            float h = getHeight();
            float gap = dp(3);
            float left = dp(4), top = dp(5);
            float paneW = (w - left * 2 - gap) / 2f;
            float paneH = (h - top * 2 - gap) / 2f;
            int[] colors = {
                    Color.rgb(0, 174, 239), Color.rgb(0, 120, 215),
                    Color.rgb(0, 153, 188), Color.rgb(0, 100, 165)
            };
            int index = 0;
            for (int row = 0; row < 2; row++) {
                for (int col = 0; col < 2; col++) {
                    float x = left + col * (paneW + gap);
                    float y = top + row * (paneH + gap);
                    paint.setColor(colors[index++]);
                    Path pane = new Path();
                    pane.moveTo(x + dp(2), y);
                    pane.lineTo(x + paneW, y + dp(2));
                    pane.lineTo(x + paneW - dp(2), y + paneH);
                    pane.lineTo(x, y + paneH - dp(2));
                    pane.close();
                    canvas.drawPath(pane, paint);
                }
            }
        }
    }

    @Override
    public void onBackPressed() {
        new AlertDialog.Builder(this)
                .setTitle("Sair do NEVOZ?")
                .setMessage("O ambiente Linux instalado continuará salvo neste aparelho.")
                .setNegativeButton("Continuar aqui", null)
                .setPositiveButton("Sair", (dialog, which) -> finish())
                .show();
    }
}
