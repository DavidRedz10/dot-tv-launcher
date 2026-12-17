package com.davidredz.dotos;

import android.app.Activity;
import android.app.ActivityManager;
import android.app.AlarmManager;
import android.app.PendingIntent;
import android.app.admin.DevicePolicyManager;
import android.content.ComponentName;
import android.app.AlertDialog;
import android.app.AppOpsManager;
import android.app.usage.UsageEvents;
import android.app.usage.UsageStatsManager;
import android.content.Context;
import android.content.DialogInterface;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.graphics.*;
import android.graphics.drawable.Drawable;
import android.net.ConnectivityManager;
import android.net.NetworkInfo;
import android.media.tv.TvContract;
import android.media.tv.TvInputInfo;
import android.media.tv.TvInputManager;
import android.net.wifi.WifiInfo;
import android.net.wifi.WifiManager;
import android.content.BroadcastReceiver;
import android.content.IntentFilter;
import android.os.Bundle;
import android.os.Environment;
import android.os.Handler;
import android.os.Process;
import android.os.StatFs;
import android.os.SystemClock;
import android.provider.Settings;
import android.view.KeyEvent;
import android.view.View;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.net.URL;
import java.util.*;

public class MainActivity extends Activity {
    private final Ui.State state = new Ui.State();
    private final Handler handler = new Handler();
    private final Map<String, Drawable> icons = new HashMap<String, Drawable>();
    private Screen screen;
    private final List<String> inputIds = new ArrayList<String>();
    private long lastWeather;
    private boolean backHeld;

