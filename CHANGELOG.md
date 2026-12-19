# Changelog

[← README](README.md) · [العربية](CHANGELOG.ar.md)

## 0.5.1

- First run now asks you to choose: GPS location or manual place entry. The permission dialog no longer appears unasked.

## 0.5.0

- No Google anywhere: your location now comes from Android's own GPS, place names from a bundled offline city list, and the app works on phones without Google Play services.
- While GPS is looking for a fix, Home shows how long it has been trying, with a Cancel button; near a window or outside is faster indoors advice included.
- Add a place by hand in Places: search cities or type coordinates — no location permission or internet needed.
- The "turn on location" prompt now explains in the app and opens Android's own location settings.

## 0.4.1

- The Qibla card is removed from Home. The finder is now only behind the compass button in the bottom bar.

## 0.4.0

- Qibla finder: the bearing to the Kaaba and the distance from your place, on Home. Tap the card or the new compass button in the bottom bar for a live compass, corrected to true north, with turn guidance until you face the qibla.
- When compass accuracy is low, the finder tells you to wave the phone in a figure-8 to calibrate it.

## 0.3.4

- Home moves to the new day at midnight and when you come back to the app, unless you picked another date.
- The countdown, the next prayer and the reminders follow the place's time zone, even when the phone is set to another one.
- Quick changes in Settings all stick.
- When you change place, the latest place always wins, and reminders are planned again for it.
- Reminders are planned again after a clock, time zone or app update.
- After Isha the countdown runs to tomorrow's Fajr.
- The date picker no longer picks the day before.

## 0.3.3

- Prayer silence is now total: no ringing, notification sounds, alarms, media or vibration. Calls and notifications still arrive, silently.

## 0.3.2

- Calls no longer ring during prayer silence, even when someone calls twice; they still arrive, silently.
- Prayer silence now lasts 25 minutes by default instead of 15 (Fajr stays at 35 minutes, Jumua at an hour). Prayers whose length you set yourself keep it.

## 0.3.1

- Without Do Not Disturb access, the whole Do Not Disturb card is locked, main switch included.
- Settings keeps its scroll position when you change something.

## 0.3.0

- Choose how long each prayer's silence lasts, from 5 minutes to 2 hours, with today's window shown.
- Settings explains every section, and each prayer shows today's time next to its reminder.

## 0.2.0

- Do Not Disturb at prayer time, on by default, and Jumua on Fridays with its own reminder and silence.
- Prayer times calculated on the phone, with the method and the Asr rule chosen by country; no internet permission.
- Today's time shown while correcting a prayer.
- Fixes: Isha after midnight in the far north, days that can't be calculated near the poles, Arabic digits in corrected times.

## 1.0

- First version: prayer times from the Aladhan API, with a 10-year download for offline use. Version numbers restarted at 0.2.0 when the app moved to on-device calculation.
