# Chinese Checker Multiplayer Game

Android board game (Kotlin, package `com.satya.chinesechecker`) for 2, 3, 4 or 6 players:
vs computer (Easy/Medium/Hard), pass & play, and Wi-Fi multiplayer on the local network.
An illustrated rules guide is available from every screen.

## Build
- Debug: `./gradlew assembleDebug`
- Release bundle: `./gradlew bundleRelease` → `app/build/outputs/bundle/release/app-release.aab`

Release signing reads `keystore.properties` (storeFile, storePassword, keyAlias, keyPassword)
from the project root. It and `keystore/` are not in git; keep your own backup.

## Store
- `store/listing.md`: Play listing text, Data safety and content rating answers, closed testing checklist
- `store/graphics/`, `store/screenshots/`: icon, feature graphic, phone and tablet screenshots
- `docs/`: privacy policy, served at https://pradeepg21.github.io/chinesechecker/privacy-policy.html

Support: support.satyadigital@gmail.com
