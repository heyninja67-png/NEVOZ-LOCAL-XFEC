package com.nevoz.app;

import android.app.Activity;
import android.app.ActivityManager;
import android.app.NativeActivity;
import android.content.Intent;
import android.content.pm.ActivityInfo;
import android.graphics.Color;
import android.os.Build;
import android.os.Bundle;
import android.os.StatFs;
import android.view.View;
import android.webkit.JavascriptInterface;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceRequest;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.Toast;

import org.json.JSONObject;

import java.io.File;
import java.util.Arrays;

/** NEVOZ WebView shell. The native Linux desktop is a separate NativeActivity. */
public final class MainActivity extends Activity {
    private WebView webView;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setRequestedOrientation(ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE);
        getWindow().setStatusBarColor(Color.rgb(8, 13, 27));
        getWindow().setNavigationBarColor(Color.rgb(8, 13, 27));
        getWindow().getDecorView().setSystemUiVisibility(0);

        webView = new WebView(this);
        webView.setBackgroundColor(Color.rgb(8, 13, 27));
        webView.setOverScrollMode(View.OVER_SCROLL_NEVER);
        WebSettings settings = webView.getSettings();
        settings.setJavaScriptEnabled(true);
        settings.setDomStorageEnabled(true);
        settings.setDatabaseEnabled(true);
        settings.setAllowFileAccess(true);
        settings.setAllowContentAccess(false);
        settings.setAllowFileAccessFromFileURLs(false);
        settings.setAllowUniversalAccessFromFileURLs(false);
        settings.setLoadsImagesAutomatically(true);
        settings.setSupportZoom(false);
        settings.setBuiltInZoomControls(false);
        settings.setDisplayZoomControls(false);
        settings.setMediaPlaybackRequiresUserGesture(true);
        webView.addJavascriptInterface(new NevozBridge(), "NevozBridge");
        webView.setWebViewClient(new WebViewClient() {
            @Override
            public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request) {
                String url = request.getUrl().toString();
                return !url.startsWith("file:///android_asset/");
            }
        });
        webView.setWebChromeClient(new WebChromeClient());
        setContentView(webView);
        webView.loadUrl("file:///android_asset/index.html");
    }

    private final class NevozBridge {
        @JavascriptInterface
        public String getDeviceInfo() {
            JSONObject out = new JSONObject();
            try {
                boolean arm64 = Arrays.asList(Build.SUPPORTED_ABIS).contains("arm64-v8a");
                ActivityManager manager = (ActivityManager) getSystemService(ACTIVITY_SERVICE);
                ActivityManager.MemoryInfo memory = new ActivityManager.MemoryInfo();
                manager.getMemoryInfo(memory);
                StatFs storage = new StatFs(getFilesDir().getAbsolutePath());
                File xfce = new File(getFilesDir(), "arch/usr/bin/xfce4-session");
                File compositor = new File(getFilesDir(), "arch/usr/bin/labwc");
                out.put("supported", arm64 && Build.VERSION.SDK_INT >= 24);
                out.put("androidSdk", Build.VERSION.SDK_INT);
                out.put("abi", Build.SUPPORTED_ABIS.length > 0 ? Build.SUPPORTED_ABIS[0] : "unknown");
                out.put("totalRamMb", memory.totalMem / (1024L * 1024L));
                out.put("availableRamMb", memory.availMem / (1024L * 1024L));
                out.put("freeStorageMb", storage.getAvailableBytes() / (1024L * 1024L));
                out.put("runtimeInstalled", xfce.isFile() && compositor.isFile());
            } catch (Exception e) {
                try { out.put("error", e.getClass().getSimpleName()); } catch (Exception ignored) { }
            }
            return out.toString();
        }

        @JavascriptInterface
        public String launchDesktop() {
            try {
                boolean arm64 = Arrays.asList(Build.SUPPORTED_ABIS).contains("arm64-v8a");
                if (!arm64 || Build.VERSION.SDK_INT < 24) {
                    return result(false, "unsupported", "Este aparelho não atende aos requisitos: é necessário Android 7+ e processador ARM64.");
                }
                File xfce = new File(getFilesDir(), "arch/usr/bin/xfce4-session");
                File compositor = new File(getFilesDir(), "arch/usr/bin/labwc");
                boolean runtimeInstalled = xfce.isFile() && compositor.isFile();
                StatFs storage = new StatFs(getFilesDir().getAbsolutePath());
                long freeBytes = storage.getAvailableBytes();
                if (!runtimeInstalled && freeBytes < 4L * 1024L * 1024L * 1024L) {
                    long freeMb = freeBytes / (1024L * 1024L);
                    return result(false, "storage", "A primeira instalação precisa de pelo menos 4 GB livres. Espaço disponível: " + freeMb + " MB.");
                }
                runOnUiThread(() -> {
                    try {
                        Intent intent = new Intent(MainActivity.this, NativeActivity.class);
                        startActivity(intent);
                    } catch (Exception e) {
                        Toast.makeText(MainActivity.this, "Não foi possível abrir o desktop Linux: " + e.getMessage(), Toast.LENGTH_LONG).show();
                    }
                });
                return result(true, "launching", "Abrindo o desktop Linux local.");
            } catch (Exception e) {
                return result(false, "error", "Falha ao iniciar: " + e.getMessage());
            }
        }

        private String result(boolean ok, String code, String message) {
            JSONObject out = new JSONObject();
            try {
                out.put("ok", ok);
                out.put("code", code);
                out.put("message", message);
            } catch (Exception ignored) { }
            return out.toString();
        }
    }

    @Override
    public void onBackPressed() {
        if (webView != null && webView.canGoBack()) {
            webView.goBack();
        } else {
            super.onBackPressed();
        }
    }

    @Override
    protected void onDestroy() {
        if (webView != null) {
            webView.loadUrl("about:blank");
            webView.stopLoading();
            webView.destroy();
            webView = null;
        }
        super.onDestroy();
    }
}
