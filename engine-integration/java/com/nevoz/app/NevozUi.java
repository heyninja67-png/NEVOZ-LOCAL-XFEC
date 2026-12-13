package com.nevoz.app;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.ObjectAnimator;
import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.DashPathEffect;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.LinearGradient;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.LayerDrawable;
import android.os.Build;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.animation.AccelerateDecelerateInterpolator;
import android.view.animation.DecelerateInterpolator;
import android.view.animation.LinearInterpolator;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

/**
 * Sistema visual do NEVOZ: azul, preto e ciano.
 * Todas as telas nativas usam estes componentes para manter a mesma linguagem
 * (vidro translúcido, bordas em degradê, brilho ciano e movimento suave).
 */
public final class NevozUi {
    public static final int BG = 0xFF02060D;
    public static final int CYAN = 0xFF4DE3FF;
    public static final int AZURE = 0xFF2F8CFF;
    public static final int DEEP = 0xFF0A3FA8;
    public static final int WHITE = 0xFFF4FAFF;
    public static final int MUTED = 0xFF9FB8D0;
    public static final int SUCCESS = 0xFF5CF2C0;

    private NevozUi() { }

    public static int alpha(int color, float factor) {
        int a = Math.max(0, Math.min(255, Math.round(Color.alpha(color) * factor)));
        return (color & 0x00FFFFFF) | (a << 24);
    }

    private static float density(Context context) {
        return context.getResources().getDisplayMetrics().density;
    }

    private static int px(Context context, float dp) {
        return Math.round(dp * density(context));
    }

    // ------------------------------------------------------------------ superfícies

    /** Liquid Glass completo: borda iluminada na diagonal, miolo translúcido, reflexo, sombra interna e grão. */
    public static LayerDrawable glass(Context context, float radiusDp, int accent, boolean selected) {
        return buildGlass(context, radiusDp, accent, selected, true);
    }

    /** Mesma linguagem, sem a textura de grão (para chips e peças pequenas). */
    public static LayerDrawable glassFlat(Context context, float radiusDp, int accent, boolean selected) {
        return buildGlass(context, radiusDp, accent, selected, false);
    }

    private static LayerDrawable buildGlass(Context context, float radiusDp, int accent, boolean selected, boolean grain) {
        float radius = radiusDp * density(context);
        float inner = Math.max(0, radius - density(context));

        // Iluminação direcional: canto superior esquerdo e inferior direito pegam luz.
        GradientDrawable border = new GradientDrawable(GradientDrawable.Orientation.TL_BR, new int[]{
                alpha(WHITE, selected ? 1.00f : 0.72f),
                alpha(accent, selected ? 0.60f : 0.20f),
                alpha(accent, selected ? 0.22f : 0.06f),
                alpha(WHITE, selected ? 0.75f : 0.38f)});
        border.setCornerRadius(radius);

        GradientDrawable fill = new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, new int[]{
                selected ? 0xB8164A86 : 0xA60F2A52,
                selected ? 0xC4081A38 : 0xB8050E1E});
        fill.setCornerRadius(inner);

