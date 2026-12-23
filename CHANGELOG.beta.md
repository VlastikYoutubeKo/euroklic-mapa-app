# Beta changelog

Changes in **beta** builds of **Euroklíč Mapa** (Android and iOS), newest first. Czech version: `CHANGELOG.beta.cs.md`.
Stable releases are in `CHANGELOG.md`.

A beta is released with a pre-release tag such as `v1.4.0-beta.1` (add its section here and in the Czech file first).
It is published as a GitHub *pre-release* (never "latest", so stable users are not affected), its notes come from
these files, and the iOS beta source lists it. Heading format: `## <version> — <date>`, items are `- ` bullets;
`[Android]` / `[iOS]` prefixes work as in `CHANGELOG.md`. Keep both files in sync.

## 2.0.0-beta.3 — 2026-12-23
- Mapy.com map tiles are no longer stored on the phone, because their terms forbid it. Without a connection you will see the places and their details, but not the map background. Downloading an area in advance is gone, and tiles saved earlier are deleted after the update.
- Toilet map: "Add place" has its own button.

## 2.0.0-beta.2 — 2026-12-22
- Departures: train numbers are shown for all operators again. After a change on the server they were missing for about a third of trains.
- Maps show the Mapy.com logo and a link to the map data authors, as the Mapy.com terms require.

## 2.0.0-beta.1 — 2026-12-22
- New controls for the whole app: only three tabs at the bottom, Toilets, Transport and Settings. You start on the map; the list of places, search and saved stops open from it, saved places are in Settings.
- On first launch you choose what you want: toilets, transport, or both. Whatever you switch off is not shown in the app. You can change it any time in Settings. No sign-in needed.
- The place card shows the most important things first: whether you need a Euroklíč, where exactly the place is, and opening hours if we know them. The rest is under "More information".
- Clearer voting: "Unlocks fine" and "Does not unlock". If it does not unlock, you can pick a reason after signing in.
- Reported problems (key did not work, out of order, place is not there) show at the place right away, with a date and without the name of the person who reported them.
- Places from the NRZP Euroklíč list are marked as an official source.
- Address search also works for Austria, Germany, Poland and Switzerland.
- Departures: low-floor services are marked where the operator says so. Confusing abbreviations next to stops are gone. When the server is slow, the app no longer claims you are offline.
- [Android] Departures show whether a service is on time or how many minutes late it is.
- [Android] Fixed a crash when going from Transport to Settings.
- [Android] First launch: you can see that places are still downloading, and there is a new "Find toilets near me" button.
- [Android] Corrected the text of the location request: your location is sent to our server only to look up places, stops and connections near you.
- [iOS] Stations with separate toilet opening hours now show those instead of the station hall hours.
- This is a beta with a big change of controls. Please tell us what does not work for you or what you cannot find.

## 1.7.0-beta.1 — 2026-12-01
- New: ride guide. In a connection tap "Ride guide" and "Start the guide". The app follows your phone's location (also with the screen off) and warns you before you get off, for buses and trams with a reminder of the STOP button. It only runs between start and end, and the guide does not send your location anywhere.
- It is a beta: please try it on real rides and do not rely on the warning alone. Location does not work underground, so in the metro the reminder follows the timetable.
- Privacy: the texts about location are corrected (since 1.6.0 the connection search sends your location to odjezdy.online).

## 1.4.0-beta.1 — 2026-11-24
- First beta. Betas come out before a stable release so new features can be tried early; they may contain bugs.
- Optional anonymous usage measurement (More → off by default). It only counts which features are used, never location or personal data. Details are in PRIVACY.md.
- [iOS] The beta is a separate app ("Euroklíč β", icon with a BETA ribbon), so it installs next to the stable version. In SideStore and other sideload stores it is the second app in the same source.
- [iOS] Data transfer between the stable version and the beta (More → Data transfer): export favorite places, favorite stops, votes and settings to a file in one app and import it in the other. Nothing is deleted, favorites are only added. Login is not transferred. Export is available in the stable version from the next stable release.
- [iOS] Odjezdy: a panel at the bottom of the map with stop search and nearby stops with their next departures. Drag the handle up or tap it to expand.
- [Android] The beta installs over the stable version and keeps your data.