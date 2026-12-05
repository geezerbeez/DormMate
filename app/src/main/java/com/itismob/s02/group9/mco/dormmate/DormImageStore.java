package com.itismob.s02.group9.mco.dormmate;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Matrix;
import android.media.ExifInterface;
import android.net.Uri;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.UUID;

/**
 * Photos an owner picks for a listing are copied into the app's private storage, so they keep working
 * after the original is moved or deleted, and the database only stores a short key:
 *   "file:<name>.jpg"  -> a photo the owner added (app storage)
 *   "res:<drawable>"   -> a sample photo bundled in the app (used by the demo data)
 */
public final class DormImageStore {

    public static final String PREFIX_FILE = "file:";
    public static final String PREFIX_RES = "res:";
    private static final int MAX_SIDE = 1600;

    private DormImageStore() { }

    /** Copies + shrinks the picked image. Call from a background thread. Returns the key to store in dorm_photos. */
    public static String importUri(Context ctx, Uri uri) throws IOException {
        BitmapFactory.Options bounds = new BitmapFactory.Options();
        bounds.inJustDecodeBounds = true;
        try (InputStream in = ctx.getContentResolver().openInputStream(uri)) {
            if (in == null) throw new IOException("Cannot open image");
            BitmapFactory.decodeStream(in, null, bounds);
        }
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) throw new IOException("Not an image");

        int sample = 1;
        while (Math.max(bounds.outWidth, bounds.outHeight) / (sample * 2) >= MAX_SIDE) sample *= 2;
        BitmapFactory.Options opts = new BitmapFactory.Options();
        opts.inSampleSize = sample;
        Bitmap bmp;
        try (InputStream in = ctx.getContentResolver().openInputStream(uri)) {
            bmp = BitmapFactory.decodeStream(in, null, opts);
        }
        if (bmp == null) throw new IOException("Cannot decode image");

        bmp = applyExifRotation(ctx, uri, bmp);

        File dir = new File(ctx.getFilesDir(), "dorm_photos");
        if (!dir.exists() && !dir.mkdirs()) throw new IOException("Cannot create photo folder");
        String name = UUID.randomUUID().toString() + ".jpg";
        try (FileOutputStream out = new FileOutputStream(new File(dir, name))) {
            bmp.compress(Bitmap.CompressFormat.JPEG, 85, out);
        }
        return PREFIX_FILE + name;
    }

    public static File fileFor(Context ctx, String key) {
        if (key == null || !key.startsWith(PREFIX_FILE)) return null;
        String name = key.substring(PREFIX_FILE.length());
        if (name.contains("/") || name.contains("..")) return null; // never leave the photo folder
        return new File(new File(ctx.getFilesDir(), "dorm_photos"), name);
    }

    /** Deletes the stored file for a "file:" key. Bundled "res:" photos are left alone. */
    public static void delete(Context ctx, String key) {
        File f = fileFor(ctx, key);
        if (f != null && f.exists()) //noinspection ResultOfMethodCallIgnored
            f.delete();
    }

    private static Bitmap applyExifRotation(Context ctx, Uri uri, Bitmap bmp) {
        try (InputStream in = ctx.getContentResolver().openInputStream(uri)) {
            if (in == null) return bmp;
            int o = new ExifInterface(in).getAttributeInt(ExifInterface.TAG_ORIENTATION,
                    ExifInterface.ORIENTATION_NORMAL);
            int degrees = o == ExifInterface.ORIENTATION_ROTATE_90 ? 90
                    : o == ExifInterface.ORIENTATION_ROTATE_180 ? 180
                    : o == ExifInterface.ORIENTATION_ROTATE_270 ? 270 : 0;
            if (degrees == 0) return bmp;
            Matrix m = new Matrix();
            m.postRotate(degrees);
            return Bitmap.createBitmap(bmp, 0, 0, bmp.getWidth(), bmp.getHeight(), m, true);
        } catch (Exception e) {
            return bmp;
        }
    }
}
