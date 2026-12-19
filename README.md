# Prayer Notifier

**English** · [العربية](README.ar.md) · Version 0.5.0 · [Changelog](CHANGELOG.md)

A privacy-first prayer times app for Android. Prayer times are calculated on your phone from the sun's position, so it works offline for any date, and the app has no internet permission at all. A reminder before each prayer, Do Not Disturb during prayer, and Jumua on Fridays, in Arabic and English. No ads, no analytics, no tracking.

Finding and naming your place needs no Google and no internet: GPS comes from Android itself and names from a bundled city list; [Privacy](docs/privacy.md) explains exactly what stays on the phone.

<p>
  <img src="docs/screenshots/home_en.png" width="160" alt="Home screen: next prayer, countdown and today's prayers" />
  <img src="docs/screenshots/settings_en.png" width="160" alt="Settings: each prayer with today's time and its reminder, and Jumua on Fridays" />
  <img src="docs/screenshots/prayer_sheet_en.png" width="160" alt="One prayer's reminder and time correction, with today's time changing from 12:35 to 12:40" />
  <img src="docs/screenshots/dnd_en.png" width="160" alt="Do Not Disturb at prayer time: how long each prayer stays silent, and today's window" />
  <img src="docs/screenshots/qibla_en.png" width="160" alt="Qibla finder: live compass with the bearing to the Kaaba" />
  <img src="docs/screenshots/home_ar.png" width="160" alt="Home screen in Arabic, right-to-left" />
</p>

## Features

- **Calculated on your phone**: any date, no internet, nothing to download. The method and the Asr time follow your country's official authority, or the one your mosque uses.
- **A reminder before each prayer**: a quiet notification, on time or 5 to 30 minutes before, for all prayers at once or each one.
- **Do Not Disturb at prayer time**: on at each adhan, off by itself after 35 minutes for Fajr, an hour for Jumua and 25 minutes for the others, or the length you choose.
- **Jumua on Fridays**: its own reminder (30 minutes before by default) and its own silence.
- **Time corrections**: move a prayer up to 30 minutes either way to match your mosque, seeing today's time change as you do, and the Hijri date up to 2 days.
- **Countdown and calendar**: the next prayer, Hijri and Gregorian dates, any day you pick, saved places.
- **Qibla finder**: the bearing to the Kaaba from your place, with the distance. Tap the compass button in the bottom bar for a live compass corrected to true north — turn until the marker reaches the top.
- **Arabic and English**, right to left in Arabic, with a design inspired by [Wonderous](https://wonderous.app).

## Documentation

| Document | What's in it |
|---|---|
| [How it works](docs/how-it-works.md) | Every feature in detail, the calculation and methods by country, reminders, Do Not Disturb, Jumua, permissions |
| [Privacy](docs/privacy.md) | What never leaves the phone, and how location works with no Google involved |
| [Development](docs/development.md) | Building, signed releases, test commands, the multi-day simulation, project structure, the optional Arabic font |
| [Changelog](CHANGELOG.md) | What changed in each version |
| [TODO](TODO.md) | Planned work and remaining follow-ups |

## Quick start

```sh
git clone https://github.com/abderrahmane-harouat/prayer-notifier.git
cd prayer-notifier
git config core.hooksPath .githooks   # blocks keys and licensed fonts from commits
./gradlew :app:installDebug           # build and install on a device or emulator
```

Needs JDK 17–21 and Android SDK 36. The app runs on Android 8.0 and later; Do Not Disturb at prayer time needs Android 10. More in [Development](docs/development.md).

## Credits

- Prayer time calculation: [Adhan](https://github.com/batoulapps/adhan-java) by Batoul Apps (MIT); method parameters from the [Aladhan API](https://aladhan.com/prayer-times-api)
- Place names, countries and time zones: [GeoNames](https://www.geonames.org) `cities5000` (CC BY 4.0), trimmed and bundled in the app; country borders from Natural Earth (public domain)
- Signed release certificate (SHA-256): `083c94aa7c20efc2b4ae687aad13e454fd68f63eb44f29e6215b71f225be899f` — check any APK with `apksigner verify --print-certs`
- Design inspiration: [Wonderous](https://wonderous.app) by gskinner
- Icons: [Phosphor Icons](https://phosphoricons.com) (MIT)
- Fonts (SIL Open Font License): [Yeseva One](https://fonts.google.com/specimen/Yeseva+One), [Tenor Sans](https://fonts.google.com/specimen/Tenor+Sans), [Raleway](https://fonts.google.com/specimen/Raleway), [Amiri](https://fonts.google.com/specimen/Amiri)
- Arabic typeface (optional, not included): [Thmanyah](https://font.thmanyah.com/)

## License

The code is released under the [MIT License](LICENSE) © 2026 Abderrahmane Harouat. Bundled fonts and icons keep their own licenses, with the texts in `app/src/main/assets/licenses/`. The Thmanyah font is not part of this repository and is not covered by the MIT License.
