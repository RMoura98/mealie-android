<p align="center">
  <img src="docs/logo.svg" width="96" alt="">
</p>

<h1 align="center">Mealie for Android</h1>

<p align="center">
  Your self-hosted <a href="https://github.com/mealie-recipes/mealie">Mealie</a> as a proper Android app,<br>
  with <b>share-to-import in the background</b>: share a TikTok, Reel, Short or recipe site and it's saved.
</p>

<p align="center">
  <a href="https://github.com/RMoura98/mealie-android/releases/latest"><img alt="Latest release" src="https://img.shields.io/github/v/release/RMoura98/mealie-android?style=flat-square&color=0B57D0"></a>
  <img alt="Android 10+" src="https://img.shields.io/badge/Android-10%2B-34A853?style=flat-square&logo=android&logoColor=white">
  <a href="LICENSE"><img alt="MIT" src="https://img.shields.io/badge/license-MIT-444746?style=flat-square"></a>
  <img alt="No dependencies" src="https://img.shields.io/badge/dependencies-none-FBBC04?style=flat-square">
</p>

<p align="center">
  <a href="https://apps.obtainium.imranr.dev/redirect?r=obtainium%3A%2F%2Fapp%2F%257B%2522id%2522%253A%2522pt.ody.mealie%2522%252C%2522url%2522%253A%2522https%253A%252F%252Fgithub.com%252FRMoura98%252Fmealie-android%2522%252C%2522author%2522%253A%2522Ody%2522%252C%2522name%2522%253A%2522Mealie%2522%252C%2522additionalSettings%2522%253A%2522%257B%255C%2522apkFilterRegEx%255C%2522%253A%2520%255C%2522mealie%255C%255C%255C%255C.apk%2524%255C%2522%252C%2520%255C%2522versionExtractionRegEx%255C%2522%253A%2520%255C%2522%255Ev%253F%2528%255B0-9%255D%255B0-9.%255D%252A%2529%2524%255C%2522%252C%2520%255C%2522matchGroupToUse%255C%2522%253A%2520%255C%25221%255C%2522%252C%2520%255C%2522sortMethodChoice%255C%2522%253A%2520%255C%2522date%255C%2522%252C%2520%255C%2522includePrereleases%255C%2522%253A%2520false%252C%2520%255C%2522fallbackToOlderReleases%255C%2522%253A%2520true%252C%2520%255C%2522appAuthor%255C%2522%253A%2520%255C%2522Ody%255C%2522%257D%2522%257D"><img src="https://raw.githubusercontent.com/ImranR98/Obtainium/main/assets/graphics/badge_obtainium.png" height="54" alt="Get it on Obtainium"></a>
</p>

---

## What it does

| | |
|---|---|
| 📲 **Share to import** | Pick **Mealie** in Android's share menu from TikTok, Instagram, YouTube or any recipe site. It imports in the background with a notification ("A importar receita…" → "Receita importada"), and you never leave the app you were in. |
| 🍳 **Mealie, full-screen** | The whole Mealie site in its own app window, with no address bar, and signed in. |
| 🔐 **Works with Google / OIDC sign-in** | Google blocks its sign-in inside apps, so the app signs in once through Chrome and gets a personal Mealie API token. You don't need a password in the app. |
| ⚙️ **Definições** | Long-press the app icon → **Definições**, or *App info → ⚙*, to change the server, re-link the account or sign out. |
| 🪶 **Tiny** | No libraries, no Gradle, no trackers. Plain Android SDK, under 30 KB. |

## Setup

1. Install it with **Obtainium** (button above) or download `mealie.apk` from the [latest release](https://github.com/RMoura98/mealie-android/releases/latest).
2. Open it, type your Mealie address (e.g. `mealie.example.com`) and tap **Entrar com Google**.
3. Chrome opens your server's hand-off page. Sign in, tap **Abrir a app Mealie**, and you're done.

Each person signs in with their own Mealie account, and each phone gets its own token (visible in Mealie under *Profile → API tokens*, where it can be revoked).

## Server side

The one-time sign-in uses a small hand-off page on the Mealie server (`/theme/app-login.html`). It ships with
**[mealie-material-theme](https://github.com/RMoura98/mealie-material-theme)**, a Google / Material 3 look for
Mealie that is injected by an nginx front door, so Mealie itself stays untouched. The theme also adds
one-tap import from the installed web app, a phone bottom bar, tap-to-play recipe videos and more.

## How it works

- **Sign-in.** Mealie accepts an API token as its normal `mealie.access_token` cookie. The hand-off page
  (opened in the real browser, where Google/OIDC sign-in works) creates a token with
  `POST /api/users/api-tokens` and hands it back via `intent://auth?token=…&server=…`. The app stores it
  and sets the cookie for its WebView.
- **Import.** `ShareActivity` pulls the first URL out of the shared text and starts `ImportService`, a
  `dataSync` foreground service that calls `POST /api/recipes/create/url` with the token. When it finishes,
  the notification opens the recipe by **id**, because the slug can change if the server renames the recipe.
- **Nothing built in.** The server address is entered at setup, so one APK works for any Mealie.

## Build

```sh
./build.sh   # → out/mealie.apk
```

It runs the Android SDK from `~/android/sdk` inside a throwaway `eclipse-temurin` JDK container, with no Gradle.
On the first run it creates a signing key (`mealie.keystore` + `.keystore-pass`). They are **git-ignored**. Keep them,
because updates must be signed with the same key. Bump `versionCode` in `AndroidManifest.xml` for each release, then
attach `out/mealie.apk` to a GitHub release tagged `vX.Y`. Obtainium reads the version from the tag.

## Licence

[MIT](LICENSE).
