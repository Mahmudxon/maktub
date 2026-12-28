# Maktub Messenger

**Maktub** is an unofficial Telegram client for Android. It is a fork of the [official Telegram source code](https://github.com/DrKLO/Telegram) and works with your existing Telegram account.

> Maktub is not made, endorsed or supported by Telegram.

<a href="https://play.google.com/store/apps/details?id=uz.maktub.messenger"><img src="docs/google-play-badge.png" width="220" alt="Get it on Google Play"></a>

[O‘zbekcha](#ozbekcha)

## What is different

- **A design for each phone.** One UI style on Samsung, HyperOS style on Xiaomi, and Maktub's own style on other Android devices, each with a day and a night theme.
- **Feed.** One full-screen stream with stories of your contacts, posts of the channels you follow and posts of similar channels.
  - Text posts are typeset to be read, and replies show the original post.
  - Videos and audio play on their own; audio plays on a spinning disc.
  - The order is new each time you open the Feed, and posts you have seen go to the end.
  - A tap opens the post in its channel.
- **Two themes only.** Telegram's custom themes and theme installation are removed.
- **No purchases in the app.** Telegram Premium and Stars can be bought only in the official Telegram app. What you already own keeps working.
- **Ads in the Feed.** Native ads from AdMob and Yandex can appear between Feed posts. Without ad ids in the build they are off.

## Status

Maktub is in development, and there is no public release yet. It is based on Telegram for Android 13.4.6 (7421).

## Build

You need Android Studio with Android SDK 36. The NDK versions used are 27.2.12479018 (app) and 28.2.13676358 (media module).

1. Clone the repository with its submodules:

   ```bash
   git clone --recursive --shallow-submodules https://github.com/Mahmudxon/maktub.git
   ```

   If you forgot `--recursive`, run this inside the folder:

   ```bash
   git submodule update --init --recursive --depth=1
   ```

2. Get your own `api_id` and `api_hash` at [my.telegram.org](https://core.telegram.org/api/obtaining_api_id) and put them in `local.properties` in the project root. This file is not in git, so keep it that way:

   ```properties
   TELEGRAM_API_ID=12345
   TELEGRAM_API_HASH=your_api_hash
   ```

   Environment variables with the same names work too. The build stops with a message if they are missing.

3. Build the debug app:

   ```bash
   ./gradlew :TMessagesProj_App:assembleAfatDebug
   ```

   The APK is written to `TMessagesProj_App/build/outputs/apk/afat/debug/app.apk`.

### Optional settings in `local.properties`

| Key | What it does |
|---|---|
| `maktub.abi` | Limits debug builds to one architecture, for example `arm64-v8a`, which makes them faster |
| `ADS_ADMOB_APP_ID`, `ADS_ADMOB_NATIVE_ID` | AdMob ids for Feed ads. Ads stay off in release builds without the app id |
| `ADS_YANDEX_NATIVE_ID` | Yandex native ad unit id |

Debug builds use the public test ids of the ad networks.

### Before you publish your own build

The files below come from the official repository and are placeholders. Replace them with your own, and do not commit your keys or passwords:

- `TMessagesProj/config/release.keystore`: a public dummy key. Anyone can sign an "update" with it. Keep your own key outside the project, and point `maktub.signing` in `local.properties` to a file with `storeFile`, `keyAlias` and `password`.
- `google-services.json`: needed for push notifications. Create a Firebase project for the package `uz.maktub.messenger` (and `uz.maktub.messenger.beta` for debug).
- The Google Maps key in the manifests, and the service files of any other store variant you build.

## For developers

Maktub's own code is mostly in:

- `TMessagesProj/src/main/java/org/telegram/ui/maktub`: design system, Feed and redesigned screens
- `TMessagesProj/src/main/java/org/telegram/messenger/ads`: Feed ads

Telegram's documentation: [API](https://core.telegram.org/api), [MTProto](https://core.telegram.org/mtproto), [security guidelines](https://core.telegram.org/mtproto/security_guidelines).

## License

GNU General Public License v2, the same as the original. See [LICENSE](LICENSE). The original code belongs to Telegram and its contributors.

Google Play and the Google Play logo are trademarks of Google LLC.

---

## O‘zbekcha

**Maktub** — Android uchun norasmiy Telegram ilovasi. U [Telegram'ning rasmiy kodi](https://github.com/DrKLO/Telegram) asosida qilingan va mavjud Telegram akkauntingiz bilan ishlaydi. Telegram kompaniyasiga aloqasi yo‘q.

<a href="https://play.google.com/store/apps/details?id=uz.maktub.messenger"><img src="docs/google-play-badge.png" width="220" alt="Google Play’dan yuklab olish"></a>

- **Har bir telefonga o‘z dizayni:** Samsung'da One UI, Xiaomi'da HyperOS, qolganlarida Maktub dizayni. Kunduzgi va tungi mavzu bor.
- **Feed:** kontaktlaringizning hikoyalari, obuna bo‘lgan va ularga o‘xshash kanallarning postlari bitta lentada. Har kirganingizda tartib yangilanadi.
- **Xaridlar:** Premium va Yulduzlarni faqat rasmiy Telegram ilovasida sotib olish mumkin.
- **Reklama:** Feed postlari orasida reklama chiqishi mumkin.

Ilova hali ishlab chiqilmoqda, ommaviy versiyasi chiqmagan. Yig‘ish tartibi yuqorida, [Build](#build) bo‘limida.
