package com.itismob.s02.group9.mco.dormmate;

/**
 * One place to get the free, key-less services the dorm screens use:
 *   Photon (search / autocomplete)  ·  Overpass (nearby places)  ·  OSRM (walk / drive routes)  ·  IP location
 * All of them run on OpenStreetMap data. No API key, no account, no billing - nothing to configure.
 */
public final class OpenApis {

    private static final HttpJson HTTP = new HttpJson();

    private OpenApis() { }

    public static PhotonApi photon() { return new PhotonApi(HTTP); }
    public static OverpassApi overpass() { return new OverpassApi(HTTP); }
    public static OsrmApi osrm() { return new OsrmApi(HTTP); }
    public static IpLocationApi ipLocation() { return new IpLocationApi(HTTP); }
}
