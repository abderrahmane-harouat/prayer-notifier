# Privacy

[← README](../README.md) · [العربية](privacy.ar.md)

The goal is a prayer app that trusts no one with where you are: not the developer, not Google, and as little as possible Android itself. The Google part is done: the app contains no Google Play services code and never talks to Google. This section says exactly what happens, and [TODO.md](../TODO.md#privacy) tracks the little that remains (country borders for manual places near a border, distribution outside Google Play, and a full test run on a phone without Google).

## What the app never does

- **It cannot go online.** It has no internet permission, so Android blocks every network connection it might try to open. Nothing can be sent anywhere, even by mistake or by a library.
- No accounts, analytics, crash reporting, ads or trackers.
- No Google Play services: no fused location, no geocoder service, no Play code in the APK at all.
- Prayer times, the calculation method, the Hijri date and the reminders are all worked out on the phone.

## What stays on the phone

Your current place and saved places (name, coordinates, country, time zone) and your settings, in the app's private storage. Android backup is turned off (`allowBackup="false"`), so none of it is copied to Google Drive or to a new phone, and uninstalling the app deletes all of it.

## How location works, with no Google

- **Position** comes from Android's own `LocationManager` GPS provider (`GpsPositionProvider.kt`). The phone's GPS chip listens to satellites and computes the fix on the phone: no Wi-Fi or cell-tower databases, no network request. GPS alone can take up to a minute indoors, so while it looks, Home shows how long it has been trying, how to get a faster fix, and a Cancel button; a recent last-known GPS fix is reused, and any last-known fix is the fallback after a timeout.
- **Naming the place, its country and its time zone** come from a city list bundled in the app (GeoNames `cities5000`, CC BY 4.0, trimmed): the nearest city names a fresh fix, and manual places take their country and time zone from the nearest city. A fresh fix's country and time zone come from the phone itself (its mobile network and its time zone), both answered on the phone. For manual places, bundled country borders (Natural Earth, simplified) decide the country first — so a place near a border gets its own country's calculation method — with the nearest city as fallback.
- **The "turn on location" prompt** is an explanation in the app leading to Android's own location settings — no Play services dialog.
- **A place can be set without the location permission at all:** in Places, search the bundled cities by name (English, ASCII or Arabic) or type coordinates. No internet is needed for any of it.
- Because nothing Google is involved, the app works on phones without Google Play services (GrapheneOS without sandboxed Play, LineageOS without microG). A whole-flow test on such a phone is still on the [TODO](../TODO.md#privacy) list.

## Good to know

- Airplane mode changes nothing: the app is never online, and GPS, naming, times and reminders all work offline.
- Once your place is set, the app needs nothing else: reminders and times keep working with location off.
- Do Not Disturb is switched through Android on the phone itself; nothing about it leaves the phone.

## What has to be trusted to Android

Every app runs on its operating system and depends on it: the GPS hardware and location stack, the clock and time zone, the alarms that fire reminders, notifications, and the app's private storage. These parts of Android run on the phone and the app sends them nothing beyond what they need. The app also reads the mobile network's country and the time zone's region, both answered on the phone without a network request. What the operating system, or the phone maker's version of it, does on its own cannot be checked from inside an app. A privacy-focused Android such as GrapheneOS reduces this, and the app no longer needs anything Google makes to run there.
