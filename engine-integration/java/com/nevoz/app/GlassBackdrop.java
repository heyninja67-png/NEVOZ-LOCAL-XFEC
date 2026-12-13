package com.nevoz.app;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.os.Handler;
import android.os.Looper;
import android.view.View;

import java.util.ArrayList;

/**
 * Captura compartilhada do que fica atrás do vidro.
 * Uma única captura em 1/3 de resolução, a ~11 quadros por segundo, serve todas as peças de
 * {@link LiquidGlassView}. Isso mantém o custo baixo e já suaviza a imagem antes do desfoque.
 */
public final class GlassBackdrop {
    public static final int SCALE = 3;
    private static final long INTERVAL_MS = 90;

    private final View source;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final ArrayList<LiquidGlassView> consumers = new ArrayList<>();
    private final Canvas canvas = new Canvas();
    private Bitmap bitmap;
    private boolean running;

    private final Runnable tick = new Runnable() {
        @Override public void run() {
            if (!running) return;
            capture();
            handler.postDelayed(this, INTERVAL_MS);
        }
    };

    public GlassBackdrop(View source) {
        this.source = source;
    }

    View source() { return source; }

    /** Última captura (pode ser nula antes do primeiro layout). */
    Bitmap bitmap() { return bitmap; }

    void register(LiquidGlassView view) {
        if (!consumers.contains(view)) consumers.add(view);
        if (!running) {
            running = true;
            handler.post(tick);
        }
    }

    void unregister(LiquidGlassView view) {
        consumers.remove(view);
        if (consumers.isEmpty()) {
            running = false;
            handler.removeCallbacks(tick);
        }
    }

    private void capture() {
        int w = source.getWidth() / SCALE;
        int h = source.getHeight() / SCALE;
        if (w <= 0 || h <= 0) return;
        if (bitmap == null || bitmap.getWidth() != w || bitmap.getHeight() != h) {
            if (bitmap != null) bitmap.recycle();
            bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        }
        bitmap.eraseColor(Color.BLACK);
        canvas.setBitmap(bitmap);
        canvas.save();
        canvas.scale(1f / SCALE, 1f / SCALE);
        // As próprias peças de vidro não se desenham durante a captura (evita o efeito "espelho infinito").
        LiquidGlassView.capturing = true;
        try {
            source.draw(canvas);
        } catch (Throwable ignored) {
            // Uma falha de captura nunca deve derrubar a tela; o vidro apenas mantém a imagem anterior.
        } finally {
            LiquidGlassView.capturing = false;
        }
        canvas.restore();
        canvas.setBitmap(null);
        for (int i = 0; i < consumers.size(); i++) consumers.get(i).invalidate();
    }
}