    private final Runnable tick = new Runnable() {
        @Override public void run() {
            refresh();
            // Justo al cambiar el minuto, para que la hora grande no se atrase.
            handler.postDelayed(this, 60050 - System.currentTimeMillis() % 60000);
        }
    };

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        saveConfig(getIntent());
        screen = new Screen(this);
        setContentView(screen);
        screen.requestFocus();
    }

    @Override protected void onNewIntent(Intent i) {
        super.onNewIntent(i);
        saveConfig(i);
    }

    /** am start ... --es name David --es city_lat 4.711 --es city_lon -74.072 */
    private void saveConfig(Intent i) {
        if (i == null) return;
        if ("off".equals(i.getStringExtra("admin")))
            try {
                policy().removeActiveAdmin(new ComponentName(this, SleepAdmin.class));
            } catch (Exception ignored) {}
        SharedPreferences.Editor e = prefs().edit();
        for (String k : new String[] {"name", "city_lat", "city_lon", "apps", "theme"}) {
            String v = i.getStringExtra(k);
            if (v != null) e.putString(k, v);
        }
        e.apply();
        lastWeather = 0;
    }

    private SharedPreferences prefs() {
        return getSharedPreferences("config", 0);
    }

    @Override protected void onResume() {
        super.onResume();
        loadApps();
        handler.post(tick);
        registerReceiver(signal, new IntentFilter(WifiManager.RSSI_CHANGED_ACTION));
        HomeButton.onHomeResumed(this);
        HomeButton.onHomeOk(this);
    }

    @Override protected void onPause() {
        super.onPause();
        drop();
        handler.removeCallbacks(tick);
        unregisterReceiver(signal);
    }

    private Intent launchIntent(String pkg) {
        PackageManager pm = getPackageManager();
        Intent i = pm.getLeanbackLaunchIntentForPackage(pkg);
        return i != null ? i : pm.getLaunchIntentForPackage(pkg);
    }

    private String label(String pkg) {
        try {
            PackageManager pm = getPackageManager();
            return pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)).toString();
        } catch (Exception e) {
            return pkg;
        }
    }

    private List<String> installed() {
        LinkedHashSet<String> out = new LinkedHashSet<String>();
        for (String category : new String[] {Intent.CATEGORY_LEANBACK_LAUNCHER, Intent.CATEGORY_LAUNCHER}) {
            Intent q = new Intent(Intent.ACTION_MAIN).addCategory(category);
            for (ResolveInfo r : getPackageManager().queryIntentActivities(q, 0))
                if (!r.activityInfo.packageName.equals(getPackageName())) out.add(r.activityInfo.packageName);
        }
        return new ArrayList<String>(out);
    }

    private void loadApps() {
        String saved = prefs().getString("apps", null);
        List<String> wanted = new ArrayList<String>();
        if (saved != null) wanted.addAll(Arrays.asList(saved.split("[,\\s]+")));
        else {
            wanted.addAll(Arrays.asList("com.google.android.youtube.tv", "com.netflix.ninja",
                    "com.amazon.amazonvideo.livingroom", "com.disney.disneyplus", "com.spotify.tv.android",
                    "com.wbd.stream"));
            for (String p : installed()) if (!wanted.contains(p)) wanted.add(p);
        }
        state.apps.clear();
        state.labels.clear();
        for (String p : wanted)
            if (state.apps.size() < Ui.MAX_APPS && launchIntent(p) != null) {
                state.apps.add(p);
                state.labels.add(label(p));
            }
        state.col = Math.min(state.col, Ui.columns(state, state.row) - 1);
    }

    private void refresh() {
        Calendar c = Calendar.getInstance();
        int hour = c.get(Calendar.HOUR_OF_DAY);
        state.greeting = hour >= 5 && hour < 12 ? "Buenos días," : hour >= 12 && hour < 19 ? "Buenas tardes," : "Buenas noches,";
        state.time = String.format(Locale.US, "%02d:%02d", hour, c.get(Calendar.MINUTE));
        state.date = Ui.date(c);
        state.name = prefs().getString("name", "David");
        theme();
        timer();

        NetworkInfo n = ((ConnectivityManager) getSystemService(CONNECTIVITY_SERVICE)).getActiveNetworkInfo();
        state.network = n == null || !n.isConnected() ? "Sin red"
                : n.getType() == ConnectivityManager.TYPE_WIFI ? "Wi-Fi" : "Ethernet";

        StatFs fs = new StatFs(Environment.getDataDirectory().getPath());
        double free = fs.getAvailableBytes() / 1e9, total = fs.getTotalBytes() / 1e9;
        state.storage = String.format(Locale.US, "%.1f GB", free);
        state.storageNote = String.format(Locale.US, "de %.0f GB en total", total);
        state.storageRatio = (float) ((total - free) / total);

        ActivityManager.MemoryInfo m = new ActivityManager.MemoryInfo();
        ((ActivityManager) getSystemService(ACTIVITY_SERVICE)).getMemoryInfo(m);
        state.ram = String.format(Locale.US, "%.1f GB", m.availMem / 1e9);

        wifi();
        loadInputs();
        screenTime();
        network();
        screen.invalidate();
    }

    /** Automático: claro de 6:00 a 18:00. */
    private void theme() {
        String t = prefs().getString("theme", "auto");
        int hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY);
        state.light = "claro".equals(t) || "auto".equals(t) && hour >= 6 && hour < 18;
        state.themeMode = "claro".equals(t) ? "Claro" : "oscuro".equals(t) ? "Oscuro" : "Auto";
    }

    private PendingIntent sleepAlarm(int flags) {
        return PendingIntent.getBroadcast(this, 0, new Intent(this, SleepAdmin.class).setAction(SleepAdmin.SLEEP),
                PendingIntent.FLAG_ONE_SHOT | flags);
    }

    private DevicePolicyManager policy() {
        return (DevicePolicyManager) getSystemService(DEVICE_POLICY_SERVICE);
    }

    private void timer() {
        DevicePolicyManager dpm = policy();
        state.timer = dpm == null || !dpm.isAdminActive(new ComponentName(this, SleepAdmin.class)) ? null
                : sleepAlarm(PendingIntent.FLAG_NO_CREATE) == null ? "Apagar"
                : "Apaga " + prefs().getString("sleep_at", "");
    }

    /** Cada pulsación: 30 min, 60 min, sin temporizador. */
    private void nextTimer() {
        AlarmManager alarms = (AlarmManager) getSystemService(ALARM_SERVICE);
        PendingIntent old = sleepAlarm(PendingIntent.FLAG_NO_CREATE);
        int minutes = old == null ? 30 : prefs().getInt("sleep_min", 0) == 30 ? 60 : 0;
        if (old != null) {
            alarms.cancel(old);
            old.cancel();
        }
        if (minutes > 0) {
            alarms.setExact(AlarmManager.ELAPSED_REALTIME_WAKEUP, SystemClock.elapsedRealtime() + minutes * 60000L,
                    sleepAlarm(0));
            Calendar at = Calendar.getInstance();
            at.add(Calendar.MINUTE, minutes);
            prefs().edit().putInt("sleep_min", minutes).putString("sleep_at", String.format(Locale.US, "%02d:%02d",
                    at.get(Calendar.HOUR_OF_DAY), at.get(Calendar.MINUTE))).apply();
        }
        timer();
    }

    /** Suelta la app que se estaba moviendo y guarda el orden. */
    private void drop() {
        if (!state.moving) return;
        state.moving = false;
        prefs().edit().putString("apps", android.text.TextUtils.join(",", state.apps)).apply();
        screen.invalidate();
    }

    /** Entradas físicas HDMI del televisor (máximo 4). */
    private void loadInputs() {
        inputIds.clear();
        state.inputs.clear();
        TvInputManager tim = (TvInputManager) getSystemService(TV_INPUT_SERVICE);
        if (tim != null) {
            List<TvInputInfo> all = new ArrayList<TvInputInfo>(tim.getTvInputList());
            Collections.sort(all, new Comparator<TvInputInfo>() {
                @Override public int compare(TvInputInfo a, TvInputInfo b) {
                    return a.getId().compareTo(b.getId());
                }
            });
            for (TvInputInfo in : all) {
                if (in.getType() != TvInputInfo.TYPE_HDMI || in.getParentId() != null || inputIds.size() == 4) continue;
                CharSequence name = in.loadLabel(this);
                inputIds.add(in.getId());
                state.inputs.add(name == null ? "HDMI " + inputIds.size() : name.toString());
            }
        }
        if (state.row == 2 && state.inputs.isEmpty()) state.row = 1;
        state.col = Math.max(0, Math.min(state.col, Ui.columns(state, state.row) - 1));
    }

    /** Cambia a una entrada. Prueba las apps de TV conocidas y, si no, la que elija el sistema. */
    private void openInput(String id) {
        Intent view = new Intent(Intent.ACTION_VIEW, TvContract.buildChannelUriForPassthroughInput(id));
        List<Intent> tries = new ArrayList<Intent>();
        ResolveInfo def = getPackageManager().resolveActivity(view, PackageManager.MATCH_DEFAULT_ONLY);
        if (def != null && "com.google.android.tv.inputplayer".equals(def.activityInfo.packageName))
            tries.add(new Intent(view).setClassName(def.activityInfo.packageName, def.activityInfo.name));
        tries.add(new Intent(view).setClassName("com.android.tv", "com.android.tv.MainActivity"));
        tries.add(new Intent(view).setClassName("com.droidlogic.android.tv", "com.android.tv.TvActivity"));
        tries.add(view);
        for (Intent i : tries)
            try {
                startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
                return;
            } catch (Exception ignored) {}
    }

    /** Señal Wi-Fi en barras, de 1 a 4. */
    private void wifi() {
        state.wifiBars = 0;
        if (!"Wi-Fi".equals(state.network)) return;
        WifiInfo info = ((WifiManager) getApplicationContext().getSystemService(WIFI_SERVICE)).getConnectionInfo();
        if (info != null) state.wifiBars = 1 + WifiManager.calculateSignalLevel(info.getRssi(), 4);
    }

    /** Actualiza las barras apenas cambia la señal. */
    private final BroadcastReceiver signal = new BroadcastReceiver() {
        @Override public void onReceive(Context c, Intent i) {
            wifi();
            screen.invalidate();
        }
    };

    /** Suma el tiempo de las apps en primer plano desde medianoche, sin contar este launcher. */
    private void screenTime() {
        AppOpsManager ops = (AppOpsManager) getSystemService(APP_OPS_SERVICE);
        if (ops.checkOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), getPackageName())
                != AppOpsManager.MODE_ALLOWED) return;
        Calendar day = Calendar.getInstance();
        day.set(Calendar.HOUR_OF_DAY, 0);
        day.set(Calendar.MINUTE, 0);
        day.set(Calendar.SECOND, 0);
        long now = System.currentTimeMillis(), total = 0, since = 0;
        String front = null;
        UsageEvents events = ((UsageStatsManager) getSystemService(Context.USAGE_STATS_SERVICE))
                .queryEvents(day.getTimeInMillis(), now);
        UsageEvents.Event e = new UsageEvents.Event();
        while (events.getNextEvent(e)) {
            String p = e.getPackageName();
            if (e.getEventType() == UsageEvents.Event.MOVE_TO_FOREGROUND) {
                if (front != null) total += e.getTimeStamp() - since;
                front = p.equals(getPackageName()) ? null : p;
                since = e.getTimeStamp();
            } else if (e.getEventType() == UsageEvents.Event.MOVE_TO_BACKGROUND && p.equals(front)) {
                total += e.getTimeStamp() - since;
                front = null;
            }
        }
        if (front != null) total += now - since;
        long min = total / 60000;
        state.screenTime = (min / 60) + "h " + (min % 60) + "m";
        state.screenNote = "Límite 4h";
        state.screenRatio = Math.min(1f, min / 240f);
    }

    private void network() {
        final boolean weather = System.currentTimeMillis() - lastWeather > 1800000;
        final String lat = prefs().getString("city_lat", "4.711"), lon = prefs().getString("city_lon", "-74.072");
        new Thread() {
            @Override public void run() {
                String ping = "Sin conexión";
                try {
                    Socket s = new Socket();
                    try {
                        long t = System.nanoTime();
                        s.connect(new InetSocketAddress("1.1.1.1", 443), 2000);
                        ping = "Ping " + (System.nanoTime() - t) / 1000000 + " ms";
                    } finally {
                        s.close();
                    }
                } catch (Exception ignored) {}
                String temp = null;
                if (weather) try {
                    HttpURLConnection h = (HttpURLConnection) new URL("https://api.open-meteo.com/v1/forecast?latitude="
                            + Float.parseFloat(lat) + "&longitude=" + Float.parseFloat(lon)
                            + "&current=temperature_2m").openConnection();
                    h.setConnectTimeout(4000);
                    h.setReadTimeout(4000);
                    BufferedReader r = new BufferedReader(new InputStreamReader(h.getInputStream(), "UTF-8"));
                    StringBuilder body = new StringBuilder();
                    for (String line; (line = r.readLine()) != null; ) body.append(line);
                    r.close();
                    temp = Math.round(new JSONObject(body.toString()).getJSONObject("current")
                            .getDouble("temperature_2m")) + "°C";
                } catch (Exception ignored) {}
                final String p = ping, w = temp;
                handler.post(new Runnable() {
                    @Override public void run() {
                        state.ping = p;
                        if (w != null) {
                            state.weather = w;
                            lastWeather = System.currentTimeMillis();
                        }
                        screen.invalidate();
                    }
                });
            }
        }.start();
    }

    private void start(Intent i) {
        if (i == null) return;
        try {
            startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
        } catch (Exception ignored) {}
    }

    private void press() {
        if (state.moving) {
            drop();
        } else if (state.row == 0) {
            int button = state.col + (state.timer == null ? 1 : 0);
            if (button == 0) nextTimer();
            else if (button == 1) {
                String t = prefs().getString("theme", "auto");
                prefs().edit().putString("theme", "auto".equals(t) ? "claro" : "claro".equals(t) ? "oscuro" : "auto").apply();
                theme();
            } else start(new Intent(Settings.ACTION_SETTINGS));
            screen.invalidate();
        } else if (state.row == 2) {
            if (state.col < inputIds.size()) openInput(inputIds.get(state.col));
        } else if (state.row == 1) {
            if (state.col == state.apps.size()) chooseApps();
            else start(launchIntent(state.apps.get(state.col)));
        } else {
            start(new Intent(state.col == 0 ? Settings.ACTION_USAGE_ACCESS_SETTINGS
                    : state.col == 2 ? Settings.ACTION_WIFI_SETTINGS : Settings.ACTION_SETTINGS));
        }
    }

    /** Marcar y desmarcar apps; el orden es el orden en que se marcan. */
    private void chooseApps() {
        final List<String> all = installed();
        final List<String> picked = new ArrayList<String>(state.apps);
        CharSequence[] names = new CharSequence[all.size()];
        boolean[] checked = new boolean[all.size()];
        for (int i = 0; i < names.length; i++) {
            names[i] = label(all.get(i));
            checked[i] = picked.contains(all.get(i));
        }
        new AlertDialog.Builder(this, state.light
                ? android.R.style.Theme_Material_Light_Dialog_Alert : android.R.style.Theme_Material_Dialog_Alert)
                .setTitle("Apps en la pantalla (máximo " + Ui.MAX_APPS + ")")
                .setMultiChoiceItems(names, checked, new DialogInterface.OnMultiChoiceClickListener() {
                    @Override public void onClick(DialogInterface d, int which, boolean on) {
                        if (on) picked.add(all.get(which));
                        else picked.remove(all.get(which));
                    }
                })
                .setPositiveButton("Guardar", new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface d, int which) {
                        prefs().edit().putString("apps", android.text.TextUtils.join(",", picked)).apply();
                        loadApps();
                        screen.invalidate();
                    }
                })
                .show();
    }

    @Override public void onBackPressed() {}

    @Override public boolean onKeyUp(int code, KeyEvent ev) {
        if (code == KeyEvent.KEYCODE_BACK) {
            if (state.moving) {
                drop();
                return true;
            }
            // Mantener Atrás abre el inicio original de Google TV.
            backHeld = ev.getEventTime() - ev.getDownTime() >= 500 && HomeButton.openGoogleTv(this);
            return true;
        }
        return super.onKeyUp(code, ev);
    }

    private final class Screen extends View implements G {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Typeface[] fonts;
        private Canvas canvas;
        private boolean okDown;

        Screen(Context c) {
            super(c);
            setFocusable(true);
            fonts = new Typeface[] {Typeface.create("sans-serif", Typeface.NORMAL),
                    Typeface.createFromAsset(c.getAssets(), "doto900.ttf"),
                    Typeface.createFromAsset(c.getAssets(), "doto700.ttf")};
        }

        @Override protected void onDraw(Canvas c) {
            canvas = c;
            c.drawColor(Ui.theme(state.light));
            float s = Math.min(getWidth() / (float) Ui.WIDTH, getHeight() / (float) Ui.HEIGHT);
            c.save();
            c.scale(s, s);
            Ui.draw(this, state);
            c.restore();
        }

        @Override public boolean onKeyDown(int code, KeyEvent e) {
            if (state.moving) {
                int step = code == KeyEvent.KEYCODE_DPAD_LEFT ? -1 : code == KeyEvent.KEYCODE_DPAD_RIGHT ? 1 : 0;
                int to = state.col + step;
                if (step != 0 && to >= 0 && to < state.apps.size()) {
                    Collections.swap(state.apps, state.col, to);
                    Collections.swap(state.labels, state.col, to);
                    state.col = to;
                    invalidate();
                }
                if (step != 0) return true;
                if (code == KeyEvent.KEYCODE_DPAD_UP || code == KeyEvent.KEYCODE_DPAD_DOWN) drop();
            }
            int row = state.row, col = state.col;
            if (code == KeyEvent.KEYCODE_DPAD_UP) row = row == 3 ? 1 : Math.max(0, row - 1);
            else if (code == KeyEvent.KEYCODE_DPAD_DOWN) row = row == 0 ? 1 : row == 1 ? (state.inputs.isEmpty() ? 3 : 2) : row;
            else if (code == KeyEvent.KEYCODE_DPAD_LEFT) {
                if (row == 3 && col == 0 && !state.inputs.isEmpty()) { row = 2; col = state.inputs.size() - 1; }
                else col--;
            } else if (code == KeyEvent.KEYCODE_DPAD_RIGHT) {
                if (row == 2 && col == state.inputs.size() - 1) { row = 3; col = 0; }
                else col++;
            }
            else if (code == KeyEvent.KEYCODE_DPAD_CENTER || code == KeyEvent.KEYCODE_ENTER) {
                if (e.getRepeatCount() == 0) okDown = true;
                else if (okDown && !state.moving && row == 1 && col < state.apps.size()
                        && e.getEventTime() - e.getDownTime() >= 500) {
                    // Mantener OK sobre una app: empieza a moverla.
                    state.moving = true;
                    okDown = false;
                    invalidate();
                }
                return true;
            } else return super.onKeyDown(code, e);
            state.row = row;
            state.col = Math.max(0, Math.min(col, Ui.columns(state, row) - 1));
            invalidate();
            return true;
        }

        @Override public boolean onKeyUp(int code, KeyEvent e) {
            if (code == KeyEvent.KEYCODE_DPAD_CENTER || code == KeyEvent.KEYCODE_ENTER) {
                if (okDown) press();
                okDown = false;
                return true;
            }
            return super.onKeyUp(code, e);
        }

        private void fill(int color) {
            paint.reset();
            paint.setAntiAlias(true);
            paint.setColor(color);
        }

        @Override public void rect(float x, float y, float w, float h, float r, int color) {
            fill(color);
            canvas.drawRoundRect(new RectF(x, y, x + w, y + h), r, r, paint);
        }

        @Override public void stroke(float x, float y, float w, float h, float r, int color, float width, boolean dashed) {
            fill(color);
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(width);
            if (dashed) paint.setPathEffect(new DashPathEffect(new float[] {5, 4}, 0));
            Path p = new Path();
            p.addRoundRect(new RectF(x, y, x + w, y + h), r, r, Path.Direction.CW);
            canvas.drawPath(p, paint);
        }

        @Override public void circle(float cx, float cy, float r, int color) {
            fill(color);
            canvas.drawCircle(cx, cy, r, paint);
        }

        @Override public void line(float x1, float y1, float x2, float y2, int color, float width) {
            fill(color);
            paint.setStrokeWidth(width);
            canvas.drawLine(x1, y1, x2, y2, paint);
        }

        @Override public void text(String s, float x, float y, float size, int font, int color) {
            fill(color);
            paint.setTextSize(size);
            paint.setTypeface(fonts[font]);
            canvas.drawText(s, x, y, paint);
        }

        @Override public float measure(String s, float size, int font) {
            paint.setTextSize(size);
            paint.setTypeface(fonts[font]);
            return paint.measureText(s);
        }

        @Override public void icon(String pkg, float x, float y, float size) {
            Drawable d = icons.get(pkg);
            if (d == null) try {
                d = getPackageManager().getApplicationIcon(pkg);
                ColorMatrix grey = new ColorMatrix();
                grey.setSaturation(0);
                d.setColorFilter(new ColorMatrixColorFilter(grey));
                icons.put(pkg, d);
            } catch (Exception e) {
                return;
            }
            d.setBounds((int) x, (int) y, (int) (x + size), (int) (y + size));
            d.draw(canvas);
        }
    }
}
