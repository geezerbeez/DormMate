# Maps, search, routes and nearby places (free, no API key)

DormMate does **not** use Google Maps Platform any more, so there is nothing to enable, no billing account and no key in `local.properties`.
Everything runs on OpenStreetMap data:

| What the app does | Service used | Replaces (Google) | Key? |
|---|---|---|---|
| Show the map, dorm price pins, route line | **osmdroid** library + OpenStreetMap tiles (`tile.openstreetmap.org`) | Maps SDK for Android | No |
| Search-as-you-type for places / universities / addresses (student search, owner address field, campus lookup) | **Photon** `photon.komoot.io` | Places API (Autocomplete, Details, Text Search) | No |
| Landmarks near a dorm (stations, food, shops, pharmacies) | **Overpass API** `overpass-api.de` (mirror: `overpass.kumi.systems`) | Places API Nearby Search | No |
| Walking and driving time + route line to campus | **OSRM** `routing.openstreetmap.de` (driving fallback: `router.project-osrm.org`) | Routes API | No |
| Approximate location when GPS is off / denied | **geojs.io**, fallback **ipwho.is** (IP-based, city level) | Geolocation API | No |
| Exact "Near me" location | Android location (Google Play services, free, unchanged) | - | No |

## Setup
1. Open the project in Android Studio and **Sync Gradle** (it downloads `org.osmdroid:osmdroid-android:6.1.20` from Maven Central).
2. Run the app. Use a device / emulator with internet.

That is all. The manifest already has INTERNET, ACCESS_NETWORK_STATE and the optional location permissions.

## Differences from Google you should know about
- **Public transport (jeepney / LRT / bus) time is an estimate** shown as `~N min`. There is no free public-transit router on OpenStreetMap.
  Walking and driving use real routes.
- **Driving time ignores traffic** (OSRM gives free-flow times).
- **Search quality**: Photon is good for landmarks, universities and street names; exact house numbers / small boarding houses may be missing
  from OpenStreetMap. If the owner's address isn't suggested, saving still tries to geocode the typed text.
- **Fair use**: these are free community servers. The app already waits for typing to pause, needs 3+ letters, caches every dorm's landmarks
  (30 days) and routes (7 days) in SQLite, and sends an identifying User-Agent (`HttpJson.USER_AGENT`). Fine for a class project and demo;
  for a public launch, host your own Photon / OSRM / Overpass or use a commercial provider, and add a contact e-mail to the User-Agent.
- Map tiles from `tile.openstreetmap.org` are also fair-use. For heavy traffic switch `OsmMap.create()` to another tile source
  (e.g. a free-tier MapTiler / Geoapify key).

## Troubleshooting
| Symptom | Cause / fix |
|---|---|
| Grey map with no tiles | No internet, or the emulator has no network. Check the emulator's Wi-Fi / data. |
| Search shows nothing | Fewer than 3 letters, no internet, or Photon rate limit (HTTP 429) - wait a few seconds. |
| Commute shows `~` times | Offline, no route found, or the TRANSIT mode (always estimated). |
| Landmarks list is the demo data | The dorm was never opened online; open it once with internet to fetch real ones. |
| Build error `Could not resolve org.osmdroid` | Check internet / that `mavenCentral()` is in `settings.gradle.kts` (it is), then Sync again. |

Filter Logcat by `DormGeoService` to see failed lookups.
