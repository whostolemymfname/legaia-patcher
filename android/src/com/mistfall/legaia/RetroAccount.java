package com.mistfall.legaia;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.content.DialogInterface;
import android.content.SharedPreferences;
import android.security.keystore.KeyGenParameterSpec;
import android.security.keystore.KeyProperties;
import android.text.InputType;
import android.util.Base64;
import android.view.View;
import android.view.WindowManager;
import android.view.inputmethod.EditorInfo;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.KeyStore;
import java.util.Arrays;
import javax.crypto.Cipher;
import javax.crypto.KeyGenerator;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;

/** Native sign-in and encrypted per-install storage. No login data enters the WebView. */
final class RetroAccount {
    interface Callback { void accept(String user, String password); }

    private static final String PROVIDER = "AndroidKeyStore";
    private static final String ALIAS = "mistfall.retroachievements.v1";
    private static final String CIPHER = "AES/GCM/NoPadding";
    private static final int IV_BYTES = 12;

    /** Show on the activity's UI thread. Cancellation never submits credentials. */
    static void login(Activity activity, final Callback callback) {
        if (activity.isFinishing() || activity.isDestroyed()) return;
        int pad = Math.round(20 * activity.getResources().getDisplayMetrics().density);
        ScrollView scroll = new ScrollView(activity);
        scroll.setImportantForAutofill(View.IMPORTANT_FOR_AUTOFILL_NO_EXCLUDE_DESCENDANTS);
        LinearLayout fields = new LinearLayout(activity);
        fields.setOrientation(LinearLayout.VERTICAL);
        fields.setPadding(pad, pad / 2, pad, pad / 2);
        scroll.addView(fields);
        TextView note = new TextView(activity);
        note.setText("Softcore achievements work only in unpatched games.\n\n" +
                "Signing in sends your credentials to retroachievements.org. Mistfall saves an " +
                "encrypted login token and discards your password. The service receives your token, " +
                "disc identifier, play activity and awards. Game and save files stay on this device.");
        note.setTextSize(14);
        fields.addView(note);
        final EditText name = field(activity, "Username", false);
        final EditText password = field(activity, "Password", true);
        fields.addView(name);
        fields.addView(password);
        final AlertDialog dialog = new AlertDialog.Builder(activity)
                .setTitle("RetroAchievements").setView(scroll)
                .setNegativeButton("Cancel", null).setPositiveButton("Sign in", null).create();
        dialog.getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);
        dialog.getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
        dialog.setOnDismissListener(new DialogInterface.OnDismissListener() {
            @Override public void onDismiss(DialogInterface d) { password.getText().clear(); }
        });
        dialog.show();
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                String user = name.getText().toString().trim();
                if (user.isEmpty()) { name.setError("Enter your username"); name.requestFocus(); return; }
                if (password.length() == 0) {
                    password.setError("Enter your password"); password.requestFocus(); return;
                }
                String secret = password.getText().toString();
                password.getText().clear();
                dialog.dismiss();
                callback.accept(user, secret);
            }
        });
    }

    private static EditText field(Activity activity, String hint, boolean secret) {
        EditText field = new EditText(activity);
        field.setHint(hint);
        field.setSaveEnabled(false);
        field.setSingleLine(true);
        field.setInputType(InputType.TYPE_CLASS_TEXT | (secret ?
                InputType.TYPE_TEXT_VARIATION_PASSWORD : InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS));
        field.setImeOptions(EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING |
                (secret ? EditorInfo.IME_ACTION_DONE : EditorInfo.IME_ACTION_NEXT));
        return field;
    }

    private static SharedPreferences preferences(Context context) {
        return context.getSharedPreferences(ALIAS, Context.MODE_PRIVATE);
    }

    private static KeyStore store() throws GeneralSecurityException, IOException {
        KeyStore store = KeyStore.getInstance(PROVIDER);
        store.load(null);
        return store;
    }

    private static SecretKey key(boolean create) throws GeneralSecurityException, IOException {
        KeyStore store = store();
        if (store.containsAlias(ALIAS)) return (SecretKey)store.getKey(ALIAS, null);
        if (!create) return null;
        KeyGenerator generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, PROVIDER);
        generator.init(new KeyGenParameterSpec.Builder(ALIAS,
                KeyProperties.PURPOSE_ENCRYPT | KeyProperties.PURPOSE_DECRYPT)
                .setKeySize(256).setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE).build());
        return generator.generateKey();
    }

    // Store both fields in one authenticated envelope. Never fall back to plaintext.
    static synchronized boolean save(Context context, String user, String token) {
        if (user == null || token == null || user.isEmpty() || token.isEmpty() ||
                user.length() > 128 || token.length() > 1024 ||
                user.indexOf('\n') >= 0 || token.indexOf('\n') >= 0) return false;
        byte[] plain = (user + "\n" + token).getBytes(StandardCharsets.UTF_8);
        try {
            Cipher cipher = Cipher.getInstance(CIPHER);
            cipher.init(Cipher.ENCRYPT_MODE, key(true));
            byte[] iv = cipher.getIV();
            if (iv.length != IV_BYTES) return false;
            byte[] encrypted = cipher.doFinal(plain);
            byte[] data = Arrays.copyOf(iv, IV_BYTES + encrypted.length);
            System.arraycopy(encrypted, 0, data, IV_BYTES, encrypted.length);
            return preferences(context).edit().putString("session",
                    Base64.encodeToString(data, Base64.NO_WRAP)).commit();
        } catch (GeneralSecurityException | IOException | RuntimeException ignored) {
            return false;
        } finally { Arrays.fill(plain, (byte)0); }
    }

    static synchronized String[] load(Context context) {
        try {
            String encoded = preferences(context).getString("session", null);
            if (encoded == null || encoded.length() > 8192) return null;
            byte[] data = Base64.decode(encoded, Base64.NO_WRAP);
            if (data.length <= IV_BYTES + 16) return null;
            SecretKey key = key(false);
            if (key == null) return null;
            Cipher cipher = Cipher.getInstance(CIPHER);
            cipher.init(Cipher.DECRYPT_MODE, key, new GCMParameterSpec(128, data, 0, IV_BYTES));
            byte[] plain = cipher.doFinal(data, IV_BYTES, data.length - IV_BYTES);
            try {
                String[] parts = new String(plain, StandardCharsets.UTF_8).split("\n", -1);
                return parts.length == 2 && !parts[0].isEmpty() && !parts[1].isEmpty() ? parts : null;
            } finally { Arrays.fill(plain, (byte)0); }
        } catch (GeneralSecurityException | IOException | RuntimeException ignored) {
            return null;
        }
    }

    static synchronized boolean clear(Context context) {
        boolean removed;
        try { removed = preferences(context).edit().remove("session").commit(); }
        catch (RuntimeException ignored) { removed = false; }
        try {
            KeyStore store = store();
            if (store.containsAlias(ALIAS)) store.deleteEntry(ALIAS);
        } catch (GeneralSecurityException | IOException | RuntimeException ignored) {
            return false;
        }
        return removed;
    }
}
