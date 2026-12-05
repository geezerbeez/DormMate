# Dorm listings backend (SQLite + Google APIs) - what changed

## Database (DatabaseHelper.java) - schema version 1 -> 2, with a real migration
`dorms_listings` gained 6 nullable columns: latitude, longitude, place_id, contact_name, contact_phone, contact_email.
3 new tables: `place_cache`, `dorm_nearby_spots`, `dorm_commutes` (Google results cache) + index `idx_dorm_listings_owner`.
`onUpgrade` used to throw; it now migrates v1 -> v2 (ALTER TABLE ... ADD COLUMN) and keeps existing rows.
Nothing was renamed, removed or re-typed. Teammates with an existing install upgrade automatically; fresh installs get the new schema.

## Other existing files edited
- DormDao.java       + searchListings, listCoverPhotos, updateLocation, setLocationInternal, countAll (existing methods untouched)
- SavedDormDao.java  + listSavedIds
- LogIn.java         + 1 line: DormSeeder.seedIfNeeded(...) (demo data + demo landlord account)
- activity_log_in.xml   removed the dead "Own a dorm?" link (owners now arrive through normal login)
- AndroidManifest.xml   INTERNET + location permissions, API key meta-data
- app/build.gradle.kts  reads MAPS_API_KEY from local.properties; + play-services-maps, play-services-location
- fragment_explore.xml, activity_dorm_details.xml, activity_landlord_add_edit_listing.xml, activity_landlord_dashboard.xml  (map, chips, address autocomplete, "Log out")

## Rewritten (were in-memory): Dorm, DormFilter, DormRepository, DormAdapter, ExploreFragment, DormDetailsActivity,
## LandlordDashboardActivity, LandlordListingAdapter, LandlordAddEditListingActivity

## New: GoogleApiClient, PlacesApi, RoutesApi, GeolocationApi, GeoUtils, GoogleApis, DormGeoService, DormGeoDao, LocationHelper,
## Session, Async, DormImageStore, DormImageLoader, DormMapController, PlaceSuggestAdapter, DormSeeder,
## item_place_suggestion.xml, MAPS_SETUP.md, local.properties.example

## Merge into main-updated (this version)
- Base for the merge: DormMate-main-updated. Only AndroidManifest.xml, DatabaseHelper.java and LogIn.java overlapped; all three were 3-way merged
  (team's changes kept: EditProfile rename, `universities` table + DatabaseSeeder, Google browser sign-in).
- DatabaseHelper: the v1->v2 migration now also creates + seeds the team's `universities` table if a v1 DB doesn't have it.
- DormSeeder: demo landlord uses users.id = 1000 so it can never collide with the team's temporary demo student (`ensureDemoProfile`, users.id = 1).
- No key: Explore map + details map show a sample map picture with a note instead of a bare message.
- HOW_TO_TEST.md: accounts, where data lives, Firebase / SQLite access, handing the project to a teacher.


## Update: Google APIs replaced by free OpenStreetMap services
Removed: GoogleApiClient, GoogleApis, PlacesApi, RoutesApi, GeolocationApi, play-services-maps, MAPS_API_KEY (gradle + manifest).
Added: HttpJson, PhotonApi, OverpassApi, OsrmApi, IpLocationApi, OpenApis, OsmMap (osmdroid helpers), osmdroid dependency, OpenApisTest.
Changed: DormGeoService, LocationHelper, PlaceSuggestAdapter, DormMapController (now osmdroid), DormDetailsActivity, ExploreFragment,
LandlordAddEditListingActivity. See MAPS_SETUP.md.
