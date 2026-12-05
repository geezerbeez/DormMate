package com.itismob.s02.group9.mco.dormmate;

import com.itismob.s02.group9.mco.dormmate.GeoUtils.GeoPoint;
import com.itismob.s02.group9.mco.dormmate.GeoUtils.Mode;
import com.itismob.s02.group9.mco.dormmate.HttpJson.ApiException;
import com.sun.net.httpserver.HttpServer;
import java.net.InetSocketAddress;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.*;

public class OpenApisTest {
    static int failures = 0;
    static void check(String name, boolean ok) { System.out.println((ok ? "PASS  " : "FAIL  ") + name); if (!ok) failures++; }
    static final List<String> paths = new ArrayList<>(), bodies = new ArrayList<>();
    static final List<Map<String,String>> headers = new ArrayList<>();
    static volatile boolean carDown = false, walkDown = false, geojsDown = false, overpassFailOnce = false;
    static int overpassCalls = 0;

    @org.junit.Test
    public void allServices() throws Exception {
        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/", ex -> {
            String path = ex.getRequestURI().toString();
            String body = new String(ex.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
            paths.add(path); bodies.add(body);
            Map<String,String> h = new HashMap<>(); for (String k : ex.getRequestHeaders().keySet()) h.put(k.toLowerCase(), ex.getRequestHeaders().getFirst(k)); headers.add(h);
            int code = 200; String resp = "{}";
            if (path.startsWith("/api/?")) {
                resp = "{\"type\":\"FeatureCollection\",\"features\":["
                  + "{\"geometry\":{\"coordinates\":[120.9932,14.5648],\"type\":\"Point\"},\"type\":\"Feature\",\"properties\":{\"osm_id\":123,\"osm_type\":\"W\",\"name\":\"De La Salle University\",\"street\":\"Taft Avenue\",\"housenumber\":\"2401\",\"district\":\"Malate\",\"city\":\"Manila\",\"state\":\"Metro Manila\",\"country\":\"Philippines\"}},"
                  + "{\"geometry\":{\"coordinates\":[120.9950,14.5600],\"type\":\"Point\"},\"type\":\"Feature\",\"properties\":{\"osm_id\":55,\"osm_type\":\"W\",\"street\":\"Taft Avenue\",\"city\":\"Pasay\",\"country\":\"Philippines\"}},"
                  + "{\"geometry\":{\"coordinates\":[120.9932,14.5648],\"type\":\"Point\"},\"type\":\"Feature\",\"properties\":{\"osm_id\":124,\"osm_type\":\"N\",\"name\":\"De La Salle University\",\"street\":\"Taft Avenue\",\"housenumber\":\"2401\",\"district\":\"Malate\",\"city\":\"Manila\",\"state\":\"Metro Manila\"}},"
                  + "{\"type\":\"Feature\",\"properties\":{\"name\":\"No geometry\"}},"
                  + "{\"geometry\":{\"coordinates\":[0,0]},\"type\":\"Feature\",\"properties\":{\"name\":\"Null island\"}}]}";
            } else if (path.startsWith("/routed-foot/")) {
                if (walkDown) code = 503; else resp = "{\"code\":\"Ok\",\"routes\":[{\"duration\":523.4,\"distance\":640.7,\"geometry\":\"_p~iF~ps|U_ulLnnqC_mqNvxq`@\"}],\"waypoints\":[]}";
            } else if (path.startsWith("/routed-car/")) {
                if (carDown) code = 503; else resp = "{\"code\":\"Ok\",\"routes\":[{\"duration\":240,\"distance\":900,\"geometry\":\"abc\"}]}";
            } else if (path.startsWith("/route/v1/driving/")) {
                resp = "{\"code\":\"Ok\",\"routes\":[{\"duration\":333,\"distance\":950,\"geometry\":\"def\"}]}";
            } else if (path.startsWith("/api/interpreter")) {
                overpassCalls++;
                if (overpassFailOnce) { overpassFailOnce = false; code = 504; }
                resp = "{\"elements\":["
                  + "{\"type\":\"node\",\"id\":1,\"lat\":14.5634,\"lon\":120.9946,\"tags\":{\"name\":\"Vito Cruz\",\"railway\":\"station\",\"network\":\"LRT-1\"}},"
                  + "{\"type\":\"way\",\"id\":2,\"center\":{\"lat\":14.5640,\"lon\":120.9937},\"tags\":{\"name\":\"Jollibee\",\"amenity\":\"fast_food\"}},"
                  + "{\"type\":\"node\",\"id\":3,\"lat\":14.5645,\"lon\":120.9930,\"tags\":{\"name\":\"Mercury Drug\",\"amenity\":\"pharmacy\"}},"
                  + "{\"type\":\"node\",\"id\":4,\"lat\":14.5642,\"lon\":120.9936,\"tags\":{\"name\":\"7-Eleven\",\"shop\":\"convenience\"}},"
                  + "{\"type\":\"node\",\"id\":5,\"lat\":14.5642,\"lon\":120.9938,\"tags\":{\"name\":\"7-Eleven\",\"shop\":\"convenience\"}},"
                  + "{\"type\":\"node\",\"id\":6,\"lat\":14.60,\"lon\":121.05,\"tags\":{\"name\":\"Far Mall\",\"shop\":\"mall\"}},"
                  + "{\"type\":\"node\",\"id\":7,\"lat\":14.5641,\"lon\":120.9935,\"tags\":{\"amenity\":\"cafe\"}},"
                  + "{\"type\":\"node\",\"id\":8,\"lat\":14.5643,\"lon\":120.9936,\"tags\":{\"name\":\"Some Cafe\",\"amenity\":\"cafe\"}},"
                  + "{\"type\":\"node\",\"id\":9,\"lat\":14.5630,\"lon\":120.9940,\"tags\":{\"name\":\"Pedro Gil\",\"public_transport\":\"station\"}}]}";
            } else if (path.startsWith("/v1/ip/geo.json")) {
                if (geojsDown) code = 500; else resp = "{\"latitude\":\"14.5995\",\"longitude\":\"120.9842\"}";
            } else if (path.equals("/")) {
                resp = "{\"success\":true,\"latitude\":14.61,\"longitude\":121.01}";
            } else if (path.startsWith("/ratelimited")) { code = 429; }
            byte[] out = resp.getBytes(StandardCharsets.UTF_8);
            ex.getResponseHeaders().add("Content-Type", "application/json");
            ex.sendResponseHeaders(code, code == 200 ? out.length : -1);
            if (code == 200) ex.getResponseBody().write(out);
            ex.close();
        });
        server.start();
        String root = "http://127.0.0.1:" + server.getAddress().getPort();
        HttpJson http = new HttpJson(root, 5000);

