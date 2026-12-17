package com.davidredz.dotos;

import android.app.Activity;
import android.app.AlarmManager;
import android.app.PendingIntent;
import android.app.admin.DevicePolicyManager;
import android.content.ComponentName;
import android.app.AlertDialog;
import android.content.Context;
import android.content.DialogInterface;
import android.content.Intent;
import android.content.pm.ApplicationInfo;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.graphics.*;
import android.graphics.drawable.Drawable;
import android.net.ConnectivityManager;
import android.net.NetworkInfo;
import android.media.MediaMetadata;
import android.media.session.MediaController;
import android.media.session.MediaSessionManager;
import android.media.session.PlaybackState;
import android.media.tv.TvContract;
import android.media.tv.TvInputInfo;
import android.media.tv.TvInputManager;
import android.net.wifi.WifiInfo;
import android.net.wifi.WifiManager;
import android.content.BroadcastReceiver;
import android.content.IntentFilter;
import android.os.Bundle;
import android.os.Handler;
import android.os.SystemClock;
import android.text.InputFilter;
import android.text.InputType;
import android.view.ContextThemeWrapper;
import android.view.inputmethod.EditorInfo;
import android.widget.EditText;
import android.widget.TextView;
import android.provider.Settings;
import android.util.DisplayMetrics;
import android.view.KeyEvent;
import android.view.View;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.File;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.net.URL;
import java.net.URLEncoder;
import java.util.*;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.io.FileOutputStream;

