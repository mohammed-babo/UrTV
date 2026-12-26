package sa.mylink.keeper;

import android.app.Activity;
import android.graphics.Color;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;

/** Status, and the one place the TV may ask «السماح بتصحيح USB؟» (the first time). */
public class Main extends Activity {
    private TextView status;
    private Button run, awake;
    private final Handler ui = new Handler(Looper.getMainLooper());

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setGravity(Gravity.CENTER);
        box.setBackgroundColor(Color.BLACK);
        box.setPadding(80, 60, 80, 60);
        TextView title = new TextView(this);
        title.setText("حارس الأزرار");
        title.setTextColor(Color.WHITE);
        title.setTextSize(34);
        title.setGravity(Gravity.CENTER);
        TextView about = new TextView(this);
        about.setText("بعد ما يطفي الجهاز ويشتغل، يرجّع أزرار الريموت المعدّلة و AirPlay لحالها، ويفحصها كل ربع ساعة.\n"
            + "أول مرة: اضغط «افحص الحين»، وإذا سألك التلفزيون «السماح بتصحيح USB؟» اختر «السماح دائماً».");
        about.setTextColor(Color.LTGRAY);
        about.setTextSize(20);
        about.setGravity(Gravity.CENTER);
        about.setPadding(0, 30, 0, 30);
        status = new TextView(this);
        status.setTextColor(Color.WHITE);
        status.setTextSize(20);
        status.setGravity(Gravity.CENTER);
        status.setPadding(0, 0, 0, 30);
        run = new Button(this);
        run.setText("افحص الحين");
        run.setTextSize(22);
        run.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { checkNow(); }
        });
        box.addView(title);
        box.addView(about);
        box.addView(status);
        box.addView(run);
        awake = new Button(this);
        awake.setTextSize(20);
        awake.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                Keeper.prefs(Main.this).edit().putBoolean("awake", !Awake.wanted(Main.this)).commit();
                Awake.sync(Main.this);
                showAwake();
            }
        });
        box.addView(awake);
        setContentView(box);
        Keeper.schedule(this);
        Awake.sync(this);
        show();
        showAwake();
        run.requestFocus();
    }

    private void show() {
        String last = Keeper.prefs(this).getString("last", "");
        String text;
        if (last.isEmpty()) text = "ما فحص للحين.";
        else if (last.contains("error")) text = "آخر فحص ما زبط:\n" + last;
        else text = "شغّال ✓  آخر فحص:\n" + last;
        status.setText(text);
    }

    private void showAwake() {
        awake.setText(Awake.wanted(this)
            ? "التشغيل من الجوال: شغّال (يلقاه تطبيق Google TV وهو طافي) — اضغط للإيقاف"
            : "التشغيل من الجوال: موقّف (ينام نوم عميق) — اضغط للتشغيل");
    }

    private void checkNow() {
        run.setEnabled(false);
        status.setText("يفحص... إذا طلع سؤال «السماح بتصحيح USB؟» اختر «السماح دائماً».");
        new Thread(new Runnable() {
            @Override public void run() {
                Keeper.check(Main.this, true);
                ui.post(new Runnable() {
                    @Override public void run() {
                        run.setEnabled(true);
                        show();
                    }
                });
            }
        }).start();
    }
}
