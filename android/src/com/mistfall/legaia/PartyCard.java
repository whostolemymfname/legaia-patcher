package com.mistfall.legaia;

import android.content.ContentResolver;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.net.Uri;
import android.util.Base64;
import java.io.IOException;
import java.io.InputStream;

/** One document, read only. Never request a folder or accept a path from JavaScript. */
final class PartyCard {
    static final int READ = Intent.FLAG_GRANT_READ_URI_PERMISSION;
    private final ContentResolver resolver;
    private final SharedPreferences prefs;
    private volatile Uri temporary;

    PartyCard(Context context) {
        resolver = context.getContentResolver();
        prefs = context.getSharedPreferences("party-card", Context.MODE_PRIVATE);
    }

    Uri current() {
        String saved = prefs.getString("document", null);
        return temporary != null ? temporary : saved == null ? null : Uri.parse(saved);
    }

    // Called only after the bundled reader recognizes a valid USA save.
    boolean remember(Uri selected) {
        Uri old = current();
        try {
            resolver.takePersistableUriPermission(selected, READ);
        } catch (RuntimeException ex) {
            clear();
            temporary = selected;
            return false;
        }
        temporary = null;
        prefs.edit().putString("document", selected.toString()).apply();
        if (!selected.equals(old)) release(old);
        return true;
    }

    private void release(Uri uri) {
        if (uri == null) return;
        try { resolver.releasePersistableUriPermission(uri, READ); }
        catch (RuntimeException ex) { /* Temporary or previously revoked. */ }
    }

    void clear() {
        Uri old = current();
        prefs.edit().remove("document").apply();
        temporary = null;
        release(old);
    }

    String read(Uri source) throws IOException {
        if (source == null || !"content".equals(source.getScheme())) throw new IOException();
        try (InputStream input = resolver.openInputStream(source)) {
            if (input == null) throw new IOException();
            byte[] card = new byte[128 * 1024];
            int used = 0;
            while (used < card.length) {
                int size = input.read(card, used, card.length - used);
                if (size <= 0) return "size";
                used += size;
            }
            if (input.read() != -1) return "size";
            return Base64.encodeToString(card, Base64.NO_WRAP);
        }
    }
}