public class MainActivity extends Activity {
    private final Ui.State state = new Ui.State();
    private final Handler handler = new Handler();
    private final Map<String, Bitmap> icons = new HashMap<String, Bitmap>();
    private static final int DOTS = 44;
    private final Set<String> pending = new HashSet<String>();
    private final ExecutorService worker = Executors.newSingleThreadExecutor();
    /** Sube cuando se vacían los iconos, para descartar los que aún se estaban preparando. */
    private int generation;
    private final RectF box = new RectF();
    private Screen screen;
    private final List<String> inputIds = new ArrayList<String>();
    private long lastWeather;
    private MediaController spotify;
    private Bitmap cover;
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
        // Crea la carpeta de dibujos propios para que install.sh pueda copiarlos.
        getExternalFilesDir("icons");
        saveConfig(getIntent());
        screen = new Screen(this);
        setContentView(screen);
        screen.requestFocus();
    }

    @Override protected void onNewIntent(Intent i) {
        super.onNewIntent(i);
        saveConfig(i);
    }

    /** am start ... --es name David --es city "Medellin" (o --es city_lat 4.711 --es city_lon -74.072) */
    private void saveConfig(Intent i) {
        if (i == null) return;
        if ("off".equals(i.getStringExtra("admin")))
            try {
                policy().removeActiveAdmin(new ComponentName(this, SleepAdmin.class));
            } catch (Exception ignored) {}
        SharedPreferences.Editor e = prefs().edit();
        for (String k : new String[] {"name", "city_lat", "city_lon", "apps", "theme", "icons"}) {
            String v = i.getStringExtra(k);
            if (v != null) e.putString(k, v);
        }
        // Ciudad nueva: se olvidan las coordenadas anteriores. Coordenadas a mano: mandan sobre la ciudad.
        String city = i.getStringExtra("city");
        if (city != null) {
            e.putString("city", city.trim()).remove("city_lat").remove("city_lon");
            state.weather = "--°C";
        } else if (i.hasExtra("city_lat") || i.hasExtra("city_lon")) e.remove("city");
        e.apply();
        lastWeather = 0;
        // Por si cambió el estilo de los iconos.
        icons.clear();
        pending.clear();
        generation++;
    }

    private SharedPreferences prefs() {
        return getSharedPreferences("config", 0);
    }

    @Override protected void onResume() {
        super.onResume();
        loadApps();
        loadInputs();
        TvInputManager tim = (TvInputManager) getSystemService(TV_INPUT_SERVICE);
        if (tim != null) tim.registerCallback(inputChanges, handler);
        handler.post(tick);
        watchMusic();
        registerReceiver(signal, new IntentFilter(WifiManager.RSSI_CHANGED_ACTION));
        HomeButton.onHomeResumed(this);
        HomeButton.onHomeOk(this);
    }

    @Override protected void onDestroy() {
        super.onDestroy();
        worker.shutdown();
    }

    @Override protected void onPause() {
        super.onPause();
        drop();
        handler.removeCallbacks(tick);
        unwatchMusic();
        unregisterReceiver(signal);
        TvInputManager tim = (TvInputManager) getSystemService(TV_INPUT_SERVICE);
        if (tim != null) tim.unregisterCallback(inputChanges);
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
        state.time = Ui.clock12(c);
        state.ampm = Ui.ampm(c);
        state.date = Ui.date(c);
        state.name = prefs().getString("name", "");
        theme();
        timer();

        NetworkInfo n = ((ConnectivityManager) getSystemService(CONNECTIVITY_SERVICE)).getActiveNetworkInfo();
        state.network = n == null || !n.isConnected() ? "Sin red"
                : n.getType() == ConnectivityManager.TYPE_WIFI ? "Wi-Fi" : "Ethernet";

        wifi();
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
            prefs().edit().putInt("sleep_min", minutes).putString("sleep_at",
                    Ui.clock12(at) + " " + Ui.ampm(at)).apply();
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
        state.inputNames.clear();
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
                state.inputNames.add(prefs().getString("input_" + in.getId(), ""));
            }
        }
        if (state.row == 2 && state.inputs.isEmpty()) state.row = 1;
        state.col = Math.max(0, Math.min(state.col, Ui.columns(state, state.row) - 1));
    }

    private final TvInputManager.TvInputCallback inputChanges = new TvInputManager.TvInputCallback() {
        @Override public void onInputAdded(String id) {
            reloadInputs();
        }

        @Override public void onInputRemoved(String id) {
            reloadInputs();
        }
    };

    private void reloadInputs() {
        loadInputs();
        screen.invalidate();
    }

    /** Mantener OK sobre una entrada: ponerle nombre. Si se deja vacío, se quita. */
    private void renameInput(final int index) {
        final String id = inputIds.get(index);
        final EditText field = new EditText(new ContextThemeWrapper(this, dialogTheme()));
        field.setSingleLine(true);
        field.setImeOptions(EditorInfo.IME_ACTION_DONE);
        field.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_WORDS);
        field.setFilters(new InputFilter[] {new InputFilter.LengthFilter(16)});
        field.setHint("Ej: Nintendo");
        field.setText(prefs().getString("input_" + id, ""));
        field.setSelection(field.length());
        final Runnable save = new Runnable() {
            @Override public void run() {
                prefs().edit().putString("input_" + id, field.getText().toString().trim()).apply();
                reloadInputs();
            }
        };
        final AlertDialog dialog = new AlertDialog.Builder(this, dialogTheme())
                .setTitle("Nombre para " + state.inputs.get(index))
                .setView(field)
                .setPositiveButton("Guardar", new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface d, int which) {
                        save.run();
                    }
                })
                .setNegativeButton("Cancelar", null)
                .create();
        // El "Listo" del teclado también guarda.
        field.setOnEditorActionListener(new TextView.OnEditorActionListener() {
            @Override public boolean onEditorAction(TextView v, int action, KeyEvent e) {
                if (action != EditorInfo.IME_ACTION_DONE) return false;
                save.run();
                dialog.dismiss();
                return true;
            }
        });
        dialog.show();
    }

    private int dialogTheme() {
        return state.light ? android.R.style.Theme_Material_Light_Dialog_Alert
                : android.R.style.Theme_Material_Dialog_Alert;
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

    /** Se queda con la sesión de Spotify, si la hay, y escucha sus cambios. */
    private void follow(List<MediaController> all) {
        MediaController found = null;
        if (all != null) for (MediaController c : all)
            if (c.getPackageName().startsWith("com.spotify.")) {
                found = c;
                break;
            }
        if (spotify != null) spotify.unregisterCallback(changes);
        spotify = found;
        if (spotify != null) spotify.registerCallback(changes, handler);
        music();
    }

    private void music() {
        MediaMetadata data = spotify == null ? null : spotify.getMetadata();
        PlaybackState now = spotify == null ? null : spotify.getPlaybackState();
        CharSequence title = data == null ? null : data.getText(MediaMetadata.METADATA_KEY_TITLE);
        state.track = title == null || title.length() == 0 ? null : title.toString();
        CharSequence artist = state.track == null ? null : data.getText(MediaMetadata.METADATA_KEY_ARTIST);
        state.artist = artist == null ? "" : artist.toString();
        Bitmap art = null;
        if (state.track != null) {
            art = data.getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART);
            if (art == null) art = data.getBitmap(MediaMetadata.METADATA_KEY_ART);
        }
        cover = art == null ? null : thumbnail(art);
        playback(now);
    }

    private void playback(PlaybackState now) {
        state.playing = now != null && (now.getState() == PlaybackState.STATE_PLAYING
                || now.getState() == PlaybackState.STATE_BUFFERING);
        state.col = Math.max(0, Math.min(state.col, Ui.columns(state, state.row) - 1));
        screen.invalidate();
    }

    /** La carátula en gris, redondeada y al tamaño con que se ve, para no guardar la original. */
    private Bitmap thumbnail(Bitmap art) {
        DisplayMetrics m = getResources().getDisplayMetrics();
        int side = Math.max(1, Math.round(72 * Math.min(m.widthPixels / (float) Ui.WIDTH,
                m.heightPixels / (float) Ui.HEIGHT)));
        Bitmap out = Bitmap.createBitmap(side, side, Bitmap.Config.ARGB_8888);
        Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
        ColorMatrix grey = new ColorMatrix();
        grey.setSaturation(0);
        paint.setColorFilter(new ColorMatrixColorFilter(grey));
        // Con la carátula como "tinta" de un rectángulo redondeado, los bordes quedan suaves.
        BitmapShader ink = new BitmapShader(art, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP);
        Matrix fit = new Matrix();
        fit.setScale(side / (float) art.getWidth(), side / (float) art.getHeight());
        ink.setLocalMatrix(fit);
        paint.setShader(ink);
        // El mismo radio del recuadro donde va: 14 de 72.
        float radius = side * 14f / 72;
        new Canvas(out).drawRoundRect(new RectF(0, 0, side, side), radius, radius, paint);
        return out;
    }

    private final MediaController.Callback changes = new MediaController.Callback() {
        @Override public void onMetadataChanged(MediaMetadata m) {
            music();
        }

        @Override public void onPlaybackStateChanged(PlaybackState s) {
            playback(s);
        }

        @Override public void onSessionDestroyed() {
            follow(null);
        }
    };

    private final MediaSessionManager.OnActiveSessionsChangedListener sessions =
            new MediaSessionManager.OnActiveSessionsChangedListener() {
                @Override public void onActiveSessionsChanged(List<MediaController> all) {
                    follow(all);
                }
            };

    /** Solo mientras esta pantalla está a la vista. */
    private void watchMusic() {
        MediaSessionManager manager = (MediaSessionManager) getSystemService(MEDIA_SESSION_SERVICE);
        ComponentName listener = new ComponentName(this, Media.class);
        try {
            manager.addOnActiveSessionsChangedListener(sessions, listener, handler);
            state.mediaAccess = true;
            follow(manager.getActiveSessions(listener));
        } catch (SecurityException e) {
            state.mediaAccess = false;
            follow(null);
        }
    }

    private void unwatchMusic() {
        ((MediaSessionManager) getSystemService(MEDIA_SESSION_SERVICE)).removeOnActiveSessionsChangedListener(sessions);
        if (spotify != null) spotify.unregisterCallback(changes);
        spotify = null;
    }

    private void network() {
        if (System.currentTimeMillis() - lastWeather <= 1800000) return;
        final String city = prefs().getString("city", "");
        final String lat = prefs().getString("city_lat", "4.711"), lon = prefs().getString("city_lon", "-74.072");
        new Thread() {
            @Override public void run() {
                String temp = null;
                try {
                    String at = lat, to = lon;
                    if (city.length() > 0) {
                        // Una sola vez: convierte el nombre de la ciudad en coordenadas y las guarda.
                        JSONObject found = find(city);
                        at = found.getString("latitude");
                        to = found.getString("longitude");
                        // Si mientras tanto cambiaron la ciudad, estas coordenadas ya no sirven.
                        if (!city.equals(prefs().getString("city", ""))) return;
                        prefs().edit().putString("city_lat", at).putString("city_lon", to).remove("city").apply();
                    }
                    temp = Math.round(get("https://api.open-meteo.com/v1/forecast?latitude="
                            + Float.parseFloat(at) + "&longitude=" + Float.parseFloat(to)
                            + "&current=temperature_2m").getJSONObject("current")
                            .getDouble("temperature_2m")) + "°C";
                } catch (Exception ignored) {}
                final String w = temp;
                handler.post(new Runnable() {
                    @Override public void run() {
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

    /** "Medellin" o "Cartagena, CO" (con código de país, si hay varias ciudades con ese nombre). */
    private static JSONObject find(String city) throws Exception {
        String[] parts = city.split(",");
        String url = "https://geocoding-api.open-meteo.com/v1/search?count=1&name="
                + URLEncoder.encode(parts[0].trim(), "UTF-8");
        if (parts.length > 1 && parts[1].trim().length() == 2)
            url += "&countryCode=" + URLEncoder.encode(parts[1].trim().toUpperCase(Locale.ROOT), "UTF-8");
        return get(url).getJSONArray("results").getJSONObject(0);
    }

    private static JSONObject get(String url) throws Exception {
        HttpURLConnection h = (HttpURLConnection) new URL(url).openConnection();
        h.setConnectTimeout(4000);
        h.setReadTimeout(4000);
        BufferedReader r = new BufferedReader(new InputStreamReader(h.getInputStream(), "UTF-8"));
        StringBuilder body = new StringBuilder();
        for (String line; (line = r.readLine()) != null; ) body.append(line);
        r.close();
        return new JSONObject(body.toString());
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
        } else if (spotify == null || state.track == null) {
            start(launchIntent("com.spotify.tv.android"));
        } else if (state.col == 0) {
            spotify.getTransportControls().skipToPrevious();
        } else if (state.col == 2) {
            spotify.getTransportControls().skipToNext();
        } else if (state.playing) {
            spotify.getTransportControls().pause();
        } else {
            spotify.getTransportControls().play();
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
        new AlertDialog.Builder(this, dialogTheme())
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

    private static Bitmap bitmap(Mono m) {
        return Bitmap.createBitmap(m.pixels, m.width, m.height, Bitmap.Config.ARGB_8888);
    }

    /**
     * La figura de una app, guardada en disco para calcularla una sola vez. Se vuelve a calcular si se
     * actualiza la app, Everything OS o el dibujo propio.
     */
    private Mono mono(String pkg) {
        File dir = new File(getCacheDir(), "figuras");
        File saved = new File(dir, pkg + "@" + stamp(pkg) + ".png");
        Bitmap b = BitmapFactory.decodeFile(saved.getPath());
        if (b != null) {
            int[] px = new int[b.getWidth() * b.getHeight()];
            b.getPixels(px, 0, b.getWidth(), 0, 0, b.getWidth(), b.getHeight());
            return Mono.of(px, b.getWidth(), b.getHeight());
        }
        Mono m = custom(pkg);
        if (m == null) m = shape(pkg);
        if (m == null) return null;
        dir.mkdirs();
        File[] old = dir.listFiles();
        if (old != null) for (File f : old)
            if (f.getName().startsWith(pkg + "@")) f.delete();
        // Se escribe aparte y se renombra, para no dejar un archivo a medias.
        File half = new File(dir, pkg + "@.tmp");
        try {
            FileOutputStream out = new FileOutputStream(half);
            try {
                bitmap(m).compress(Bitmap.CompressFormat.PNG, 100, out);
            } finally {
                out.close();
            }
            half.renameTo(saved);
        } catch (Exception ignored) {}
        return m;
    }

    /** Cambia cuando hay que volver a calcular la figura. */
    private String stamp(String pkg) {
        PackageManager pm = getPackageManager();
        long app = 0, own = 0;
        try {
            app = pm.getPackageInfo(pkg, 0).lastUpdateTime;
            own = pm.getPackageInfo(getPackageName(), 0).lastUpdateTime;
        } catch (Exception ignored) {}
        File dir = getExternalFilesDir("icons");
        return app + "-" + own + "-" + (dir == null ? 0 : new File(dir, pkg + ".png").lastModified());
    }

    /** Dibujo propio: Android/data/com.davidredz.dotos/files/icons/<paquete>.png */
    private Mono custom(String pkg) {
        File dir = getExternalFilesDir("icons");
        if (dir == null) return null;
        Bitmap image = BitmapFactory.decodeFile(new File(dir, pkg + ".png").getPath());
        if (image == null) return null;
        float k = Math.min(1f, 512f / Math.max(image.getWidth(), image.getHeight()));
        int w = Math.max(16, Math.round(image.getWidth() * k)), h = Math.max(16, Math.round(image.getHeight() * k));
        int[] px = new int[w * h];
        Bitmap.createScaledBitmap(image, w, h, true).getPixels(px, 0, w, 0, 0, w, h);
        return Mono.from(px, w, h, false);
    }

    private Mono shape(String pkg) {
        try {
            Drawable d = icon(getPackageManager().getApplicationInfo(pkg, 0));
            int n = 384;
            Bitmap full = Bitmap.createBitmap(n, n, Bitmap.Config.ARGB_8888);
            d.setBounds(0, 0, n, n);
            d.draw(new Canvas(full));
            int[] px = new int[n * n];
            full.getPixels(px, 0, n, 0, 0, n, n);
            return Mono.from(px, n, n);
        } catch (Exception e) {
            return null;
        }
    }

    /** El icono en su mayor resolución, no en la que corresponde a la densidad del TV. */
    @SuppressWarnings("deprecation")
    private Drawable icon(ApplicationInfo app) throws Exception {
        Drawable d = null;
        if (app.icon != 0) try {
            d = getPackageManager().getResourcesForApplication(app)
                    .getDrawableForDensity(app.icon, DisplayMetrics.DENSITY_XXXHIGH);
        } catch (Exception ignored) {}
        if (d == null) d = getPackageManager().getApplicationIcon(app);
        d.setFilterBitmap(true);
        return d;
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
                // En una entrada, mantener OK y soltar abre el cuadro para ponerle nombre.
                if (okDown && state.row == 2 && state.col < inputIds.size()
                        && e.getEventTime() - e.getDownTime() >= 500) renameInput(state.col);
                else if (okDown) press();
                okDown = false;
                return true;
            }
            return super.onKeyUp(code, e);
        }

        private RectF box(float x, float y, float w, float h) {
            box.set(x, y, x + w, y + h);
            return box;
        }

        private void fill(int color) {
            paint.reset();
            paint.setAntiAlias(true);
            paint.setColor(color);
        }

        @Override public void rect(float x, float y, float w, float h, float r, int color) {
            fill(color);
            canvas.drawRoundRect(box(x, y, w, h), r, r, paint);
        }

        @Override public void stroke(float x, float y, float w, float h, float r, int color, float width, boolean dashed) {
            fill(color);
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(width);
            if (dashed) paint.setPathEffect(new DashPathEffect(new float[] {5, 4}, 0));
            Path p = new Path();
            p.addRoundRect(box(x, y, w, h), r, r, Path.Direction.CW);
            canvas.drawPath(p, paint);
        }

        @Override public void circle(float cx, float cy, float r, int color) {
            fill(color);
            canvas.drawCircle(cx, cy, r, paint);
        }

        private float[] points;

        @Override public void grid(float x0, float y0, float step, float r, int color) {
            if (points == null) {
                int cols = (int) Math.ceil((Ui.WIDTH - x0) / step), rows = (int) Math.ceil((Ui.HEIGHT - y0) / step);
                points = new float[cols * rows * 2];
                for (int i = 0; i < cols * rows; i++) {
                    points[i * 2] = x0 + i % cols * step;
                    points[i * 2 + 1] = y0 + i / cols * step;
                }
            }
            fill(color);
            paint.setStrokeCap(Paint.Cap.ROUND);
            paint.setStrokeWidth(2 * r);
            canvas.drawPoints(points, paint);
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

        @Override public void cover(float x, float y, float size) {
            if (cover == null) return;
            fill(0xFFFFFFFF);
            paint.setFilterBitmap(true);
            canvas.drawBitmap(cover, null, box(x, y, size, size), paint);
        }

        @Override public void icon(String pkg, float x, float y, float size, int color) {
            float screen = Math.min(getWidth() / (float) Ui.WIDTH, getHeight() / (float) Ui.HEIGHT);
            if (!"puntos".equals(prefs().getString("icons", "lisos"))) {
                smooth(pkg, x, y, size, color);
                return;
            }
            // Cada punto ocupa un número entero de píxeles, para que todos salgan iguales.
            Bitmap b = prepared(pkg, DOTS * Math.max(1, Math.round(size * screen / DOTS)));
            if (b == null) return;
            fill(0xFFFFFFFF);
            paint.setColorFilter(new PorterDuffColorFilter(color, PorterDuff.Mode.SRC_IN));
            // Centrado y sin reescalar: un píxel del dibujo es un píxel de la pantalla.
            float side = b.getWidth() / screen;
            float left = Math.round((x + (size - side) / 2) * screen) / screen;
            float top = Math.round((y + (size - side) / 2) * screen) / screen;
            canvas.drawBitmap(b, null, box(left, top, side, side), paint);
        }

        /** Figura lisa de un solo color, el estilo por defecto. */
        private void smooth(String pkg, float x, float y, float size, int color) {
            Bitmap b = prepared(pkg, 0);
            if (b == null) return;
            // Figuras anchas y cuadradas pesan parecido dentro de la tarjeta.
            float side = size * 0.68f;
            float k = (float) Math.min(Math.min(side * 1.2f / b.getWidth(), side / b.getHeight()),
                    Math.sqrt(side * side * 0.72f / (b.getWidth() * b.getHeight())));
            float w = b.getWidth() * k, h = b.getHeight() * k;
            float left = x + (size - w) / 2, top = y + (size - h) / 2;
            fill(0xFFFFFFFF);
            paint.setFilterBitmap(true);
            paint.setColorFilter(new PorterDuffColorFilter(color, PorterDuff.Mode.SRC_IN));
            canvas.drawBitmap(b, null, box(left, top, w, h), paint);
        }

        /**
         * El icono listo para dibujar; px mayor que 0 lo pide en matriz de puntos.
         * Devuelve null mientras se prepara en segundo plano.
         */
        private Bitmap prepared(final String pkg, final int px) {
            Bitmap b = icons.get(pkg);
            if (b != null || icons.containsKey(pkg) || !pending.add(pkg)) return b;
            final int asked = generation;
            worker.execute(new Runnable() {
                @Override public void run() {
                    Bitmap made = null;
                    try {
                        Mono m = mono(pkg);
                        if (m != null && px > 0) made = matrix(m, px);
                        else if (m != null) {
                            made = bitmap(m);
                            // Al reducirlo en pantalla, los niveles intermedios evitan los dientes de sierra.
                            made.setHasMipMap(true);
                        }
                    } catch (RuntimeException ignored) {}
                    final Bitmap result = made;
                    handler.post(new Runnable() {
                        @Override public void run() {
                            if (asked != generation) return;
                            pending.remove(pkg);
                            icons.put(pkg, result);
                            invalidate();
                        }
                    });
                }
            });
            return null;
        }

        /** La figura de la app en 44 x 44 puntos. Se dibuja una sola vez por app. */
        private Bitmap matrix(Mono m, int px) {
            if (px < DOTS) return null;
            boolean[] on = m.dots(DOTS);
            Bitmap out = Bitmap.createBitmap(px, px, Bitmap.Config.ARGB_8888);
            Canvas c = new Canvas(out);
            Paint dot = new Paint(Paint.ANTI_ALIAS_FLAG);
            dot.setColor(0xFFFFFFFF);
            float cell = px / (float) DOTS;
            for (int i = 0; i < on.length; i++)
                if (on[i]) c.drawCircle((i % DOTS + 0.5f) * cell, (i / DOTS + 0.5f) * cell, cell * 0.45f, dot);
            return out;
        }
    }
}
