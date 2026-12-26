package sa.mylink.watch;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.view.View;

/** The on-screen pointer moved with the remote's arrows (pointer mode). */
public class Cursor extends View {
    float x = -1, y = -1;
    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG), ring = new Paint(Paint.ANTI_ALIAS_FLAG);

    public Cursor(Context c) {
        super(c);
        fill.setColor(Color.argb(150, 255, 255, 255));
        ring.setColor(Color.argb(220, 0, 0, 0));
        ring.setStyle(Paint.Style.STROKE);
        ring.setStrokeWidth(3);
    }

    @Override protected void onDraw(Canvas c) {
        if (x < 0) { x = getWidth() / 2f; y = getHeight() / 2f; }
        float r = getHeight() / 60f;
        c.drawCircle(x, y, r, fill);
        c.drawCircle(x, y, r, ring);
    }
}
