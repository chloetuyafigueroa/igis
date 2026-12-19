package com.ileco1.igis;

import android.annotation.SuppressLint;
import android.content.Context;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.os.Build;
import android.view.View;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebResourceRequest;
import android.webkit.WebResourceError;
import android.webkit.WebResourceResponse;
import android.util.Log;
import android.view.autofill.AutofillManager;

import com.getcapacitor.BridgeActivity;
import com.getcapacitor.BridgeWebViewClient;
import com.getcapacitor.CapConfig;

public class MainActivity extends BridgeActivity {
    public static Context cnt;
    private boolean usingCache = false;
    private boolean pageFailed = false;

    @SuppressLint("SetJavaScriptEnabled")
    @Override
    public void onCreate(Bundle savedInstanceState) {
        cnt=this;
        registerPlugin(AutofillPlugin.class);
        registerPlugin(NativeBridgePlugin.class);
//test
// Retrieve user preferences
        SharedPreferences prefs = getSharedPreferences(
                "iGIS_Settings",
                Context.MODE_PRIVATE
        );

        String serverUrl = prefs.getString(
                "serverUrl",
                "http://172.21.102.53:8080/Omms/iGIS"
        );

        String mode = prefs.getString("mode", "online");

        Log.d("CONFIG", "Preferred server: " + serverUrl);
        Log.d("CONFIG", "Mode: " + mode);

// Create dynamic Capacitor configuration
        CapConfig.Builder configBuilder =
                new CapConfig.Builder(this);

        configBuilder.setAllowMixedContent(true);
        configBuilder.setWebContentsDebuggingEnabled(true);

        //if (!"offline".equals(mode)) {
            configBuilder.setServerUrl(serverUrl);
       // }

// Apply configuration before bridge initialization
        this.config = configBuilder.create();

        super.onCreate(savedInstanceState);

        WebView webView = getBridge().getWebView();

        WebSettings settings = webView.getSettings();

        settings.setJavaScriptEnabled(true);
        settings.setDomStorageEnabled(true);
        settings.setDatabaseEnabled(true);

        // Initially attempt normal server loading
        settings.setCacheMode(WebSettings.LOAD_DEFAULT);

        // Preserve Capacitor bridge functionality
        webView.setWebViewClient(
                new BridgeWebViewClient(getBridge()) {

                    @Override
                    public void onPageStarted(
                            WebView view,
                            String url,
                            android.graphics.Bitmap favicon) {

                        pageFailed = false;

                        Log.d("SERVER", "Loading: " + url);

                        super.onPageStarted(view, url, favicon);
                    }

                    @Override
                    public void onPageFinished(WebView view, String url) {

                        super.onPageFinished(view, url);

                        if (pageFailed) {

                            Log.e("CACHE", "Page loading failed");

                            return;
                        }

                        if (usingCache) {

                            verifyCachedPage(view);

                        } else {

                            Log.d("SERVER", "Page finished loading: " + url);
                        }
                    }

                    @Override
                    public void onReceivedError(
                            WebView view,
                            WebResourceRequest request,
                            WebResourceError error) {

                        if (request.isForMainFrame()) {

                            pageFailed = true;

                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                                Log.e("SERVER",
                                        "Server loading failed: " +
                                                error.getDescription());
                            }

                            loadCachedPage(
                                    view,
                                    request.getUrl().toString()
                            );

                        } else {

                            super.onReceivedError(
                                    view, request, error
                            );
                        }
                    }

                    @Override
                    public void onReceivedHttpError(
                            WebView view,
                            WebResourceRequest request,
                            WebResourceResponse errorResponse) {

                        int status = errorResponse.getStatusCode();

                        if (request.isForMainFrame() &&
                                status >= 500) {

                            pageFailed = true;

                            Log.e("SERVER",
                                    "HTTP Error: " + status);

                            loadCachedPage(
                                    view,
                                    request.getUrl().toString()
                            );

                        } else {

                            super.onReceivedHttpError(
                                    view, request, errorResponse
                            );
                        }
                    }
                }
        );

        // Autofill configuration
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {

            webView.setImportantForAutofill(
                    View.IMPORTANT_FOR_AUTOFILL_YES
            );

            AutofillManager manager =
                    getSystemService(AutofillManager.class);

            if (manager != null) {

                Log.d("AUTOFILL",
                        "Supported: " +
                                manager.isAutofillSupported());

                Log.d("AUTOFILL",
                        "Enabled: " +
                                manager.isEnabled());
            }
        }
    }
    private void verifyCachedPage(WebView view) {

        String js =
                "(function() {" +
                        "    return document.readyState === 'complete'" +
                        "        && document.getElementById('map') !== null" +
                        "        && typeof angular !== 'undefined'" +
                        "        && typeof L !== 'undefined';" +
                        "})();";

        view.evaluateJavascript(js, result -> {

            if ("true".equals(result)) {

                Log.d("CACHE",
                        "SUCCESS: Cached iGIS loaded successfully");

            } else {

                Log.e("CACHE",
                        "FAILED: Cached iGIS incomplete");

            }
        });
    }
    private void loadCachedPage(WebView view, String url) {

        // Prevent infinite reload loop
        if (usingCache) {

            Log.e("CACHE",
                    "Cached page unavailable");

            return;
        }

        usingCache = true;

        view.stopLoading();

        view.getSettings().setCacheMode(
                WebSettings.LOAD_CACHE_ONLY
        );

        Log.d("CACHE",
                "Attempting to load cached HTML: " + url);

        view.post(() -> view.loadUrl(url));
    }
}