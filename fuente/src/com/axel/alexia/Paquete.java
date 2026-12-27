package com.axel.alexia;

import android.content.ContentProvider;
import android.content.ContentValues;
import android.database.Cursor;
import android.database.MatrixCursor;
import android.net.Uri;
import android.os.ParcelFileDescriptor;
import android.provider.OpenableColumns;

import java.io.File;
import java.io.FileNotFoundException;

/** Le presta al instalador de Android la version nueva ya descargada y revisada. No entrega ningun otro archivo. */
public final class Paquete extends ContentProvider {
    static final Uri LIGA = Uri.parse("content://com.axel.alexia.paquete/Alexia.apk");
    /** Donde la camara del telefono deja la foto para el personaje. Se borra en cuanto se lee. */
    static final Uri FOTO = Uri.parse("content://com.axel.alexia.paquete/foto.jpg");
    static File foto(android.content.Context c) { return new File(c.getCacheDir(), "foto_personaje.jpg"); }
    static File archivo(android.content.Context c) { return new File(c.getCacheDir(), "nueva.apk"); }
    @Override public boolean onCreate() { return true; }
    @Override public String getType(Uri u) { return FOTO.equals(u) ? "image/jpeg" : "application/vnd.android.package-archive"; }
    @Override public ParcelFileDescriptor openFile(Uri u, String modo) throws FileNotFoundException {
        if (FOTO.equals(u)) return ParcelFileDescriptor.open(foto(getContext()), ParcelFileDescriptor.parseMode(modo));
        if (!LIGA.equals(u) || !"r".equals(modo)) throw new FileNotFoundException();
        return ParcelFileDescriptor.open(archivo(getContext()), ParcelFileDescriptor.MODE_READ_ONLY);
    }
    @Override public Cursor query(Uri u, String[] p, String s, String[] a, String o) {
        String[] n = p == null ? new String[]{OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE} : p;
        Object[] v = new Object[n.length];
        for (int i = 0; i < n.length; i++) v[i] = n[i].equals(OpenableColumns.DISPLAY_NAME) ? "Alexia.apk" : n[i].equals(OpenableColumns.SIZE) ? (Object) archivo(getContext()).length() : null;
        MatrixCursor c = new MatrixCursor(n);
        c.addRow(v);
        return c;
    }
    @Override public Uri insert(Uri u, ContentValues v) { return null; }
    @Override public int delete(Uri u, String s, String[] a) { return 0; }
    @Override public int update(Uri u, ContentValues v, String s, String[] a) { return 0; }
}
