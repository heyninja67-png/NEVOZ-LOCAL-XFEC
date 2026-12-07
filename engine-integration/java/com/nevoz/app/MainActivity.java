package com.nevoz.app;

import android.app.Activity;
import android.app.ActivityManager;
import android.app.AlertDialog;
import android.app.NativeActivity;
import android.content.Intent;
import android.content.pm.ActivityInfo;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RadialGradient;
import android.graphics.RectF;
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

    private TextView ramValue;
    private TextView storageValue;
    private TextView installState;
    private Button linuxButton;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setRequestedOrientation(ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE);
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
        page.setPadding(dp(13), dp(7), dp(13), dp(7));
        root.addView(page, new FrameLayout.LayoutParams(-1, -1));

        // Compact brand bar.
        LinearLayout header = new LinearLayout(this);
        header.setGravity(Gravity.CENTER_VERTICAL);
        page.addView(header, new LinearLayout.LayoutParams(-1, dp(35)));

        ImageView logo = assetImage("nevoz-icon.png");
        header.addView(logo, new LinearLayout.LayoutParams(dp(30), dp(30)));
        LinearLayout brand = new LinearLayout(this);
        brand.setOrientation(LinearLayout.VERTICAL);
        brand.setPadding(dp(8), 0, 0, 0);
        brand.addView(text("NEVOZ", 14, TEXT, true));
        brand.addView(text("LOCAL DESKTOP", 7, CYAN, true));
        header.addView(brand);

        View spacer = new View(this);
        header.addView(spacer, new LinearLayout.LayoutParams(0, 1, 1));
        header.addView(chip("●  EXECUÇÃO LOCAL", GREEN,
                Color.rgb(10, 45, 43), Color.rgb(30, 104, 89)));
        TextView info = text("ⓘ", 18, MUTED, true);
        info.setGravity(Gravity.CENTER);
        header.addView(info, new LinearLayout.LayoutParams(dp(38), dp(32)));
        info.setOnClickListener(v -> showInfo());

        // One-line introduction designed for a short landscape viewport.
        LinearLayout intro = new LinearLayout(this);
        intro.setGravity(Gravity.CENTER_VERTICAL);
        intro.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams introParams = new LinearLayout.LayoutParams(-1, dp(46));
        introParams.topMargin = dp(2);
        page.addView(intro, introParams);

        LinearLayout introCopy = new LinearLayout(this);
        introCopy.setOrientation(LinearLayout.VERTICAL);
        intro.addView(introCopy, new LinearLayout.LayoutParams(0, -2, 1));
        introCopy.addView(text("Seu PC. Seu jeito.", 19, TEXT, true));
        introCopy.addView(text("Escolha um ambiente para executar no próprio celular.",
                8.5f, MUTED, false));

        TextView deviceBadge = chip("ANDROID  ·  ARM64", CYAN,
                Color.rgb(10, 34, 52), Color.rgb(26, 83, 112));
        intro.addView(deviceBadge);

        // Fixed viewport: no ScrollView and no oversized content page.
        LinearLayout osCards = new LinearLayout(this);
        osCards.setGravity(Gravity.FILL);
        osCards.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams cardsParams = new LinearLayout.LayoutParams(-1, 0, 1);
        cardsParams.topMargin = dp(5);
        cardsParams.bottomMargin = dp(7);
        page.addView(osCards, cardsParams);

        osCards.addView(buildLinuxCard(), new LinearLayout.LayoutParams(0, -1, 1.22f));
        View separation = new View(this);
        osCards.addView(separation, new LinearLayout.LayoutParams(dp(8), 1));
        osCards.addView(buildWindowsCard(), new LinearLayout.LayoutParams(0, -1, 0.88f));

        // Small information dock at the bottom.
        LinearLayout dock = new LinearLayout(this);
        dock.setGravity(Gravity.CENTER_VERTICAL);
        dock.setPadding(dp(11), dp(4), dp(11), dp(4));
        dock.setBackground(roundRect(Color.rgb(9, 18, 34), 12, BORDER));
        page.addView(dock, new LinearLayout.LayoutParams(-1, dp(38)));

        LinearLayout system = miniStat("SISTEMA", "Arch + XFCE", CYAN);
        dock.addView(system, new LinearLayout.LayoutParams(0, -1, 1));
        ramValue = text("-- GB RAM", 8.5f, TEXT, true);
        dock.addView(ramValue, new LinearLayout.LayoutParams(0, -1, 0.85f));
        storageValue = text("-- GB LIVRES", 8.5f, TEXT, true);
        dock.addView(storageValue, new LinearLayout.LayoutParams(0, -1, 0.95f));
        installState = text("●  VERIFICANDO", 8, MUTED, true);
        installState.setGravity(Gravity.CENTER_VERTICAL | Gravity.RIGHT);
        dock.addView(installState, new LinearLayout.LayoutParams(0, -1, 1.2f));

        setContentView(root);
    }

    private View buildLinuxCard() {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.HORIZONTAL);
        card.setGravity(Gravity.CENTER_VERTICAL);
        card.setPadding(dp(13), dp(9), dp(8), dp(9));
        card.setBackground(gradient(
                new int[]{Color.rgb(17, 69, 98), Color.rgb(12, 39, 67), Color.rgb(9, 22, 43)},
                18, Color.rgb(53, 137, 164)));

        LinearLayout copy = new LinearLayout(this);
        copy.setOrientation(LinearLayout.VERTICAL);
        card.addView(copy, new LinearLayout.LayoutParams(0, -1, 1));

        copy.addView(chip("●  DISPONÍVEL", GREEN,
                Color.rgb(10, 45, 43), Color.rgb(30, 104, 89)));
        addGap(copy, 5);
        copy.addView(text("LINUX XFCE", 17, TEXT, true));
        addGap(copy, 1);
        copy.addView(text("Arch Linux ARM64", 8.5f, CYAN, true));
        copy.addView(text("Leve • sem root • arquivos locais", 8, MUTED, false));

        LinearLayout tags = new LinearLayout(this);
        tags.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams tagsParams = new LinearLayout.LayoutParams(-1, dp(20));
        tagsParams.topMargin = dp(4);
        copy.addView(tags, tagsParams);
        tags.addView(smallTag("WAYLAND"));
        tags.addView(smallTag("PROOT"));
        tags.addView(smallTag("XFCE"));

        View flexible = new View(this);
        copy.addView(flexible, new LinearLayout.LayoutParams(1, 0, 1));
        linuxButton = actionButton("INSTALAR E ABRIR", true, this::launchDesktop);
        copy.addView(linuxButton, new LinearLayout.LayoutParams(-1, dp(34)));
        addGap(copy, 2);
        copy.addView(text("Primeira instalação: uma vez só", 7, MUTED, false));

        FrameLayout artFrame = new FrameLayout(this);
        LinearLayout.LayoutParams artParams = new LinearLayout.LayoutParams(dp(142), -1);
        artParams.leftMargin = dp(7);
        card.addView(artFrame, artParams);
        artFrame.addView(new DesktopPreview(this),
                new FrameLayout.LayoutParams(-1, -1));
        TextView artBadge = chip("ARM64", CYAN,
                Color.rgb(8, 30, 49), Color.rgb(28, 91, 125));
        FrameLayout.LayoutParams badgeParams = new FrameLayout.LayoutParams(-2, dp(20),
                Gravity.BOTTOM | Gravity.RIGHT);
        badgeParams.bottomMargin = dp(1);
        artFrame.addView(artBadge, badgeParams);

        return card;
    }

    private View buildWindowsCard() {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(dp(12), dp(9), dp(12), dp(9));
        card.setBackground(gradient(
                new int[]{Color.rgb(30, 40, 68), Color.rgb(18, 27, 48), Color.rgb(10, 18, 34)},
                18, Color.rgb(58, 77, 112)));

        LinearLayout top = new LinearLayout(this);
        top.setGravity(Gravity.CENTER_VERTICAL);
        top.addView(text("OUTRO SISTEMA", 7, MUTED, true),
                new LinearLayout.LayoutParams(0, -2, 1));
        top.addView(chip("EM ESTUDO", Color.rgb(255, 206, 137),
                Color.rgb(54, 41, 27), Color.rgb(112, 82, 47)));
        card.addView(top);

        LinearLayout center = new LinearLayout(this);
        center.setGravity(Gravity.CENTER_VERTICAL);
        center.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams centerParams = new LinearLayout.LayoutParams(-1, 0, 1);
        centerParams.topMargin = dp(3);
        card.addView(center, centerParams);

        center.addView(new WindowsMark(this),
                new LinearLayout.LayoutParams(dp(47), dp(47)));
        LinearLayout details = new LinearLayout(this);
        details.setOrientation(LinearLayout.VERTICAL);
        details.setPadding(dp(8), 0, 0, 0);
        center.addView(details, new LinearLayout.LayoutParams(0, -2, 1));
        details.addView(text("WINDOWS 10", 14, TEXT, true));
        details.addView(text("ARM64  ·  QEMU", 7.5f, CYAN, true));
        details.addView(text("Ainda não inicia\nnesta versão.", 8, MUTED, false));

        LinearLayout specs = new LinearLayout(this);
        specs.setOrientation(LinearLayout.VERTICAL);
        specs.setPadding(dp(8), dp(5), dp(8), dp(5));
        specs.setBackground(roundRect(Color.rgb(11, 21, 39), 9, Color.rgb(48, 62, 91)));
        card.addView(specs, new LinearLayout.LayoutParams(-1, dp(34)));
        specs.addView(text("REQUISITOS DE VM", 6.5f, MUTED, true));
        specs.addView(text("Mais RAM e armazenamento", 8, TEXT, true));

        Button detail = actionButton("VER COMPATIBILIDADE", false, this::showWindowsNotice);
        LinearLayout.LayoutParams buttonParams = new LinearLayout.LayoutParams(-1, dp(31));
        buttonParams.topMargin = dp(5);
        card.addView(detail, buttonParams);
        return card;
    }

    private TextView smallTag(String value) {
        TextView tag = text(value, 6.5f, Color.rgb(182, 219, 236), true);
        tag.setGravity(Gravity.CENTER);
        tag.setPadding(dp(5), dp(3), dp(5), dp(3));
        tag.setBackground(roundRect(Color.rgb(9, 39, 57), 5, Color.rgb(41, 93, 120)));
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-2, -1);
        params.rightMargin = dp(4);
        tag.setLayoutParams(params);
        return tag;
    }

    private LinearLayout miniStat(String heading, String value, int accent) {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setGravity(Gravity.CENTER_VERTICAL);
        box.addView(text(heading, 6.5f, accent, true));
        box.addView(text(value, 8.5f, TEXT, true));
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
        boolean installed = isLinuxInstalled();

        ramValue.setText(String.format(Locale.US, "%.1f GB RAM",
                memory.totalMem / 1073741824.0));
        storageValue.setText(String.format(Locale.US, "%.1f GB LIVRES",
                free / 1073741824.0));
        installState.setText(installed ? "●  LINUX INSTALADO" : "●  PRIMEIRO USO");
        installState.setTextColor(installed ? GREEN : CYAN);

        if (linuxButton != null) {
            linuxButton.setText(installed ? "ABRIR MEU LINUX" : "INSTALAR E ABRIR");
            if (!arm64) {
                linuxButton.setText("ARM64 NECESSÁRIO");
                linuxButton.setEnabled(false);
            }
        }
    }

    private boolean isLinuxInstalled() {
        File xfce = new File(getFilesDir(), "arch/usr/bin/xfce4-session");
        File compositor = new File(getFilesDir(), "arch/usr/bin/labwc");
        return xfce.isFile() && compositor.isFile();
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

        boolean installed = isLinuxInstalled();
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
                .setTitle("Windows 10 em avaliação")
                .setMessage("O NEVOZ atual executa Linux ARM64 em PRoot, sem root. "
                        + "Uma VM real de Windows 10 exige imagem de instalação, muito espaço e emulação de CPU. "
                        + "A aceleração QEMU/KVM em Android depende de suporte KVM no kernel e acesso privilegiado. "
                        + "Em aparelhos com 4 GB de RAM, a experiência tende a ser limitada. "
                        + "Este cartão é informativo; ele não baixa nem inicia uma instalação do Windows.")
                .setPositiveButton("Entendi", null)
                .show();
    }

    private void showInfo() {
        new AlertDialog.Builder(this)
                .setTitle("Sobre o NEVOZ")
                .setMessage("O ambiente Linux é executado neste telefone: Arch Linux ARM64 + XFCE, "
                        + "sem servidor remoto e sem root. O download inicial é feito uma vez e o sistema "
                        + "permanece no armazenamento privado do aplicativo.")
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
        button.setTextSize(8.5f);
        button.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        button.setAllCaps(false);
        button.setTextColor(primary ? Color.rgb(4, 24, 33) : TEXT);
        button.setPadding(dp(7), 0, dp(7), 0);
        button.setMinHeight(dp(30));
        button.setBackground(primary
                ? gradient(new int[]{Color.rgb(108, 231, 241), Color.rgb(69, 190, 223)},
                        10, Color.rgb(133, 241, 247))
                : roundRect(Color.rgb(29, 43, 66), 10, BORDER));
        button.setOnClickListener(v -> action.run());
        return button;
    }

    private TextView chip(String value, int color, int background, int stroke) {
        TextView view = text(value, 7, color, true);
        view.setGravity(Gravity.CENTER);
        view.setPadding(dp(7), dp(4), dp(7), dp(4));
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

        AmbientBackground(Activity activity) { super(activity); }

        @Override
        protected void onDraw(Canvas canvas) {
            super.onDraw(canvas);
            float w = getWidth();
            float h = getHeight();
            paint.setShader(new RadialGradient(w * .12f, h * .08f, w * .52f,
                    new int[]{0x3823BEEA, 0x12216D9B, 0x00050A16},
                    null, Shader.TileMode.CLAMP));
            canvas.drawRect(0, 0, w, h, paint);
            paint.setShader(new RadialGradient(w * .91f, h * .92f, w * .40f,
                    new int[]{0x263875EE, 0x003875EE},
                    null, Shader.TileMode.CLAMP));
            canvas.drawRect(0, 0, w, h, paint);
            paint.setShader(null);
            paint.setColor(0x164C98B8);
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(dp(1));
            for (int i = 0; i < 5; i++) {
                canvas.drawCircle(w * .92f, h * .05f, dp(80 + i * 24), paint);
            }
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(0x183B80A8);
            float step = dp(27);
            for (float x = step; x < w; x += step) {
                for (float y = step; y < h; y += step) {
                    canvas.drawCircle(x, y, dp(0.7f > 0 ? 1 : 1), paint);
                }
            }
        }
    }

    private final class DesktopPreview extends View {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);

        DesktopPreview(Activity activity) { super(activity); }

        @Override
        protected void onDraw(Canvas canvas) {
            super.onDraw(canvas);
            float w = getWidth();
            float h = getHeight();
            float s = Math.min(w / 142f, h / 126f);
            canvas.save();
            canvas.translate((w - 142f * s) / 2f, (h - 126f * s) / 2f);
            canvas.scale(s, s);

            RectF monitor = new RectF(5, 9, 137, 91);
            paint.setShader(new RadialGradient(72, 46, 98,
                    new int[]{0xFF2C85B8, 0xFF15375F, 0xFF09182E},
                    null, Shader.TileMode.CLAMP));
            canvas.drawRoundRect(monitor, 9, 9, paint);
            paint.setShader(null);
            paint.setColor(0xFF75DDF0);
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(1.3f);
            canvas.drawRoundRect(monitor, 9, 9, paint);
            paint.setStyle(Paint.Style.FILL);

            RectF screen = new RectF(10, 14, 132, 86);
            paint.setShader(new LinearGradient(10, 14, 132, 86,
                    new int[]{0xFF174D78, 0xFF10274D, 0xFF08162D},
                    null, Shader.TileMode.CLAMP));
            canvas.drawRoundRect(screen, 5, 5, paint);
            paint.setShader(null);

            Path wallpaper = new Path();
            wallpaper.moveTo(10, 63);
            wallpaper.cubicTo(40, 25, 75, 75, 132, 29);
            wallpaper.lineTo(132, 86);
            wallpaper.lineTo(10, 86);
            wallpaper.close();
            paint.setShader(new LinearGradient(10, 35, 130, 86,
                    new int[]{0xAA28D4E5, 0x663B70E8, 0x102C4E89},
                    null, Shader.TileMode.CLAMP));
            canvas.drawPath(wallpaper, paint);
            paint.setShader(null);

            // Tiny desktop panel and app icons.
            paint.setColor(0xDD0B1528);
            canvas.drawRect(10, 14, 132, 23, paint);
            paint.setColor(0xFF70D9EE);
            canvas.drawCircle(16, 18.5f, 2, paint);
            paint.setColor(0xFF70D9A4);
            canvas.drawCircle(22, 18.5f, 2, paint);
            paint.setColor(0xFFFFC56E);
            canvas.drawCircle(28, 18.5f, 2, paint);

            // Terminal window.
            RectF terminal = new RectF(51, 34, 124, 75);
            paint.setColor(0xEA0A1423);
            canvas.drawRoundRect(terminal, 4, 4, paint);
            paint.setColor(0xFF2A4864);
            canvas.drawRect(51, 34, 124, 42, paint);
            paint.setColor(0xFF7FE0F0);
            canvas.drawCircle(56, 38, 1.1f, paint);
            paint.setColor(0xFF7ADBAF);
            paint.setStrokeWidth(1.4f);
            canvas.drawLine(57, 48, 69, 48, paint);
            canvas.drawLine(73, 48, 105, 48, paint);
            paint.setColor(0xFF6C9CC4);
            canvas.drawLine(57, 55, 91, 55, paint);
            canvas.drawLine(57, 61, 111, 61, paint);
            paint.setColor(0xFF7ADBAF);
            canvas.drawLine(57, 68, 79, 68, paint);

            // Monitor stand and glowing base.
            paint.setColor(0xFF9FC8DB);
            canvas.drawRect(67, 91, 75, 108, paint);
            paint.setShader(new LinearGradient(48, 108, 94, 115,
                    new int[]{0xFF2C7798, 0xFF9DEBEE, 0xFF2C7798},
                    null, Shader.TileMode.CLAMP));
            canvas.drawRoundRect(new RectF(45, 107, 97, 113), 3, 3, paint);
            paint.setShader(null);

            // Small indicator lights.
            paint.setColor(0xFF53D9EE);
            canvas.drawCircle(71, 84, 1.5f, paint);
            paint.setColor(0xFFB8E8F7);
            canvas.drawCircle(20, 29, 2.3f, paint);
            canvas.drawCircle(20, 37, 2.3f, paint);
            canvas.drawCircle(20, 45, 2.3f, paint);
            canvas.restore();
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
            float gap = dp(2);
            float inset = dp(3);
            float paneW = (w - inset * 2 - gap) / 2f;
            float paneH = (h - inset * 2 - gap) / 2f;
            int[] colors = {
                    Color.rgb(0, 174, 239), Color.rgb(0, 120, 215),
                    Color.rgb(0, 153, 188), Color.rgb(0, 100, 165)
            };
            int i = 0;
            for (int row = 0; row < 2; row++) {
                for (int column = 0; column < 2; column++) {
                    float left = inset + column * (paneW + gap);
                    float top = inset + row * (paneH + gap);
                    paint.setColor(colors[i++]);
                    canvas.drawRoundRect(new RectF(left, top, left + paneW, top + paneH),
                            dp(2), dp(2), paint);
                }
            }
        }
    }

    @Override
    public void onBackPressed() {
        super.onBackPressed();
    }
}
