package br.icemania.app;
import android.app.Activity;
import android.content.*;
import android.net.Uri;
import android.os.Bundle;
import android.webkit.*;
import java.io.*;
import java.util.*;
public class Main extends Activity {
  static final String BASE = "https://appassets.androidplatform.net/";
  static String NOVIDADES = "https://raw.githubusercontent.com/CarolinaMeira/icemania/main/app/";
  WebView w; Atualizador at; volatile byte[] pagina; long ultima; volatile boolean buscando; volatile String recebido; volatile int mostrando; int embutida;
  ValueCallback<Uri[]> escolha;
  WebResourceResponse vazio() { return new WebResourceResponse("text/plain", "utf-8", 404, "Not Found", new HashMap<String,String>(), new ByteArrayInputStream(new byte[0])); }
  @Override protected void onCreate(Bundle b) {
    super.onCreate(b);
    int v = 0; try { v = getPackageManager().getPackageInfo(getPackageName(), 0).versionCode; } catch (Exception e) { }
    embutida = v; at = new Atualizador(new File(getFilesDir(), "site"), NOVIDADES, v);
    w = new WebView(this); w.setBackgroundColor(0xffbd1022);
    WebSettings s = w.getSettings(); s.setJavaScriptEnabled(true); s.setDomStorageEnabled(true); s.setAllowFileAccess(false); s.setTextZoom(100);
    w.addJavascriptInterface(new Ponte(), "Celular");
    w.setWebViewClient(new WebViewClient() {
      @Override public WebResourceResponse shouldInterceptRequest(WebView v, WebResourceRequest r) {
        String u = r.getUrl().toString();
        if (u.startsWith("blob:") || u.startsWith("data:")) return null;
        if (!u.equals(BASE + "index.html")) return vazio(); // a pagina nao fala com a internet
        try { byte[] n = pagina; return new WebResourceResponse("text/html", "utf-8", n != null ? new ByteArrayInputStream(n) : getAssets().open("index.html")); }
        catch (IOException e) { return vazio(); }
      }
      @Override public boolean shouldOverrideUrlLoading(WebView v, String u) { return !u.startsWith(BASE); }
    });
    w.setWebChromeClient(new WebChromeClient() {
      @Override public boolean onShowFileChooser(WebView v, ValueCallback<Uri[]> c, FileChooserParams p) {
        if (escolha != null) escolha.onReceiveValue(null);
        escolha = c;
        Intent i = new Intent(Intent.ACTION_GET_CONTENT); i.addCategory(Intent.CATEGORY_OPENABLE); i.setType(Arrays.toString(p.getAcceptTypes()).contains("image") ? "image/*" : "*/*");
        try { startActivityForResult(i, 1); } catch (ActivityNotFoundException e) { escolha = null; return false; }
        return true;
      }
    });
    setContentView(w);
    if (b == null) abrirArquivo(getIntent());
    abrir();
  }
  void abrir() {
    pagina = null; mostrando = embutida;
    try { File f = at.escolher(); if (f != null) { pagina = Atualizador.ler(new FileInputStream(f)); mostrando = at.baixada(); } } catch (IOException e) { }
    w.loadUrl(BASE + "index.html");
  }
  /** Arquivo aberto ou compartilhado pelo WhatsApp. A pagina confere e pede confirmacao. */
  void abrirArquivo(Intent i) {
    if (i == null) return;
    if (Intent.ACTION_VIEW.equals(i.getAction()) && i.getData() != null && "icemania".equals(i.getData().getScheme())) {
      String d = i.getData().getLastPathSegment(); recebido = "pedido:" + (d != null && d.length() < 9000 ? d : "");
      w.evaluateJavascript("window.arquivoRecebido&&window.arquivoRecebido()", null); return;
    }
    final Uri u = Intent.ACTION_VIEW.equals(i.getAction()) ? i.getData() : Intent.ACTION_SEND.equals(i.getAction()) ? (Uri) i.getParcelableExtra(Intent.EXTRA_STREAM) : null;
    if (u == null || !"content".equals(u.getScheme()) || "br.icemania.app.arquivo".equals(u.getAuthority())) return;
    new Thread() { public void run() {
      try { recebido = new String(Atualizador.ler(getContentResolver().openInputStream(u)), "UTF-8"); } catch (Exception e) { recebido = "x"; }
      runOnUiThread(new Runnable() { public void run() { w.evaluateJavascript("window.arquivoRecebido&&window.arquivoRecebido()", null); } });
    } }.start();
  }
  @Override protected void onNewIntent(Intent i) { super.onNewIntent(i); abrirArquivo(i); }
  /** Avisa a pagina sempre que ha uma versao baixada mais nova do que a que esta na tela. */
  void avisarNova() { if (at.baixada() > mostrando) runOnUiThread(new Runnable() { public void run() { w.evaluateJavascript("window.novaVersao&&window.novaVersao()", null); } }); }
  void responder(final int r) { runOnUiThread(new Runnable() { public void run() { w.evaluateJavascript("window.resultadoAtualizacao&&window.resultadoAtualizacao(" + r + ")", null); } }); }
  void procurar(final boolean agora) {
    if (buscando) return;
    if (!agora && System.currentTimeMillis() - ultima < 60000) { avisarNova(); return; }
    buscando = true;
    new Thread() { public void run() {
      try { at.buscar(); ultima = System.currentTimeMillis(); if (agora) responder(at.baixada() > mostrando ? 1 : 0); else avisarNova();
      } catch (Exception e) { if (agora) responder(-1); else avisarNova(); }
      buscando = false;
    } }.start();
  }
  @Override protected void onActivityResult(int q, int r, Intent d) {
    super.onActivityResult(q, r, d);
    if (q == 1 && escolha != null) { escolha.onReceiveValue(r == RESULT_OK && d != null && d.getData() != null ? new Uri[]{d.getData()} : null); escolha = null; }
  }
  @Override public void onBackPressed() {
    w.evaluateJavascript("!!(window.voltar&&window.voltar())", new ValueCallback<String>() { public void onReceiveValue(String s) { if (!"true".equals(s)) moveTaskToBack(true); } });
  }
  @Override protected void onResume() { super.onResume(); w.onResume(); permissao(); procurar(false); }
  @Override protected void onPause() { super.onPause(); w.onPause(); }
  void mandar(final Intent i) { runOnUiThread(new Runnable() { public void run() { try { startActivity(Intent.createChooser(i, "Mandar")); } catch (ActivityNotFoundException e) { } } }); }
  File copia() { File d = new File(getFilesDir(), "copia"); d.mkdirs(); return new File(d, "dados.json"); }
  @Override public void onRequestPermissionsResult(int q, String[] p, int[] r) { super.onRequestPermissionsResult(q, p, r); permissao(); }
  void permissao() { w.evaluateJavascript("window.permissaoAvisos&&window.permissaoAvisos()", null); }
  class Ponte {
    @JavascriptInterface public void avisos(String j) { Avisos.guardar(Main.this, j); }
    @JavascriptInterface public boolean podeAvisar() { return Avisos.pode(Main.this); }
    @JavascriptInterface public void testarAviso() { Avisos.mostrar(Main.this, 3, "Hoje: Limpar a máquina", "Este é só um teste. É assim que o aviso aparece."); }
    @JavascriptInterface public void pedirAvisos() { runOnUiThread(new Runnable() { public void run() { if (android.os.Build.VERSION.SDK_INT >= 33) requestPermissions(new String[]{"android.permission.POST_NOTIFICATIONS"}, 2); else permissao(); } }); }
    @JavascriptInterface public void abrirAjustes() { runOnUiThread(new Runnable() { public void run() {
      Intent i = android.os.Build.VERSION.SDK_INT >= 26 ? new Intent("android.settings.APP_NOTIFICATION_SETTINGS").putExtra("android.provider.extra.APP_PACKAGE", getPackageName())
        : new Intent("android.settings.APPLICATION_DETAILS_SETTINGS", Uri.parse("package:" + getPackageName()));
      try { startActivity(i); } catch (ActivityNotFoundException e) { } } }); }
    @JavascriptInterface public boolean copiaGravar(String t) { try { Atualizador.gravar(copia(), t.getBytes("UTF-8")); return true; } catch (Exception e) { return false; } }
    @JavascriptInterface public String copiaLer() { try { return new String(Atualizador.ler(new FileInputStream(copia())), "UTF-8"); } catch (Exception e) { return ""; } }
    @JavascriptInterface public void mandarTexto(String t) { mandar(new Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, t)); }
    @JavascriptInterface public boolean mandarArquivo(String n, String t) {
      if (!n.matches("icemania-[a-z0-9-]+\\.json")) return false;
      try { Atualizador.gravar(new File(Arquivo.pasta(Main.this), n), t.getBytes("UTF-8")); } catch (Exception e) { return false; }
      Uri u = Arquivo.uri(Main.this, n); Intent i = new Intent(Intent.ACTION_SEND).setType("application/json").putExtra(Intent.EXTRA_STREAM, u).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
      i.setClipData(ClipData.newRawUri("", u)); mandar(i); return true;
    }
    /** Imagem do post. A legenda vai junto e tambem fica copiada, porque o Instagram nao aceita legenda pronta. */
    @JavascriptInterface public boolean mandarImagem(String b64, final String texto) {
      final String n = "icemania-post-" + System.currentTimeMillis() + ".jpg";
      try { File[] v = Arquivo.pasta(Main.this).listFiles(); if (v != null) for (File x : v) if (x.getName().endsWith(".jpg") && System.currentTimeMillis() - x.lastModified() > 86400000L) x.delete();
        Atualizador.gravar(new File(Arquivo.pasta(Main.this), n), android.util.Base64.decode(b64, android.util.Base64.DEFAULT)); } catch (Exception e) { return false; }
      runOnUiThread(new Runnable() { public void run() { ((ClipboardManager) getSystemService(CLIPBOARD_SERVICE)).setPrimaryClip(ClipData.newPlainText("Legenda", texto)); } });
      Uri u = Arquivo.uri(Main.this, n); Intent i = new Intent(Intent.ACTION_SEND).setType("image/jpeg").putExtra(Intent.EXTRA_STREAM, u).putExtra(Intent.EXTRA_TEXT, texto).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
      i.setClipData(ClipData.newRawUri("", u)); mandar(i); return true;
    }
    /** Carrossel: as imagens chegam uma por uma e depois vao todas juntas. */
    final ArrayList<Uri> juntas = new ArrayList<Uri>();
    @JavascriptInterface public synchronized boolean juntarImagem(String b64, int i) {
      if (i == 0) juntas.clear(); if (juntas.size() >= 10) return false; String n = "icemania-carrossel-" + System.currentTimeMillis() + "-" + i + ".jpg";
      try { Atualizador.gravar(new File(Arquivo.pasta(Main.this), n), android.util.Base64.decode(b64, android.util.Base64.DEFAULT)); } catch (Exception e) { return false; }
      juntas.add(Arquivo.uri(Main.this, n)); return true;
    }
    @JavascriptInterface public synchronized boolean mandarJuntas(final String texto) {
      if (juntas.isEmpty()) return false;
      runOnUiThread(new Runnable() { public void run() { ((ClipboardManager) getSystemService(CLIPBOARD_SERVICE)).setPrimaryClip(ClipData.newPlainText("Legenda", texto)); } });
      ArrayList<Uri> l = new ArrayList<Uri>(juntas); Intent i = new Intent(Intent.ACTION_SEND_MULTIPLE).setType("image/jpeg").putParcelableArrayListExtra(Intent.EXTRA_STREAM, l).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
      ClipData c = ClipData.newRawUri("", l.get(0)); for (int k = 1; k < l.size(); k++) c.addItem(new ClipData.Item(l.get(k))); i.setClipData(c); mandar(i); return true;
    }
    @JavascriptInterface public String salvarImagem(String b64) { return salvar(b64, ".jpg", "image/jpeg", android.provider.MediaStore.Images.Media.EXTERNAL_CONTENT_URI); }
    @JavascriptInterface public String salvarVideo(String b64) { return salvar(b64, ".mp4", "video/mp4", android.provider.MediaStore.Video.Media.EXTERNAL_CONTENT_URI); }
    /** Salva na galeria, no album Ice Mania. Devolve ok, permissao (so no Android 9 ou mais antigo) ou erro. */
    String salvar(String b64, String fim, String tipo, Uri base) {
      String n = "icemania-post-" + System.currentTimeMillis() + fim; Uri u = null; boolean novo = android.os.Build.VERSION.SDK_INT >= 29;
      if (!novo && checkSelfPermission("android.permission.WRITE_EXTERNAL_STORAGE") != android.content.pm.PackageManager.PERMISSION_GRANTED) { runOnUiThread(new Runnable() { public void run() { requestPermissions(new String[]{"android.permission.WRITE_EXTERNAL_STORAGE"}, 3); } }); return "permissao"; }
      try { byte[] b = android.util.Base64.decode(b64, android.util.Base64.DEFAULT);
        if (!novo) { File d = new File(android.os.Environment.getExternalStoragePublicDirectory(android.os.Environment.DIRECTORY_PICTURES), "Ice Mania"); d.mkdirs(); File f = new File(d, n); Atualizador.gravar(f, b); android.media.MediaScannerConnection.scanFile(Main.this, new String[]{f.getPath()}, new String[]{tipo}, null); return "ok"; }
        ContentValues v = new ContentValues(); v.put("_display_name", n); v.put("mime_type", tipo); v.put("relative_path", "Pictures/Ice Mania"); v.put("is_pending", 1);
        u = getContentResolver().insert(base, v); if (u == null) return "erro";
        OutputStream o = getContentResolver().openOutputStream(u); try { o.write(b); } finally { o.close(); }
        v.clear(); v.put("is_pending", 0); getContentResolver().update(u, v, null, null); return "ok";
      } catch (Exception e) { try { if (u != null) getContentResolver().delete(u, null, null); } catch (Exception x) { } return "erro"; }
    }
    @JavascriptInterface public void abrirLink(final String u) {
      if (!u.matches("https://(www\\.instagram\\.com|wa\\.me)/[A-Za-z0-9._/]*")) return;
      runOnUiThread(new Runnable() { public void run() { try { startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(u))); } catch (ActivityNotFoundException e) { } } });
    }
    @JavascriptInterface public boolean mandarPdf(String b64, boolean ver) {
      String n = "icemania-cardapio.pdf";
      try { Atualizador.gravar(new File(Arquivo.pasta(Main.this), n), android.util.Base64.decode(b64, android.util.Base64.DEFAULT)); } catch (Exception e) { return false; }
      Uri u = Arquivo.uri(Main.this, n); Intent i = ver ? new Intent(Intent.ACTION_VIEW).setDataAndType(u, "application/pdf") : new Intent(Intent.ACTION_SEND).setType("application/pdf").putExtra(Intent.EXTRA_STREAM, u);
      i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION); i.setClipData(ClipData.newRawUri("", u)); mandar(i); return true;
    }
    @JavascriptInterface public void abrirZap(String numero, String texto) {
      if (!numero.matches("\\d{10,15}")) return;
      final Intent i = new Intent(Intent.ACTION_VIEW, Uri.parse("https://wa.me/" + numero + "?text=" + Uri.encode(texto)));
      runOnUiThread(new Runnable() { public void run() { try { startActivity(i); } catch (ActivityNotFoundException e) { } } });
    }
    @JavascriptInterface public String pegarArquivo() { String t = recebido; recebido = null; return t; }
    @JavascriptInterface public void pronto() { at.pronto(); }
    @JavascriptInterface public void atualizarAgora() { procurar(true); }
    @JavascriptInterface public void recarregar() { runOnUiThread(new Runnable() { public void run() { abrir(); } }); }
  }
}
