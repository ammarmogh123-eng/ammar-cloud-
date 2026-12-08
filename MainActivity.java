package com.ammar.cloud;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.DownloadManager;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.net.Uri;
import android.os.Bundle;
import android.os.Environment;
import android.view.View;
import android.view.WindowManager;
import android.webkit.*;
import android.widget.EditText;
import android.widget.ProgressBar;
import android.widget.FrameLayout;
import android.text.InputType;

public class MainActivity extends Activity {
    static final String DEFAULT_URL = "http://192.168.1.100";   // Ammar Cloud server address
    WebView web;
    ProgressBar bar;
    ValueCallback<Uri[]> filePicker;
    View customView;
    WebChromeClient.CustomViewCallback customCb;
    FrameLayout root;
    SharedPreferences prefs;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        prefs = getSharedPreferences("ac", MODE_PRIVATE);
        root = new FrameLayout(this);
        web = new WebView(this);
        bar = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        root.addView(web, new FrameLayout.LayoutParams(-1, -1));
        root.addView(bar, new FrameLayout.LayoutParams(-1, 8));
        setContentView(root);

        WebSettings s = web.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        s.setMediaPlaybackRequiresUserGesture(false);
        s.setAllowFileAccess(false);
        s.setBuiltInZoomControls(false);
        CookieManager.getInstance().setAcceptCookie(true);

        web.setWebViewClient(new WebViewClient() {
            @Override public void onPageFinished(WebView v, String u) { bar.setVisibility(View.GONE); }
            @Override public void onReceivedError(WebView v, WebResourceRequest r, WebResourceError e) {
                if (r.isForMainFrame()) {
                    v.loadData("<html dir='rtl'><body style='font-family:sans-serif;text-align:center;padding:40px'>"
                        + "<h3>تعذر الاتصال بالسيرفر</h3><p>تأكد أن السيرفر شغال وأن الموبايل على نفس الشبكة.</p>"
                        + "<p><a href='" + serverUrl() + "'>إعادة المحاولة</a></p></body></html>", "text/html", "UTF-8");
                }
            }
        });
        web.setWebChromeClient(new WebChromeClient() {
            @Override public void onProgressChanged(WebView v, int p) { bar.setVisibility(p < 100 ? View.VISIBLE : View.GONE); bar.setProgress(p); }
            @Override public boolean onShowFileChooser(WebView v, ValueCallback<Uri[]> cb, FileChooserParams p) {
                if (filePicker != null) filePicker.onReceiveValue(null);
                filePicker = cb;
                try { startActivityForResult(p.createIntent(), 1); } catch (Exception e) { filePicker = null; return false; }
                return true;
            }
            @Override public void onShowCustomView(View v, CustomViewCallback cb) {   // fullscreen video
                customView = v; customCb = cb;
                root.addView(v, new FrameLayout.LayoutParams(-1, -1));
                web.setVisibility(View.GONE);
                getWindow().addFlags(WindowManager.LayoutParams.FLAG_FULLSCREEN);
            }
            @Override public void onHideCustomView() {
                if (customView == null) return;
                root.removeView(customView); customView = null; customCb.onCustomViewHidden();
                web.setVisibility(View.VISIBLE);
                getWindow().clearFlags(WindowManager.LayoutParams.FLAG_FULLSCREEN);
            }
        });
        web.setDownloadListener((url, ua, cd, mime, len) -> {
            DownloadManager.Request r = new DownloadManager.Request(Uri.parse(url));
            r.addRequestHeader("Cookie", CookieManager.getInstance().getCookie(url));
            r.addRequestHeader("User-Agent", ua);
            String name = URLUtil.guessFileName(url, cd, mime);
            r.setTitle(name);
            r.setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED);
            r.setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, name);
            ((DownloadManager) getSystemService(Context.DOWNLOAD_SERVICE)).enqueue(r);
        });

        if (b != null) web.restoreState(b); else web.loadUrl(serverUrl());
    }

    String serverUrl() { return prefs.getString("url", DEFAULT_URL); }

    @Override public boolean onCreateOptionsMenu(android.view.Menu m) { return false; }

    @Override protected void onActivityResult(int req, int res, Intent d) {
        if (req == 1 && filePicker != null) {
            filePicker.onReceiveValue(WebChromeClient.FileChooserParams.parseResult(res, d));
            filePicker = null;
        }
    }

    @Override protected void onSaveInstanceState(Bundle o) { super.onSaveInstanceState(o); web.saveState(o); }

    @Override public void onBackPressed() {
        if (customView != null) { web.getWebChromeClient().onHideCustomView(); }
        else if (web.canGoBack()) web.goBack();
        else super.onBackPressed();
    }

    // Long-press the progress area is not needed; change server address via the menu key / volume-up long press
    @Override public boolean onKeyLongPress(int k, android.view.KeyEvent e) {
        if (k == android.view.KeyEvent.KEYCODE_VOLUME_UP) { askUrl(); return true; }
        return super.onKeyLongPress(k, e);
    }
    @Override public boolean onKeyDown(int k, android.view.KeyEvent e) {
        if (k == android.view.KeyEvent.KEYCODE_VOLUME_UP) { e.startTracking(); return true; }
        return super.onKeyDown(k, e);
    }

    void askUrl() {
        EditText t = new EditText(this);
        t.setInputType(InputType.TYPE_TEXT_VARIATION_URI);
        t.setText(serverUrl());
        new AlertDialog.Builder(this).setTitle("عنوان السيرفر").setView(t)
            .setPositiveButton("حفظ", (d, w) -> {
                String u = t.getText().toString().trim();
                if (!u.startsWith("http")) u = "http://" + u;
                prefs.edit().putString("url", u).apply();
                web.loadUrl(u);
            }).setNegativeButton("إلغاء", null).show();
    }
}
