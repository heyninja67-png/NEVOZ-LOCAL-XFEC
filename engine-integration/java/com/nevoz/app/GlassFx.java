package com.nevoz.app;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RecordingCanvas;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.RenderEffect;
import android.graphics.RenderNode;
import android.graphics.RuntimeShader;
import android.graphics.Shader;
import android.os.Build;
import android.util.Log;

/**
 * Parte do vidro que usa APIs novas: desfoque (API 31+) e o shader AGSL de refração (API 33+).
 * Mantida numa classe separada para que aparelhos antigos nunca carreguem estes tipos.
 */
final class GlassFx {
    private static final String TAG = "NevozGlass";

    /**
     * Lente de vidro: campo de distância assinado do retângulo arredondado dá a borda e a normal;
     * a amostra é puxada para dentro perto da borda (refração), com dispersão cromática mínima,
     * vibrância, luz de borda direcional, brilho de Fresnel e reflexo diagonal.
     */
    private static final String AGSL =
            "uniform shader content;\n"
            + "uniform float2 iResolution;\n"
            + "uniform float iCorner;\n"
            + "uniform float iLens;\n"
            + "uniform float iRim;\n"
            + "uniform float iSat;\n"
            + "uniform float3 iTint;\n"
            + "\n"
            + "float sdRoundRect(float2 p, float2 b, float r) {\n"
            + "  float2 q = abs(p) - b + float2(r, r);\n"
            + "  return min(max(q.x, q.y), 0.0) + length(max(q, float2(0.0, 0.0))) - r;\n"
            + "}\n"
            + "\n"
            + "half4 main(float2 coord) {\n"
            + "  float2 hs = iResolution * 0.5;\n"
            + "  float2 p = coord - hs;\n"
            + "  float d = sdRoundRect(p, hs, iCorner);\n"
            + "  float rimT = clamp(-d / iRim, 0.0, 1.0);\n"
            + "  float rim = (1.0 - rimT) * (1.0 - rimT);\n"
            + "  float e = 1.0;\n"
            + "  float gx = sdRoundRect(p + float2(e, 0.0), hs, iCorner) - sdRoundRect(p - float2(e, 0.0), hs, iCorner);\n"
            + "  float gy = sdRoundRect(p + float2(0.0, e), hs, iCorner) - sdRoundRect(p - float2(0.0, e), hs, iCorner);\n"
            + "  float2 n = float2(gx, gy) / (length(float2(gx, gy)) + 0.00001);\n"
            + "  float guard = smoothstep(0.0, 5.0, -d);\n"
            + "  float2 disp = n * rim * iLens * guard;\n"
            + "  float2 uv = coord - disp;\n"
            + "  float2 ca = n * rim * iLens * 0.02;\n"
            + "  float2 hi = iResolution - float2(1.0, 1.0);\n"
            + "  half r = content.eval(clamp(uv + ca, float2(0.0, 0.0), hi)).r;\n"
            + "  half g = content.eval(clamp(uv, float2(0.0, 0.0), hi)).g;\n"
            + "  half b = content.eval(clamp(uv - ca, float2(0.0, 0.0), hi)).b;\n"
            + "  half3 col = half3(r, g, b);\n"
            + "  half luma = dot(col, half3(0.2126, 0.7152, 0.0722));\n"
            + "  col = half3(luma) + (col - half3(luma)) * half(iSat);\n"
            + "  float lightDir = dot(n, normalize(float2(-0.55, -0.83)));\n"
            + "  float facing = clamp(lightDir * 0.5 + 0.5, 0.0, 1.0);\n"
            + "  float rimLine = 1.0 - smoothstep(0.0, 2.4, -d);\n"
            + "  col += half3(1.0, 1.0, 1.0) * half(rimLine * (0.22 + 0.78 * facing * facing) * 0.85);\n"
            + "  col += half3(iTint) * half(rim * 0.16);\n"
            + "  float sheen = smoothstep(0.0, 1.0, 1.0 - coord.y / iResolution.y);\n"
            + "  col += half3(sheen * 0.05);\n"
            + "  col = clamp(col, half3(0.0), half3(1.0));\n"
            + "  float alpha = 1.0 - smoothstep(-0.5, 0.8, d);\n"
            + "  return half4(col * half(alpha), half(alpha));\n"
            + "}\n";

    private final RenderNode node = new RenderNode("nevoz-liquid-glass");
    private final Paint paint = new Paint(Paint.FILTER_BITMAP_FLAG);
    private RuntimeShader shader;
    private int width;
    private int height;
    private boolean configured;
    private final boolean wantShader;

    GlassFx() {
        wantShader = Build.VERSION.SDK_INT >= 33;
        if (wantShader) {
            try {
                shader = new RuntimeShader(AGSL);
            } catch (Throwable error) {
                Log.w(TAG, "Shader AGSL indisponível; usando só desfoque: " + error);
                shader = null;
            }
        }
    }

    boolean hasLens() { return shader != null; }

    /** (Re)monta o efeito quando o tamanho muda. Tamanhos em pixels. */
    void configure(int w, int h, float cornerPx, float lensPx, float rimPx, float blurPx, float saturation, int accent) {
        if (configured && w == width && h == height) return;
        width = w;
        height = h;
        configured = true;
        node.setPosition(0, 0, w, h);
        RenderEffect blur = RenderEffect.createBlurEffect(blurPx, blurPx, Shader.TileMode.CLAMP);
        RenderEffect result = blur;
        if (shader != null) {
            try {
                float rim = Math.max(2f, Math.min(rimPx, Math.min(w, h) * 0.45f));
                shader.setFloatUniform("iResolution", (float) w, (float) h);
                shader.setFloatUniform("iCorner", Math.min(cornerPx, Math.min(w, h) / 2f));
                shader.setFloatUniform("iLens", lensPx);
                shader.setFloatUniform("iRim", rim);
                shader.setFloatUniform("iSat", saturation);
                shader.setFloatUniform("iTint",
                        ((accent >> 16) & 0xFF) / 255f, ((accent >> 8) & 0xFF) / 255f, (accent & 0xFF) / 255f);
                RenderEffect lens = RenderEffect.createRuntimeShaderEffect(shader, "content");
                result = RenderEffect.createChainEffect(lens, blur);
            } catch (Throwable error) {
                Log.w(TAG, "Falha ao montar a lente; usando só desfoque: " + error);
                shader = null;
                result = blur;
            }
        }
        node.setRenderEffect(result);
    }

    /** Grava o recorte do fundo no nó e o desenha já com desfoque e lente. */
    void draw(Canvas canvas, Bitmap source, Rect src, RectF dst) {
        RecordingCanvas recording = node.beginRecording(width, height);
        try {
            recording.drawBitmap(source, src, dst, paint);
        } finally {
            node.endRecording();
        }
        canvas.drawRenderNode(node);
    }
}
