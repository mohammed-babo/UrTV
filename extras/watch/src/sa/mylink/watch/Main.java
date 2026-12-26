package sa.mylink.watch;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.DialogInterface;
import android.graphics.Color;
import android.os.Bundle;
import android.os.SystemClock;
import android.text.InputType;
import android.view.InputDevice;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.webkit.ValueCallback;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceRequest;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.Toast;

/**
 * Shows the saved link full screen. Two ways to move, switched from the menu (long OK, Menu, or Play/Pause):
 *  - frame: the arrows jump from link to link, a blue frame shows which (res/raw/nav.js);
 *  - pointer: the arrows move a pointer, the pointer at an edge scrolls.
 * OK opens / clicks, Back goes back a page and then closes.
 */
public class Main extends Activity {
    private WebView web;
    private Cursor cursor;
    private FrameLayout root;
    private View fullView;
    private WebChromeClient.CustomViewCallback fullCallback;
    private AlertDialog dialog;
    private String loaded = "", nav;
    private boolean longOk, pointer;

    private static FrameLayout.LayoutParams fill() {
        return new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT);
    }

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        root = new FrameLayout(this);
        root.setBackgroundColor(Color.BLACK);
        web = new WebView(this);
        web.setBackgroundColor(Color.BLACK);
        WebSettings s = web.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        s.setMediaPlaybackRequiresUserGesture(false);
        s.setLoadWithOverviewMode(true);
        s.setUseWideViewPort(true);
        web.setWebViewClient(new WebViewClient() {
            @Override public boolean shouldOverrideUrlLoading(WebView v, WebResourceRequest r) {
                String scheme = r.getUrl().getScheme();
                return !("http".equals(scheme) || "https".equals(scheme));   // stay inside; ignore app links
            }
        });
        web.setWebChromeClient(new WebChromeClient() {   // full-screen video
            @Override public void onShowCustomView(View view, CustomViewCallback cb) {
                if (fullView != null) { cb.onCustomViewHidden(); return; }
                fullView = view;
                fullCallback = cb;
                root.addView(view, fill());
                web.setVisibility(View.GONE);
                cursor.setVisibility(View.GONE);
            }
            @Override public void onHideCustomView() { exitFull(); }
        });
        nav = readNav();
        cursor = new Cursor(this);
        root.addView(web, fill());
        root.addView(cursor, fill());
        setContentView(root);
        pointer = getSharedPreferences("link", MODE_PRIVATE).getBoolean("pointer", false);
        cursor.setVisibility(pointer ? View.VISIBLE : View.GONE);
    }

    @Override protected void onResume() {
        super.onResume();
        web.onResume();
        String url = getSharedPreferences("link", MODE_PRIVATE).getString("url", "");
        if (url.isEmpty()) askLink();
        else if (!url.equals(loaded)) open(url);   // a new link was set: start from it
    }

    @Override protected void onPause() { web.onPause(); super.onPause(); }

    @Override protected void onStop() {   // never come back to a forgotten box: it would take the arrows
        if (dialog != null && dialog.isShowing()) dialog.dismiss();
        super.onStop();
    }

    private void open(String url) {
        loaded = url;
        web.clearHistory();
        web.loadUrl(url);
    }

    // ---- the menu (long OK / Menu) ----

    private void menu() {
        if (dialog != null && dialog.isShowing()) return;
        String[] items = { pointer ? "التنقل بالإطار الأزرق" : "التنقل بالمؤشر", "تغيير الرابط", "تحديث الصفحة" };
        dialog = new AlertDialog.Builder(this)
            .setItems(items, new DialogInterface.OnClickListener() {
                @Override public void onClick(DialogInterface d, int which) {
                    if (which == 0) setPointer(!pointer);
                    else if (which == 1) { dialog = null; askLink(); }
                    else web.reload();
                }
            })
            .show();
    }

    private void setPointer(boolean on) {
        pointer = on;
        getSharedPreferences("link", MODE_PRIVATE).edit().putBoolean("pointer", on).apply();
        cursor.setVisibility(on ? View.VISIBLE : View.GONE);
        if (on) {
            cursor.invalidate();
            web.evaluateJavascript("window.__nav&&(__nav.cur=null,__nav.place())", null);
        } else {
            move("down");
        }
        Toast.makeText(this, on ? "المؤشر: الأسهم تحرّكه و OK يضغط" : "الإطار: الأسهم تنقلك بين الروابط", Toast.LENGTH_SHORT).show();
    }

    private void askLink() {
        if (dialog != null && dialog.isShowing()) return;
        final EditText field = new EditText(this);
        field.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_URI);
        field.setSingleLine(true);
        field.setText(getSharedPreferences("link", MODE_PRIVATE).getString("url", "https://"));
        field.setSelection(field.getText().length());
        dialog = new AlertDialog.Builder(this)
            .setTitle("رابط المشاهدة")
            .setView(field)
            .setPositiveButton("افتح", new DialogInterface.OnClickListener() {
                @Override public void onClick(DialogInterface d, int w) {
                    String u = field.getText().toString().trim();
                    if (u.isEmpty()) return;
                    if (!u.startsWith("http://") && !u.startsWith("https://")) u = "https://" + u;
                    getSharedPreferences("link", MODE_PRIVATE).edit().putString("url", u).commit();
                    open(u);
                }
            })
            .setNegativeButton("إلغاء", null)
            .show();
    }

    private void exitFull() {
        if (fullView == null) return;
        root.removeView(fullView);
        fullView = null;
        web.setVisibility(View.VISIBLE);
        if (pointer) cursor.setVisibility(View.VISIBLE);
        if (fullCallback != null) fullCallback.onCustomViewHidden();
        fullCallback = null;
    }

    // ---- the frame ----

    private String readNav() {
        try (java.io.InputStream in = getResources().openRawResource(R.raw.nav)) {
            java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream();
            byte[] b = new byte[8192];
            for (int n; (n = in.read(b)) > 0; ) out.write(b, 0, n);
            return out.toString("UTF-8");
        } catch (java.io.IOException e) {
            return "";
        }
    }

    private void move(String dir) {
        web.evaluateJavascript(nav + ";window.__nav&&__nav.move('" + dir + "')", null);
    }

    private void scrollPage(int sign) {
        web.evaluateJavascript(nav + ";window.__nav&&__nav.scroll(" + sign + "*innerHeight*0.85)", null);
    }

    /** OK in frame mode: a real tap in the middle of the framed thing (so text boxes get the keyboard too). */
    private void press() {
        web.evaluateJavascript(nav + ";window.__nav?__nav.center():''", new ValueCallback<String>() {
            @Override public void onReceiveValue(String v) {
                v = v == null ? "" : v.replace("\"", "");
                String[] xy = v.split(",");
                if (xy.length != 2) { move("down"); return; }   // nothing framed yet: frame the first thing
                float k = web.getScale();
                tap(Float.parseFloat(xy[0]) * k, Float.parseFloat(xy[1]) * k);
            }
        });
    }

    // ---- the pointer ----

    private void pointerMove(int dx, int dy, int repeat) {
        int w = root.getWidth(), h = root.getHeight();
        if (cursor.x < 0) { cursor.x = w / 2f; cursor.y = h / 2f; }
        float step = Math.min(w / 110f + repeat * w / 300f, w / 22f);
        float nx = cursor.x + dx * step, ny = cursor.y + dy * step, m = h / 60f;
        if (ny < m) { pointerScroll(0, -h / 4); ny = m; }
        else if (ny > h - m) { pointerScroll(0, h / 4); ny = h - m; }
        if (nx < m) { pointerScroll(-w / 4, 0); nx = m; }
        else if (nx > w - m) { pointerScroll(w / 4, 0); nx = w - m; }
        cursor.x = nx;
        cursor.y = ny;
        cursor.invalidate();
    }

    /** Scrolls whatever can scroll under the pointer (a box in the page, else the page). */
    private void pointerScroll(int dx, int dy) {
        float k = web.getScale();
        web.evaluateJavascript("(function(x,y,dx,dy){var e=document.elementFromPoint(x,y);"
            + "while(e&&e!==document.body&&e!==document.documentElement){var s=getComputedStyle(e);"
            + "if((dy&&e.scrollHeight>e.clientHeight+2&&/(auto|scroll)/.test(s.overflowY))||"
            + "(dx&&e.scrollWidth>e.clientWidth+2&&/(auto|scroll)/.test(s.overflowX))){e.scrollBy(dx,dy);return;}"
            + "e=e.parentElement;}window.scrollBy(dx,dy);})(" + (int) (cursor.x / k) + "," + (int) (cursor.y / k)
            + "," + (int) (dx / k) + "," + (int) (dy / k) + ")", null);
    }

    private void tap(float x, float y) {
        long t = SystemClock.uptimeMillis();
        MotionEvent down = MotionEvent.obtain(t, t, MotionEvent.ACTION_DOWN, x, y, 0);
        MotionEvent up = MotionEvent.obtain(t, t + 60, MotionEvent.ACTION_UP, x, y, 0);
        down.setSource(InputDevice.SOURCE_TOUCHSCREEN);
        up.setSource(InputDevice.SOURCE_TOUCHSCREEN);
        web.dispatchTouchEvent(down);
        web.dispatchTouchEvent(up);
        down.recycle();
        up.recycle();
    }

    // ---- the remote ----

    private void arrow(int dx, int dy, String dir, KeyEvent e) {
        if (pointer) pointerMove(dx, dy, e.getRepeatCount());
        else move(dir);
    }

    @Override public boolean dispatchKeyEvent(KeyEvent e) {
        int code = e.getKeyCode();
        boolean down = e.getAction() == KeyEvent.ACTION_DOWN;
        if (fullView != null) {   // video full screen: keys go to the player; Back leaves full screen
            if (code == KeyEvent.KEYCODE_BACK) { if (!down) exitFull(); return true; }
            return super.dispatchKeyEvent(e);
        }
        switch (code) {
            case KeyEvent.KEYCODE_DPAD_UP:    if (down) arrow(0, -1, "up", e); return true;
            case KeyEvent.KEYCODE_DPAD_DOWN:  if (down) arrow(0, 1, "down", e); return true;
            case KeyEvent.KEYCODE_DPAD_LEFT:  if (down) arrow(-1, 0, "left", e); return true;
            case KeyEvent.KEYCODE_DPAD_RIGHT: if (down) arrow(1, 0, "right", e); return true;
            case KeyEvent.KEYCODE_CHANNEL_UP: case KeyEvent.KEYCODE_PAGE_UP:
                if (down) scrollPage(-1);
                return true;
            case KeyEvent.KEYCODE_CHANNEL_DOWN: case KeyEvent.KEYCODE_PAGE_DOWN:
                if (down) scrollPage(1);
                return true;
            case KeyEvent.KEYCODE_MENU:
                if (!down) menu();
                return true;
            case KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE: case KeyEvent.KEYCODE_MEDIA_PLAY: case KeyEvent.KEYCODE_MEDIA_PAUSE:
                if (!down) setPointer(!pointer);
                return true;
            case KeyEvent.KEYCODE_DPAD_CENTER: case KeyEvent.KEYCODE_ENTER:
                if (down) {
                    if (e.getRepeatCount() == 0) longOk = false;
                    else if ((e.isLongPress() || e.getRepeatCount() >= 10) && !longOk) { longOk = true; menu(); }   // held ~half a second
                } else if (!longOk) {
                    if (pointer) tap(cursor.x, cursor.y);
                    else press();
                }
                return true;
            case KeyEvent.KEYCODE_BACK:
                if (!down) { if (web.canGoBack()) web.goBack(); else finish(); }
                return true;
        }
        return super.dispatchKeyEvent(e);
    }

    @Override protected void onDestroy() { root.removeAllViews(); web.destroy(); super.onDestroy(); }
}
