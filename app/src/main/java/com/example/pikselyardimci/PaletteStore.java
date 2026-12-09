package com.example.pikselyardimci;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Color;
import java.util.Locale;

/** Oyundaki palet (satır x sütun) ve ayarlar. Tüm ayarlar "piksel" tercihlerinde durur. */
final class PaletteStore {
    static SharedPreferences p(Context c) { return c.getSharedPreferences("piksel", 0); }
    static int rows(Context c) { return p(c).getInt("palRows", 4); }
    static int cols(Context c) { return p(c).getInt("palCols", 8); }
    static int size(Context c) { return p(c).getInt("size", 16); }

    static String hex(int c) { return String.format(Locale.US, "#%06X", c & 0xFFFFFF); }

    static int[] rainbow(int rows, int cols) {
        int n = rows * cols;
        int[] a = new int[n];
        int colorCount = Math.max(1, n - cols);
        for (int i = 0; i < n; i++) {
            if (rows > 1 && i >= n - cols) {
                int g = cols > 1 ? 255 * (i - (n - cols)) / (cols - 1) : 128;
                a[i] = 0xFF000000 | (g << 16) | (g << 8) | g;
            } else {
                a[i] = Color.HSVToColor(new float[]{360f * i / colorCount, 1f, 1f});
            }
        }
        return a;
    }

    static int[] load(Context c) {
        int[] a = rainbow(rows(c), cols(c));
        String s = p(c).getString("pal", "");
        if (!s.isEmpty()) {
            String[] t = s.split(",");
            for (int i = 0; i < a.length && i < t.length; i++) {
                try { a[i] = Color.parseColor(t[i]) | 0xFF000000; } catch (Exception ignored) { }
            }
        }
        return a;
    }

    static void save(Context c, int[] a) {
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < a.length; i++) {
            if (i > 0) b.append(',');
            b.append(hex(a[i]));
        }
        p(c).edit().putString("pal", b.toString()).apply();
    }
}
