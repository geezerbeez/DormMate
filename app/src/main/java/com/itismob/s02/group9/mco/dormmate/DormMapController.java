package com.itismob.s02.group9.mco.dormmate;

import android.content.Context;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.TextView;

import androidx.fragment.app.Fragment;

import org.osmdroid.util.GeoPoint;
import org.osmdroid.views.MapView;
import org.osmdroid.views.overlay.Marker;
import org.osmdroid.views.overlay.Overlay;
import org.osmdroid.views.overlay.mylocation.GpsMyLocationProvider;
import org.osmdroid.views.overlay.mylocation.MyLocationNewOverlay;

import java.util.ArrayList;
import java.util.List;

/**
 * The Explore "Map" view: one price-tag marker per dorm on an OpenStreetMap map (osmdroid - free, no API key).
 * Tap a pin to see its name and price, tap it again to open that dorm's details.
 * The host fragment must forward onResume() / onPause() / onDestroyView() to this controller.
 */
public class DormMapController {

    public interface OnDormClick {
        void onDormClick(long dormId);
    }

    private final Fragment host;
    private final FrameLayout container;
    private final TextView messageTv;
    private final OnDormClick listener;

    private MapView map;
    private MyLocationNewOverlay myLocation;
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
        messageTv.setVisibility(View.GONE);
        if (map != null) {
            map.onResume();
            return;
        }
        Context ctx = host.requireContext();
        map = OsmMap.create(ctx);
        container.addView(map, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
        // The map sits inside a scrolling / pager parent: don't let it steal pans from the map itself.
        map.setOnTouchListener((v, e) -> {
            v.getParent().requestDisallowInterceptTouchEvent(true);
            return false;
        });
        map.getController().setZoom(14.0);
        map.getController().setCenter(new GeoPoint(DormGeoService.DEFAULT_CAMPUS.lat, DormGeoService.DEFAULT_CAMPUS.lng));
        map.onResume();
        draw();
    }

    public void onResume() {
        if (map != null && container.getVisibility() == View.VISIBLE) {
            map.onResume();
            if (myLocation != null) myLocation.enableMyLocation();
        }
    }

    public void onPause() {
        if (map != null) {
            if (myLocation != null) myLocation.disableMyLocation();
            map.onPause();
        }
    }

    public void onDestroyView() {
        if (map != null) {
            if (myLocation != null) myLocation.disableMyLocation();
            map.onDetach();
            container.removeView(map);
            map = null;
            myLocation = null;
        }
    }

    /** Update the markers. Safe to call before the map exists - it is applied when it does. */
    public void setDorms(List<Dorm> dorms, DormGeoService.Campus campus) {
        this.pending = new ArrayList<>(dorms);
        this.campus = campus;
        if (map != null) draw();
    }

    private void draw() {
        if (map == null || !host.isAdded()) return;
        Context ctx = host.requireContext();
        if (myLocation != null) myLocation.disableMyLocation();
        map.getOverlays().clear();
        myLocation = null;
        map.getOverlays().add(tapToCloseOverlay());

        List<GeoPoint> all = new ArrayList<>();
        int count = 0;
        for (Dorm d : pending) {
            if (!d.hasLocation()) continue;
            GeoPoint pos = new GeoPoint(d.getLatitude(), d.getLongitude());
            Marker m = new Marker(map);
            m.setPosition(pos);
            m.setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM);
            m.setTitle(d.getName());
            m.setSnippet(d.getPriceLabel() + " / month \u00B7 " + d.getRoomType() + " \u00B7 " + d.getSlotsLabel());
            m.setIcon(OsmMap.priceMarker(ctx, OsmMap.shortPrice(d.getPrice()), d.isFull()));
            final long id = d.getId();
            // first tap: show name + price; second tap on the same pin: open the dorm
            m.setOnMarkerClickListener((marker, mv) -> {
                if (marker.isInfoWindowShown()) {
                    listener.onDormClick(id);
                } else {
                    marker.showInfoWindow();
                    mv.getController().animateTo(marker.getPosition());
                }
                return true;
            });
            map.getOverlays().add(m);
            all.add(pos);
            count++;
        }
        if (campus != null) {
            GeoPoint c = new GeoPoint(campus.lat, campus.lng);
            Marker cm = new Marker(map);
            cm.setPosition(c);
            cm.setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_CENTER);
            cm.setTitle(campus.name);
            cm.setSnippet("Campus");
            cm.setIcon(OsmMap.dot(ctx, 0xFF2F80ED));
            map.getOverlays().add(cm);
            all.add(c);
        }

        if (LocationHelper.hasPermission(ctx)) {   // the blue "you are here" dot
            myLocation = new MyLocationNewOverlay(new GpsMyLocationProvider(ctx), map);
            myLocation.enableMyLocation();
            map.getOverlays().add(myLocation);
        }

        if (!all.isEmpty()) OsmMap.fit(map, all);
        map.invalidate();
    }

    /** Tapping empty map closes any open info bubble. */
    private Overlay tapToCloseOverlay() {
        return new org.osmdroid.views.overlay.Overlay() {
            @Override
            public boolean onSingleTapConfirmed(android.view.MotionEvent e, MapView mapView) {
                org.osmdroid.views.overlay.infowindow.InfoWindow.closeAllInfoWindowsOn(mapView);
                return false;
            }
        };
    }
}
