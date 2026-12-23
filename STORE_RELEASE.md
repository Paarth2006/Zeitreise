# Releasing Zeitreise

How to build Zeitreise for Google Play, the App Store and GitHub, and what to answer in their forms.
The answers describe version 1.1.0. Check them again whenever the app starts to store or send something new.

## 1. Before every release

1. Raise the version in **both** places. Every upload needs a higher build number.
   * `versionCode` and `versionName` in [`androidApp/build.gradle.kts`](androidApp/build.gradle.kts)
   * `CURRENT_PROJECT_VERSION` and `MARKETING_VERSION` in [`Config.xcconfig`](iosApp/Configuration/Config.xcconfig)
2. Run the checks:
   ```bash
   scripts/check-version.sh && scripts/check-secrets.sh && ./gradlew ktlintCheck detekt allTests
   ```
3. Make sure the Supabase project is running and [`supabase/setup.sql`](supabase/setup.sql) has been applied. A free
   project pauses after about a week without use, and a reviewer would then find sign-in broken.
4. Push the commit to `main`, so the privacy policy and terms that the app links to are online.

Store builds never contain a Gemini key. An Android release stops if `local.properties` would put one in, unless
`-PpublicBuild` leaves it out. Release builds from Xcode always leave it out. Debug builds keep working as before.

## 2. Android

The signing key and its password are read from `~/.gradle/gradle.properties`, or from environment variables of the
same name:

```properties
ZEITREISE_KEYSTORE=/path/to/zeitreise-release.p12
ZEITREISE_KEYSTORE_PASSWORD=...
```

```bash
./gradlew :androidApp:bundleRelease :androidApp:assembleRelease -PpublicBuild
scripts/check-secrets.sh androidApp/build/outputs/bundle/release/*.aab androidApp/build/outputs/apk/release/*.apk
```

* **Google Play:** upload `androidApp/build/outputs/bundle/release/androidApp-release.aab`.
* **GitHub:** attach `androidApp/build/outputs/apk/release/androidApp-release.apk` as `Zeitreise.apk`.
* Keep `androidApp/build/outputs/mapping/release/mapping.txt` of each release. It makes crash reports readable.

**Choose the Play signing key on the first upload.** With Google's own key, the Play version can't update the APK from
GitHub, and the other way round. To let them update each other, choose to upload your existing key to Play App Signing.

### Play Console: App content

| Form | Answer |
| --- | --- |
| Privacy policy | `https://paarth2006.github.io/Zeitreise/privacy.html` |
| Ads | No |
| App access | All functionality is available without special access. The account is optional. |
| Target audience | 13 and older |
| Government, financial, health features | None |
| Advertising ID | Not used |
| Category | Education |
| AI-generated content | The optional AI guide writes short texts about places with a key the user enters. No images, no chat, no sharing. |

### Play Console: Data safety

* **Does your app collect or share any of the required user data types?** Yes
* **Is all of the user data collected by your app encrypted in transit?** Yes
* **Account creation:** username and password (the username is an email address)
* **Delete account URL:** `https://paarth2006.github.io/Zeitreise/delete-account.html`
* **Can users ask for some data to be deleted without deleting the account?** No

| Data type | Collected | Shared | Processed ephemerally | Required or optional | Purpose |
| --- | --- | --- | --- | --- | --- |
| Personal info: Email address | Yes | No | No | Optional | App functionality, Account management |
| Personal info: User IDs | Yes | No | No | Optional | App functionality, Account management |
| Personal info: Name (the name written in the passport) | Yes | No | No | Optional | App functionality |
| App activity: Other actions (stamps, home country, best score) | Yes | No | No | Optional | App functionality |

Everything else is **not** collected: no location, contacts, photos, device IDs, diagnostics or analytics. Supabase
only stores data on the developer's behalf, which Google doesn't count as sharing. With the user's own Gemini key,
place names and Wikipedia text go to Google, but nothing about the user.

### Play Console: Content rating

Reference or educational app. Answer **No** to violence, sexuality, language, controlled substances, gambling, user
interaction, location sharing and purchases. If the form asks about web content: the app shows Wikipedia articles, which are not
filtered.

## 3. iOS

Put your team in `iosApp/Configuration/Local.xcconfig`, which Git ignores:

```properties
TEAM_ID=ABCDE12345
```

Open `iosApp/iosApp.xcodeproj` in Xcode, choose **Any iOS Device** and **Product > Archive**, then upload from the
Organizer.

### App Store Connect

| Field | Answer |
| --- | --- |
| Bundle ID | `com.paarth.zeitreise` |
| Primary category | Education |
| Price, in-app purchases | Free, none |
| Privacy policy URL | `https://paarth2006.github.io/Zeitreise/privacy.html` |
| Support URL | `https://github.com/Paarth2006/Zeitreise/issues` |
| Encryption | Exempt; `ITSAppUsesNonExemptEncryption` is already `false` in `Info.plist` |
| Content rights | The app shows third-party content and has the right to: Wikipedia under CC BY-SA, Natural Earth and Wikidata in the public domain |
| Sign in with Apple | Not needed, since the app offers no third-party sign-in |

**App privacy.** Data linked to the user, for **App Functionality** only, never for tracking: Email Address, Name,
User ID, Gameplay Content. [`PrivacyInfo.xcprivacy`](iosApp/iosApp/PrivacyInfo.xcprivacy) says the same.

### Notes for App Review

```text
Zeitreise is a free, educational globe. No account, key or purchase is needed to review it.

WITHOUT ANY SETUP
1. Skip or follow the short introduction.
2. Tap a country, for example Japan. Its story comes from texts bundled with the app or from Wikipedia.
3. Tap "Explore places" to drop pins, and tap a pin for its card.
4. Close the card and tap "Time Travel" to drag through historical maps.
5. "Quiz" and "Passport" are next to it.

OPTIONAL AI GUIDE
About > AI guide accepts the user's own free Gemini API key. Without a key, nothing is sent to an AI
service and every feature above works. The key is stored in the Keychain and is not sold or provided by us.

OPTIONAL ACCOUNT
About > Sync across devices. Any email address works, and no confirmation email is sent.
To delete the account: About > Delete account > Delete. This removes the account and its data at once (5.1.1(v)).

SOURCES
Wikipedia (CC BY-SA 4.0), Wikidata and Natural Earth (public domain), and historical-basemaps, whose maps
are downloaded as data. They are credited in About > Data and credits and linked from every story.
The app contains no ads, analytics or tracking.
```

## 4. GitHub

Pushing a tag such as `v1.1.0` starts [`release.yml`](.github/workflows/release.yml). It checks that the tag matches the
version, tests and builds the unsigned Android and iOS apps, and looks for leaked keys. It publishes nothing. Once it
is green, create the release by hand with the **signed** APK.

If a release turns out to be broken, delete its APK from GitHub or halt the rollout in the Play Console, then ship a
fix with a higher version code. Installed apps can't go back to a lower one.

## 5. Licences

* The code is under the [MIT License](LICENSE).
* Wikipedia texts are under [CC BY-SA 4.0](https://creativecommons.org/licenses/by-sa/4.0/). Every story and place card
  names Wikipedia and links to its article, and the [terms](https://paarth2006.github.io/Zeitreise/terms.html) explain
  how texts are adapted.
* Wikimedia Commons photos in **store screenshots** need their own credit. Use screenshots without photos, or name the
  author and licence.
* The historical maps are under the GPL 3.0. They are downloaded while the app runs and are not in the app.
* The full list is under [Credits](README.md#credits).
