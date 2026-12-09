package com.example.pikselyardimci;

import android.accessibilityservice.AccessibilityService;
import android.accessibilityservice.GestureDescription;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.View;
import android.view.WindowManager;
import android.view.accessibility.AccessibilityEvent;
import android.widget.Button;
import android.widget.Toast;
import java.util.ArrayList;

/**
 * Otomatik boyama. Boyut (n) boyama başlarken kopyalanır ve iş bitene kadar DEĞİŞMEZ.
 * Sayaç yalnızca dokunuş gerçekten tamamlanınca (onCompleted) artar; sonuçta
 * "boyanan / beklenen" birebir raporlanır.
 */
public class PaintService extends AccessibilityService {
    static PaintService instance;

    private final Handler h = new Handler(Looper.getMainLooper());
    private final ArrayList<float[]> q = new ArrayList<>(); // {tür(0=palet,1=piksel), x, y}
    private int idx, retries, done, failed, expected, skipped;
    private boolean stop, running;
    private Button stopBtn;
    private WindowManager wm;

    @Override protected void onServiceConnected() {
        instance = this;
        wm = (WindowManager) getSystemService(WINDOW_SERVICE);
    }

    @Override public void onAccessibilityEvent(AccessibilityEvent e) { }
    @Override public void onInterrupt() { }

    @Override public boolean onUnbind(Intent i) {
        instance = null;
        return super.onUnbind(i);
    }

    private void toast(String s) { Toast.makeText(this, s, Toast.LENGTH_LONG).show(); }

    /** only = -1 ise hepsini, değilse yalnızca o RGB rengini boyar. */
    void start(ImageAnalyzer.Result r, int[] pal, int only) {
        if (running) return;
        SharedPreferences p = PaletteStore.p(this);
        if (!p.contains("canL") || !p.contains("palX0")) {
            toast("Önce \"Alanı ayarla\" ile çizim alanını ve paleti işaretle");
            return;
        }
        float L = p.getFloat("canL", 0), T = p.getFloat("canT", 0), R = p.getFloat("canR", 0), B = p.getFloat("canB", 0);
        float x0 = p.getFloat("palX0", 0), y0 = p.getFloat("palY0", 0), x1 = p.getFloat("palX1", 0), y1 = p.getFloat("palY1", 0);
        int rows = PaletteStore.rows(this), cols = PaletteStore.cols(this);
        float cw = (R - L) / r.n, ch = (B - T) / r.n;

        q.clear();
        expected = 0;
        skipped = 0;
        for (ImageAnalyzer.Entry e : r.entries) {
            if (only >= 0 && e.rgb != only) continue;
            if (e.palIdx < 0) { skipped += e.cells.size(); continue; }
            int pr = e.palIdx / cols, pc = e.palIdx % cols;
            float px = cols > 1 ? x0 + pc * (x1 - x0) / (cols - 1) : x0;
            float py = rows > 1 ? y0 + pr * (y1 - y0) / (rows - 1) : y0;
            q.add(new float[]{0, px, py});
            for (int cell : e.cells) {
                q.add(new float[]{1, L + (cell % r.n + 0.5f) * cw, T + (cell / r.n + 0.5f) * ch});
                expected++;
            }
        }
        if (expected == 0) { toast("Boyanacak piksel yok"); return; }

        idx = 0; retries = 0; done = 0; failed = 0; stop = false; running = true;
        if (OverlayService.inst != null) OverlayService.inst.setIconVisible(false);
        showStop();
        toast("2 sn sonra boyama başlıyor (" + expected + " piksel, " + r.n + "×" + r.n + "). Çizim ekranı açık olsun!");
        h.postDelayed(new Runnable() { @Override public void run() { step(); } }, 2000);
    }

    private void step() {
        if (stop || idx >= q.size()) { finish(); return; }
        final float[] t = q.get(idx);
        Path path = new Path();
        path.moveTo(t[1], t[2]);
        GestureDescription g = new GestureDescription.Builder()
                .addStroke(new GestureDescription.StrokeDescription(path, 0, 40)).build();
        boolean ok = dispatchGesture(g, new GestureResultCallback() {
            @Override public void onCompleted(GestureDescription d) {
                if (t[0] == 1) done++;
                idx++;
                retries = 0;
                h.postDelayed(new Runnable() { @Override public void run() { step(); } }, t[0] == 0 ? 200 : 70);
            }
            @Override public void onCancelled(GestureDescription d) { retry(t); }
        }, null);
        if (!ok) retry(t);
    }

    private void retry(float[] t) {
        if (++retries < 3) {
            h.postDelayed(new Runnable() { @Override public void run() { step(); } }, 150);
            return;
        }
        retries = 0;
        if (t[0] == 0) { // palet dokunuşu başarısız: o renkteki pikselleri yanlış renkle boyama
            idx++;
            while (idx < q.size() && q.get(idx)[0] == 1) { failed++; idx++; }
        } else {
            failed++;
            idx++;
        }
        h.postDelayed(new Runnable() { @Override public void run() { step(); } }, 100);
    }

    private void finish() {
        running = false;
        hideStop();
        if (OverlayService.inst != null) OverlayService.inst.setIconVisible(true);
        String s = (stop ? "Boyama durdu: " : "Boyama bitti: ") + done + "/" + expected + " piksel boyandı";
        if (failed > 0) s += ", " + failed + " hata";
        if (skipped > 0) s += ", " + skipped + " özel renk atlandı";
        toast(s);
    }

    private void showStop() {
        stopBtn = new Button(this);
        stopBtn.setText("Durdurmak için dokun");
        stopBtn.setAllCaps(false);
        stopBtn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { stop = true; }
        });
        WindowManager.LayoutParams lp = new WindowManager.LayoutParams(
                WindowManager.LayoutParams.WRAP_CONTENT, WindowManager.LayoutParams.WRAP_CONTENT,
                WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE, PixelFormat.TRANSLUCENT);
        lp.gravity = Gravity.TOP | Gravity.END;
        try { wm.addView(stopBtn, lp); } catch (Exception ignored) { }
    }

    private void hideStop() {
        if (stopBtn != null) {
            try { wm.removeView(stopBtn); } catch (Exception ignored) { }
            stopBtn = null;
        }
    }
}
