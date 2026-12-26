package sa.mylink.keeper;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.Service;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.os.Handler;
import android.os.HandlerThread;
import android.os.IBinder;
import android.os.PowerManager;

/**
 * «التشغيل من الجوال». On this box Xiaomi forces a deep sleep (Wi-Fi off) about 10 seconds after the box goes to sleep, so the
 * Google TV phone app cannot find it any more. So the box is never left asleep:
 *  - The box goes to sleep while the TV is on (power button, or the TV was turned off): the TV gets its usual «standby» from the
 *    box, then within about 2 seconds the box is woken again quietly, with the HDMI-CEC «turn the TV on» setting switched off
 *    for those seconds so the TV stays off. The box stays awake with the TV off, on Wi-Fi.
 *  - The box goes to sleep while in that state (power pressed in the phone app, or on the box remote): it is woken with
 *    the setting on, so it turns the TV on too.
 *  - The TV is turned on with its own remote while in that state: seen from the TV's HDMI-CEC messages, back to normal.
 *  - The box's Bluetooth remote drops when the box sleeps; when the quiet wake brings it back it reconnects and, a few seconds
 *    later, sends «power» again by itself (once or more). The box's key events are followed (getevent), so a «power» from the
 *    remote that soon after a quiet wake is taken as that echo and the box stays off. A «power» from the phone app never is.
 */
public class Awake extends Service {
    private static final String CEC = "hdmi_control_one_touch_play_enabled";
    /** Wake the box without turning the TV on; the setting is always put back to on (1). */
    private static final String QUIET_WAKE =
        "settings put global " + CEC + " 0; sleep 1; input keyevent KEYCODE_WAKEUP; sleep 1; "
        + "input keyevent KEYCODE_MEDIA_PAUSE; sleep 3; settings put global " + CEC + " 1; "
        + "dumpsys power | grep -m1 mWakefulness=";
    /** Wake the box and, through HDMI-CEC, the TV. */
    private static final String WAKE_WITH_TV =
        "settings put global " + CEC + " 1; input keyevent KEYCODE_WAKEUP; sleep 1; dumpsys power | grep -m1 mWakefulness=";
    /** The latest message from the TV that it sends when it is turned on (routing / stream path / active source). */
    private static final String TV_ON_MARK =
        "dumpsys hdmi_control | grep -E '\\[R\\].*message=<(Routing Change|Set Stream Path|Request Active Source|Active Source)>' | tail -1";
    private static final long WATCH_MS = 20_000;
    /** Turn the TV off after this long with nothing playing and the remote not used (after a sleep timer paused the video). */
    static final long IDLE_MS = 15 * 60_000L;
    private static final String IDLE_STATE =
        "dumpsys power | grep mLastUserActivityTime=; "
        + "echo playing=$(( $(dumpsys media_session | grep -c 'state=PlaybackState {state=3') "
        + "+ $(dumpsys audio | grep -c 'AudioPlaybackConfiguration.*state:started') ))";
    private long playingAt = android.os.SystemClock.uptimeMillis();

    private final Runnable idle = new Runnable() {
        @Override public void run() {
            work.postDelayed(this, 60_000);
            if (!Awake.wanted(Awake.this)) return;
            String r = Keeper.run(Awake.this, IDLE_STATE);
            if (r.startsWith("error")) return;
            long now = android.os.SystemClock.uptimeMillis();
            if (!r.contains("playing=0")) { playingAt = now; return; }
            java.util.regex.Matcher m = java.util.regex.Pattern.compile("\\((\\d+) ms ago\\)").matcher(r);
            long sinceUser = m.find() ? Long.parseLong(m.group(1)) : 0;
            // weekly restart: the TV off, or (turned off with its own remote, which the box cannot see) nobody using it for an hour
            if (tvOff || (sinceUser >= 60 * 60_000L && now - playingAt >= 60 * 60_000L)) maybeRestart();
            if (tvOff) return;
            if (sinceUser >= IDLE_MS && now - playingAt >= IDLE_MS) {
                log("nothing playing and no remote for 15 min: turning the TV off");
                Keeper.run(Awake.this, "input keyevent KEYCODE_SLEEP");
            }
        }
    };

