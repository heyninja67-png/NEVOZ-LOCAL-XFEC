package com.nevoz.app;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.ObjectAnimator;
import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Color;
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
import android.widget.FrameLayout;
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

    /** Vidro com borda em degradê, preenchimento profundo e reflexo superior. */
    public static LayerDrawable glass(Context context, float radiusDp, int accent, boolean selected) {
        float radius = radiusDp * density(context);
        GradientDrawable border = new GradientDrawable(GradientDrawable.Orientation.TL_BR, new int[]{
                alpha(accent, selected ? 1.0f : 0.55f),
                alpha(WHITE, selected ? 0.20f : 0.10f),
                alpha(accent, selected ? 0.60f : 0.20f)});
        border.setCornerRadius(radius);

        GradientDrawable fill = new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, new int[]{
                selected ? 0xF0103A70 : 0xE60B2142,
                selected ? 0xF4061630 : 0xF2040B18});
        fill.setCornerRadius(Math.max(0, radius - density(context)));

        GradientDrawable sheen = new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, new int[]{
                0x24FFFFFF, 0x00FFFFFF, 0x00FFFFFF});
        sheen.setCornerRadius(Math.max(0, radius - density(context)));

        LayerDrawable layers = new LayerDrawable(new android.graphics.drawable.Drawable[]{border, fill, sheen});
        int edge = px(context, selected ? 1.6f : 1f);
        layers.setLayerInset(1, edge, edge, edge, edge);
        layers.setLayerInset(2, edge, edge, edge, edge);
        return layers;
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

    /** Fundo com luzes em movimento lento. Leve: só translação, sem blur em tempo real. */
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
        TextView button = text(context, label, sizeSp, WHITE, true);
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
        row.setBackground(pill(context, 0x66030B18, alpha(WHITE, 0.14f), 20));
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
}
