package sa.mylink.watch;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/** am broadcast -n sa.mylink.watch/.SetLink -a sa.mylink.watch.SET --es url https://...  (ADB shell only) */
public class SetLink extends BroadcastReceiver {
    @Override public void onReceive(Context c, Intent i) {
        String url = i.getStringExtra("url");
        if (url == null || !(url.startsWith("https://") || url.startsWith("http://"))) {
            setResultData("error: url must start with http:// or https://");
            return;
        }
        c.getSharedPreferences("link", Context.MODE_PRIVATE).edit().putString("url", url).commit();
        setResultData("ok " + url);
    }
}