        // Reflexo no topo e sombra interna embaixo.
        GradientDrawable glare = new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, new int[]{
                0x34FFFFFF, 0x00FFFFFF, 0x00000000, 0x44000000});
        glare.setCornerRadius(inner);

        java.util.ArrayList<android.graphics.drawable.Drawable> list = new java.util.ArrayList<>();
        list.add(border);
        list.add(fill);
        list.add(glare);
        if (grain) {
            Bitmap tile = bitmap(context, "lg-grain.png");
            if (tile != null) {
                android.graphics.drawable.BitmapDrawable texture =
                        new android.graphics.drawable.BitmapDrawable(context.getResources(), tile);
                texture.setTileModeXY(Shader.TileMode.REPEAT, Shader.TileMode.REPEAT);
                texture.setAlpha(150);
                list.add(texture);
            }
        }
        LayerDrawable layers = new LayerDrawable(list.toArray(new android.graphics.drawable.Drawable[0]));
        int edge = px(context, selected ? 1.6f : 1f);
        for (int i = 1; i < list.size(); i++) layers.setLayerInset(i, edge, edge, edge, edge);
        return layers;
    }

    /**
     * Película que fica por cima do fundo refratado: borda iluminada na diagonal, véu translúcido,
     * reflexo no topo, sombra interna embaixo e grão. Deixa o fundo aparecer (é vidro, não tinta).
     */
    public static LayerDrawable glassFilm(Context context, float radiusDp, int accent) {
        float radius = radiusDp * density(context);
        float inner = Math.max(0, radius - density(context));
        GradientDrawable veil = new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, new int[]{
                0x2A1B4F8F, 0x26040C1C});
        veil.setCornerRadius(inner);
        GradientDrawable glare = new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, new int[]{
                0x30FFFFFF, 0x00FFFFFF, 0x00000000, 0x3A000000});
        glare.setCornerRadius(inner);
        java.util.ArrayList<android.graphics.drawable.Drawable> list = new java.util.ArrayList<>();
        list.add(veil);
        list.add(glare);
        Bitmap tile = bitmap(context, "lg-grain.png");
        if (tile != null) {
            android.graphics.drawable.BitmapDrawable texture =
                    new android.graphics.drawable.BitmapDrawable(context.getResources(), tile);
            texture.setTileModeXY(Shader.TileMode.REPEAT, Shader.TileMode.REPEAT);
            texture.setAlpha(110);
            list.add(texture);
        }
        // Borda fina de vidro por cima de tudo; a luz direcional da borda vem do shader (API 33+).
        GradientDrawable edge = new GradientDrawable();
        edge.setShape(GradientDrawable.RECTANGLE);
        edge.setCornerRadius(radius);
        edge.setColor(Color.TRANSPARENT);
        edge.setStroke(Math.max(1, px(context, 1f)), alpha(accent == 0 ? WHITE : WHITE, 0.30f));
        list.add(edge);
        return new LayerDrawable(list.toArray(new android.graphics.drawable.Drawable[0]));
    }

    /** Peça de Liquid Glass pronta (desfoque + lente + película). */
    public static LiquidGlassView glassView(Context context, GlassBackdrop backdrop, float radiusDp, int accent) {
        return new LiquidGlassView(context, backdrop, radiusDp, accent);
    }

    /** Chip de status em vidro de verdade: ponto colorido + texto. */
    public static LiquidGlassView glassChip(Context context, GlassBackdrop backdrop, View[] dotOut,
                                            TextView[] textOut, String label, int dotColor, float sizeSp) {
        LiquidGlassView chip = new LiquidGlassView(context, backdrop, 12, dotColor);
        chip.lensDp = 6f;
        chip.rimDp = 9f;
        chip.blurDp = 4f;
        LinearLayout row = new LinearLayout(context);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(px(context, 9), px(context, 3), px(context, 10), px(context, 3));
        View dot = new View(context);
        dot.setBackground(pill(context, dotColor, 0, 20));
        row.addView(dot, new LinearLayout.LayoutParams(px(context, 6), px(context, 6)));
        TextView text = text(context, label, sizeSp, WHITE, true);
        text.setLetterSpacing(0.04f);
        LinearLayout.LayoutParams textParams = new LinearLayout.LayoutParams(-2, -2);
        textParams.leftMargin = px(context, 6);
        row.addView(text, textParams);
        chip.addView(row, new FrameLayout.LayoutParams(-2, -1, Gravity.CENTER));
        if (dotOut != null) dotOut[0] = dot;
        if (textOut != null) textOut[0] = text;
        return chip;
    }

    // ------------------------------------------------------------------ PNGs de vidro

    private static final java.util.HashMap<String, Bitmap> BITMAPS = new java.util.HashMap<>();

    /** Carrega (e guarda em cache) um PNG da pasta assets. */
    public static Bitmap bitmap(Context context, String name) {
        synchronized (BITMAPS) {
            Bitmap cached = BITMAPS.get(name);
            if (cached != null) return cached;
            try (java.io.InputStream in = context.getAssets().open(name)) {
                Bitmap decoded = BitmapFactory.decodeStream(in);
                if (decoded != null) BITMAPS.put(name, decoded);
                return decoded;
            } catch (Exception ignored) {
                return null;
            }
        }
    }

    /** Camada decorativa de PNG que não recebe toque. */
    public static ImageView overlay(Context context, String name, float alpha, ImageView.ScaleType scale) {
        ImageView view = new ImageView(context);
        Bitmap bitmap = bitmap(context, name);
        if (bitmap != null) view.setImageBitmap(bitmap);
        view.setAlpha(alpha);
        view.setScaleType(scale);
        view.setClickable(false);
        view.setFocusable(false);
        return view;
    }

    public static ObjectAnimator spin(View view, long durationMs, boolean clockwise) {
        ObjectAnimator animator = ObjectAnimator.ofFloat(view, View.ROTATION, 0f, clockwise ? 360f : -360f);
        animator.setDuration(durationMs);
        animator.setRepeatCount(ValueAnimator.INFINITE);
        animator.setInterpolator(new LinearInterpolator());
        animator.start();
        return animator;
    }

    /** Pulsa brilho e tamanho (flares, esferas). */
    public static ObjectAnimator breathe(View view, float minAlpha, float maxAlpha,
                                         float minScale, float maxScale, long durationMs) {
        android.animation.PropertyValuesHolder a = android.animation.PropertyValuesHolder.ofFloat(View.ALPHA, minAlpha, maxAlpha);
        android.animation.PropertyValuesHolder sx = android.animation.PropertyValuesHolder.ofFloat(View.SCALE_X, minScale, maxScale);
        android.animation.PropertyValuesHolder sy = android.animation.PropertyValuesHolder.ofFloat(View.SCALE_Y, minScale, maxScale);
        ObjectAnimator animator = ObjectAnimator.ofPropertyValuesHolder(view, a, sx, sy);
        animator.setDuration(durationMs);
        animator.setRepeatCount(ValueAnimator.INFINITE);
        animator.setRepeatMode(ValueAnimator.REVERSE);
        animator.setInterpolator(new AccelerateDecelerateInterpolator());
        animator.start();
        return animator;
    }

    /** Balanço leve (raios de luz). */
    public static ObjectAnimator sway(View view, float degrees, long durationMs) {
        ObjectAnimator animator = ObjectAnimator.ofFloat(view, View.ROTATION, -degrees, degrees);
        animator.setDuration(durationMs);
        animator.setRepeatCount(ValueAnimator.INFINITE);
        animator.setRepeatMode(ValueAnimator.REVERSE);
        animator.setInterpolator(new AccelerateDecelerateInterpolator());
        animator.start();
        return animator;
    }

    public static GradientDrawable pill(Context context, int fill, int stroke, float radiusDp) {
        GradientDrawable drawable = new GradientDrawable();
        drawable.setColor(fill);
        drawable.setCornerRadius(radiusDp * density(context));
        if (stroke != 0) drawable.setStroke(Math.max(1, px(context, 1f)), stroke);
        return drawable;
    }

    /** Mancha de luz suave (usada no fundo). */
    public static View glow(Context context, int color, float opacity, int sizeDp) {
        int size = px(context, sizeDp);
        GradientDrawable drawable = new GradientDrawable();
        drawable.setGradientType(GradientDrawable.RADIAL_GRADIENT);
        drawable.setGradientRadius(size / 2f);
        drawable.setColors(new int[]{alpha(color, opacity), alpha(color, opacity * 0.35f), alpha(color, 0f)});
        drawable.setShape(GradientDrawable.OVAL);
        View view = new View(context);
        view.setBackground(drawable);
        view.setLayoutParams(new FrameLayout.LayoutParams(size, size));
        return view;
    }

    /** Fundo vivo: luzes, bokeh, raios, esferas e anel de vidro em movimento lento. */
    public static void addAmbientBackground(FrameLayout root) {
        Context context = root.getContext();
        View top = glow(context, CYAN, 0.30f, 520);
        FrameLayout.LayoutParams topParams = new FrameLayout.LayoutParams(px(context, 520), px(context, 520));
        topParams.gravity = Gravity.TOP | Gravity.RIGHT;
        topParams.topMargin = -px(context, 210);
        topParams.rightMargin = -px(context, 140);
        root.addView(top, topParams);

        View bottom = glow(context, AZURE, 0.34f, 640);
        FrameLayout.LayoutParams bottomParams = new FrameLayout.LayoutParams(px(context, 640), px(context, 640));
        bottomParams.gravity = Gravity.BOTTOM | Gravity.LEFT;
        bottomParams.bottomMargin = -px(context, 300);
        bottomParams.leftMargin = -px(context, 220);
        root.addView(bottom, bottomParams);

        drift(top, -px(context, 46), px(context, 46), -px(context, 22), px(context, 22), 17000);
        drift(bottom, px(context, 40), -px(context, 40), px(context, 18), -px(context, 18), 21000);

        // Bokeh de vidro ocupando a tela, devagar.
        ImageView bokeh = overlay(context, "lg-bokeh.png", 0.28f, ImageView.ScaleType.CENTER_CROP);
        bokeh.setScaleX(1.15f);
        bokeh.setScaleY(1.15f);
        root.addView(bokeh, new FrameLayout.LayoutParams(-1, -1));
        drift(bokeh, -px(context, 26), px(context, 26), px(context, 12), -px(context, 12), 26000);

        // Raios de luz descendo do canto superior direito, com balanço suave.
        int rayW = px(context, 600);
        int rayH = px(context, 300);
        ImageView rays = overlay(context, "lg-rays.png", 0.75f, ImageView.ScaleType.FIT_XY);
        FrameLayout.LayoutParams rayParams = new FrameLayout.LayoutParams(rayW, rayH, Gravity.TOP | Gravity.RIGHT);
        rayParams.topMargin = -px(context, 30);
        root.addView(rays, rayParams);
        rays.setPivotX(rayW);
        rays.setPivotY(0f);
        sway(rays, 2.6f, 9000);

        // Esferas de vidro flutuando, uma ciano e outra azul.
        ImageView orbCyan = overlay(context, "lg-orb-cyan.png", 0.9f, ImageView.ScaleType.FIT_CENTER);
        FrameLayout.LayoutParams orbCyanParams = new FrameLayout.LayoutParams(px(context, 150), px(context, 150),
                Gravity.TOP | Gravity.RIGHT);
        orbCyanParams.topMargin = -px(context, 46);
        orbCyanParams.rightMargin = px(context, 150);
        root.addView(orbCyan, orbCyanParams);
        floatY(orbCyan, 7f, 5200, 0);

        ImageView orbAzure = overlay(context, "lg-orb-azure.png", 0.85f, ImageView.ScaleType.FIT_CENTER);
        FrameLayout.LayoutParams orbAzureParams = new FrameLayout.LayoutParams(px(context, 118), px(context, 118),
                Gravity.BOTTOM | Gravity.LEFT);
        orbAzureParams.bottomMargin = px(context, 6);
        orbAzureParams.leftMargin = -px(context, 40);
        root.addView(orbAzure, orbAzureParams);
        floatY(orbAzure, 6f, 6100, 700);

        // Anel de vidro girando devagar no canto inferior direito.
        ImageView ring = overlay(context, "lg-ring.png", 0.42f, ImageView.ScaleType.FIT_CENTER);
        FrameLayout.LayoutParams ringParams = new FrameLayout.LayoutParams(px(context, 250), px(context, 250),
                Gravity.BOTTOM | Gravity.RIGHT);
        ringParams.bottomMargin = -px(context, 90);
        ringParams.rightMargin = -px(context, 70);
        root.addView(ring, ringParams);
        spin(ring, 70000, true);
    }

    private static void drift(View view, float x0, float x1, float y0, float y1, long duration) {
        ObjectAnimator x = ObjectAnimator.ofFloat(view, View.TRANSLATION_X, x0, x1);
        ObjectAnimator y = ObjectAnimator.ofFloat(view, View.TRANSLATION_Y, y0, y1);
        for (ObjectAnimator animator : new ObjectAnimator[]{x, y}) {
            animator.setDuration(duration);
            animator.setRepeatCount(ValueAnimator.INFINITE);
            animator.setRepeatMode(ValueAnimator.REVERSE);
            animator.setInterpolator(new AccelerateDecelerateInterpolator());
            animator.start();
        }
    }

    // ------------------------------------------------------------------ texto

    public static TextView text(Context context, String value, float sizeSp, int color, boolean bold) {
        TextView view = new TextView(context);
        view.setText(value);
        view.setTextSize(sizeSp);
        view.setTextColor(color);
        view.setGravity(Gravity.CENTER_VERTICAL);
        view.setIncludeFontPadding(false);
        view.setTypeface(Typeface.create(bold ? "sans-serif-medium" : "sans-serif", bold ? Typeface.BOLD : Typeface.NORMAL));
        return view;
    }

    /** Título com degradê branco → ciano. */
    public static void gradientText(final TextView view, final int... colors) {
        view.post(new Runnable() {
            @Override public void run() {
                float width = Math.max(1f, view.getWidth());
                view.getPaint().setShader(new LinearGradient(0, 0, width, 0, colors, null, Shader.TileMode.CLAMP));
                view.invalidate();
            }
        });
    }

    // ------------------------------------------------------------------ botões e chips

    /** Botão principal: degradê ciano → azul, brilho colorido e leve reflexo. */
    public static TextView primaryButton(Context context, String label, float sizeSp, final Runnable action) {
        ShimmerTextView button = new ShimmerTextView(context);
        button.setText(label);
        button.setTextSize(sizeSp);
        button.setTextColor(WHITE);
        button.setIncludeFontPadding(false);
        button.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        button.setGravity(Gravity.CENTER);
        button.setLetterSpacing(0.04f);
        GradientDrawable base = new GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT,
                new int[]{0xFF1DB9F2, 0xFF2F6BFF});
        base.setCornerRadius(px(context, 40));
        GradientDrawable sheen = new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{0x4DFFFFFF, 0x00FFFFFF});
        sheen.setCornerRadius(px(context, 40));
        LayerDrawable layers = new LayerDrawable(new android.graphics.drawable.Drawable[]{base, sheen});
        button.setBackground(layers);
        button.setElevation(px(context, 8));
        glowShadow(button, CYAN);
        button.setClickable(true);
        pressable(button);
        button.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { action.run(); }
        });
        return button;
    }

    /** Botão circular de play dos cards. */
    public static TextView playButton(Context context, int sizeDp, final Runnable action) {
        TextView button = text(context, "\u25B6\uFE0E", sizeDp * 0.34f, WHITE, true);
        button.setGravity(Gravity.CENTER);
        button.setPadding(px(context, 2), 0, 0, 0);
        GradientDrawable base = new GradientDrawable(GradientDrawable.Orientation.TL_BR,
                new int[]{0xFF28C9F7, 0xFF2D63F5});
        base.setShape(GradientDrawable.OVAL);
        base.setStroke(Math.max(1, px(context, 1f)), alpha(WHITE, 0.35f));
        button.setBackground(base);
        button.setElevation(px(context, 5));
        glowShadow(button, CYAN);
        button.setClickable(true);
        pressable(button);
        button.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { action.run(); }
        });
        return button;
    }

    public static TextView chip(Context context, String label, float sizeSp, int textColor, int fill, int stroke) {
        TextView view = text(context, label, sizeSp, textColor, true);
        view.setGravity(Gravity.CENTER);
        view.setLetterSpacing(0.08f);
        view.setPadding(px(context, 8), px(context, 3), px(context, 8), px(context, 3));
        view.setBackground(pill(context, fill, stroke, 20));
        return view;
    }

    /** Chip de status: ponto colorido + texto. */
    public static LinearLayout statusChip(Context context, View[] dotOut, TextView[] textOut,
                                          String label, int dotColor, float sizeSp) {
        LinearLayout row = new LinearLayout(context);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(px(context, 8), px(context, 3), px(context, 9), px(context, 3));
        row.setBackground(glassFlat(context, 12, CYAN, false));
        View dot = new View(context);
        dot.setBackground(pill(context, dotColor, 0, 20));
        row.addView(dot, new LinearLayout.LayoutParams(px(context, 6), px(context, 6)));
        TextView text = text(context, label, sizeSp, WHITE, true);
        text.setLetterSpacing(0.04f);
        LinearLayout.LayoutParams textParams = new LinearLayout.LayoutParams(-2, -2);
        textParams.leftMargin = px(context, 6);
        row.addView(text, textParams);
        if (dotOut != null) dotOut[0] = dot;
        if (textOut != null) textOut[0] = text;
        return row;
    }

    public static void setDotColor(Context context, View dot, int color) {
        dot.setBackground(pill(context, color, 0, 20));
    }

    private static void glowShadow(View view, int color) {
        if (Build.VERSION.SDK_INT >= 28) {
            view.setOutlineSpotShadowColor(color);
            view.setOutlineAmbientShadowColor(alpha(color, 0.6f));
        }
    }

    // ------------------------------------------------------------------ movimento

    /** Escala suave ao tocar. Não consome o evento, o clique continua funcionando. */
    public static void pressable(final View view) {
        view.setOnTouchListener(new View.OnTouchListener() {
            @Override public boolean onTouch(View v, MotionEvent event) {
                switch (event.getActionMasked()) {
                    case MotionEvent.ACTION_DOWN:
                        v.animate().scaleX(0.96f).scaleY(0.96f).setDuration(90).start();
                        break;
                    case MotionEvent.ACTION_UP:
                    case MotionEvent.ACTION_CANCEL:
                        v.animate().scaleX(1f).scaleY(1f).setDuration(160).start();
                        break;
                    default:
                        break;
                }
                return false;
            }
        });
    }

    /** Entrada em cascata: sobe 14dp e aparece. */
    public static void reveal(View view, int index) {
        Context context = view.getContext();
        view.setAlpha(0f);
        view.setTranslationY(px(context, 14));
        view.animate().alpha(1f).translationY(0f)
                .setStartDelay(60L + index * 70L).setDuration(420)
                .setInterpolator(new DecelerateInterpolator(1.6f)).start();
    }

    /** Destaque do card selecionado. */
    public static void select(final View view, boolean selected) {
        float target = selected ? 1.025f : 1f;
        view.animate().scaleX(target).scaleY(target).setDuration(220)
                .setInterpolator(new DecelerateInterpolator()).start();
        view.setElevation(selected ? view.getResources().getDisplayMetrics().density * 10 : 0f);
        glowShadow(view, CYAN);
    }

    public static void fadeOutAndRemove(final View view) {
        view.animate().alpha(0f).setDuration(200).setListener(new AnimatorListenerAdapter() {
            @Override public void onAnimationEnd(Animator animation) {
                if (view.getParent() instanceof android.view.ViewGroup) {
                    ((android.view.ViewGroup) view.getParent()).removeView(view);
                }
            }
        }).start();
    }

    // ------------------------------------------------------------------ elementos animados

    /** Poeira de luz que sobe devagar e pisca, sem custo relevante de GPU. */
    public static final class ParticleField extends View {
        private final float[] x, y, r, speed, phase;
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final long start = System.nanoTime();
        private ValueAnimator animator;

        public ParticleField(Context context, int count) {
            super(context);
            float density = density(context);
            java.util.Random random = new java.util.Random(11);
            x = new float[count]; y = new float[count]; r = new float[count];
            speed = new float[count]; phase = new float[count];
            for (int i = 0; i < count; i++) {
                x[i] = random.nextFloat();
                y[i] = random.nextFloat();
                r[i] = (0.6f + random.nextFloat() * 1.5f) * density;
                speed[i] = 0.004f + random.nextFloat() * 0.011f;
                phase[i] = random.nextFloat() * 6.283f;
            }
            paint.setColor(CYAN);
            setClickable(false);
        }

        @Override protected void onAttachedToWindow() {
            super.onAttachedToWindow();
            animator = ValueAnimator.ofFloat(0f, 1f);
            animator.setDuration(1000);
            animator.setRepeatCount(ValueAnimator.INFINITE);
            animator.setInterpolator(new LinearInterpolator());
            animator.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() {
                @Override public void onAnimationUpdate(ValueAnimator a) { invalidate(); }
            });
            animator.start();
        }

        @Override protected void onDetachedFromWindow() {
            if (animator != null) animator.cancel();
            super.onDetachedFromWindow();
        }

        @Override protected void onDraw(Canvas canvas) {
            float t = (System.nanoTime() - start) / 1e9f;
            int w = getWidth();
            int h = getHeight();
            for (int i = 0; i < x.length; i++) {
                float yy = ((y[i] - t * speed[i]) % 1f + 1f) % 1f;
                float xx = x[i] + (float) Math.sin(t * 0.4f + phase[i]) * 0.012f;
                float twinkle = 0.35f + 0.65f * (0.5f + 0.5f * (float) Math.sin(t * 1.3f + phase[i]));
                paint.setAlpha((int) (120 * twinkle));
                canvas.drawCircle(xx * w, yy * h, r[i], paint);
            }
        }
    }

    /** Anéis orbitais girando com núcleo pulsante: elemento de destaque do herói. */
    public static final class OrbitView extends View {
        private final Paint ring = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint arc = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint core = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint dot = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final RectF box = new RectF();
        private final float density;
        private ValueAnimator animator;
        private float phase;
        private RadialGradient coreGradient;

        public OrbitView(Context context) {
            super(context);
            density = density(context);
            ring.setStyle(Paint.Style.STROKE);
            arc.setStyle(Paint.Style.STROKE);
            arc.setStrokeCap(Paint.Cap.ROUND);
            dot.setStyle(Paint.Style.FILL);
            core.setStyle(Paint.Style.FILL);
        }

        @Override protected void onSizeChanged(int w, int h, int oldw, int oldh) {
            float radius = Math.min(w, h) / 2f;
            coreGradient = new RadialGradient(w / 2f, h / 2f, Math.max(1f, radius * 0.62f),
                    new int[]{alpha(CYAN, 0.55f), alpha(AZURE, 0.20f), 0x00000000}, null, Shader.TileMode.CLAMP);
            core.setShader(coreGradient);
        }

        @Override protected void onAttachedToWindow() {
            super.onAttachedToWindow();
            animator = ValueAnimator.ofFloat(0f, 1f);
            animator.setDuration(24000);
            animator.setRepeatCount(ValueAnimator.INFINITE);
            animator.setInterpolator(new LinearInterpolator());
            animator.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() {
                @Override public void onAnimationUpdate(ValueAnimator a) {
                    phase = (Float) a.getAnimatedValue();
                    invalidate();
                }
            });
            animator.start();
        }

        @Override protected void onDetachedFromWindow() {
            if (animator != null) animator.cancel();
            super.onDetachedFromWindow();
        }

        @Override protected void onDraw(Canvas canvas) {
            float cx = getWidth() / 2f;
            float cy = getHeight() / 2f;
            float radius = Math.min(getWidth(), getHeight()) / 2f * 0.94f;
            float pulse = 0.5f + 0.5f * (float) Math.sin(phase * 6.283f * 24f);

            core.setAlpha((int) (150 + 105 * pulse));
            canvas.drawCircle(cx, cy, radius * 0.62f, core);

            ring.setStrokeWidth(1.2f * density);
            ring.setColor(alpha(CYAN, 0.30f));
            ring.setPathEffect(null);
            canvas.drawCircle(cx, cy, radius, ring);

            ring.setColor(alpha(WHITE, 0.18f));
            ring.setPathEffect(new DashPathEffect(new float[]{3f * density, 7f * density}, phase * 200f * density));
            canvas.drawCircle(cx, cy, radius * 0.84f, ring);
            ring.setPathEffect(null);

            arc.setStrokeWidth(2.6f * density);
            arc.setColor(alpha(CYAN, 0.95f));
            canvas.save();
            canvas.rotate(phase * 360f * 4f, cx, cy);
            box.set(cx - radius * 0.72f, cy - radius * 0.72f, cx + radius * 0.72f, cy + radius * 0.72f);
            canvas.drawArc(box, 0f, 84f, false, arc);
            canvas.drawArc(box, 150f, 28f, false, arc);
            canvas.restore();

            arc.setStrokeWidth(1.8f * density);
            arc.setColor(alpha(AZURE, 0.95f));
            canvas.save();
            canvas.rotate(-phase * 360f * 6f, cx, cy);
            box.set(cx - radius * 0.52f, cy - radius * 0.52f, cx + radius * 0.52f, cy + radius * 0.52f);
            canvas.drawArc(box, 40f, 110f, false, arc);
            canvas.drawArc(box, 220f, 50f, false, arc);
            canvas.restore();

            double angle = phase * 6.283 * 12.0;
            float sx = cx + (float) Math.cos(angle) * radius;
            float sy = cy + (float) Math.sin(angle) * radius;
            dot.setColor(alpha(CYAN, 0.35f));
            canvas.drawCircle(sx, sy, 6f * density, dot);
            dot.setColor(WHITE);
            canvas.drawCircle(sx, sy, 2.4f * density, dot);

            dot.setColor(alpha(WHITE, 0.55f + 0.45f * pulse));
            canvas.drawCircle(cx, cy, (3.2f + 1.2f * pulse) * density, dot);
        }
    }

    /** Texto/botão com brilho que varre a superfície a cada poucos segundos. */
    public static final class ShimmerTextView extends TextView {
        private final Paint band = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Path clip = new Path();
        private final RectF rect = new RectF();
        private final android.graphics.Matrix matrix = new android.graphics.Matrix();
        private LinearGradient shader;
        private ValueAnimator animator;
        private float phase = -1f;

        public ShimmerTextView(Context context) { super(context); }

        @Override protected void onSizeChanged(int w, int h, int oldw, int oldh) {
            super.onSizeChanged(w, h, oldw, oldh);
            shader = new LinearGradient(-w * 0.3f, 0, w * 0.3f, 0,
                    new int[]{0x00FFFFFF, 0x66FFFFFF, 0x00FFFFFF}, null, Shader.TileMode.CLAMP);
            band.setShader(shader);
            rect.set(0, 0, w, h);
            clip.reset();
            clip.addRoundRect(rect, h / 2f, h / 2f, Path.Direction.CW);
        }

        @Override protected void onAttachedToWindow() {
            super.onAttachedToWindow();
            animator = ValueAnimator.ofFloat(-0.4f, 2.6f);
            animator.setDuration(3600);
            animator.setRepeatCount(ValueAnimator.INFINITE);
            animator.setInterpolator(new LinearInterpolator());
            animator.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() {
                @Override public void onAnimationUpdate(ValueAnimator a) {
                    phase = (Float) a.getAnimatedValue();
                    if (phase < 1.4f) invalidate();
                }
            });
            animator.start();
        }

        @Override protected void onDetachedFromWindow() {
            if (animator != null) animator.cancel();
            super.onDetachedFromWindow();
        }

        @Override protected void onDraw(Canvas canvas) {
            if (shader != null && phase > -0.4f && phase < 1.4f) {
                canvas.save();
                canvas.clipPath(clip);
                matrix.setTranslate(phase * getWidth(), 0);
                shader.setLocalMatrix(matrix);
                canvas.drawRect(rect, band);
                canvas.restore();
            }
            super.onDraw(canvas);
        }
    }

    /** Anel que expande e some, indicando o card/ação ativa. */
    public static ObjectAnimator startPulse(final View ring) {
        ring.setVisibility(View.VISIBLE);
        android.animation.PropertyValuesHolder sx = android.animation.PropertyValuesHolder.ofFloat(View.SCALE_X, 1f, 1.85f);
        android.animation.PropertyValuesHolder sy = android.animation.PropertyValuesHolder.ofFloat(View.SCALE_Y, 1f, 1.85f);
        android.animation.PropertyValuesHolder a = android.animation.PropertyValuesHolder.ofFloat(View.ALPHA, 0.75f, 0f);
        ObjectAnimator animator = ObjectAnimator.ofPropertyValuesHolder(ring, sx, sy, a);
        animator.setDuration(1700);
        animator.setRepeatCount(ValueAnimator.INFINITE);
        animator.setInterpolator(new DecelerateInterpolator());
        animator.start();
        return animator;
    }

    public static View ringView(Context context, int sizeDp, int color) {
        View ring = new View(context);
        GradientDrawable drawable = new GradientDrawable();
        drawable.setShape(GradientDrawable.OVAL);
        drawable.setColor(Color.TRANSPARENT);
        drawable.setStroke(Math.max(1, px(context, 2f)), color);
        ring.setBackground(drawable);
        ring.setLayoutParams(new FrameLayout.LayoutParams(px(context, sizeDp), px(context, sizeDp), Gravity.CENTER));
        ring.setAlpha(0f);
        return ring;
    }

    /** Flutuação suave vertical (logos e selos). */
    public static void floatY(View view, float amplitudeDp, long duration, long delay) {
        float amp = amplitudeDp * view.getResources().getDisplayMetrics().density;
        ObjectAnimator animator = ObjectAnimator.ofFloat(view, View.TRANSLATION_Y, -amp, amp);
        animator.setDuration(duration);
        animator.setStartDelay(delay);
        animator.setRepeatCount(ValueAnimator.INFINITE);
        animator.setRepeatMode(ValueAnimator.REVERSE);
        animator.setInterpolator(new AccelerateDecelerateInterpolator());
        animator.start();
    }
}
