package com.example.pikselyardimci;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.view.MotionEvent;
import android.view.View;

public class PixelGridView extends View {
    public interface CellListener { void onCell(int idx); }

    private ImageAnalyzer.Result r;
    private int hl = -1;
    private CellListener listener;
    private final Paint p = new Paint();

    public PixelGridView(Context c) { super(c); }

    void setResult(ImageAnalyzer.Result x) { r = x; hl = -1; invalidate(); }
    void setHighlight(int rgb) { hl = rgb; invalidate(); }
    void setCellListener(CellListener l) { listener = l; }

    @Override protected void onDraw(Canvas c) {
        if (r == null) return;
        float s = getWidth() / (float) r.n;
        p.setStyle(Paint.Style.FILL);
        for (int i = 0; i < r.n * r.n; i++) {
            int x = i % r.n, y = i / r.n;
            int col = r.px[i];
            p.setColor(col == 0 ? (((x + y) & 1) == 0 ? 0xFF555555 : 0xFF444444) : col);
            c.drawRect(x * s, y * s, (x + 1) * s, (y + 1) * s, p);
        }
        if (s >= 6) {
            p.setColor(0x33000000);
            for (int k = 0; k <= r.n; k++) {
                c.drawRect(k * s - 0.5f, 0, k * s + 0.5f, getHeight(), p);
                c.drawRect(0, k * s - 0.5f, getWidth(), k * s + 0.5f, p);
            }
        }
        if (hl >= 0) {
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(3);
            p.setColor(0xFFFFFFFF);
            for (int i = 0; i < r.n * r.n; i++) {
                if (r.px[i] != 0 && (r.px[i] & 0xFFFFFF) == hl) {
                    int x = i % r.n, y = i / r.n;
                    c.drawRect(x * s + 2, y * s + 2, (x + 1) * s - 2, (y + 1) * s - 2, p);
                }
            }
        }
    }

    @Override public boolean onTouchEvent(MotionEvent e) {
        if (r == null) return false;
        if (e.getAction() == MotionEvent.ACTION_DOWN || e.getAction() == MotionEvent.ACTION_MOVE) {
            float s = getWidth() / (float) r.n;
            int x = Math.max(0, Math.min(r.n - 1, (int) (e.getX() / s)));
            int y = Math.max(0, Math.min(r.n - 1, (int) (e.getY() / s)));
            if (listener != null && r.px[y * r.n + x] != 0) listener.onCell(y * r.n + x);
        }
        return true;
    }
}
