package io.github.localdesktop;

import android.app.Activity;
import android.app.Application;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.util.Log;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.webkit.WebResourceRequest;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.PopupWindow;

/**
 * First-run Linux setup screen. The popup is owned by the NativeActivity and
 * explicitly returns to the Flutter launcher when the user taps Back/Return.
 */
public final class SetupWebView {
    private static final String TAG = "NEVOZ-SETUP";
    private static Activity currentActivity;
    private static WebView webView;
    private static PopupWindow popup;
    private static String currentUrl;
    private static Application registeredApplication;
    private static Application.ActivityLifecycleCallbacks lifecycleCallbacks;

    private SetupWebView() {}

    public static void show(final Activity activity, final String url) {
        activity.runOnUiThread(() -> showOnUiThread(activity, url));
    }

    private static void showOnUiThread(final Activity activity, final String url) {
        if (activity == null || activity.isFinishing() || activity.isDestroyed()) return;

        if (currentActivity == activity && webView != null && popup != null) {
            if (!url.equals(currentUrl)) {
                currentUrl = url;
                webView.loadUrl(url);
            }
            if (!popup.isShowing()) attachPopup(activity, popup);
            return;
        }

        dismissCurrent();
        currentActivity = activity;
        currentUrl = url;
        registerLifecycleCleanup(activity);

        webView = new WebView(activity);
        webView.setBackgroundColor(Color.rgb(5, 13, 25));
        webView.setLayerType(View.LAYER_TYPE_HARDWARE, null);

        WebSettings settings = webView.getSettings();
        settings.setJavaScriptEnabled(true);
        settings.setDomStorageEnabled(true);
        settings.setAllowFileAccess(true);
        settings.setAllowContentAccess(false);
        settings.setAllowFileAccessFromFileURLs(true);
        // The bundled setup page uses a local WebSocket at 127.0.0.1 for installer progress.
        settings.setAllowUniversalAccessFromFileURLs(true);

        webView.setWebViewClient(new WebViewClient() {
            @Override
            public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request) {
                return handleNavigation(request.getUrl());
            }

            @Override
            @SuppressWarnings("deprecation")
            public boolean shouldOverrideUrlLoading(WebView view, String url) {
                return handleNavigation(Uri.parse(url));
            }
        });

        webView.setOnKeyListener((view, keyCode, event) -> {
            if (keyCode == KeyEvent.KEYCODE_BACK) {
                if (event.getAction() == KeyEvent.ACTION_UP) returnToLauncher();
                return true;
            }
            return false;
        });

        webView.requestFocus();
        webView.loadUrl(url);

        popup = new PopupWindow(
                webView,
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT);
        popup.setFocusable(true);
        popup.setTouchable(true);
        popup.setOutsideTouchable(false);
        popup.setBackgroundDrawable(new ColorDrawable(Color.rgb(5, 13, 25)));
        popup.setInputMethodMode(PopupWindow.INPUT_METHOD_NEEDED);
        popup.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
        attachPopup(activity, popup);
    }

    private static boolean handleNavigation(Uri uri) {
        if (uri != null && "nevoz".equalsIgnoreCase(uri.getScheme())
                && "return".equalsIgnoreCase(uri.getHost())) {
            returnToLauncher();
            return true;
        }
        return false;
    }

    private static void attachPopup(final Activity activity, final PopupWindow target) {
        final View decor = activity.getWindow().getDecorView();
        decor.post(() -> {
            if (currentActivity != activity || popup != target
                    || activity.isFinishing() || activity.isDestroyed()
                    || target.isShowing()) return;
            try {
                target.showAtLocation(decor, Gravity.CENTER, 0, 0);
            } catch (RuntimeException error) {
                Log.e(TAG, "Could not attach setup progress window", error);
                returnToLauncher();
            }
        });
    }

    private static void returnToLauncher() {
        final Activity activity = currentActivity;
        dismissCurrent();
        if (activity != null && !activity.isFinishing() && !activity.isDestroyed()) {
            activity.finish();
        }
    }

    private static void registerLifecycleCleanup(Activity activity) {
        final Application application = activity.getApplication();
        registeredApplication = application;
        lifecycleCallbacks = new Application.ActivityLifecycleCallbacks() {
            @Override public void onActivityCreated(Activity a, Bundle state) {}
            @Override public void onActivityStarted(Activity a) {}
            @Override public void onActivityResumed(Activity a) {}
            @Override public void onActivityPaused(Activity a) {}
            @Override public void onActivityStopped(Activity a) {}
            @Override public void onActivitySaveInstanceState(Activity a, Bundle state) {}
            @Override
            public void onActivityDestroyed(Activity a) {
                if (a == currentActivity) dismissCurrent();
            }
        };
        application.registerActivityLifecycleCallbacks(lifecycleCallbacks);
    }

    private static void dismissCurrent() {
        PopupWindow oldPopup = popup;
        WebView oldWebView = webView;
        popup = null;
        webView = null;
        currentActivity = null;
        currentUrl = null;

        if (registeredApplication != null && lifecycleCallbacks != null) {
            try {
                registeredApplication.unregisterActivityLifecycleCallbacks(lifecycleCallbacks);
            } catch (RuntimeException ignored) {
                // Activity/application was already shutting down.
            }
        }
        registeredApplication = null;
        lifecycleCallbacks = null;

        if (oldPopup != null) {
            try {
                if (oldPopup.isShowing()) oldPopup.dismiss();
            } catch (RuntimeException ignored) {
                // The Android window may already have been detached.
            }
        }
        if (oldWebView != null) {
            try {
                oldWebView.stopLoading();
                oldWebView.loadUrl("about:blank");
                oldWebView.setWebViewClient(null);
                oldWebView.destroy();
            } catch (RuntimeException ignored) {
                // WebView cleanup is best-effort during Activity destruction.
            }
        }
    }
}
