package br.icemania.app;
import android.content.*;
import android.database.*;
import android.net.Uri;
import android.os.ParcelFileDescriptor;
import java.io.*;
/** Entrega o arquivo de dados para o WhatsApp. So serve o que estiver em cache/mandar. */
public class Arquivo extends ContentProvider {
  static File pasta(Context c) { File d = new File(c.getCacheDir(), "mandar"); d.mkdirs(); return d; }
  static Uri uri(Context c, String n) { return Uri.parse("content://br.icemania.app.arquivo/" + n); }
  File f(Uri u) throws FileNotFoundException { String n = u.getLastPathSegment(); if (n == null || !n.matches("icemania-[a-z0-9-]+\\.(json|jpg|pdf)")) throw new FileNotFoundException(); return new File(pasta(getContext()), n); }
  @Override public boolean onCreate() { return true; }
  @Override public ParcelFileDescriptor openFile(Uri u, String m) throws FileNotFoundException { return ParcelFileDescriptor.open(f(u), ParcelFileDescriptor.MODE_READ_ONLY); }
  @Override public String getType(Uri u) { return u.toString().endsWith(".pdf") ? "application/pdf" : u.toString().endsWith(".jpg") ? "image/jpeg" : "application/json"; }
  @Override public Cursor query(Uri u, String[] p, String s, String[] a, String o) {
    if (p == null) p = new String[]{"_display_name", "_size"};
    MatrixCursor c = new MatrixCursor(p); Object[] l = new Object[p.length];
    try { File f = f(u); for (int i = 0; i < p.length; i++) l[i] = p[i].equals("_display_name") ? f.getName() : p[i].equals("_size") ? (Object) f.length() : null; c.addRow(l); } catch (FileNotFoundException e) { }
    return c;
  }
  @Override public Uri insert(Uri u, ContentValues v) { return null; }
  @Override public int delete(Uri u, String s, String[] a) { return 0; }
  @Override public int update(Uri u, ContentValues v, String s, String[] a) { return 0; }
}
