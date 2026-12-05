package com.itismob.s02.group9.mco.dormmate;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.drawable.ColorDrawable;
import android.util.LruCache;
import android.widget.ImageView;

import java.io.File;

/** Shows a listing photo from its stored key ("res:..." or "file:..."). Safe to use inside RecyclerView rows. */
public final class DormImageLoader {

    private static final int PLACEHOLDER_COLOR = 0xFFEFE6DA;
    private static final LruCache<String, Bitmap> CACHE =
            new LruCache<String, Bitmap>((int) (Runtime.getRuntime().maxMemory() / 8 / 1024)) {
                @Override protected int sizeOf(String key, Bitmap value) {
                    return value.getByteCount() / 1024;
                }
            };

    private DormImageLoader() { }

    /** @param targetWidthPx roughly how wide the image is shown (used to shrink big photos); 0 = 1080 */
    public static void load(ImageView view, String key, int targetWidthPx) {
        final Context ctx = view.getContext().getApplicationContext();
        view.setTag(key);

        if (key == null || key.isEmpty()) {
            view.setImageDrawable(new ColorDrawable(PLACEHOLDER_COLOR));
            return;
        }

        if (key.startsWith(DormImageStore.PREFIX_RES)) {
            String name = key.substring(DormImageStore.PREFIX_RES.length());
            int id = ctx.getResources().getIdentifier(name, "drawable", ctx.getPackageName());
            if (id != 0) view.setImageResource(id);
            else view.setImageDrawable(new ColorDrawable(PLACEHOLDER_COLOR));
            return;
        }

        final int width = targetWidthPx > 0 ? targetWidthPx : 1080;
        final String cacheKey = key + "@" + width;
        Bitmap cached = CACHE.get(cacheKey);
        if (cached != null) {
            view.setImageBitmap(cached);
            return;
        }

        view.setImageDrawable(new ColorDrawable(PLACEHOLDER_COLOR));
        final File file = DormImageStore.fileFor(ctx, key);
        if (file == null || !file.exists()) return;

        final String requested = key;
        Async.io(() -> {
            Bitmap bmp = decodeScaled(file, width);
            if (bmp == null) return;
            CACHE.put(cacheKey, bmp);
            Async.main(() -> {
                // The row may have been recycled for another listing while we were decoding.
                if (requested.equals(view.getTag())) view.setImageBitmap(bmp);
            });
        });
    }

    private static Bitmap decodeScaled(File file, int targetWidth) {
        BitmapFactory.Options o = new BitmapFactory.Options();
        o.inJustDecodeBounds = true;
        BitmapFactory.decodeFile(file.getAbsolutePath(), o);
        int sample = 1;
        while (o.outWidth / (sample * 2) >= targetWidth) sample *= 2;
        BitmapFactory.Options o2 = new BitmapFactory.Options();
        o2.inSampleSize = sample;
        return BitmapFactory.decodeFile(file.getAbsolutePath(), o2);
    }
}