    /**
     * The box never really sleeps now, so its memory fills up over the weeks (swap was almost full after 29 days). Once a
     * week, between 4 and 5 at night, with nothing playing and the TV off (or nobody using it for an hour), it restarts quietly: HDMI-CEC «turn the TV on» is
     * switched off first so the restart does not light the TV, and it is put back 90 seconds after the box is up.
     */
    static final long RESTART_AFTER_MS = 6L * 24 * 3600_000;

    static final String ACTION_RESTART_NOW = "sa.mylink.keeper.RESTART_NOW";

    private void maybeRestart() {
        int hour = java.util.Calendar.getInstance().get(java.util.Calendar.HOUR_OF_DAY);
        if (hour != 4 || android.os.SystemClock.elapsedRealtime() < RESTART_AFTER_MS) return;
        quietRestart("weekly");
    }

    private void quietRestart(String why) {
        log("quiet restart (" + why + ")");
        Keeper.prefs(this).edit().putBoolean("quietBoot", true).commit();
        Keeper.run(this, "settings put global " + CEC + " 0; sleep 1; svc power reboot");
    }

    private PowerManager.WakeLock cpu, screen;
    private HandlerThread thread;
    private Handler work;
    private volatile boolean tvOff;
    private String mark = "";
    private long quietAt;
    private int echoes;
    private static final long ECHO_MS = 15_000;
    private static final int MAX_ECHOES = 4;
    /** When the box's own Bluetooth remote last sent «power» (uptime ms, the clock key events use). */
    private volatile long remotePowerAt = -1_000_000;
    private volatile boolean running = true;
    private Thread keys;

    static boolean wanted(Context c) { return Keeper.prefs(c).getBoolean("awake", true); }

    static void sync(Context c) {
        Intent i = new Intent(c, Awake.class);
        if (wanted(c)) c.startForegroundService(i); else c.stopService(i);
    }

    private final BroadcastReceiver screenOff = new BroadcastReceiver() {
        @Override public void onReceive(Context c, Intent i) {
            cpu.acquire(30_000);   // stay up while it is handled (the forced deep sleep comes ~10 s later)
            work.post(new Runnable() { @Override public void run() { onSleep(); } });
        }
    };

    private final Runnable watch = new Runnable() {
        @Override public void run() {
            if (!tvOff) return;
            String now = Keeper.run(Awake.this, TV_ON_MARK);
            if (!now.startsWith("error") && !now.equals(mark)) {
                log("tv turned on by its own remote");
                setTvOff(false);
                return;
            }
            work.postDelayed(this, WATCH_MS);
        }
    };

