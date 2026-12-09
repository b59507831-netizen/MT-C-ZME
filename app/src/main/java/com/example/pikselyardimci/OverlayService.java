package com.example.pikselyardimci;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.Service;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Intent;
import android.graphics.PixelFormat;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.os.IBinder;
import android.provider.Settings;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.WindowManager;
import android.widget.*;
import java.io.File;

public class OverlayService extends Service {
    static OverlayService inst;

    private WindowManager wm;
    private TextView icon, nameTv, selInfo, summary;
    private WindowManager.LayoutParams iconLp, panelLp;
    private LinearLayout panel, listBox;
    private PixelGridView grid;
    private File[] files = new File[0];
    private ImageAnalyzer.Result res;
    private int[] pal;
    private int idx = 0;
    private boolean panelShown;

    @Override public IBinder onBind(Intent i) { return null; }

    @Override public int onStartCommand(Intent i, int f, int id) {
        startNotification();
        inst = this;
        if (icon == null) startOverlay();
        return START_STICKY;
    }

    @Override public void onDestroy() {
        inst = null;
        hidePanel();
        if (icon != null) { try { wm.removeView(icon); } catch (Exception ignored) { } icon = null; }
        super.onDestroy();
    }

    private int dp(int v) { return (int) (v * getResources().getDisplayMetrics().density); }
    private int type() {
        return Build.VERSION.SDK_INT >= 26 ? WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
                : WindowManager.LayoutParams.TYPE_PHONE;
    }

    private void startNotification() {
        NotificationManager nm = (NotificationManager) getSystemService(NOTIFICATION_SERVICE);
        Notification.Builder b;
        if (Build.VERSION.SDK_INT >= 26) {
            nm.createNotificationChannel(new NotificationChannel("piksel", "Piksel Yardımcı", NotificationManager.IMPORTANCE_LOW));
            b = new Notification.Builder(this, "piksel");
        } else {
            b = new Notification.Builder(this);
        }
        b.setSmallIcon(R.drawable.ic_launcher).setContentTitle("Piksel Yardımcı").setContentText("Piksel Yardımcı çalışıyor");
        startForeground(1, b.build());
    }

    void setIconVisible(boolean v) { if (icon != null) icon.setVisibility(v ? View.VISIBLE : View.GONE); }

