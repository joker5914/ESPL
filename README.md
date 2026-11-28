# ESPL — backyard fence lights

ESPL is an Android app (and, from milestone M2, firmware for NodeMCU ESP8266 boards) that controls addressable LED strips along a backyard fence. Pick a scene in one tap, or build your own looks: colours, chases, flicker, fades, and pixel painting. Effects run on the boards, synced to a shared clock, and flow across fence sections and gates as one continuous fence.

- Design: [`docs/superpowers/specs/2026-11-28-espl-fence-lights-design.md`](docs/superpowers/specs/2026-11-28-espl-fence-lights-design.md)
- M1 plan: [`docs/superpowers/plans/2026-11-28-espl-m1-app.md`](docs/superpowers/plans/2026-11-28-espl-m1-app.md)

## How builds reach your phone

Every push to `main` runs `.github/workflows/deploy.yml`:

1. The unit tests run, then a debug APK is built.
2. The APK is signed with the permanent ESPL key, stored in GitHub secrets (`ANDROID_KEYSTORE_B64`, `ANDROID_KEYSTORE_PASSWORD`, `ANDROID_KEY_ALIAS`, `ANDROID_KEY_PASSWORD`).
3. The build is uploaded to Firebase App Distribution for the `testers` group.

Because the key never changes, each new build installs as an update over the last one.

**Signing key backup.** The keystore and its password are in `%USERPROFILE%\.espl\` on the development PC (`espl-signing.jks` and `README.txt`). Keep a copy somewhere safe. If the key is lost, the next build must use a new key, and the app has to be uninstalled and reinstalled once.

## One-time setup: deploy the database rules

The Firebase config in `app/google-services.json` is public, so `database.rules.json` is what keeps strangers out. It lets only the owner's phone, plus claimed controllers, read or change the lights.

Do this **before opening the new build**:

1. Open the [Firebase console](https://console.firebase.google.com/) and select the project.
2. Go to **Realtime Database**, then the **Rules** tab.
3. Replace the contents with the contents of `database.rules.json` and click **Publish**.

The new app no longer uses the old `/lights` data. You can delete it from the **Data** tab.

## One-time setup: Google sign-in

Ownership is tied to a Google account, so reinstalling the app or switching phones never locks you out.

1. Firebase console → **Authentication → Sign-in method** → enable **Google** (pick a support email) → **Save**. Leave **Anonymous** enabled too: the light controllers use it.
2. Firebase console → **Project settings → Your apps** → the Android app → **Add fingerprint**, and add the signing key's SHA-1:
   `31:ED:9B:D9:AE:3C:FC:FB:21:2D:4A:C7:59:60:EF:A6:81:23:FA:AF`
   (SHA-256, optional: `EB:18:4E:54:5E:50:FE:33:75:E2:D2:23:A0:5E:10:65:E7:7F:AE:B5:7A:E9:F3:F1:6A:65:8A:39:E1:DE:CA:18`)

Without step 2, the account picker fails with "Developer console is not set up correctly".

## Ownership

The first Google account to sign in claims the lights: its ID is written to `/owner`. Only that account can then control them, from any phone.

A phone from before Google sign-in is asked to **link** its Google account once. Linking keeps the same ID, so it stays the owner.

If ESPL shows **"This account doesn't own these lights"**, tap **Use a different Google account** and pick the owner account. To hand the lights to a new account instead:

1. In the Firebase console, open **Realtime Database → Data**.
2. Delete the `owner` value.
3. Reopen ESPL. The signed-in account becomes the owner.

## M1 on-phone test checklist

1. **Uninstall the old ESPL app**. You only do this once, because the new build is signed with the new permanent key.
2. Publish the database rules (above).
3. Install the new build from the App Distribution email or the App Tester app, then open it.
   - You should see **Sign in to your lights**. Tap **Continue with Google**, then a short "Connecting" screen, then the Yard.
   - In the background, the app claims ownership and adds the 8 built-in scenes.
4. **Yard empty state:** "No controllers yet" appears, with **Add demo controller** and **Set up a controller**.
5. Tap **Add demo controller** three times.
   - Left, Back and Right demo sections appear on the yard map.
   - The pill reads "3 of 3 online".
6. **Quick scenes:** tap Campfire, Aurora, Ocean Drift and Party in turn. The yard map animates each one.
7. **Power and brightness:** the power button turns the map dark and back on. Dragging brightness changes the percentage.
8. **Scenes tab:**
   - Use the filter chips.
   - Tap a card: it shows **PLAYING** and the Yard follows.
9. **Studio tab:**
   - Pick an effect, a palette (try **Custom** and add a colour), a speed and a direction, then tap **Send to fence**.
   - Tap **Save as scene** and name it. It appears under Scenes. Long-press it to rename or delete it.
10. **Fence tab:**
    - Select a demo controller and paint some pixels with the brushes, then try **Fill all** and the eraser.
    - The Yard shows the painted pixels (the effect switches to Paint).
11. **Controller health** (from the Fence tab):
    - Turn on **Gap before this section** on the Back section (for example 1.0 m at 30 LEDs/m), then **Save placement**.
    - The yard map shows a dashed **GATE** break, and chases keep flowing across it on time.
    - Also try "Pixel 1 is at the right end", the ▲/▼ reordering on the Fence tab, and the power supply limit slider.
12. **Schedule tab:**
    - Add a sunset automation. The phone asks for location once.
    - The automation appears in the list and on the tonight timeline. Toggle it off and on.
13. **Offline:**
    - Turn on airplane mode. The "Offline — changes will sync when you're back" banner appears.
    - Change a scene, then turn airplane mode off. The change syncs.
14. **Remove controller:** in Controller health, tap **Remove controller** twice. The section disappears from the Fence tab and the Yard.

Real controllers (Wi-Fi setup, Identify, Restart, Change Wi-Fi) arrive with the firmware in M2.

## Building locally

The build needs JDK 17+ and the Android SDK (platform 35, build-tools 35.0.0). `local.properties` must point `sdk.dir` at the SDK.

```
./gradlew :app:testDebugUnitTest :app:assembleDebug
```

Local builds use the standard debug key unless the `ESPL_KEYSTORE_PATH`, `ESPL_KEYSTORE_PASSWORD`, `ESPL_KEY_ALIAS` and `ESPL_KEY_PASSWORD` environment variables are set.