    @Override public void onCreate() {
        super.onCreate();
        NotificationManager nm = getSystemService(NotificationManager.class);
        nm.createNotificationChannel(new NotificationChannel("awake", "التشغيل من الجوال", NotificationManager.IMPORTANCE_MIN));
        Notification n = new Notification.Builder(this, "awake")
            .setSmallIcon(R.drawable.icon)
            .setContentTitle("حارس الأزرار")
            .setContentText("التشغيل من الجوال: الجهاز يبقى على الواي فاي وهو طافي")
            .build();
        startForeground(1, n);
        PowerManager pm = getSystemService(PowerManager.class);
        cpu = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "keeper:handle");
        cpu.setReferenceCounted(false);
        @SuppressWarnings("deprecation")
        PowerManager.WakeLock s = pm.newWakeLock(PowerManager.SCREEN_DIM_WAKE_LOCK, "keeper:tvoff");
        screen = s;
        screen.setReferenceCounted(false);
        thread = new HandlerThread("awake");
        thread.start();
        work = new Handler(thread.getLooper());
        registerReceiver(screenOff, new IntentFilter(Intent.ACTION_SCREEN_OFF));
        keys = new Thread(new Runnable() { @Override public void run() { followKeys(); } }, "keys");
        keys.start();
        work.postDelayed(idle, 60_000);
        final boolean quietBoot = Keeper.prefs(this).getBoolean("quietBoot", false);
        final Runnable restoreCec = new Runnable() { @Override public void run() {
            Keeper.run(Awake.this, "settings put global " + CEC + " 1");
            Keeper.prefs(Awake.this).edit().putBoolean("quietBoot", false).apply();
        } };
        if (quietBoot) {
            // after a quiet restart the TV is off and the box awake: the same state as after a turn-off
            work.post(new Runnable() { @Override public void run() {
                mark = Keeper.run(Awake.this, TV_ON_MARK);
                setTvOff(true);
                work.postDelayed(watch, WATCH_MS);
                log("back from a quiet restart, TV left off");
            } });
            work.postDelayed(restoreCec, 90_000);
        } else {
            // in case the box was left with the setting off (the app was stopped in the middle)
            work.post(restoreCec);
        }
    }

    private void onSleep() {
        try { Thread.sleep(400); } catch (InterruptedException e) { }   // let the key event that caused it arrive
        long now = android.os.SystemClock.elapsedRealtime();
        boolean byRemote = android.os.SystemClock.uptimeMillis() - remotePowerAt < 4_000;
        boolean echo = tvOff && byRemote && now - quietAt < ECHO_MS && echoes < MAX_ECHOES;
        if (!tvOff || echo) {
            String r = Keeper.run(this, QUIET_WAKE);
            if (!r.contains("Awake")) r = Keeper.run(this, QUIET_WAKE);   // the first wake key can be lost
            log((echo ? "remote echo, quiet wake again: " : "quiet wake: ") + r);
            if (r.contains("Awake")) {
                if (!echo) { mark = Keeper.run(this, TV_ON_MARK); echoes = 0; } else echoes++;
                quietAt = android.os.SystemClock.elapsedRealtime();
                setTvOff(true);
                work.postDelayed(watch, WATCH_MS);
            }
        } else {
            String r = Keeper.run(this, WAKE_WITH_TV);
            log("wake with tv (" + (byRemote ? "remote" : "phone app") + "): " + r);
            setTvOff(false);
        }
        if (cpu.isHeld()) cpu.release();
    }

    /** Follows the box's key events and notes «power» from its Bluetooth remote («Xiaomi RC ...»). Reconnects if dropped. */
    private void followKeys() {
        final java.util.Map<String, String> names = new java.util.HashMap<>();
        final String[] adding = { null };
        while (running) {
            AdbClient adb = null;
            try {
                adb = Keeper.open(this);
                if (adb == null) throw new java.io.IOException("not allowed");
                adb.stream("getevent -lt", new AdbClient.Lines() {
                    @Override public void line(String s) {
                        if (s.startsWith("add device")) {
                            adding[0] = s.substring(s.indexOf("/dev/")).trim();
                        } else if (adding[0] != null && s.trim().startsWith("name:")) {
                            names.put(adding[0], s.substring(s.indexOf(':') + 1).trim());
                            adding[0] = null;
                        } else if (s.contains("KEY_POWER") && s.contains("DOWN")) {
                            int a = s.indexOf(']'), b = s.indexOf(':', a);
                            String dev = a > 0 && b > a ? s.substring(a + 1, b).trim() : "";
                            String name = names.get(dev);
                            if (name != null && name.contains("Xiaomi RC")) {
                                try {
                                    double t = Double.parseDouble(s.substring(s.indexOf('[') + 1, a).trim());
                                    remotePowerAt = (long) (t * 1000);
                                } catch (RuntimeException e) {
                                    remotePowerAt = android.os.SystemClock.uptimeMillis();
                                }
                            }
                        }
                    }
                });
            } catch (java.io.IOException | RuntimeException e) {
                log("keys: " + e.getMessage());
            } finally {
                if (adb != null) adb.close();
            }
            try { Thread.sleep(5_000); } catch (InterruptedException e) { return; }
        }
    }

    /** While the TV is off the box is kept from its own 10-minute sleep timer (that sleep would deep-sleep it again). */
    private void setTvOff(boolean off) {
        tvOff = off;
        work.removeCallbacks(watch);
        if (off) screen.acquire(); else if (screen.isHeld()) screen.release();
    }

    private void log(String s) { android.util.Log.i("keeper", s); }

    @Override public int onStartCommand(Intent i, int flags, int id) {
        if (!wanted(this)) { stopSelf(); return START_NOT_STICKY; }
        if (i != null && ACTION_RESTART_NOW.equals(i.getAction())) {
            work.post(new Runnable() { @Override public void run() {
                quietRestart("asked");
            } });
        }
        return START_STICKY;
    }

    @Override public void onDestroy() {
        running = false;
        keys.interrupt();
        unregisterReceiver(screenOff);
        if (cpu.isHeld()) cpu.release();
        if (screen.isHeld()) screen.release();
        thread.quitSafely();
        super.onDestroy();
    }

    @Override public IBinder onBind(Intent i) { return null; }
}
