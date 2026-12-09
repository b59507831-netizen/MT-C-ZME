package com.example.pikselyardimci;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.net.Uri;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.util.Arrays;

final class ImageStore {
    static File dir(Context c) {
        File d = new File(c.getFilesDir(), "images");
        d.mkdirs();
        return d;
    }

    static File[] list(Context c) {
        File[] f = dir(c).listFiles();
        if (f == null) return new File[0];
        Arrays.sort(f);
        return f;
    }

    static boolean add(Context c, Uri u) {
        try (InputStream in = c.getContentResolver().openInputStream(u)) {
            BitmapFactory.Options o = new BitmapFactory.Options();
            o.inScaled = false;
            Bitmap b = BitmapFactory.decodeStream(in, null, o);
            if (b == null) return false;
            File f = new File(dir(c), String.format("%020d.png", System.currentTimeMillis()));
            while (f.exists()) f = new File(dir(c), String.format("%020d.png", System.nanoTime()));
            try (FileOutputStream out = new FileOutputStream(f)) {
                b.compress(Bitmap.CompressFormat.PNG, 100, out);
            }
            return true;
        } catch (Exception e) {
            return false;
        }
    }
}
