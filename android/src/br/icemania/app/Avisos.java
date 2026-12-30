package br.icemania.app;
import android.app.*;
import android.content.*;
import android.os.Build;
import java.text.SimpleDateFormat;
import java.util.*;
import org.json.*;
/** Avisos com o app fechado. A pagina calcula o que avisar em cada dia; aqui so guarda, agenda e mostra. */
public class Avisos extends BroadcastReceiver {
  static final String DIARIO = "br.icemania.app.DIARIO", CANAL = "cuidados";
  static JSONObject ler(Context c) { try { return new JSONObject(c.getSharedPreferences("avisos", 0).getString("j", "{}")); } catch (JSONException e) { return new JSONObject(); } }
  static void guardar(Context c, String j) { try { new JSONObject(j); } catch (JSONException e) { return; } c.getSharedPreferences("avisos", 0).edit().putString("j", j).commit(); agendar(c); }
  static String dia() { return new SimpleDateFormat("yyyy-MM-dd", Locale.US).format(new Date()); }
  static boolean pode(Context c) {
    if (Build.VERSION.SDK_INT < 24) return true;
    try { return (Boolean) NotificationManager.class.getMethod("areNotificationsEnabled").invoke(c.getSystemService(Context.NOTIFICATION_SERVICE)); } catch (Exception e) { return true; }
  }
  static void agendar(Context c) { JSONObject o = ler(c); um(c, DIARIO, 1, o.optBoolean("on"), o.optInt("h", 9), o.optInt("m")); }
  static void um(Context c, String acao, int n, boolean liga, int h, int m) {
    AlarmManager a = (AlarmManager) c.getSystemService(Context.ALARM_SERVICE);
    PendingIntent p = PendingIntent.getBroadcast(c, n, new Intent(c, Avisos.class).setAction(acao), PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    if (!liga) { a.cancel(p); return; }
    Calendar q = Calendar.getInstance(); q.set(Calendar.HOUR_OF_DAY, h); q.set(Calendar.MINUTE, m); q.set(Calendar.SECOND, 0); q.set(Calendar.MILLISECOND, 0);
    if (q.getTimeInMillis() <= System.currentTimeMillis()) q.add(Calendar.DAY_OF_MONTH, 1);
    a.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, q.getTimeInMillis(), p);
  }
  @Override public void onReceive(Context c, Intent i) {
    JSONObject o = ler(c); String a = i.getAction();
    if (DIARIO.equals(a) && o.optBoolean("on")) {
      JSONObject d = o.optJSONObject("dias"); JSONArray l = d == null ? null : d.optJSONArray(dia());
      if (l != null && l.length() > 0) { StringBuilder s = new StringBuilder(); for (int k = 1; k < l.length(); k++) s.append(k > 1 ? "\n" : "").append(l.optString(k)); mostrar(c, 1, l.optString(0), s.length() > 0 ? s.toString() : "Toque para abrir a Ice Mania."); }
    }
    agendar(c);
  }
  static void mostrar(Context c, int n, String titulo, String texto) {
    if (!pode(c)) return;
    NotificationManager m = (NotificationManager) c.getSystemService(Context.NOTIFICATION_SERVICE);
    Notification.Builder b = new Notification.Builder(c);
    // canal exigido do Android 8 em diante; por reflexao porque compilamos com a API 23
    if (Build.VERSION.SDK_INT >= 26) try {
      Class<?> k = Class.forName("android.app.NotificationChannel");
      m.getClass().getMethod("createNotificationChannel", k).invoke(m, k.getConstructor(String.class, CharSequence.class, int.class).newInstance(CANAL, "Avisos do dia", 3));
      Notification.Builder.class.getMethod("setChannelId", String.class).invoke(b, CANAL);
    } catch (Exception e) { return; }
    PendingIntent p = PendingIntent.getActivity(c, 0, new Intent(c, Main.class).setAction(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK), PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    m.notify(n, b.setSmallIcon(R.drawable.aviso).setColor(0xffbd1022).setContentTitle(titulo).setContentText(texto.replace("\n", ", ")).setStyle(new Notification.BigTextStyle().bigText(texto)).setContentIntent(p).setAutoCancel(true).build());
  }
}
