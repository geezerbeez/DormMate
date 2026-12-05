# How to test: accounts, data and the map services

## Where does the data live?
| What | Where | How to look at it |
|---|---|---|
| Login accounts (email, Google, Facebook) | **Firebase Authentication** (cloud, project `dormmate-d47ad`) | console.firebase.google.com -> the project -> Build -> Authentication -> Users |
| Everything else: users' profiles, dorm listings, photos, saved dorms, inquiries, chats | **SQLite on the phone/emulator** (file `dormMate_db.sqlite`) | Android Studio -> View -> Tool Windows -> **App Inspection -> Database Inspector** (app must be running from Studio) |

Dorm listings are **not** in Firebase.

## Logging in needs TWO things
1. a Firebase account (email/password, Google or Facebook), **and**
2. a row in the phone's local `users` table with the same Firebase UID.
If (2) is missing you see "No local account found" and get signed out. The local database is wiped by uninstalling or
clearing app data, so an account made earlier on another emulator/phone (or before a reinstall) will not work until you
register again. **Sign up inside the app** creates both at once. (Use an email you haven't used, or delete the old user in the Firebase console.)

## Student test account
Open the app -> Sign up -> finish the sign-up screens -> log in.

## Dorm-owner test account (there is no owner sign-up screen yet)
On first launch the app creates a demo owner ("Demo Landlord", local user id 1000) and 6 sample dorms (`DormSeeder`).
To log in as that owner:
1. Firebase console -> Authentication -> Users -> **Add user** -> e.g. owner@test.com + a password. Copy its **User UID**.
2. Paste the UID into `DormSeeder.DEMO_LANDLORD_FIREBASE_UID`. Run the app again (data is kept; the demo row is re-pointed).
3. Log in with that email/password -> you land on **My Listings**.
(If you can't open the Firebase console, ask whoever created the project to add you under Project settings -> Users and permissions.)

## Map services: nothing to set up
The map, place search, routes and nearby landmarks use free OpenStreetMap-based services that need **no API key, no account and no billing**
(see MAPS_SETUP.md). You only need an internet connection. With no internet the app still works from saved data:
cached routes / landmarks, straight-line distances, and estimated commute times shown as `~12 min`.

## Handing the project to a teacher
Just send the project or an APK. There is no key to hide or hand over. Make sure the phone / emulator has internet for the first view of each dorm.
