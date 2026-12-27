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
import java.util.concurrent.Executor;
import java.util.concurrent.Executors;

/** Single offline screen. Only the bundled editor gets access to the Android bridge. */
public final class MainActivity extends Activity {
    private static final int OPEN = 10, SAVE = 11, TREE = 12, CARD = 13;
    private PartyCard card;
    private boolean liveBusy;
    private static final Executor LIVE_WORKER = Executors.newSingleThreadExecutor();
    private Uri candidate;
    private boolean readingCard;
    private static final Executor CARD_WORKER = Executors.newSingleThreadExecutor();
    private static final Executor FOLDER_WORKER = Executors.newSingleThreadExecutor();
    private CheatFolder folder;
    private boolean folderBusy;
    private WebView editor;
    private ValueCallback<Uri[]> selection;
    private String pending;

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        folder = new CheatFolder(this);
        card = new PartyCard(this);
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

    private interface FolderWork { String run() throws IOException; }

    // Serialize across Activity recreation. Queries, writes and verification stay off the UI thread.
    private void submit(final FolderWork work) {
        folderBusy = true;
        FOLDER_WORKER.execute(new Runnable() {
            @Override public void run() {
                String status;
                try {
                    status = work.run();
                } catch (SecurityException ex) {
                    status = "denied";
                } catch (IOException | RuntimeException ex) {
                    status = "failed";
                }
                final String result = status;
                runOnUiThread(new Runnable() {
                    @Override public void run() { syncResult(result); }
                });
            }
        });
    }

    private void syncResult(String status) {
        folderBusy = false;
        // Only fixed internal status tokens enter JavaScript. Names come through linkedFolder().
        if (editor != null) editor.evaluateJavascript("window.mistfallSync('" + status + "')", null);
    }

    // Bridge calls originate on the WebView worker. All UI state belongs to the main thread.
    private void cardResult(String value) {
        readingCard = false;
        // Only a fixed status or unwrapped standard Base64. Never a filename, URI or exception.
        if (editor != null) editor.evaluateJavascript("window.mistfallCard('" + value + "')", null);
    }

    private void readCard(final Uri uri) {
        readingCard = true;
        CARD_WORKER.execute(new Runnable() {
            @Override public void run() {
                String value;
                try {
                    value = card.read(uri);
                } catch (IOException | RuntimeException ex) {
                    value = "failed";
                }
                final String result = value;
                runOnUiThread(new Runnable() {
                    @Override public void run() { cardResult(result); }
                });
            }
        });
    }

    public final class Documents {
        @JavascriptInterface public void pollParty() {
            runOnUiThread(new Runnable() {
                @Override public void run() {
                    if (editor == null || liveBusy) return;
                    liveBusy = true;
                    LIVE_WORKER.execute(new Runnable() {
                        @Override public void run() {
                            final String result = LiveParty.poll();
                            runOnUiThread(new Runnable() {
                                @Override public void run() {
                                    liveBusy = false;
                                    if (editor != null) editor.evaluateJavascript(
                                            "window.mistfallLive(" + org.json.JSONObject.quote(result) + ")", null);
                                }
                            });
                        }
                    });
                }
            });
        }

        @JavascriptInterface public boolean hasCard() { return card.current() != null; }

        @JavascriptInterface public void partyCard(final String action) {
            runOnUiThread(new Runnable() {
                @Override public void run() {
                    if (editor == null || readingCard) return;
                    if ("choose".equals(action)) {
                        readingCard = true;
                        candidate = null;
                        try {
                            startActivityForResult(new Intent(Intent.ACTION_OPEN_DOCUMENT)
                                    .addCategory(Intent.CATEGORY_OPENABLE).setType("*/*")
                                    .addFlags(PartyCard.READ | Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION), CARD);
                        } catch (RuntimeException ex) {
                            cardResult("failed");
                        }
                    } else if ("remember".equals(action) && candidate != null) {
                        boolean saved = card.remember(candidate);
                        candidate = null;
                        cardResult(saved ? "remembered" : "temporary");
                    } else if ("refresh".equals(action)) {
                        readCard(card.current());
                    } else if ("clear".equals(action)) {
                        candidate = null;
                        card.clear();
                        cardResult("cleared");
                    } else {
                        cardResult("failed");
                    }
                }
            });
        }

        @JavascriptInterface public String linkedFolder() { return folder.label(); }

        @JavascriptInterface public void linkBeta() {
            runOnUiThread(new Runnable() {
                @Override public void run() {
                    if (editor == null || folderBusy) return;
                    folderBusy = true;
                    try {
                        startActivityForResult(new Intent(Intent.ACTION_OPEN_DOCUMENT_TREE)
                                .addFlags(CheatFolder.ACCESS | Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION
                                        | Intent.FLAG_GRANT_PREFIX_URI_PERMISSION), TREE);
                    } catch (RuntimeException ex) {
                        syncResult("denied");
                    }
                }
            });
        }

        @JavascriptInterface public void applyBeta(final String text) {
            runOnUiThread(new Runnable() {
                @Override public void run() {
                    if (editor == null || folderBusy) return;
                    submit(new FolderWork() {
                        @Override public String run() throws IOException { return folder.apply(text); }
                    });
                }
            });
        }

        @JavascriptInterface public void unlinkBeta() {
            runOnUiThread(new Runnable() {
                @Override public void run() {
                    if (editor == null || folderBusy) return;
                    submit(new FolderWork() {
                        @Override public String run() throws IOException { return folder.unlink(); }
                    });
                }
            });
        }

        @JavascriptInterface public void launchDuckStation() {
            runOnUiThread(new Runnable() {
                @Override public void run() {
                    if (editor == null || folderBusy) return;
                    try {
                        Intent launch = getPackageManager().getLaunchIntentForPackage("com.github.stenzek.duckstation");
                        if (launch == null) {
                            notice("Couldn't find DuckStation. Open it from your apps.");
                            return;
                        }
                        startActivity(launch);
                    } catch (RuntimeException ex) {
                        notice("Couldn't launch DuckStation. Open it from your apps.");
                    }
                }
            });
        }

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
            boolean options = name != null && name.matches("[A-Za-z0-9][A-Za-z0-9 _.,()\\[\\]!-]{0,119}\\.opt");
            if (name == null || (!options && !name.matches("Mistfall-[A-Za-z0-9.-]{1,96}\\.(cht|txt|json)"))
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
        if (request == CARD) {
            if (!valid) {
                cardResult(result == RESULT_OK ? "failed" : "cancelled");
                return;
            }
            candidate = url;
            readCard(url);
        } else if (request == TREE) {
            if (!valid) {
                syncResult(result == RESULT_OK ? "denied" : "cancelled");
                return;
            }
            final int flags = data.getFlags();
            submit(new FolderWork() {
                @Override public String run() throws IOException { return folder.link(url, flags); }
            });
        } else if (request == OPEN && selection != null) {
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
