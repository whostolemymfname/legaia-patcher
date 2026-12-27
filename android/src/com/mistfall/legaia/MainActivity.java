package com.mistfall.legaia;

import android.app.Activity;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.webkit.JavascriptInterface;
import android.webkit.ValueCallback;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceRequest;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.Toast;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;

/** Single offline screen. Only the bundled editor gets access to the Android bridge. */
public final class MainActivity extends Activity {
    private static final int OPEN = 10, SAVE = 11;
    private WebView editor;
    private ValueCallback<Uri[]> selection;
    private String pending;

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        editor = new WebView(this);
        editor.setBackgroundColor(0xff09131d);
        setContentView(editor);
        WebSettings settings = editor.getSettings();
        settings.setJavaScriptEnabled(true);
        settings.setDomStorageEnabled(true);
        settings.setAllowFileAccess(false);
        settings.setAllowContentAccess(false);
        settings.setBlockNetworkLoads(true);
        editor.setWebViewClient(new WebViewClient() {
            @Override public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request) {
                // Never navigate the privileged page, even when an opener requests a new window.
                return true;
            }
        });
        editor.setWebChromeClient(new WebChromeClient() {
            @Override public boolean onShowFileChooser(WebView view, ValueCallback<Uri[]> callback,
                                                       FileChooserParams params) {
                if (selection != null) {
                    callback.onReceiveValue(null);
                    return true;
                }
                selection = callback;
                try {
                    // Some providers classify .cht as binary and others as text.
                    startActivityForResult(new Intent(Intent.ACTION_OPEN_DOCUMENT)
                            .addCategory(Intent.CATEGORY_OPENABLE).setType("*/*"), OPEN);
                } catch (RuntimeException ex) {
                    selection = null;
                    callback.onReceiveValue(null);
                    notice("Android couldn't open the file picker.");
                }
                return true;
            }
        });
        editor.addJavascriptInterface(new Documents(), "MistfallAndroid");
        try (InputStream in = getAssets().open("Mistfall-Thor.html")) {
            ByteArrayOutputStream bytes = new ByteArrayOutputStream();
            byte[] buffer = new byte[8192];
            int count;
            while ((count = in.read(buffer)) != -1) bytes.write(buffer, 0, count);
            editor.loadDataWithBaseURL("https://appassets.androidplatform.net/",
                    bytes.toString("UTF-8"), "text/html", "UTF-8", null);
        } catch (IOException ex) {
            notice("Could not load Mistfall. Reinstall the APK.");
            finish();
        }
    }

    private void notice(String message) {
        Toast.makeText(this, message, Toast.LENGTH_LONG).show();
    }

    // Bridge calls originate on the WebView worker. All UI state belongs to the main thread.
    public final class Documents {
        @JavascriptInterface public void openLink(String link) {
            if (link == null || link.length() > 1024) return;
            final Uri url = Uri.parse(link);
            if (!"https".equals(url.getScheme()) || !("github.com".equals(url.getAuthority())
                    || "www.reddit.com".equals(url.getAuthority()))) return;
            runOnUiThread(new Runnable() {
                @Override public void run() {
                    if (editor == null) return;
                    try {
                        startActivity(new Intent(Intent.ACTION_VIEW, url));
                    } catch (RuntimeException ex) {
                        notice("Open this link in a browser on your device.");
                    }
                }
            });
        }

        @JavascriptInterface public void save(final String name, final String text) {
            if (name == null || !name.matches("Mistfall-[A-Za-z0-9.-]{1,96}\\.(cht|txt|json)")
                    || text == null || text.length() > 10000000) return;
            runOnUiThread(new Runnable() {
                @Override public void run() {
                    if (editor == null || pending != null) return;
                    pending = text;
                    String mime = name.endsWith(".json") ? "application/json"
                            : name.endsWith(".txt") ? "text/plain" : "application/octet-stream";
                    try {
                        startActivityForResult(new Intent(Intent.ACTION_CREATE_DOCUMENT)
                                .addCategory(Intent.CATEGORY_OPENABLE).setType(mime)
                                .putExtra(Intent.EXTRA_TITLE, name), SAVE);
                    } catch (RuntimeException ex) {
                        saved("failed");
                    }
                }
            });
        }

        @JavascriptInterface public void copy(final String text) {
            if (text == null || text.length() > 200000) return;
            runOnUiThread(new Runnable() {
                @Override public void run() {
                    if (editor == null) return;
                    try {
                        ClipboardManager clipboard = (ClipboardManager) getSystemService(CLIPBOARD_SERVICE);
                        clipboard.setPrimaryClip(ClipData.newPlainText("Mistfall", text));
                        savedCopy(true);
                    } catch (RuntimeException ex) {
                        savedCopy(false);
                    }
                }
            });
        }
    }

    private void savedCopy(boolean ok) {
        editor.evaluateJavascript("window.mistfallCopied(" + ok + ")", null);
    }

    private void saved(String result) {
        pending = null;
        if (editor != null) editor.evaluateJavascript("window.mistfallSaved('" + result + "')", null);
    }

    @Override protected void onActivityResult(int request, int result, Intent data) {
        super.onActivityResult(request, result, data);
        final Uri url = result == RESULT_OK && data != null ? data.getData() : null;
        boolean valid = url != null && "content".equals(url.getScheme());
        if (request == OPEN && selection != null) {
            ValueCallback<Uri[]> callback = selection;
            selection = null;
            callback.onReceiveValue(valid ? new Uri[]{url} : null);
        } else if (request == SAVE) {
            if (pending == null) {
                notice("Save interrupted. Please export again.");
                return;
            }
            if (!valid) {
                saved(result == RESULT_OK ? "failed" : "cancelled");
                return;
            }
            final String text = pending;
            new Thread(new Runnable() {
                @Override public void run() {
                    try (OutputStream stream = getContentResolver().openOutputStream(url, "wt")) {
                        if (stream == null) throw new IOException("No output stream");
                        stream.write(text.getBytes(StandardCharsets.UTF_8));
                    } catch (IOException | RuntimeException ex) {
                        runOnUiThread(new Runnable() {
                            @Override public void run() { saved("failed"); }
                        });
                        return;
                    }
                    runOnUiThread(new Runnable() {
                        @Override public void run() { saved("saved"); }
                    });
                }
            }, "Mistfall export").start();
        }
    }

    @Override public void onBackPressed() {
        editor.evaluateJavascript("Boolean(window.mistfallBack && window.mistfallBack())",
                new ValueCallback<String>() {
                    @Override public void onReceiveValue(String consumed) {
                        if (editor != null && !"true".equals(consumed)) finish();
                    }
                });
    }

    @Override protected void onDestroy() {
        if (selection != null) selection.onReceiveValue(null);
        selection = null;
        editor.removeJavascriptInterface("MistfallAndroid");
        editor.destroy();
        editor = null;
        super.onDestroy();
    }
}
