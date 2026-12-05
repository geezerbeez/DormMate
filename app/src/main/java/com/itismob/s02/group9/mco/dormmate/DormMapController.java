package com.itismob.s02.group9.mco.dormmate;

import android.annotation.SuppressLint;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.TextView;

import androidx.fragment.app.Fragment;

import com.google.android.gms.maps.CameraUpdateFactory;
import com.google.android.gms.maps.GoogleMap;
import com.google.android.gms.maps.OnMapReadyCallback;
import com.google.android.gms.maps.SupportMapFragment;
import com.google.android.gms.maps.model.BitmapDescriptor;
import com.google.android.gms.maps.model.BitmapDescriptorFactory;
import com.google.android.gms.maps.model.LatLng;
import com.google.android.gms.maps.model.LatLngBounds;
import com.google.android.gms.maps.model.Marker;
import com.google.android.gms.maps.model.MarkerOptions;

import java.util.ArrayList;
import java.util.List;

/**
 * The Explore "Map" view: one price-tag marker per dorm (Google Maps SDK). Tapping a marker's info
 * window opens that dorm's details. If no API key is configured it shows a message instead of an empty map.
 */
public class DormMapController implements OnMapReadyCallback {

    public interface OnDormClick {
        void onDormClick(long dormId);
    }

    private final Fragment host;
    private final FrameLayout container;
    private final TextView messageTv;
    private final OnDormClick listener;

    private GoogleMap map;
    private boolean requested;
    private List<Dorm> pending = new ArrayList<>();
    private DormGeoService.Campus campus;

    public DormMapController(Fragment host, FrameLayout container, TextView messageTv, OnDormClick listener) {
        this.host = host;
        this.container = container;
        this.messageTv = messageTv;
        this.listener = listener;
    }

    /** Call when the Map tab becomes visible. Creates the map the first time. */
    public void show() {
        Context ctx = host.requireContext();
        if (!GoogleApis.isConfigured(ctx)) {
            // No key: show a sample picture of the map instead of a blank box, so the screen still makes sense.
            if (container.getChildCount() == 0) {
                android.widget.ImageView img = new android.widget.ImageView(ctx);
                img.setScaleType(android.widget.ImageView.ScaleType.CENTER_CROP);
                img.setImageResource(R.drawable.sample_map);
                img.setContentDescription("Sample map");
                container.addView(img, new FrameLayout.LayoutParams(
                        FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
            }
            messageTv.setText("Sample map \u2013 the live map with dorm markers needs a Google Maps API key (see MAPS_SETUP.md).");
            messageTv.setVisibility(View.VISIBLE);
            return;
        }
        messageTv.setVisibility(View.GONE);
        if (requested) return;
        requested = true;
        SupportMapFragment mf = SupportMapFragment.newInstance();
        host.getChildFragmentManager().beginTransaction()
                .replace(container.getId(), mf, "dorm_map")
                .commitAllowingStateLoss();
        mf.getMapAsync(this);
    }

    /** Update the markers. Safe to call before the map is ready - it is applied when it is. */
    public void setDorms(List<Dorm> dorms, DormGeoService.Campus campus) {
        this.pending = new ArrayList<>(dorms);
        this.campus = campus;
        if (map != null) draw();
    }

    @SuppressLint("MissingPermission")
    @Override
    public void onMapReady(GoogleMap googleMap) {
        map = googleMap;
        map.getUiSettings().setMapToolbarEnabled(false);
        map.getUiSettings().setZoomControlsEnabled(true);
        if (LocationHelper.hasPermission(host.requireContext())) {
            map.setMyLocationEnabled(true);   // the blue dot
        }
        map.setOnInfoWindowClickListener(marker -> {
            Object tag = marker.getTag();
            if (tag instanceof Long) listener.onDormClick((Long) tag);
        });
        draw();
    }

    private void draw() {
        if (map == null || !host.isAdded()) return;
        Context ctx = host.requireContext();
        map.clear();

        LatLngBounds.Builder bounds = new LatLngBounds.Builder();
        int count = 0;
        for (Dorm d : pending) {
            if (!d.hasLocation()) continue;
            LatLng pos = new LatLng(d.getLatitude(), d.getLongitude());
            Marker m = map.addMarker(new MarkerOptions()
                    .position(pos)
                    .title(d.getName())
                    .snippet(d.getPriceLabel() + " / month \u00B7 " + d.getRoomType() + " \u00B7 " + d.getSlotsLabel())
                    .icon(priceMarker(ctx, shortPrice(d.getPrice()), d.isFull())));
            if (m != null) m.setTag(d.getId());
            bounds.include(pos);
            count++;
        }
        if (campus != null) {
            LatLng c = new LatLng(campus.lat, campus.lng);
            map.addMarker(new MarkerOptions().position(c).title(campus.name).snippet("Campus")
                    .icon(BitmapDescriptorFactory.defaultMarker(BitmapDescriptorFactory.HUE_AZURE)));
            if (count == 0) {
                map.moveCamera(CameraUpdateFactory.newLatLngZoom(c, 14f));
            } else {
                bounds.include(c);
            }
        }
        if (count == 0) return;

        LatLngBounds b = bounds.build();
        int w = container.getWidth(), h = container.getHeight();
        try {
            if (w > 0 && h > 0) map.moveCamera(CameraUpdateFactory.newLatLngBounds(b, w, h, 120));
            else map.moveCamera(CameraUpdateFactory.newLatLngZoom(b.getCenter(), 14f));
        } catch (IllegalStateException e) {
            map.moveCamera(CameraUpdateFactory.newLatLngZoom(b.getCenter(), 14f));
        }
    }

    /** 8500 -> "8.5k", 12000 -> "12k" (keeps the pin small). */
    static String shortPrice(int price) {
        if (price < 1000) return "\u20B1" + price;
        double k = price / 1000.0;
        return "\u20B1" + (k == Math.floor(k) ? String.valueOf((int) k) : String.format(java.util.Locale.US, "%.1f", k)) + "k";
    }

    /** A rounded orange price tag (grey when the dorm is full), drawn with Canvas - no image files needed. */
    static BitmapDescriptor priceMarker(Context ctx, String text, boolean full) {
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
        android.graphics.Path p = new android.graphics.Path();
        p.moveTo(w / 2 - tail, h - 1);
        p.lineTo(w / 2 + tail, h - 1);
        p.lineTo(w / 2, h + tail);
        p.close();
        canvas.drawPath(p, bg);
        canvas.drawText(text, padH, padV + textPaint.getTextSize() * 0.82f, textPaint);
        return BitmapDescriptorFactory.fromBitmap(bmp);
    }
}
