package com.itismob.s02.group9.mco.dormmate;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.drawable.BitmapDrawable;
import android.graphics.drawable.Drawable;

import org.osmdroid.config.Configuration;
import org.osmdroid.config.IConfigurationProvider;
import org.osmdroid.tileprovider.tilesource.TileSourceFactory;
import org.osmdroid.util.BoundingBox;
import org.osmdroid.util.GeoPoint;
import org.osmdroid.views.MapView;

import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Shared setup + drawing helpers for the osmdroid map (OpenStreetMap tiles - free, no API key).
 * Replaces the Google Maps SDK.
 */
public final class OsmMap {

    private static boolean configured;

    private OsmMap() { }

    /** One-time osmdroid configuration: identify the app to the tile server and keep the tile cache private. */
    public static synchronized void init(Context ctx) {
        if (configured) return;
        Context app = ctx.getApplicationContext();
        IConfigurationProvider cfg = Configuration.getInstance();
        cfg.setUserAgentValue(HttpJson.USER_AGENT);
        File base = new File(app.getCacheDir(), "osmdroid");   // app-private: no storage permission needed
        cfg.setOsmdroidBasePath(base);
        cfg.setOsmdroidTileCache(new File(base, "tiles"));
        configured = true;
    }

    /** A ready-to-use MapView with the standard OpenStreetMap tiles. */
    public static MapView create(Context ctx) {
        init(ctx);
        MapView mv = new MapView(ctx);
        mv.setTileSource(TileSourceFactory.MAPNIK);
        mv.setTilesScaledToDpi(true);   // readable labels on high-density phones
        mv.setMultiTouchControls(true);
        mv.setMinZoomLevel(4.0);
        mv.setMaxZoomLevel(19.0);
        return mv;
    }

    /** Zoom so that every point is visible. Safe before layout and for a single / identical point. */
    public static void fit(final MapView mv, final List<GeoPoint> points) {
        if (points.isEmpty()) return;
        final Runnable apply = () -> {
            double minLat = 90, maxLat = -90, minLng = 180, maxLng = -180;
            for (GeoPoint p : points) {
                minLat = Math.min(minLat, p.getLatitude());
                maxLat = Math.max(maxLat, p.getLatitude());
                minLng = Math.min(minLng, p.getLongitude());
                maxLng = Math.max(maxLng, p.getLongitude());
            }
            if (maxLat - minLat < 0.0005 && maxLng - minLng < 0.0005) {   // one spot: just centre on it
                mv.getController().setZoom(16.0);
                mv.getController().setCenter(points.get(0));
                return;
            }
            double padLat = (maxLat - minLat) * 0.2, padLng = (maxLng - minLng) * 0.2;
            mv.zoomToBoundingBox(new BoundingBox(maxLat + padLat, maxLng + padLng, minLat - padLat, minLng - padLng), false);
        };
        if (mv.getWidth() > 0 && mv.getHeight() > 0) apply.run();
        else mv.post(() -> {
            if (mv.getWidth() > 0 && mv.getHeight() > 0) apply.run();
            else {   // still not laid out: wait for the first layout
                mv.addOnFirstLayoutListener((v, l, t, r, b) -> apply.run());
            }
        });
    }

    // ---- marker artwork (drawn with Canvas, no image files) ----------------------------

    /** 8500 -> "8.5k", 12000 -> "12k" (keeps the pin small). */
    static String shortPrice(int price) {
        if (price < 1000) return "\u20B1" + price;
        double k = price / 1000.0;
        return "\u20B1" + (k == Math.floor(k) ? String.valueOf((int) k) : String.format(Locale.US, "%.1f", k)) + "k";
    }

    /** A rounded orange price tag (grey when the dorm is full). Anchor it at the bottom centre. */
    static Drawable priceMarker(Context ctx, String text, boolean full) {
        float density = ctx.getResources().getDisplayMetrics().density;
        Paint textPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        textPaint.setColor(0xFFFFFFFF);
        textPaint.setTextSize(13 * density);
        textPaint.setFakeBoldText(true);
        float padH = 10 * density, padV = 6 * density, tail = 6 * density;
        float w = textPaint.measureText(text) + padH * 2;
        float h = textPaint.getTextSize() + padV * 2;

        Bitmap bmp = Bitmap.createBitmap((int) Math.ceil(w), (int) Math.ceil(h + tail), Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(bmp);
        Paint bg = new Paint(Paint.ANTI_ALIAS_FLAG);
        bg.setColor(full ? 0xFF8A8A8A : 0xFFED6445);
        canvas.drawRoundRect(new RectF(0, 0, w, h), h / 2, h / 2, bg);
        Path p = new Path();
        p.moveTo(w / 2 - tail, h - 1);
        p.lineTo(w / 2 + tail, h - 1);
        p.lineTo(w / 2, h + tail);
        p.close();
        canvas.drawPath(p, bg);
        canvas.drawText(text, padH, padV + textPaint.getTextSize() * 0.82f, textPaint);
        return new BitmapDrawable(ctx.getResources(), bmp);
    }

    /** A round pin with a white rim - orange for the dorm, blue for the campus. Anchor at the centre. */
    static Drawable dot(Context ctx, int color) {
        float density = ctx.getResources().getDisplayMetrics().density;
        int size = (int) (22 * density);
        Bitmap bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(bmp);
        Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        paint.setColor(0xFFFFFFFF);
        canvas.drawCircle(size / 2f, size / 2f, size / 2f, paint);
        paint.setColor(color);
        canvas.drawCircle(size / 2f, size / 2f, size / 2f - 3 * density, paint);
        return new BitmapDrawable(ctx.getResources(), bmp);
    }

    static List<GeoPoint> points(double... latLng) {
        List<GeoPoint> out = new ArrayList<>();
        for (int i = 0; i + 1 < latLng.length; i += 2) out.add(new GeoPoint(latLng[i], latLng[i + 1]));
        return out;
    }
}
