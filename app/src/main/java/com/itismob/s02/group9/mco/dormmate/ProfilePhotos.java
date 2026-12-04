package com.itismob.s02.group9.mco.dormmate;

import android.content.Context;
import android.net.Uri;
import android.widget.ImageView;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;

// either a drawable name or filename
public final class ProfilePhotos {

    private static final String FILE_PREFIX = "file:";
    private static final String DIR = "profile_photos";

    private ProfilePhotos() {}

    // Copies the picked image into app storage (the picker's Uri is only temporary).
    // Returns the cover_key to save. Each save gets a new file name so the ImageView
    // doesn't keep showing a cached copy; the user's older photo files are deleted.
    public static String save(Context context, Uri source, int userId) throws IOException {
        File dir = new File(context.getFilesDir(), DIR);
        if (!dir.exists() && !dir.mkdirs()) throw new IOException("Can't create " + dir);

        String name = "profile_" + userId + "_" + System.currentTimeMillis() + ".jpg";
        File target = new File(dir, name);
        try (InputStream in = context.getContentResolver().openInputStream(source);
             OutputStream out = new FileOutputStream(target)) {
            if (in == null) throw new IOException("Can't open " + source);
            byte[] buffer = new byte[8192];
            int read;
            while ((read = in.read(buffer)) != -1) out.write(buffer, 0, read);
        }

        File[] old = dir.listFiles((d, n) -> n.startsWith("profile_" + userId + "_") && !n.equals(name));
        if (old != null) {
            for (File f : old) f.delete();
        }
        return FILE_PREFIX + name;
    }

    // Shows the photo for a cover_key; falls back to the default picture.
    public static void show(ImageView view, String coverKey) {
        Context context = view.getContext();

        if (coverKey != null && coverKey.startsWith(FILE_PREFIX)) {
            File file = new File(new File(context.getFilesDir(), DIR),
                    coverKey.substring(FILE_PREFIX.length()));
            if (file.exists()) {
                view.setImageURI(Uri.fromFile(file));
                return;
            }
        }

        int resId = coverKey == null ? 0 : context.getResources()
                .getIdentifier(coverKey, "drawable", context.getPackageName());
        view.setImageResource(resId != 0 ? resId : R.drawable.baseline_person_24);
    }
}