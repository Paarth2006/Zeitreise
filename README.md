# Zeitreise

<p align="center">
  <a href="https://kotlinlang.org/docs/multiplatform.html"><img src="https://img.shields.io/badge/Kotlin-2.4.21-7F52FF?logo=kotlin&amp;logoColor=white" alt="Kotlin 2.4.21"/></a>
  <a href="https://www.jetbrains.com/compose-multiplatform/"><img src="https://img.shields.io/badge/Compose_Multiplatform-1.12.2-4285F4?logo=jetpackcompose&amp;logoColor=white" alt="Compose Multiplatform 1.12.2"/></a>
  <a href="#android"><img src="https://img.shields.io/badge/Android-7.0+-3DDC84?logo=android&amp;logoColor=white" alt="Android 7.0 or later"/></a>
  <a href="#ios"><img src="https://img.shields.io/badge/iOS-000000?logo=apple&amp;logoColor=white" alt="iOS"/></a>
  <a href="#web"><img src="https://img.shields.io/badge/Web-Wasm-654FF0?logo=webassembly&amp;logoColor=white" alt="Web with WebAssembly"/></a>
  <a href="https://github.com/Paarth2006/Zeitreise/actions/workflows/ci.yml"><img src="https://github.com/Paarth2006/Zeitreise/actions/workflows/ci.yml/badge.svg?branch=main" alt="CI status"/></a>
  <a href="https://github.com/Paarth2006/Zeitreise/releases/latest"><img src="https://img.shields.io/github/v/release/Paarth2006/Zeitreise?label=Release" alt="Latest release"/></a>
  <a href="LICENSE"><img src="https://img.shields.io/badge/License-MIT-blue" alt="MIT license"/></a>
</p>

<p align="center">
  <img src="App_ScreenShots/Time_Travel.gif" alt="Today's borders on the globe dissolve into the world of 1492" width="60%"/>
</p>