    private TextView tv(String s, int sp) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextSize(sp);
        t.setTextColor(0xFFFFFFFF);
        return t;
    }

    private Button btn(String s, View.OnClickListener l) {
        Button b = new Button(this);
        b.setText(s);
        b.setTextSize(12);
        b.setAllCaps(false);
        b.setOnClickListener(l);
        return b;
    }

    private void drag(View handle, final WindowManager.LayoutParams lp, final View target, final Runnable click) {
        handle.setOnTouchListener(new View.OnTouchListener() {
            float dx, dy; int sx, sy; boolean moved;
            @Override public boolean onTouch(View v, MotionEvent e) {
                switch (e.getAction()) {
                    case MotionEvent.ACTION_DOWN:
                        dx = e.getRawX(); dy = e.getRawY(); sx = lp.x; sy = lp.y; moved = false;
                        return true;
                    case MotionEvent.ACTION_MOVE: {
                        float mx = e.getRawX() - dx, my = e.getRawY() - dy;
                        if (Math.abs(mx) > 10 || Math.abs(my) > 10) moved = true;
                        lp.x = sx + (int) mx; lp.y = sy + (int) my;
                        try { wm.updateViewLayout(target, lp); } catch (Exception ignored) { }
                        return true;
                    }
                    case MotionEvent.ACTION_UP:
                        if (!moved && click != null) click.run();
                        return true;
                }
                return false;
            }
        });
    }

    private void startOverlay() {
        if (!Settings.canDrawOverlays(this)) { stopSelf(); return; }
        wm = (WindowManager) getSystemService(WINDOW_SERVICE);
        icon = new TextView(this);
        icon.setText("P");
        icon.setTextSize(22);
        icon.setTextColor(0xFFFFFFFF);
        icon.setGravity(Gravity.CENTER);
        GradientDrawable bg = new GradientDrawable();
        bg.setShape(GradientDrawable.OVAL);
        bg.setColor(0xFF3F7D3A);
        icon.setBackground(bg);
        iconLp = new WindowManager.LayoutParams(dp(56), dp(56), type(),
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE, PixelFormat.TRANSLUCENT);
        iconLp.gravity = Gravity.TOP | Gravity.START;
        iconLp.x = 0; iconLp.y = dp(200);
        wm.addView(icon, iconLp);
        drag(icon, iconLp, icon, new Runnable() {
            @Override public void run() { if (panelShown) hidePanel(); else showPanel(); }
        });
    }

    private void buildPanel() {
        panel = new LinearLayout(this);
        panel.setOrientation(LinearLayout.VERTICAL);
        panel.setPadding(dp(8), dp(8), dp(8), dp(8));
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(0xEE202020);
        bg.setCornerRadius(dp(10));
        panel.setBackground(bg);

        TextView head = tv("Piksel Yardımcı  (buradan sürükle)", 14);
        head.setPadding(0, 0, 0, dp(6));
        panel.addView(head);
        drag(head, panelLp, panel, null);

        LinearLayout nav = new LinearLayout(this);
        nav.setGravity(Gravity.CENTER_VERTICAL);
        nav.addView(btn("◀", new View.OnClickListener() { @Override public void onClick(View v) { idx--; load(); } }));
        nameTv = tv("", 12);
        nameTv.setGravity(Gravity.CENTER);
        nav.addView(nameTv, new LinearLayout.LayoutParams(0, -2, 1));
        nav.addView(btn("▶", new View.OnClickListener() { @Override public void onClick(View v) { idx++; load(); } }));
        panel.addView(nav);

        grid = new PixelGridView(this);
        grid.setCellListener(new PixelGridView.CellListener() {
            @Override public void onCell(int i) {
                if (res == null) return;
                int rgb = res.px[i] & 0xFFFFFF;
                for (ImageAnalyzer.Entry e : res.entries) if (e.rgb == rgb) { select(e); return; }
            }
        });
        LinearLayout.LayoutParams glp = new LinearLayout.LayoutParams(dp(240), dp(240));
        glp.gravity = Gravity.CENTER_HORIZONTAL;
        panel.addView(grid, glp);

        selInfo = tv("Bir renge dokun: hex kodu burada görünür.", 12);
        panel.addView(selInfo);
        summary = tv("", 11);
        panel.addView(summary);

        ScrollView sv = new ScrollView(this);
        listBox = new LinearLayout(this);
        listBox.setOrientation(LinearLayout.VERTICAL);
        sv.addView(listBox);
        panel.addView(sv, new LinearLayout.LayoutParams(-1, dp(150)));

        LinearLayout bar = new LinearLayout(this);
        bar.addView(btn("Hepsini otomatik boya", new View.OnClickListener() { @Override public void onClick(View v) { paint(-1); } }), new LinearLayout.LayoutParams(0, -2, 2));
        bar.addView(btn("Alanı ayarla", new View.OnClickListener() { @Override public void onClick(View v) { calibrate(); } }), new LinearLayout.LayoutParams(0, -2, 1));
        bar.addView(btn("Kapat", new View.OnClickListener() { @Override public void onClick(View v) { hidePanel(); } }), new LinearLayout.LayoutParams(0, -2, 1));
        panel.addView(bar);
    }

    private void showPanel() {
        if (panelShown) return;
        if (panelLp == null) {
            panelLp = new WindowManager.LayoutParams(dp(290), WindowManager.LayoutParams.WRAP_CONTENT, type(),
                    WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE, PixelFormat.TRANSLUCENT);
            panelLp.gravity = Gravity.TOP | Gravity.START;
            panelLp.x = dp(20); panelLp.y = dp(60);
        }
        if (panel == null) buildPanel();
        load();
        wm.addView(panel, panelLp);
        panelShown = true;
    }

    private void hidePanel() {
        if (panelShown && panel != null) {
            try { wm.removeView(panel); } catch (Exception ignored) { }
        }
        panelShown = false;
    }

    /** Boyut her yüklemede tercihlerden okunur; analiz de, boyama da aynı n'yi kullanır. */
    private void load() {
        files = ImageStore.list(this);
        pal = PaletteStore.load(this);
        listBox.removeAllViews();
        if (files.length == 0) {
            res = null;
            grid.setResult(null);
            nameTv.setText("Henüz resim yok. Uygulamayı açıp \"Resim ekle\" ile yükle.");
            summary.setText("");
            return;
        }
        if (idx >= files.length) idx = 0;
        if (idx < 0) idx = files.length - 1;
        int n = PaletteStore.size(this);
        res = ImageAnalyzer.analyze(files[idx].getAbsolutePath(), n, pal);
        if (res == null) {
            grid.setResult(null);
            nameTv.setText("Resim açılamadı");
            summary.setText("");
            return;
        }
        nameTv.setText("Resim " + (idx + 1) + "/" + files.length + "  Boyut: " + n + "×" + n);
        grid.setResult(res);
        String s = "Toplam " + res.total + " piksel: " + res.painted + " otomatik, " + res.custom
                + " özel renk (atlanır), " + res.transparent + " şeffaf (boş). Izgara: " + (n * n) + " hücre.";
        if (res.srcW != n || res.srcH != n)
            s += "\nUyarı: resim " + res.srcW + "×" + res.srcH + ", " + n + "×" + n + "'e ölçeklendi.";
        summary.setText(s);
        selInfo.setText("Bir renge dokun: hex kodu burada görünür.");

        for (final ImageAnalyzer.Entry e : res.entries) {
            LinearLayout row = new LinearLayout(this);
            row.setGravity(Gravity.CENTER_VERTICAL);
            View sw = new View(this);
            sw.setBackgroundColor(0xFF000000 | e.rgb);
            row.addView(sw, new LinearLayout.LayoutParams(dp(26), dp(26)));
            String info = e.hex + "  " + e.cells.size() + " px  "
                    + (e.palIdx >= 0 ? "→ S" + (e.palIdx / PaletteStore.cols(this) + 1) + " C" + (e.palIdx % PaletteStore.cols(this) + 1) : "özel");
            TextView t = tv(info, 12);
            t.setPadding(dp(6), 0, 0, 0);
            t.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) { select(e); } });
            row.addView(t, new LinearLayout.LayoutParams(0, -2, 1));
            Button b = btn("Boya", new View.OnClickListener() { @Override public void onClick(View v) { paint(e.rgb); } });
            b.setEnabled(e.palIdx >= 0);
            row.addView(b);
            listBox.addView(row);
        }
    }

    private void select(ImageAnalyzer.Entry e) {
        grid.setHighlight(e.rgb);
        ClipboardManager cm = (ClipboardManager) getSystemService(CLIPBOARD_SERVICE);
        cm.setPrimaryClip(ClipData.newPlainText("hex", e.hex));
        selInfo.setText("HEX: " + e.hex + "  " + e.cells.size() + " piksel (kopyalandı)");
    }

    private void paint(int only) {
        if (res == null) return;
        if (PaintService.instance == null) {
            Toast.makeText(this, "Önce Erişilebilirlik ayarlarında \"Piksel Yardımcı\" hizmetini aç", Toast.LENGTH_LONG).show();
            Intent i = new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS);
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            startActivity(i);
            return;
        }
        if (!PaletteStore.p(this).contains("canL")) {
            Toast.makeText(this, "Önce \"Alanı ayarla\" ile çizim alanını ve paleti işaretle", Toast.LENGTH_LONG).show();
            return;
        }
        hidePanel();
        PaintService.instance.start(res, pal, only);
    }

    /** 4 dokunuş: alan sol üst, alan sağ alt, palet ilk hücre merkezi, palet son hücre merkezi. */
    private void calibrate() {
        hidePanel();
        final String[] prompts = {
                "1/4  Çizim alanının SOL ÜST köşesine dokun",
                "2/4  Çizim alanının SAĞ ALT köşesine dokun",
                "3/4  Paletteki İLK rengin (sol üst) ortasına dokun",
                "4/4  Paletteki SON rengin (sağ alt) ortasına dokun"};
        final float[] v = new float[8];
        final int[] k = {0};
        final FrameLayout f = new FrameLayout(this);
        f.setBackgroundColor(0x44000000);
        final TextView t = tv(prompts[0], 18);
        t.setBackgroundColor(0xCC000000);
        t.setPadding(dp(12), dp(12), dp(12), dp(12));
        f.addView(t, new FrameLayout.LayoutParams(-2, -2, Gravity.CENTER));
        f.setOnTouchListener(new View.OnTouchListener() {
            @Override public boolean onTouch(View view, MotionEvent e) {
                if (e.getAction() != MotionEvent.ACTION_DOWN) return true;
                v[k[0] * 2] = e.getRawX();
                v[k[0] * 2 + 1] = e.getRawY();
                k[0]++;
                if (k[0] < 4) { t.setText(prompts[k[0]]); return true; }
                PaletteStore.p(OverlayService.this).edit()
                        .putFloat("canL", Math.min(v[0], v[2])).putFloat("canT", Math.min(v[1], v[3]))
                        .putFloat("canR", Math.max(v[0], v[2])).putFloat("canB", Math.max(v[1], v[3]))
                        .putFloat("palX0", v[4]).putFloat("palY0", v[5])
                        .putFloat("palX1", v[6]).putFloat("palY1", v[7]).apply();
                try { wm.removeView(f); } catch (Exception ignored) { }
                Toast.makeText(OverlayService.this, "Alan ve palet ayarlandı", Toast.LENGTH_SHORT).show();
                return true;
            }
        });
        WindowManager.LayoutParams lp = new WindowManager.LayoutParams(-1, -1, type(),
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
                PixelFormat.TRANSLUCENT);
        wm.addView(f, lp);
    }
}