        PhotonApi photon = new PhotonApi(http);
        List<PhotonApi.Place> res = photon.search("de la salle", 14.56, 120.99, 6);
        check("photon: skips no-geometry / 0,0 features, dedups", res.size() == 2);
        PhotonApi.Place p0 = res.get(0);
        check("photon: [lon,lat] order", p0.lat == 14.5648 && p0.lng == 120.9932);
        check("photon: texts", p0.mainText.equals("De La Salle University") && p0.secondaryText.equals("2401 Taft Avenue, Malate, Manila, Metro Manila") && p0.id.equals("W123"));
        check("photon: street-only result", res.get(1).mainText.equals("Taft Avenue") && res.get(1).secondaryText.equals("Pasay"));
        String u = paths.get(0);
        check("photon: query params", u.contains("q=de+la+salle") && u.contains("limit=6") && u.contains("bbox=116.9,4.5,126.7,21.2") && u.contains("lat=14.56") && u.contains("lon=120.99"));
        check("photon: User-Agent, no key", headers.get(0).get("user-agent").startsWith("DormMate/1.0") && !u.contains("key="));
        int n = paths.size();
        check("photon: <3 letters = no request", photon.search("ta", null, null, 5).isEmpty() && paths.size() == n);
        check("photon: findFirst", photon.findFirst("De La Salle University", null, null).id.equals("W123"));

