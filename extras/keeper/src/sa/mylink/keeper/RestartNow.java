package sa.mylink.keeper;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/** A quiet restart now, only while the TV is off (to test the weekly one). Only the box's own shell can send it (DUMP). */
public class RestartNow extends BroadcastReceiver {
    @Override public void onReceive(Context c, Intent i) {
        c.startForegroundService(new Intent(c, Awake.class).setAction(Awake.ACTION_RESTART_NOW));
    }
}
