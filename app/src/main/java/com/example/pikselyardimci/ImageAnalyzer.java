package com.example.pikselyardimci;

import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Color;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;

/**
 * Resmi n x n ızgaraya çevirir ve her rengi sayar.
 * n DIŞARIDAN verilir ve sonuçta sabit kalır (boyut kendiliğinden değişmez).
 * Sayım kuralı: total + transparent == n*n her zaman geçerlidir.
 */
final class ImageAnalyzer {
    static final int PAL_THRESHOLD = 48; // paletteki en yakın renge izin verilen RGB uzaklığı

    static class Entry {
        int rgb;
        String hex;
        int palIdx = -1; // -1 = özel renk (otomatik boyanmaz)
        ArrayList<Integer> cells = new ArrayList<>();
    }

    static class Result {
        int n, srcW, srcH;
        int[] px;                 // 0 = şeffaf, aksi halde 0xFFRRGGBB
        ArrayList<Entry> entries = new ArrayList<>();
        int total, painted, custom, transparent;
    }

    static Result analyze(String path, int n, int[] pal) {
        BitmapFactory.Options o = new BitmapFactory.Options();
        o.inScaled = false;
        Bitmap b = BitmapFactory.decodeFile(path, o);
        if (b == null) return null;
        Result r = new Result();
        r.n = n;
        r.srcW = b.getWidth();
        r.srcH = b.getHeight();
        Bitmap s = (r.srcW == n && r.srcH == n) ? b : Bitmap.createScaledBitmap(b, n, n, false);
        r.px = new int[n * n];
        s.getPixels(r.px, 0, n, 0, 0, n, n);

        LinkedHashMap<Integer, Entry> m = new LinkedHashMap<>();
        for (int i = 0; i < n * n; i++) {
            int c = r.px[i];
            if (Color.alpha(c) < 128) {
                r.transparent++;
                r.px[i] = 0;
                continue;
            }
            int rgb = c & 0xFFFFFF;
            r.px[i] = 0xFF000000 | rgb;
            Entry e = m.get(rgb);
            if (e == null) {
                e = new Entry();
                e.rgb = rgb;
                e.hex = PaletteStore.hex(rgb);
                e.palIdx = nearest(rgb, pal);
                m.put(rgb, e);
            }
            e.cells.add(i);
        }
        r.entries.addAll(m.values());
        Collections.sort(r.entries, new Comparator<Entry>() {
            @Override public int compare(Entry a, Entry b2) { return b2.cells.size() - a.cells.size(); }
        });
        for (Entry e : r.entries) {
            r.total += e.cells.size();
            if (e.palIdx >= 0) r.painted += e.cells.size(); else r.custom += e.cells.size();
        }
        return r;
    }

    static int nearest(int rgb, int[] pal) {
        int best = -1;
        double bd = 1e9;
        int r = (rgb >> 16) & 255, g = (rgb >> 8) & 255, b = rgb & 255;
        for (int i = 0; i < pal.length; i++) {
            int dr = r - ((pal[i] >> 16) & 255), dg = g - ((pal[i] >> 8) & 255), db = b - (pal[i] & 255);
            double d = Math.sqrt(dr * dr + dg * dg + db * db);
            if (d < bd) { bd = d; best = i; }
        }
        return bd <= PAL_THRESHOLD ? best : -1;
    }
}