## Table of Contents
- [At a Glance](#at-a-glance)
- [A Two-Minute Tour](#a-two-minute-tour)
- [Motivation and Background](#motivation-and-background)
- [Features](#features)
- [Screenshots](#screenshots)
- [Technical Implementation](#technical-implementation)
  - [Kotlin Multiplatform](#kotlin-multiplatform)
  - [The Globe](#the-globe)
  - [AI Guide](#ai-guide)
  - [Data](#data)
  - [Time Travel](#time-travel)
  - [Sync](#sync)
  - [UI](#ui)
  - [Architecture](#architecture)
  - [Code Quality](#code-quality)
- [How to run](#how-to-run)
  - [Trying the AI guide](#trying-the-ai-guide)
  - [Android](#android)
  - [iOS](#ios)
  - [Web](#web)
  - [Gradle](#gradle)
- [Future Steps](#future-steps)
- [Credits](#credits)
- [License](#license)

**Zeitreise** (German for "time travel") is a cross-platform app for Android, iOS and the web that turns geography into something you can touch. You spin a 3D globe, tap any country to meet it, and an AI guide grounded in Wikipedia tells you something surprising about it and drops pins on the places worth a visit. Press Time Travel and the borders melt back through 54 historical maps, from 123,000 BC to 2010, while famous landmarks rise and fall with the years. A globe quiz, a passport of stamps and a country of the day turn exploring into a habit. One Kotlin codebase runs all three platforms, with 99% of the code shared.

**[Watch the demo video](https://drive.google.com/file/d/1VSIlnn-KSe1UCdBO0f791_YdbfTHu_Ao/view?usp=sharing)** (under 5 minutes): every feature on Android, iOS and the web.

**[Try it in your browser](https://paarth2006.github.io/Zeitreise/)**, with nothing to install (use Chrome or another Chromium-based browser on a computer; Safari and iPhone browsers can't run it yet). The hosted version has no Gemini key built in: to try the AI guide there, paste your own free key into the About card (see [Trying the AI guide](#trying-the-ai-guide)).

**[Download the Android app](https://github.com/Paarth2006/Zeitreise/releases/latest/download/Zeitreise.apk)** (17 MB, Android 7.0 or later). Open the file on your phone and allow the install when Android asks. Like the website, it has no Gemini key built in.

## At a Glance

| | |
| --- | --- |
| **One codebase** | 10,270 lines of shared Kotlin against 86 lines of platform code, and a single `expect`/`actual` |
| **A hand-made globe** | No map SDK: the projection, hit testing and flying camera are pure Kotlin functions, drawn on a Compose canvas |
| **The whole world** | 242 countries and territories, 4,584 states and provinces, each loaded only when you open its country |
| **Through time** | 54 historical maps from 123,000 BC to 2010, 1,307 realms in 1492 alone, and 61 landmarks that rise and fall with the years |
| **An AI that can't make things up** | Gemini (through JetBrains' Koog) may only suggest names; Wikipedia confirms every place and supplies every fact |
| **Fast** | AI answers in about two seconds, and a still globe draws nothing, so it costs no battery |
| **Works for everyone** | Runs with no API key and no account, and today's countries and states work offline; sign in only to sync your passport |
| **Tested** | 405 tests in `commonTest`, run on the JVM, the iOS simulator and in a headless browser on every push |

## A Two-Minute Tour

The quickest way to see what Zeitreise can do, on the [website](https://paarth2006.github.io/Zeitreise/) or on a phone:

1. **Meet a country.** Search for **Peru**. The camera flies in, its flag appears on a pane of glass, and a story is waiting. Tap **Next fact** for more.
2. **Go deeper.** Tap the state of **Cusco**, then **Explore places**. Pins drop onto the Andes one by one; tap a name for its photo card.
3. **Travel in time.** Close the card and press **Time Travel**. Today's borders dissolve into 1492. Tap the **Ming Empire**, then **1500 ›** until 1650: the empire is gone, and the card tells you the Manchu Empire holds its land.
4. **Watch a city vanish.** Turn the globe to Mexico. Tenochtitlan, the Aztec capital, stands in 1492; drag the slider to 1530 and it is gone.
5. **Test yourself.** Tap **Quiz** and answer by tapping the globe. Guess wrong on purpose and the globe shows you, in green, where the answer really is.
6. **Open your passport.** Every country you opened is stamped in it, in its continent's ink.

## Motivation and Background

Maps on our phones are built to get us somewhere: the fastest route, the nearest café. I wanted a map that does the opposite and makes you want to go somewhere. A globe you can grab and fling, where every country is one tap away from a story, and where the borders themselves can travel back in time, because the world we see today is only one frame in a very long film.

When I heard about the Kotlin Multiplatform Contest, I wanted to find out how far one Kotlin codebase could go. Could a 3D globe, drawn entirely by hand without any map SDK, run the same way on an Android phone, an iPhone and in a browser? Could an AI guide be fun without being allowed to make things up? Zeitreise is my answer to both questions. I tried to keep it as simple to use as a map app: there is only one screen, the globe, and every feature is a view of it.

## Features

* **Interactive Globe**
  * Drag to turn the globe, with inertia when you let go; pinch or scroll to zoom
  * All 242 countries and territories, with borders, a graticule, sunlit shading, an atmosphere glow and a starfield
  * Tap a country to fly to it; its states and provinces fade in with their names, and tapping one zooms in on it
  * One dark glass dock at the bottom: buttons for Time Travel, the quiz, the passport (with a badge counting your stamps) and About, above a search field for any country or state; the buttons fold away while you type
  * On a computer, the country under the mouse lights up and shows its name before you click
  * A slow drift when left alone, and no drawing at all while the globe is still, so it costs no battery

* **Countries**
  * A glass sheet with each country's flag, continent and capital (every capital, for countries such as South Africa or Bolivia)
  * A surprising fact from the guide, "Next fact" for more, and a link to the full Wikipedia article
  * No waiting for the AI: a story from the guidebook or Wikipedia shows at once, and the AI guide's own story slides in when it's ready
  * A country of the day, the same on every device, in a button at the top that flies you there

* **Places to Visit**
  * "Explore places" asks the guide for about eight places worth a visit, in a country or in a single state
  * Without a Gemini key, a state's places come from a Wikipedia search for its best-known sights
  * Every place is checked against Wikipedia, which supplies its location and photo
  * Pins drop onto the globe one by one; tap one, or its name in the row at the bottom of the card, for a card with its photo, summary and facts
  * Pins never overlap: where two places are too close to tell apart, one is shown until you zoom in, so every pin opens exactly one place

* **Time Travel**
  * A year slider through 54 historical maps, from 123,000 BC to 2010, with one-tap jumps to Ancient Rome, 1492, 1815, 1914 and 1945
  * Tap an empire, kingdom or people to fly to it and read its story; with a Gemini key, the guide speaks from the year shown
  * Step a realm through the years from its card and watch it grow and shrink; when it's gone, the card shows who held its land, such as the Ming Empire giving way to the Manchu Empire by 1650
  * About sixty landmarks stand only in the years they existed: the Lighthouse of Alexandria falls after 1480, and the Aztec capital Tenochtitlan stands in 1492 but is gone by 1530

* **Globe Quiz**
  * Ten questions a round, answered by tapping the globe: "Find Peru", or by capital, "Where is Lima?"
  * A row of ten dots shows how the round is going, green for right and red for wrong
  * The last three questions travel back in time: the globe switches to a historical map, such as "Find Ming Empire" in the world of 1492
  * Right answers turn green; a wrong one turns red while the right country lights up in green. A guess close to the answer is framed together with it; a guess on the far side of the world sends the camera straight to the answer, so it is never a speck at the rim
  * Streaks, a score card, and your best score saved

* **Passport**
  * Every country you open is stamped into your passport
  * Stamps show each country's flag in its continent's ink, tilted as if pressed by hand
  * Progress overall and for each continent
  * Write your name in it, next to the flag of the home country you picked when you started
  * Moved? Change your home country right from the passport

* **Sync Across Devices (optional)**
  * Create an account with an email and password, then sign in with it on your other devices
  * Your passport, home country, name and best quiz score follow you to Android, iOS and the web
  * No account is needed, and the globe and your passport work offline; signing in only adds the sync
  * Delete the account at any time, which removes everything saved in it; this device keeps its progress

* **Works Without a Key**
  * Without a Gemini key, every country and state still gets a story from its Wikipedia article, and ten countries have hand-written stories and places to visit
  * Countries, states, capitals and landmarks are bundled, so today's globe works offline

## Screenshots

<p align="center">
  <img src="App_ScreenShots/Welcome_Screen_v3.png" alt="Welcome screen" width="25%"/>
  <img src="App_ScreenShots/Home_Country_Screen_v3.png" alt="Picking a home country" width="25%"/>
  <img src="App_ScreenShots/Onboarding_Tour_Screen_v2.png" alt="The guided tour" width="25%"/>
</p>

<p align="center">
  <img src="App_ScreenShots/Globe_Screen_v4.png" alt="The globe" width="25%"/>
  <img src="App_ScreenShots/Country_Screen_v4.png" alt="A country's sheet" width="25%"/>
  <img src="App_ScreenShots/State_Screen_v3.png" alt="Places to visit in a state" width="25%"/>
</p>

<p align="center">
  <img src="App_ScreenShots/Time_Travel_Screen_v3.png" alt="Time Travel in 1492" width="25%"/>
  <img src="App_ScreenShots/Quiz_Screen_v4.png" alt="A quiz question" width="25%"/>
</p>

<p align="center">
  <img src="App_ScreenShots/Passport_Screen_v4.png" alt="The passport" width="25%"/>
  <img src="App_ScreenShots/About_Screen_v4.png" alt="About and account" width="25%"/>
</p>

## Technical Implementation

In this section, I describe the tradeoffs I made and some interesting moments I ran into.

### Kotlin Multiplatform

About **99% of the app's code lives in `commonMain`**: 10,270 lines, against 86 lines of platform code (lines of code, without blank lines and comments). The UI is Compose Multiplatform everywhere, including iOS, where a thin SwiftUI wrapper only hosts the shared view controller.

| Part | Where | Lines |
| --- | --- | --- |
| Globe maths, data, AI, view models and every screen | `shared/src/commonMain` | 10,270 |
| Android entry point (`MainActivity`) | `androidApp` | 25 |
| iOS entry point (`mainViewController()`) and its SwiftUI host | `shared/src/iosMain`, `iosApp` | 29 |
| Web entry point (`main()` with `ComposeViewport`) | `webApp` | 10 |
| Protected storage for secrets (`platformVault()`), the only `expect`/`actual` | `shared/src/iosMain`, `androidMain`, `wasmJsMain` | 22 |

I set myself the rule of using `expect`/`actual` only where it was unavoidable, and in the end one was enough: `platformVault()` in [`SecretSettings.kt`](shared/src/commonMain/kotlin/com/paarth/zeitreise/data/SecretSettings.kt). On iOS it is the Keychain, which keeps the sign-in and the Gemini key out of backups. On Android and the web it is `null`, and the app uses its ordinary settings, which Android leaves out of backups. Wherever else the platforms differ, a multiplatform library already covers it: Ktor picks each platform's HTTP engine, multiplatform-settings stores data in shared preferences, user defaults or local storage, and Coil loads images on all three.

### The Globe

The globe is not a map SDK. I wrote the orthographic projection, its inverse and the camera as pure functions in `globe/`, so they are easy to test. A tap is turned back into a latitude and longitude and tested against the country outlines in geographic space, so hit testing never has to be redone when the globe turns.

Drawing about 240 countries every frame needed some care. Each outline is held twice: in degrees for hit testing, and as unit-sphere vectors for drawing, which the renderer only has to rotate, so a frame allocates nothing and runs no trigonometry for the outlines. When the whole globe is in view, a coarser copy of each outline is drawn instead, since the lost detail is smaller than a pixel.

One interesting moment came late. On the iOS simulator, the app kept using 70 to 90% of the CPU with a country open and nothing moving. The camera's frame loop asked for a new frame on every screen refresh, so the still globe, glass and all, was redrawn sixty times a second. Now the loop sleeps until a flight, a fling or the idle drift moves the camera again, and a still globe idles near zero. Because the fix lives in shared code, it fixed all three platforms at once.

Another was framing countries. Zooming to fit all of a country's land sent the camera far away for France, because of French Guiana, and missed Okinawa for Japan. The camera now frames the largest landmass and the islands close to it.

The quiz had a similar problem. After a wrong answer, the camera framed the guess and the answer together, so guessing the United States for Dushanbe zoomed out to half the planet and left Tajikistan a green speck at the rim. Now the two are framed together only when they fit in a modest view; otherwise the camera flies to the answer alone. It is one small pure function on spherical caps, with its own tests.

### AI Guide

The guide uses Google's Gemini through JetBrains' [Koog](https://github.com/JetBrains/koog). I only use Koog's Google client and its Ktor binding rather than its full agents framework, which kept the app's minimum Android version at API 24.

The hardest part was trust. A language model will happily invent a place and its coordinates, so the guide follows strict rules:
* For places to visit, the AI returns only names and Wikipedia titles, never coordinates or pictures. Each title is checked against Wikipedia, which supplies the location and photo, and anything that doesn't resolve is dropped.
* Every story is written from the Wikipedia article, which is passed into the prompt.
* Countries and states are matched to their articles through their Wikidata IDs, not by the AI's guess.
* Every answer is cached and each tap makes at most one request. On top of that, the app keeps its own budget for the free tier: at most 4 requests a minute and 20 a day, counted on the device and kept across restarts, with the day reset at midnight Pacific time like Google's. If Gemini still answers with a quota error, the app pauses for a minute, or until tomorrow for the daily quota. The guide uses Gemini 3.5 Flash-Lite, which answers in about two seconds. Each request may take at most 15 seconds; when the model is overloaded or too slow, the app tries Gemini 3.1 Flash-Lite once, counted against the same budget. Whenever the guide still can't answer, the app falls back to the Wikipedia story with a friendly message.
* A key can be pasted into the About card at runtime, so the AI guide also works on the hosted website. It is kept only on that device, never synced, and sent only to Google.

One interesting moment came the day before the deadline: the guide had become painfully slow, sometimes taking minutes to answer. Instead of guessing, I timed the same request against each model with my own key. The larger Gemini Flash model, busy on the free tier, either failed as overloaded after 5 to 13 seconds or held the request for 192 seconds before answering, and Koog's default timeout of 15 minutes let it. Gemini 3.5 Flash-Lite answered the same prompt in about 1.5 seconds. Short, grounded prompts like these don't need the larger model, so the guide switched, and every request now has a 15-second limit with one fallback.

Without a key, a demo guide serves bundled stories and places for ten countries, so anyone can run the app straight from the repository.

### Data

A small JVM tool in `tools/dataprep` downloads the source data once and writes it into the compose resources, where it is committed. It simplifies the Natural Earth outlines, splits the states into one file per country so they load on demand, and reads the landmarks' dates and the countries' capitals and flags from Wikidata.

Wikidata needed a few lessons. It lists Bonn as one of Germany's capitals, with an end date, so the tool only keeps current, preferred statements. It gave Stonehenge an "end time" in 1400 BC, which marked the end of construction, not its destruction, so only real destruction dates are read, with an exception list for sites that still stand. And St. John's, the capital of Antigua and Barbuda, has no English label at all, only a label shared by every language.

Flags stay on Wikimedia Commons. The tool works out each flag's address from the MD5 hash of its file name and uses one of Commons' standard sizes, which are served with the cross-origin headers the web version needs.

### Time Travel

The historical borders come from [historical-basemaps](https://github.com/aourednik/historical-basemaps), which is licensed under the GPL. Bundling them would have made the whole app GPL, so instead the app downloads each year's map while it runs, from a pinned commit so the borders never change underneath it. This keeps Zeitreise under the MIT licence.

Dragging the slider through dozens of years would start dozens of downloads, so the app waits until the slider has rested on a year for 250 ms before fetching its map, and keeps the last four maps in memory. The bundled landmarks, by contrast, update instantly as you slide.

Following a realm from year to year was harder than it sounds, because the maps were drawn by many hands. The Ming Empire of 1492 is the "Ming Chinese Empire" in 1500, so the app matches names that differ only in words like "Empire" or "Chinese", while "Holy Roman Empire" never turns into "Eastern Roman Empire". When a realm is really gone, the app looks up which realm holds a point inside its old land and says so plainly, without claiming who succeeded whom.

### Sync

Sync is optional and written entirely in common code. Each device keeps its own copy of the user's progress, so the app works offline and without an account. A signed-in user also has one row in a [Supabase](https://supabase.com) table, holding the same progress as JSON. Each change is merged into it two seconds later, so typing a name sends one request, not one per letter. Each launch pulls in what other devices saved.

The two copies are merged by a pure function. Stamps from both are kept and the best score wins. For the home country and the name, the account wins when signing in on a new device, and the device wins when it changed them since the last sync. Accounts use an email and password, and the project doesn't ask new users to confirm their email, so no email is ever sent and anyone can try it. The app keeps only the session token, never the password. If a second person signs in on the same device, the first one's progress is put aside until they sign in again, so two passports never mix. The app talks to Supabase's REST APIs with plain Ktor calls, so the same code runs on Android, iOS and in the browser, and the tests use a fake server on Ktor's mock engine. Row-level security lets each user reach only their own row, which is what makes it safe to ship the project's public key in the app.

### UI

All the UI is written once with Compose Multiplatform and Material 3. The app is a single screen, like Apple Maps: every feature is a view of the same globe, so the globe and its camera are never rebuilt. The controls are dark frosted-glass panes made with [Haze](https://github.com/chrisbanes/haze), which blur the globe glowing behind them, and the controls are a second backdrop layer so that cards opened over them blur the controls too. On wide screens, such as the web or a tablet, the sheets become floating cards.

### Architecture

Each mode of the globe has its own `ViewModel` exposing `StateFlow`s: the globe itself, Explore, Time Travel, the quiz, the passport and the onboarding. The globe screen composes them. Dependencies are provided by Koin, dispatchers are injected so tests can control them, and what the app remembers (the passport, the best quiz score, cached AI answers) is kept with multiplatform-settings.

### Code Quality

* `ktlint` (IntelliJ IDEA style) and `detekt`, with no issues allowed
* Every Kotlin warning is treated as an error, and the shared module uses explicit API mode: only the two entry points, `App()` and `mainViewController()`, are public, and everything else is `internal`
* 405 tests in `commonTest`, covering the globe maths, GeoJSON parsing, the Wikipedia checks (with Ktor's mock engine), the AI fallbacks, sync merging and the view models; they run on the JVM, the iOS simulator and in a headless browser
* GitHub Actions builds the Android and web apps and runs every check and test on each push; the website is only published once they pass

## How to run

1) Clone the repository: `git clone https://github.com/Paarth2006/Zeitreise.git`
2) Open the project in IntelliJ IDEA with the Kotlin Multiplatform plugin (Android Studio works too), with JDK 21, and let Gradle sync. No API key is needed.
3) Optional: to let the AI guide write a story for every place, you need a free [Gemini API key](https://aistudio.google.com/apikey). The quickest way is to open About in the running app and paste it into the **AI guide** field: it works at once, on every platform and on the hosted website, with no rebuild. The key stays on that device and is only sent to Google. Or build it into the app by adding it to `local.properties` in the project root, then rebuilding:
```properties
GEMINI_API_KEY=your-key-here
```
`local.properties` is never committed, and the key is written into a generated file at build time, so no source file ever holds it. On the web the key is compiled into the downloaded app, so use a key restricted to the Gemini API and leave it out of any public deployment. An Android release build stops if it would contain the key; add `-PpublicBuild` to build one without it. Release builds of the iOS app always leave it out.

**What is bundled, and how to check the AI guide.** Ten countries ship with hand-written stories and places to visit, so they work fully without a key: **India, Germany, Japan, Brazil, Egypt, Italy, Peru, Australia, Canada and Iceland.** Every other country and every state gets its story from its Wikipedia article instead. Each story says where it came from, in small print under the facts:

| Line under the facts | Where the story came from |
| --- | --- |
| *Written by the AI guide from Wikipedia (CC BY-SA)* | Gemini, from the Wikipedia article |
| *From the Zeitreise guidebook* | the bundled stories for the ten countries above |
| *From Wikipedia (CC BY-SA)* | sentences taken straight from the Wikipedia article |

#### Trying the AI guide
To check that your key works, paste it into About (or rebuild with it in `local.properties`), open a country that is **not** in the list above (Portugal or Kenya, for example) and look for *Written by the AI guide*. Then tap Explore places: the line under the pinned places says *Chosen by the AI guide, checked against Wikipedia*. With a key, the ten bundled countries use the AI guide too.

To stay within the free tier, the app sends at most 4 Gemini requests a minute and 20 a day, and caches every answer, so opening a country again costs nothing. Answers usually arrive in about two seconds. When the model is overloaded or takes longer than 15 seconds, the app asks a second model once instead. If that fails too or the limit is reached, the story falls back to Wikipedia with a short note saying why.

Optional: to let users sync their progress across devices, set up a free [Supabase](https://supabase.com) project:
* In the SQL editor, run [`supabase/setup.sql`](supabase/setup.sql). It creates the progress table and its row-level security.
* Under Authentication, in Sign In / Providers, open Email and turn off Confirm email, so new accounts work right away without an email.
* Under Project Settings, in the API keys section, copy the project URL and the anon (or publishable) key into `local.properties`, then rebuild:
```properties
SUPABASE_URL=https://your-project.supabase.co
SUPABASE_ANON_KEY=your-anon-key
```
Without them, sync is simply hidden.

Free Supabase projects pause after about a week without use. While it is paused, signing in and syncing fail with a message, and everything else keeps working. Restore the project from the Supabase dashboard to bring sync back.

#### Android
4) Make sure the Android SDK with API level 37 is installed and an emulator or device is available (Android 7.0 or newer).
5) Select the `androidApp` run configuration and click Run.

#### iOS
6) Select the `iosApp` run configuration and an iPhone simulator, and click Run. Or open `iosApp/iosApp.xcodeproj` in Xcode and run it from there (iOS 18.2 or newer).

#### Web
7) Select the `webApp [wasmJs]` run configuration and click Run, or from the terminal:
```bash
./gradlew :webApp:wasmJsBrowserDevelopmentRun
```
The app opens at `http://localhost:8080`. Every push to `main` that passes all checks also publishes the web app to [GitHub Pages](https://paarth2006.github.io/Zeitreise/) through [`.github/workflows/pages.yml`](.github/workflows/pages.yml). Use Chrome or another Chromium-based browser; Safari does not currently render Compose for Web.

#### Gradle
8) Formatting, static analysis and the tests on every platform:
```bash
./gradlew ktlintCheck detekt allTests
```
9) Regenerating the bundled data is not needed to run the app. The generators are `countries`, `states`, `landmarks` and `facts`:
```bash
./gradlew :tools:dataprep:run --args="facts"
```

#### Releasing
Signing, version numbers and the answers for Google Play and the App Store are in [`STORE_RELEASE.md`](STORE_RELEASE.md).

## Contributing

Bug reports, corrections, ideas and code are welcome. Start with the [contributing guide](CONTRIBUTING.md). Please report security problems [privately](SECURITY.md). What works with assistive technology, and what doesn't yet, is in [`ACCESSIBILITY.md`](ACCESSIBILITY.md).

## Future Steps

1) **More to explore**
* Places to visit for every country without an API key.
* Landmarks for more eras and continents.

2) **More time travel**
* Founding and end dates for each realm from Wikidata, shown on its card when they exist.
* A short animation of a realm's borders as you step it through the years.

## Credits

* Country, state and province outlines: [Natural Earth](https://www.naturalearthdata.com/), in the public domain.
* Historical borders: [historical-basemaps](https://github.com/aourednik/historical-basemaps) by André Ourednik and contributors, under the [GNU GPL 3.0](https://www.gnu.org/licenses/gpl-3.0.html). They are downloaded while the app runs and are not part of this repository.
* Landmark locations and dates, and each country's capitals: [Wikidata](https://www.wikidata.org/), in the public domain (CC0).
* Display font: [Libre Baskerville](https://github.com/impallari/Libre-Baskerville) by the Libre Baskerville Project Authors, under the [SIL Open Font License 1.1](licenses/LibreBaskerville-OFL.txt).
* Toolbar icons: [Material Symbols](https://fonts.google.com/icons) by Google, under the [Apache License 2.0](https://www.apache.org/licenses/LICENSE-2.0).
* Flags: [Wikimedia Commons](https://commons.wikimedia.org/), where most flags are in the public domain. They are downloaded while the app runs and are not part of this repository.
* Place descriptions and facts: [Wikipedia](https://www.wikipedia.org/), under [CC BY-SA 4.0](https://creativecommons.org/licenses/by-sa/4.0/).

Made by **Paarth Singh**, B.Tech Computer Science student at Graphic Era University, Dehradun, India, for the Kotlin Multiplatform Contest.

## License
This project is licensed under the [MIT License](LICENSE). See also the [privacy policy](https://paarth2006.github.io/Zeitreise/privacy.html) and the [terms and sources](https://paarth2006.github.io/Zeitreise/terms.html).
