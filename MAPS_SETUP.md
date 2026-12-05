# Google Maps / Places / Routes / Geolocation setup

The dorm screens work **without** a key (saved data, estimated commute times, no map). With a key you get the
map, place autocomplete, "Near me", real commute routes and nearby landmarks.

## 1. Get a key (once per group)
1. https://console.cloud.google.com -> create a project -> **enable billing** (Google requires it, even for the free tier).
2. APIs & Services -> Library -> enable all four:
   - **Maps SDK for Android**  (the map)
   - **Places API (New)**      (autocomplete, place details, nearby landmarks)
   - **Routes API**            (commute time + route line)
   - **Geolocation API**       (approximate "near me" when location permission is denied)
3. APIs & Services -> Credentials -> Create credentials -> API key. Then **restrict it**:
   - Application restrictions: *Android apps* -> add package `com.itismob.s02.group9.mco.dormmate`
     + the SHA-1 of **each teammate's debug keystore** (run `./gradlew signingReport`, copy the `debug` SHA-1).
   - API restrictions: only the four APIs above.
4. Billing -> set a **budget alert**, and optionally a daily quota cap on each API, so a bug can't run up a bill.

## 2. Give the key to the app
Create/edit `local.properties` in the project root (it is git-ignored - never commit the key):

    MAPS_API_KEY=AIzaSy...your key...

Sync Gradle and run. Use an emulator image **with Google Play** (Maps and location need Play services).

## 3. Log in as the demo dorm owner (optional)
The first launch seeds 6 sample dorms owned by a demo landlord. To log in as that landlord:
Firebase Console -> Authentication -> add a user (email + password) -> copy its **UID** -> paste it into
`DormSeeder.DEMO_LANDLORD_FIREBASE_UID` -> run again. (The existing demo row is re-pointed automatically.)

## Troubleshooting (Logcat, filter `DormGeoService`)
| Symptom | Usual cause |
|---|---|
| Map is blank / grey | Key restriction: wrong package name or SHA-1, or Maps SDK for Android not enabled |
| `PERMISSION_DENIED ... has not been used ... or it is disabled` | That API isn't enabled in the Cloud project |
| `API key not valid` / `REQUEST_DENIED` | Key typo, or restricted to a different app/SHA-1 |
| Commute shows `~12 min` | Estimate: Routes API failed or no key. Real values have no `~` |
| "Pick a suggestion so your dorm shows on the map" never turns green | Places API (New) not enabled, or no internet |

## How the cost is kept down
- Results are cached in SQLite (`place_cache`, `dorm_nearby_spots`, `dorm_commutes`): landmarks 30 days, commutes 7 days,
  campus position forever. A dorm is looked up once, not on every view. Moving a dorm clears its cache.
- Autocomplete waits 350 ms after typing stops, ignores out-of-date answers, and uses session tokens.
- A "no route" answer from Routes is cached too, so it isn't paid for again.