        OsrmApi osrm = new OsrmApi(http);
        OsrmApi.Route w = osrm.route(14.5640, 120.9935, 14.5648, 120.9932, Mode.WALK);
        check("osrm WALK parse", w.durationSec == 523 && w.distanceM == 641 && !w.polyline.isEmpty());
        String wp = paths.stream().filter(s -> s.startsWith("/routed-foot/")).findFirst().get();
        check("osrm lon,lat order + foot profile", wp.startsWith("/routed-foot/route/v1/driving/120.993500,14.564000;120.993200,14.564800"));
        check("osrm DRIVE car profile", osrm.route(14.5640, 120.9935, 14.5648, 120.9932, Mode.DRIVE).durationSec == 240);
        carDown = true;
        check("osrm DRIVE fallback to demo server", osrm.route(14.5640, 120.9935, 14.5648, 120.9932, Mode.DRIVE).durationSec == 333);
        walkDown = true;
        try { osrm.route(14.5640, 120.9935, 14.5648, 120.9932, Mode.WALK); check("osrm WALK failure raises", false); }
        catch (ApiException e) { check("osrm WALK failure raises ApiException", e.httpStatus == 503); }
        int before = paths.size();
        check("osrm TRANSIT unsupported, no network call", osrm.route(1, 1, 2, 2, Mode.TRANSIT) == null && paths.size() == before);

        OverpassApi op = new OverpassApi(http);
        List<OverpassApi.NearbySpot> spots = op.nearby(14.5640, 120.9935, 800);
        String q = URLDecoder.decode(bodies.get(bodies.size() - 1), "UTF-8");
        check("overpass: form POST + query", q.startsWith("data=[out:json]") && q.contains("around:800,14.564000,120.993500") && q.contains("out center"));
        check("overpass: filters (unnamed, far) + dedup", spots.stream().noneMatch(s -> s.name.equals("Far Mall")) && spots.size() == 6 && spots.stream().filter(s -> s.name.equals("7-Eleven")).count() == 1);
        check("overpass: transit first, network label", spots.get(0).category.equals("transit") && spots.stream().anyMatch(s -> s.name.equals("Vito Cruz (LRT-1)")));
        check("overpass: way center + categories", spots.stream().anyMatch(s -> s.name.equals("Jollibee") && s.category.equals("food") && s.lat == 14.5640) && spots.stream().anyMatch(s -> s.category.equals("health")));
        overpassCalls = 0; overpassFailOnce = true;
        check("overpass: 504 on first host -> second host used", !new OverpassApi(http).nearby(14.5640, 120.9935, 800).isEmpty() && overpassCalls == 2);

        IpLocationApi ip = new IpLocationApi(http);
        GeoPoint g = ip.approximateLocation();
        check("ip: geojs", g.lat == 14.5995 && g.lng == 120.9842);
        geojsDown = true;
        GeoPoint g2 = ip.approximateLocation();
        check("ip: fallback ipwho.is", g2.lat == 14.61 && g2.lng == 121.01);

        try { new PhotonApi(new HttpJson(root + "/ratelimited", 3000)).search("manila", null, null, 3); check("429 raises", false); }
        catch (ApiException e) { check("429 -> rate-limit ApiException", e.httpStatus == 429); }
        try { new PhotonApi(new HttpJson("http://127.0.0.1:1", 2000)).search("manila", null, null, 3); check("offline raises", false); }
        catch (ApiException e) { check("offline -> ApiException(0)", e.httpStatus == 0); }
        server.stop(0);
        org.junit.Assert.assertEquals(failures + " check(s) failed - see the FAIL lines above", 0, failures);
    }
}
