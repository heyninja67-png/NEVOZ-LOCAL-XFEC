package com.nevoz.app;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.drawable.Drawable;
import android.os.Build;
import android.view.View;
import android.widget.FrameLayout;

/**
 * Superfície de Liquid Glass.
 *
 * - API 33+: o fundo capturado é desfocado e refratado por um shader AGSL (lente de vidro).
 * - API 31-32: desfoque real por RenderEffect.
 * - API 24-30: recorte do fundo já suavizado (captura em 1/3 de resolução) com a mesma película de vidro.
 *
 * Os filhos (texto, ícones) são desenhados nítidos por cima.
 */
public class LiquidGlassView extends FrameLayout {
    /** Verdadeiro enquanto o {@link GlassBackdrop} captura a tela: o vidro some da própria captura. */
    static volatile boolean capturing;

    private final GlassBackdrop backdrop;
    private final float radiusPx;
    private final int accent;
    private final Drawable film;
    private final Path clip = new Path();
    private final Rect src = new Rect();
    private final RectF dst = new RectF();
    private final int[] where = new int[2];
    private final int[] rootWhere = new int[2];
    private final Paint fallbackPaint = new Paint(Paint.FILTER_BITMAP_FLAG | Paint.ANTI_ALIAS_FLAG);
    private GlassFx fx;
    private boolean fxFailed;

    /** Intensidades em dp (padrões equilibrados para peças pequenas e grandes). */
    public float blurDp = 5f;
    public float lensDp = 11f;
    public float rimDp = 15f;
    public float saturation = 1.35f;

    public LiquidGlassView(Context context, GlassBackdrop backdrop, float radiusDp, int accent) {
        super(context);
        this.backdrop = backdrop;
        this.accent = accent;
        this.radiusPx = radiusDp * context.getResources().getDisplayMetrics().density;
        this.film = NevozUi.glassFilm(context, radiusDp, accent);
        setWillNotDraw(false);
        setClipChildren(false);
    }

    @Override protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        if (getWindowVisibility() == VISIBLE) backdrop.register(this);
    }

    @Override protected void onDetachedFromWindow() {
        backdrop.unregister(this);
        super.onDetachedFromWindow();
    }

    @Override protected void onWindowVisibilityChanged(int visibility) {
        super.onWindowVisibilityChanged(visibility);
        if (visibility == VISIBLE) backdrop.register(this); else backdrop.unregister(this);
    }

    @Override protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        super.onSizeChanged(w, h, oldw, oldh);
        clip.reset();
        clip.addRoundRect(new RectF(0, 0, w, h), radiusPx, radiusPx, Path.Direction.CW);
        film.setBounds(0, 0, w, h);
        fx = null;
    }

    @Override public void draw(Canvas canvas) {
        if (capturing) return;
        super.draw(canvas);
    }

    @Override protected void dispatchDraw(Canvas canvas) {
        if (capturing) return;
        int w = getWidth();
        int h = getHeight();
        if (w > 0 && h > 0) {
            canvas.save();
            canvas.clipPath(clip);
            drawBackdrop(canvas, w, h);
            canvas.restore();
            film.draw(canvas);
        }
        super.dispatchDraw(canvas);
    }

    private void drawBackdrop(Canvas canvas, int w, int h) {
        Bitmap bitmap = backdrop.bitmap();
        if (bitmap == null || bitmap.isRecycled()) return;

        getLocationInWindow(where);
        backdrop.source().getLocationInWindow(rootWhere);
        float s = GlassBackdrop.SCALE;
        float l = (where[0] - rootWhere[0]) / s;
        float t = (where[1] - rootWhere[1]) / s;
        float r = l + w / s;
        float b = t + h / s;
        float cl = Math.max(0f, l);
        float ct = Math.max(0f, t);
        float cr = Math.min(bitmap.getWidth(), r);
        float cb = Math.min(bitmap.getHeight(), b);
        if (cr <= cl || cb <= ct) return;
        src.set((int) cl, (int) ct, (int) Math.ceil(cr), (int) Math.ceil(cb));
        float sx = w / (r - l);
        float sy = h / (b - t);
        dst.set((cl - l) * sx, (ct - t) * sy, (cr - l) * sx, (cb - t) * sy);

        if (Build.VERSION.SDK_INT >= 31 && canvas.isHardwareAccelerated() && !fxFailed) {
            try {
                if (fx == null) {
                    fx = new GlassFx();
                }
                float d = getResources().getDisplayMetrics().density;
                fx.configure(w, h, radiusPx, lensDp * d, rimDp * d, blurDp * d, saturation, accent);
                fx.draw(canvas, bitmap, src, dst);
                return;
            } catch (Throwable error) {
                fxFailed = true;
                fx = null;
            }
        }
        canvas.drawBitmap(bitmap, src, dst, fallbackPaint);
    }
}
