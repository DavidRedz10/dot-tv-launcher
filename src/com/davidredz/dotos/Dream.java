package com.davidredz.dotos;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.os.Handler;
import android.service.dreams.DreamService;
import android.view.View;

import java.util.Calendar;
import java.util.Locale;

/** Reloj en reposo. Se redibuja una vez por minuto y cambia de sitio para no marcar la pantalla. */
public class Dream extends DreamService {
    private final Handler handler = new Handler();
    private View clock;

    private final Runnable tick = new Runnable() {
        @Override public void run() {
            clock.invalidate();
            handler.postDelayed(this, 60050 - System.currentTimeMillis() % 60000);
        }
    };

    @Override public void onAttachedToWindow() {
        super.onAttachedToWindow();
        setInteractive(false);
        setFullscreen(true);
        setScreenBright(false);
        clock = new Clock(this);
        setContentView(clock);
        handler.post(tick);
    }

    @Override public void onDetachedFromWindow() {
        handler.removeCallbacks(tick);
        super.onDetachedFromWindow();
    }

    private static final class Clock extends View {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Typeface big, small;

        Clock(Context c) {
            super(c);
            big = Typeface.createFromAsset(c.getAssets(), "doto900.ttf");
            small = Typeface.createFromAsset(c.getAssets(), "doto700.ttf");
        }

        @Override protected void onDraw(Canvas c) {
            Calendar now = Calendar.getInstance();
            int minute = now.get(Calendar.MINUTE);
            float h = getHeight(), w = getWidth();
            float dx = (minute % 5 - 2) * w * 0.07f, dy = (minute % 3 - 1) * h * 0.15f;
            c.drawColor(0xFF000000);
            paint.setTextAlign(Paint.Align.CENTER);
            paint.setTypeface(big);
            paint.setTextSize(h * 0.26f);
            paint.setColor(0xFFB4B4B4);
            c.drawText(String.format(Locale.US, "%02d:%02d", now.get(Calendar.HOUR_OF_DAY), minute),
                    w / 2 + dx, h / 2 + dy, paint);
            paint.setTypeface(small);
            paint.setTextSize(h * 0.035f);
            paint.setColor(0xFF77777C);
            c.drawText(Ui.date(now), w / 2 + dx, h / 2 + dy + h * 0.08f, paint);
        }
    }
}
