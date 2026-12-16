# Google Play store listing — Chinese Checker Multiplayer Game

Package: `com.satya.chinesechecker` · Version 1.0.1 (versionCode 2)

## App name (max 30)
Chinese Checker Multiplayer Game   ← 32 characters, too long for Play's 30-character limit. Use one of:
- **Chinese Checker Multiplayer** (27)
- Chinese Checkers: Multiplayer (29)

(The name on the phone's home screen stays "Chinese Checker Multiplayer Game"; only the Play listing has the 30-character limit.)

## Short description (max 80)
Classic Chinese Checkers for 2–6 players: vs computer, pass & play or Wi-Fi.

## Full description (max 4000)
Jump, hop and race your marbles across the star in this polished version of the classic board game Chinese Checkers!

★ PLAY YOUR WAY
• Offline vs computer: three difficulty levels (Easy, Medium, Hard)
• Pass & play: share one phone or tablet with friends and family
• Mix humans and computer players in the same game
• Multiplayer over Wi-Fi: host or join a game with friends on the same Wi-Fi network or hotspot. No account and no internet needed.

★ 2, 3, 4 OR 6 PLAYERS
Each player gets a full set of 10 marbles in six vivid colours: Ruby, Sapphire, Emerald, Amber, Amethyst and Pearl.

★ PROPER RULES
• Step to any neighbouring hole, or jump over one marble at a time
• Chain as many jumps as you like in a single turn
• Anti-blocking rule so nobody can win by parking in your home
• Optional "no parking" rule for advanced players
• Finishing order and medals for 1st, 2nd and 3rd place

★ LEARN IN TWO MINUTES
A built-in illustrated guide explains every rule and strategy tip. Open it any time with the ? button, even in the middle of a game.

★ PREMIUM LOOK & FEEL
• Hand-crafted wooden board with glossy marbles
• Smooth hop animations and move trail
• Highlighted legal moves and a Hint button
• Undo, auto-save and resume
• Sound effects and haptics (can be turned off)

No sign-in. No account. Play offline or on your own Wi-Fi.

## Category / tags
- App category: Game → Board
- Tags: Board, Strategy, Multiplayer, Offline, Family
- Contains ads: **No** for this release (see "If you add ads later" below)
- In-app purchases: No

## Graphics (ready to upload)
| Play Console field | File | Size |
|---|---|---|
| App icon | graphics/icon-512.png | 512×512 PNG |
| Feature graphic | graphics/feature-graphic.png | 1024×500 PNG |
| Phone screenshots (upload in this order) | screenshots/phone/01-game.png … 06-board.png | 1080×1920 |
| 7-inch tablet screenshots | screenshots/tablet/01-game.png … 04-menu.png | 2560×1600 |
| 10-inch tablet screenshots | the same 4 tablet files | 2560×1600 |

Plain, uncaptioned captures are in screenshots/*/raw/ if you prefer those.
To rebuild the captioned versions: `python store/src/frames.py` (needs Microsoft Edge and Pillow).

## Release bundle
- release/chinese-checker-multiplayer-1.0.1-vc2.aab (signed with the upload key, R8-minified)
- Rebuild: `./gradlew bundleRelease` → app/build/outputs/bundle/release/app-release.aab
- Next upload: raise `versionCode` (and `versionName`) in app/build.gradle.kts first.
- **Back up `keystore/upload-keystore.jks` and `keystore.properties` somewhere safe** (for example a password manager or cloud drive). Without them you cannot publish updates; Play support can reset a lost upload key, but that takes days.

## Data safety form answers
- Does your app collect or share any of the required user data types? **No**
- The player name typed in the app stays on the device. In a Wi-Fi game it is sent only to the other players' devices on the same local network, never to a server.
- Is all user data encrypted in transit? Not applicable, because no data is collected.
- Privacy policy URL: **https://pradeepg21.github.io/chinesechecker/privacy-policy.html** (source: docs/privacy-policy.html, served by GitHub Pages from the `develop` branch). It already mentions that a later version may show ads.

## Contact details (Store settings)
- Email: support.satyadigital@gmail.com
- Website (optional): https://pradeepg21.github.io/chinesechecker/

## If you add ads later
The privacy policy already covers future ads. When a version with an ad SDK (for example AdMob) is ready:
1. App content → Ads: change to **Yes, my app contains ads**.
2. App content → Advertising ID: declare **Yes**, used for advertising. The AdMob SDK adds the `com.google.android.gms.permission.AD_ID` permission.
3. Data safety: declare **Device or other IDs** (and approximate location, app interactions and diagnostics if your ad network collects them) as collected and shared for **Advertising or marketing**.
4. Add a consent prompt (Google's User Messaging Platform) for users in the EEA, UK and US states that require it.
5. Keep the target audience at 13+. Under-13 audiences need Families-certified ad networks.
6. Update the policy's effective date and the "Advertising" section to say ads are shown.

## Content rating questionnaire (IARC)
- Category: Game
- Violence, sexuality, language, controlled substances, gambling: **No** to all
- Users can interact or exchange information: **Yes, but only with players on the same local Wi-Fi network**. There is no chat; only player names and moves are shared.
- Expected rating: Everyone / PEGI 3

## Target audience
Choose **13–15, 16–17 and 18+**. If you include under-13s, the app falls under the Families policy, which needs extra review and limits which ad networks you can use later.

## Closed testing checklist
1. Play Console → Create app → name, default language, **Game**, **Free**.
2. Testing → Closed testing → Create track → add a tester email list (or a Google Group).
3. Upload `store/release/chinese-checker-multiplayer-1.0.1-vc2.aab` (or a fresh `app/build/outputs/bundle/release/app-release.aab`). Opt in to **Play App Signing** (the default).
4. Release notes: "First test release: offline vs computer, pass & play, Wi-Fi multiplayer, illustrated guide."
5. Complete: Store listing, App content (privacy policy URL above, ads = No, advertising ID = No, data safety, content rating, target audience, government apps = No, financial features = No, health = No).
6. Send for review. Then share the opt-in link with testers.
7. New personal developer accounts need **12 testers opted in for 14 continuous days** before applying for production access.
