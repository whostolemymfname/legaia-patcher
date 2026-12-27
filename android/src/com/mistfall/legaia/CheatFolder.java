package com.mistfall.legaia;

import android.content.ContentResolver;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.database.Cursor;
import android.net.Uri;
import android.provider.DocumentsContract;
import android.provider.DocumentsContract.Document;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;

/** Storage Access Framework access, scoped to a folder the user has picked. */
final class CheatFolder {
    static final int ACCESS = Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_GRANT_WRITE_URI_PERMISSION;
    private final ContentResolver resolver;
    private final SharedPreferences prefs;

    CheatFolder(Context context) {
        resolver = context.getContentResolver();
        prefs = context.getSharedPreferences("cheat-folder", Context.MODE_PRIVATE);
    }

    String label() { return prefs.getString("label", ""); }

    private String documentName(Uri doc, boolean directory) throws IOException {
        try (Cursor c = resolver.query(doc, new String[]{Document.COLUMN_DISPLAY_NAME,
                Document.COLUMN_MIME_TYPE}, null, null, null)) {
            if (c == null || !c.moveToNext() || c.getString(0) == null || c.getString(0).isEmpty()
                    || Document.MIME_TYPE_DIR.equals(c.getString(1)) != directory)
                throw new IOException("Invalid document");
            return c.getString(0);
        }
    }

    private void release(String uri) {
        if (uri != null) {
            try { resolver.releasePersistableUriPermission(Uri.parse(uri), ACCESS); }
            catch (RuntimeException ex) { /* The provider may already have revoked access. */ }
        }
    }

    private void setLink(String uri, String name) throws IOException {
        String previous = prefs.getString("tree", null);
        String oldName = prefs.getString("label", null);
        if (!prefs.edit().putString("tree", uri).putString("label", name).commit()) {
            // Android may update the in-memory map even on a failed disk commit.
            prefs.edit().putString("tree", previous).putString("label", oldName).apply();
            throw new IOException("Cannot store link");
        }
    }

    String link(Uri tree, int flags) throws IOException {
        if (tree == null) return "cancelled";
        if (!"content".equals(tree.getScheme()) || (flags & ACCESS) != ACCESS) return "denied";
        String uri = tree.toString();
        String old = prefs.getString("tree", null);
        String name = documentName(DocumentsContract.buildDocumentUriUsingTree(tree,
                DocumentsContract.getTreeDocumentId(tree)), true);
        resolver.takePersistableUriPermission(tree, ACCESS);
        try {
            setLink(uri, name);
        } catch (IOException ex) {
            if (!uri.equals(old)) release(uri);
            throw ex;
        }
        if (!uri.equals(old)) release(old);
        return "linked";
    }

    String unlink() throws IOException {
        String old = prefs.getString("tree", null);
        setLink(null, null);
        release(old);
        return "unlinked";
    }

    String apply(String text) throws IOException {
        String uri = prefs.getString("tree", null);
        if (uri == null) return "denied";
        return ManagedProfile.update(new Sidecar(Uri.parse(uri)), text);
    }

    private final class Sidecar implements ManagedProfile.Storage {
        private final Uri tree;
        private final String root;
        private final String receipt;
        private Uri file;
        private Uri created;

        Sidecar(Uri tree) {
            this.tree = tree;
            root = DocumentsContract.getTreeDocumentId(tree);
            receipt = "verified:" + tree;
        }

        /** Only read the exact target. Stop on a case collision, ambiguous result or directory. */
        private Uri locate() throws IOException {
            Uri children = DocumentsContract.buildChildDocumentsUriUsingTree(tree, root);
            Uri found = null;
            try (Cursor c = resolver.query(children, new String[]{Document.COLUMN_DOCUMENT_ID,
                    Document.COLUMN_DISPLAY_NAME, Document.COLUMN_MIME_TYPE}, null, null, null)) {
                if (c == null) throw new IOException("Folder unavailable");
                while (c.moveToNext()) {
                    String name = c.getString(1);
                    if (!ManagedProfile.NAME.equalsIgnoreCase(name)) continue;
                    if (!ManagedProfile.NAME.equals(name) || found != null || c.getString(0) == null
                            || Document.MIME_TYPE_DIR.equals(c.getString(2)))
                        throw new IOException("Ambiguous filename");
                    found = DocumentsContract.buildDocumentUriUsingTree(tree, c.getString(0));
                }
            }
            return found;
        }

        @Override public String read() throws IOException {
            Uri target = locate();
            if (file != null && !file.equals(target)) throw new IOException("Target changed");
            if (target == null) return null;
            file = target;
            try (InputStream in = resolver.openInputStream(file)) {
                if (in == null) throw new IOException("Cannot read codes");
                byte[] buffer = new byte[4096];
                ByteArrayOutputStream out = new ByteArrayOutputStream();
                int length;
                while ((length = in.read(buffer)) != -1) {
                    if (out.size() + length > ManagedProfile.LIMIT) throw new IOException("File too large");
                    out.write(buffer, 0, length);
                }
                return out.toString("UTF-8");
            }
        }

        @Override public void write(String text, boolean create) throws IOException {
            if (create) {
                if (locate() != null) throw new IOException("Target appeared");
                created = DocumentsContract.createDocument(resolver,
                        DocumentsContract.buildDocumentUriUsingTree(tree, root),
                        "application/octet-stream", ManagedProfile.NAME);
                if (created == null || !ManagedProfile.NAME.equals(documentName(created, false)))
                    throw new IOException("Provider changed filename");
                file = created;
            }
            if (file == null || !file.equals(locate())) throw new IOException("Target changed");
            try (OutputStream out = resolver.openOutputStream(file, "wt")) {
                if (out == null) throw new IOException("Cannot open codes");
                out.write(text.getBytes(StandardCharsets.UTF_8));
            }
        }

        @Override public void discardCreated() throws IOException {
            if (created != null && !DocumentsContract.deleteDocument(resolver, created))
                throw new IOException("Could not remove incomplete file");
        }

        @Override public String previous() {
            return prefs.getString(receipt, null);
        }

        @Override public void remember(String text) throws IOException {
            String old = previous();
            if (!prefs.edit().putString(receipt, text).commit()) {
                prefs.edit().putString(receipt, old).apply();
                throw new IOException("Could not record previous write");
            }
        }
    }
}
