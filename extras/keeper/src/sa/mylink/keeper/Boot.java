package sa.mylink.keeper;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/** The box finished starting (or this app was updated): check now, and keep checking every 15 minutes. */
public class Boot extends BroadcastReceiver {
    @Override public void onReceive(Context c, Intent i) {
        Keeper.schedule(c);
        Awake.sync(c);
    }
}
