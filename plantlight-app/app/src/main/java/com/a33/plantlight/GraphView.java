package com.a33.plantlight;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.view.View;

import java.util.Locale;

/** Simple scrolling line graph of the most recent PPFD values. */
public class GraphView extends View {

    private static final int CAPACITY = 120;   // 120 points x 5 s = 10 minutes

    private final float[] data = new float[CAPACITY];
    private int count = 0, head = 0;

    private final Paint line = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint grid = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint label = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path path = new Path();

    public GraphView(Context context) {
        super(context);
        float d = context.getResources().getDisplayMetrics().density;
        line.setColor(Color.rgb(246, 199, 68));
        line.setStyle(Paint.Style.STROKE);
        line.setStrokeWidth(2.5f * d);
        fill.setColor(Color.argb(50, 246, 199, 68));
        fill.setStyle(Paint.Style.FILL);
        grid.setColor(Color.argb(60, 255, 255, 255));
        grid.setStrokeWidth(d);
        label.setColor(Color.GRAY);
        label.setTextSize(11 * d);
        setBackgroundColor(Color.rgb(24, 36, 30));
    }

    public void add(float value) {
        data[head] = value;
        head = (head + 1) % CAPACITY;
        if (count < CAPACITY) count++;
        invalidate();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        int w = getWidth(), h = getHeight();
        float max = 100f;
        for (int i = 0; i < count; i++) max = Math.max(max, data[i]);
        max *= 1.1f;

        for (int i = 1; i <= 3; i++) {
            float y = h - h * i / 4f;
            canvas.drawLine(0, y, w, y, grid);
            canvas.drawText(String.format(Locale.US, "%.0f", max * i / 4f), 6, y - 4, label);
        }
        if (count < 2) {
            canvas.drawText("collecting...", 6, h - 8, label);
            return;
        }

        path.reset();
        int start = (head - count + CAPACITY) % CAPACITY;
        float step = (float) w / (CAPACITY - 1);
        float x0 = w - (count - 1) * step;
        for (int i = 0; i < count; i++) {
            float x = x0 + i * step;
            float y = h - (data[(start + i) % CAPACITY] / max) * h;
            if (i == 0) path.moveTo(x, y); else path.lineTo(x, y);
        }
        Path area = new Path(path);
        area.lineTo(w, h);
        area.lineTo(x0, h);
        area.close();
        canvas.drawPath(area, fill);
        canvas.drawPath(path, line);
    }
}
