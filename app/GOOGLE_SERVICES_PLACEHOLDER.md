# Missing: `app/google-services.json`

This file is NOT in the repo yet and the build will fail without it
(the `com.google.gms.google-services` plugin requires it).

1. Firebase console -> Project settings -> Your apps -> add/select the Android app
   with package name `com.purcell.esp32lights`.
2. Download `google-services.json` and place it at `app/google-services.json`.
3. `git add app/google-services.json` and commit it (this repo is private; it is not git-ignored).
4. Enable **Anonymous** sign-in (Authentication -> Sign-in method) and create a
   **Realtime Database**; rules must allow authenticated users, e.g.
   `{ "rules": { ".read": "auth != null", ".write": "auth != null" } }`

Delete this file once `google-services.json` is in place.
