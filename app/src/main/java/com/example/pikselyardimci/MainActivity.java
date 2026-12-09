package com.example.pikselyardimci;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ClipData;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Color;
import android.graphics.drawable.BitmapDrawable;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.text.InputType;
import android.view.View;
import android.widget.*;
import java.io.File;

public class MainActivity extends Activity {
    static final int REQ_PICK = 1;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        if (Build.VERSION.SDK_INT >= 33 && checkSelfPermission("android.permission.POST_NOTIFICATIONS") != PackageManager.PERMISSION_GRANTED)
            requestPermissions(new String[]{"android.permission.POST_NOTIFICATIONS"}, 2);
    }

    @Override protected void onResume() { super.onResume(); build(); }

    private int dp(int v) { return (int) (v * getResources().getDisplayMetrics().density); }

    private TextView tv(String s, int sp) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextSize(sp);
        t.setPadding(0, dp(6), 0, dp(2));
        return t;
    }

    private Button btn(String s, final Runnable r) {
        Button b = new Button(this);
        b.setText(s);
        b.setAllCaps(false);
        b.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) { r.run(); } });
        return b;
    }

    private void build() {
        ScrollView sv = new ScrollView(this);
        LinearLayout l = new LinearLayout(this);
        l.setOrientation(LinearLayout.VERTICAL);
        l.setPadding(dp(16), dp(16), dp(16), dp(32));
        sv.addView(l);

        l.addView(tv("Piksel Yardımcı", 24));
        l.addView(tv("1) Resim ekle  2) Boyutu seç  3) Yüzen simgeyi başlat  4) Erişilebilirlik iznini aç  "
                + "5) Oyunda çizim ekranını aç, simgeye dokun, \"Alanı ayarla\" ile alanı ve paleti işaretle  "
                + "6) Resmi seç, \"Hepsini otomatik boya\"ya bas.", 14));

        // Boyut: yalnızca kullanıcı değiştirir, kendiliğinden değişmez
        l.addView(tv("Boyut (boyama bitene kadar sabit kalır)", 16));
        RadioGroup g = new RadioGroup(this);
        g.setOrientation(RadioGroup.HORIZONTAL);
        RadioButton r16 = new RadioButton(this); r16.setText("16×16"); r16.setId(16);
        RadioButton r32 = new RadioButton(this); r32.setText("32×32"); r32.setId(32);
        g.addView(r16);
        g.addView(r32);
        g.check(PaletteStore.size(this) == 32 ? 32 : 16);
        g.setOnCheckedChangeListener(new RadioGroup.OnCheckedChangeListener() {
            @Override public void onCheckedChanged(RadioGroup group, int id) {
                PaletteStore.p(MainActivity.this).edit().putInt("size", id).apply();
            }
        });
        l.addView(g);

        // Resimler
        l.addView(tv("Yüklenen resimler", 16));
        l.addView(btn("Resim ekle (galeriden)", new Runnable() { @Override public void run() { pick(); } }));
        File[] files = ImageStore.list(this);
        if (files.length == 0) l.addView(tv("Henüz resim yok.", 14));
        for (int i = 0; i < files.length; i++) {
            final File f = files[i];
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(android.view.Gravity.CENTER_VERTICAL);
            ImageView iv = new ImageView(this);
            Bitmap bm = BitmapFactory.decodeFile(f.getAbsolutePath());
            if (bm != null) {
                BitmapDrawable d = new BitmapDrawable(getResources(), bm);
                d.setFilterBitmap(false);
                iv.setImageDrawable(d);
                row.addView(iv, new LinearLayout.LayoutParams(dp(48), dp(48)));
                TextView t = tv("Resim " + (i + 1) + "  (" + bm.getWidth() + "×" + bm.getHeight() + ")", 14);
                t.setPadding(dp(8), 0, 0, 0);
                row.addView(t, new LinearLayout.LayoutParams(0, -2, 1));
            }
            row.addView(btn("Sil", new Runnable() { @Override public void run() { f.delete(); build(); } }));
            l.addView(row);
        }

        // Yüzen simge ve izinler
        l.addView(tv("Başlat", 16));
        l.addView(btn("Yüzen simgeyi başlat", new Runnable() { @Override public void run() { startOverlay(); } }));
        l.addView(btn("Yüzen simgeyi durdur", new Runnable() {
            @Override public void run() { stopService(new Intent(MainActivity.this, OverlayService.class)); }
        }));
        l.addView(btn("Otomatik boyama iznini aç (Erişilebilirlik)", new Runnable() {
            @Override public void run() { startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)); }
        }));

        // Palet
        l.addView(tv("Oyundaki palet", 16));
        l.addView(tv("Rengi değiştirmek için hücreye dokun. Hücreler oyundaki palette soldan sağa, yukarıdan aşağıya sıralıdır.", 13));
        final int rows = PaletteStore.rows(this), cols = PaletteStore.cols(this);
        int[] pal = PaletteStore.load(this);
        for (int r = 0; r < rows; r++) {
            LinearLayout row = new LinearLayout(this);
            for (int c = 0; c < cols; c++) {
                final int i = r * cols + c;
                Button b = new Button(this);
                b.setBackgroundColor(pal[i]);
                b.setText((r + 1) + "," + (c + 1));
                b.setTextSize(9);
                int lum = (Color.red(pal[i]) * 3 + Color.green(pal[i]) * 6 + Color.blue(pal[i])) / 10;
                b.setTextColor(lum > 128 ? 0xFF000000 : 0xFFFFFFFF);
                b.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) { editCell(i, cols); } });
                row.addView(b, new LinearLayout.LayoutParams(0, dp(44), 1));
            }
            l.addView(row);
        }
        LinearLayout rc = new LinearLayout(this);
        final EditText er = new EditText(this), ec = new EditText(this);
        er.setInputType(InputType.TYPE_CLASS_NUMBER); er.setText(String.valueOf(rows)); er.setHint("Satır");
        ec.setInputType(InputType.TYPE_CLASS_NUMBER); ec.setText(String.valueOf(cols)); ec.setHint("Sütun");
        rc.addView(er, new LinearLayout.LayoutParams(0, -2, 1));
        rc.addView(ec, new LinearLayout.LayoutParams(0, -2, 1));
        l.addView(rc);
        l.addView(btn("Satır/sütunu kaydet (palet sıfırlanır)", new Runnable() {
            @Override public void run() {
                try {
                    int nr = Math.max(1, Math.min(10, Integer.parseInt(er.getText().toString().trim())));
                    int nc = Math.max(1, Math.min(16, Integer.parseInt(ec.getText().toString().trim())));
                    PaletteStore.p(MainActivity.this).edit().putInt("palRows", nr).putInt("palCols", nc).remove("pal").apply();
                    build();
                } catch (Exception e) { Toast.makeText(MainActivity.this, "Geçersiz sayı", Toast.LENGTH_SHORT).show(); }
            }
        }));
        l.addView(btn("Gökkuşağı ile doldur", new Runnable() {
            @Override public void run() { PaletteStore.save(MainActivity.this, PaletteStore.rainbow(rows, cols)); build(); }
        }));
        l.addView(btn("Varsayılana dön", new Runnable() {
            @Override public void run() {
                PaletteStore.p(MainActivity.this).edit().remove("pal").apply();
                Toast.makeText(MainActivity.this, "Palet sıfırlandı", Toast.LENGTH_SHORT).show();
                build();
            }
        }));
        setContentView(sv);
    }

    private void editCell(final int i, final int cols) {
        final int[] pal = PaletteStore.load(this);
        final EditText et = new EditText(this);
        et.setText(PaletteStore.hex(pal[i]));
        new AlertDialog.Builder(this)
                .setTitle("Satır " + (i / cols + 1) + " Sütun " + (i % cols + 1))
                .setView(et)
                .setPositiveButton("Kaydet", new android.content.DialogInterface.OnClickListener() {
                    @Override public void onClick(android.content.DialogInterface d, int w) {
                        String s = et.getText().toString().trim();
                        if (!s.startsWith("#")) s = "#" + s;
                        try {
                            pal[i] = Color.parseColor(s) | 0xFF000000;
                            PaletteStore.save(MainActivity.this, pal);
                            build();
                        } catch (Exception e) {
                            Toast.makeText(MainActivity.this, "Geçersiz renk. Örnek: #FF8800", Toast.LENGTH_SHORT).show();
                        }
                    }
                })
                .setNegativeButton("İptal", null)
                .show();
    }

    private void pick() {
        Intent i = new Intent(Intent.ACTION_GET_CONTENT);
        i.setType("image/*");
        i.addCategory(Intent.CATEGORY_OPENABLE);
        i.putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true);
        startActivityForResult(i, REQ_PICK);
    }

    @Override protected void onActivityResult(int req, int res, Intent d) {
        super.onActivityResult(req, res, d);
        if (req != REQ_PICK || res != RESULT_OK || d == null) return;
        int n = 0;
        ClipData cd = d.getClipData();
        if (cd != null) {
            for (int i = 0; i < cd.getItemCount(); i++) if (ImageStore.add(this, cd.getItemAt(i).getUri())) n++;
        } else if (d.getData() != null) {
            Uri u = d.getData();
            if (ImageStore.add(this, u)) n++;
        }
        Toast.makeText(this, n > 0 ? n + " resim eklendi" : "Resim açılamadı", Toast.LENGTH_SHORT).show();
        build();
    }

    private void startOverlay() {
        if (!Settings.canDrawOverlays(this)) {
            Toast.makeText(this, "Önce \"diğer uygulamaların üzerinde göster\" iznini aç", Toast.LENGTH_LONG).show();
            startActivity(new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:" + getPackageName())));
            return;
        }
        Intent i = new Intent(this, OverlayService.class);
        if (Build.VERSION.SDK_INT >= 26) startForegroundService(i); else startService(i);
        Toast.makeText(this, "Yüzen simge başladı. Oyuna geçebilirsin.", Toast.LENGTH_LONG).show();
    }
          }
