package sa.mylink.keeper;

import android.app.job.JobInfo;
import android.app.job.JobScheduler;
import android.content.ComponentName;
import android.content.Context;
import android.content.SharedPreferences;
import android.os.Build;
import android.util.Base64;

import java.io.IOException;
import java.security.KeyPair;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/**
 * After the box restarts, brings back what does not come back by itself: Key Mapper's Expert Mode (the remapped remote
 * buttons run through it) and the AirPlay receiver. It talks to the box's own adb at 127.0.0.1:5555 with this app's key,
 * accepted once on the TV («السماح دائماً»). Only the fixed commands below are ever run.
 */
final class Keeper {
    private Keeper() { }

    static final int JOB_NOW = 1, JOB_EVERY = 2;
    private static final String HOST = "127.0.0.1";
    private static final int PORT = 5555;

    /** Expert Mode: start it when it is not running, then make sure the key maps are not left paused. */
    private static final String BUTTONS =
        "if pidof keymapper_sysbridge >/dev/null; then echo buttons=ok; else "
        + "sh /data/user_de/0/io.github.sds100.keymapper/start.sh >/dev/null 2>&1; sleep 2; "
        + "am broadcast -a io.github.sds100.keymapper.ACTION_RESUME_MAPPINGS "
        + "-n io.github.sds100.keymapper/.api.PauseMappingsBroadcastReceiver >/dev/null 2>&1; "
        + "if pidof keymapper_sysbridge >/dev/null; then echo buttons=fixed; else echo buttons=failed; fi; fi";

    /**
     * AirPlay: its server only starts from its own screen, so it is opened and the home screen put back. That flashes for a
     * few seconds, so it is done only while a home screen is in front (never over a film or an app).
     */
    private static final String AIRPLAY =
        "if pidof io.github.jqssun.airplay >/dev/null; then echo airplay=ok; else "
        + "f=$(dumpsys window 2>/dev/null | grep -m1 mCurrentFocus); "
        + "case \"$f\" in *sa.urtv.home*|*launcherx*|*null*) "
        + "am start -n io.github.jqssun.airplay/.MainActivity >/dev/null 2>&1; sleep 6; "
        + "am start -n sa.urtv.home/.MainActivity >/dev/null 2>&1; sleep 1; "
        + "if pidof io.github.jqssun.airplay >/dev/null; then echo airplay=fixed; else echo airplay=failed; fi;; "
        + "*) echo airplay=later;; esac; fi";

    /**
     * One check. {@code ask}: true only from the app's own screen, where the TV may show «السماح بتصحيح USB؟» once;
     * in the background an unknown key just fails quietly, so no prompt ever pops up on its own.
     */
    static synchronized String check(Context c, boolean ask) {   // one at a time: two at once would start Expert Mode twice
        String result;
        AdbClient adb = null;
        try {
            KeyPair keys = AdbKeys.load(c);
            adb = ask
                ? AdbClient.connect(HOST, PORT, keys, Build.VERSION.SDK_INT, 90_000, null,
                    new AdbClient.Base64Coder() {
                        @Override public String encode(byte[] b) { return Base64.encodeToString(b, Base64.NO_WRAP); }
                    })
                : AdbClient.signedIn(HOST, PORT, keys);
            if (adb == null) throw new IOException("not allowed yet: open «حارس الأزرار» once and press «السماح دائماً»");
            adb.setReadTimeout(30_000);
            result = (adb.shell(BUTTONS) + "\n" + adb.shell(AIRPLAY)).trim();
        } catch (IOException | RuntimeException e) {
            result = "error: " + e.getMessage();
        } finally {
            if (adb != null) adb.close();
        }
        String stamp = new SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.ENGLISH).format(new Date());
        prefs(c).edit().putString("last", stamp + "  " + result.replace('\n', ' ')).apply();
        return result;
    }

    /** One fixed command through the box's own adb, with the key already allowed (never asks). Returns its output, or "error: ...". */
    static String run(Context c, String command) {
        AdbClient adb = null;
        try {
            adb = AdbClient.signedIn(HOST, PORT, AdbKeys.load(c));
            if (adb == null) return "error: not allowed";
            adb.setReadTimeout(30_000);
            return adb.shell(command).trim();
        } catch (IOException | RuntimeException e) {
            return "error: " + e.getMessage();
        } finally {
            if (adb != null) adb.close();
        }
    }

    /** A connection for a long stream (key events); null when the key is not allowed. */
    static AdbClient open(Context c) throws IOException {
        AdbClient adb = AdbClient.signedIn(HOST, PORT, AdbKeys.load(c));
        if (adb != null) adb.setReadTimeout(0);
        return adb;
    }

    static SharedPreferences prefs(Context c) { return c.getSharedPreferences("keeper", Context.MODE_PRIVATE); }

    /** A check right away (it retries while the box is still starting), and one every 15 minutes, kept across restarts. */
    static void schedule(Context c) {
        JobScheduler js = c.getSystemService(JobScheduler.class);
        ComponentName svc = new ComponentName(c, Check.class);
        js.schedule(new JobInfo.Builder(JOB_NOW, svc).setOverrideDeadline(5_000).build());
        if (js.getPendingJob(JOB_EVERY) == null) {
            js.schedule(new JobInfo.Builder(JOB_EVERY, svc).setPeriodic(15 * 60 * 1000L).setPersisted(true).build());
        }
    }
}
