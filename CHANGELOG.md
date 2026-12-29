# Changelog

Changes to **Euroklíč Mapa** (Android and iOS), newest version first. Czech version: `CHANGELOG.cs.md`.

When a version is released (git tag `v*`), the matching section of both files is used as the
GitHub Release description, and both files are bundled in the app (More → What's new; it also
shows by itself after an update). The app shows the one matching the phone's language.
A section heading must look like `## <version> — <date>`, items are `- ` bullets. A bullet starting
with `[Android]` or `[iOS]` is shown only in that app (the tag is hidden); untagged bullets are shown
in both. Keep both files in sync.

## 2.0.0 — 2026-12-29
- New navigation for the whole app: just three tabs at the bottom, Toilets, Transport and Settings. You start right on the map. Open the list of places and the search from there; favourite places are in Settings.
- On the first start you choose what you want: toilets, transport, or both. What you turn off disappears from the app. You can change it in Settings at any time.
- A short tour of how the app works, including the voice of the ride guide. It only starts if you say yes, and you can find it again in Settings → How the app works.
- The place card shows the most important things first: whether you need a Euroklíč, where exactly the place is, and opening hours if we know them. The rest is under “More information”.
- Clearer voting on whether the toilet can be unlocked. If it can't, you can pick a reason after signing in.
- Reported problems (the key didn't work, out of order, the place isn't there) are shown on the place with a date and without the name of the person who reported them.
- Address search shows places around that address and also works for Austria, Germany, Poland and Switzerland. If it can't find the address, it says so.
- “Nearest toilet” never offers a key pickup point instead of a toilet.
- Places from the NRZP Euroklíč list are marked as an official source.
- Departures: low-floor services are marked if the operator provides that. When the server is slow, the app no longer claims you are offline.
- [Android] Stored places appear right after the start, without waiting for the server.
- [Android] Departures show whether a service is on time or how many minutes late it is.
- [Android] Works better with large text and with the phone turned sideways.
- [iOS] When you open the app or get back online, older places update by themselves, so you also see newly reported problems. Before, you had to refresh the list by hand.
- [iOS] If the places can't be downloaded on the first start, the map says so and offers “Try again”.
- [iOS] Stations with separate toilet opening hours now show those instead of the station hall hours.
- [iOS] The map of the whole country no longer freezes the app when an accessibility tool reads it. When zoomed far out it reads the controls, and the places are in the List.

## 1.7.6 — 2026-12-23
- Mapy.com map tiles are no longer stored on the phone, because their terms forbid it. Without a connection you will see the places and their details, but not the map background. Downloading an area in advance is gone, and tiles saved earlier are deleted after the update.
- Toilet map: "Add place" has its own button.

## 1.7.5 — 2026-12-22
- Departures: train numbers are shown for all operators again. After a change on the server they were missing for about a third of trains.
- Maps show the Mapy.com logo and a link to the map data authors, as the Mapy.com terms require.

## 1.7.4 — 2026-12-19
- Wheelchair platforms, lifts and accessible entrances are no longer shown as toilets. They have their own filter "Platforms and lifts", their own teal marker, and the detail says plainly that it is not a toilet and that nobody has checked it. "Nearest toilet" never picks one.
- Notices from the author: when something important changes (for example the key distribution is paused), a dismissible notice appears at the top of the app. Closed notices stay closed.

## 1.7.3 — 2026-12-19
- Clearer screens: both maps have the same "Toilets | Departures" switch at the top left, so you can see which mode you are in.
- Place detail: one main button instead of two. When it is walkable it is "Walk"; otherwise "Public transport connection". The other option stays as a quieter button and the distance is no longer repeated.
- Toilet map [iOS]: "Add place" and the offline map are in the "…" menu at the top; the "Nearest toilet" button only shows until your location is known (otherwise the panel at the bottom lists the nearest places).
- Both maps look the same: the mode switch and location button at the top, below them the search and the filters in the same style (an active filter is blue with a check mark). On the Departures map the stop or vehicle search is at the top like on the toilet map, and the bottom panel is titled "Nearby stops".
- Departures: a train no longer shows twice. When it runs in a regional feed (DÚK, PID, IDOL…) with delay and stops, its copy from the national rail feed (without delay and stops) is hidden.
- Departures: a train shows its line or train number, never a train name. The vehicle card also says "Train no. …".
- Departures: zoomed in, the fleet number of a bus or tram is shown under its line as a small dark tag, so the two are not confused. The vehicle card shows it too.

## 1.7.2 — 2026-12-03
- Ride guide: a map of the connection. The ride is drawn along the road or rail (as the planner computes it, not the operator's own route), walks as a dashed line, the stops of the current ride, the destination and your position. A button makes the map follow you. Without internet the line and stops stay, only the map tiles are missing.
- Ride guide: while riding it shows how far and how long to your stop ("About 1.2 km to your stop · stops: 7 · ~11 min") and the list of stops with times, the passed ones greyed out.
- Ride guide: the delay is now shown for every carrier. It is measured from your position against the timetable stop by stop, and the planner's delay (PID only) is used until then. The expected times in the list shift by the delay.
- Connections: when the planner says the timetables for that day are only partial (typically from 13 December), a warning is shown in the connection list and in the guide.
- Ride guide [Android]: the ongoing notification also shows the distance to your stop and the delay.

## 1.7.1 — 2026-12-02
- Ride guide: the warnings are now also spoken aloud like in a navigation app (music is lowered for a moment, it works with the screen off). You can turn the voice off in the guide.
- Ride guide [iOS]: a Live Activity on the lock screen and in the Dynamic Island shows the line, the next stop and when your stop is coming.
- Ride guide: before boarding it tells you to walk to the stop, and at a transfer to walk to the next stop. Until now it showed only "Board at ...".
- Ride guide [Android]: the ongoing notification shows the next stop and how many are left.

## 1.7.0 — 2026-12-01
- New, experimental: ride guide. In a connection tap "Ride guide" and "Start the guide". The app then follows your phone's location (also with the screen off) and warns you before you get off. For buses, trams and trolleybuses it reminds you of the STOP button after you leave the stop before yours. In the metro, where location does not work, the reminder follows the timetable and is only an estimate. The guide runs only between start and end and does not send your location anywhere. Please do not rely on the warning alone and follow the announcements in the vehicle.
- Privacy texts corrected: since 1.6.0 the app sends your location to odjezdy.online to look up connections, stops and departures near you. The text of the location permission and the privacy notes now say so.

## 1.6.1 — 2026-11-27
- Connections: new step-by-step instructions in plain sentences (walk to the stop, which line to board and when, where to get off). For buses, trams and trolleybuses they remind you of the STOP button at request stops. When the planner knows the current delay, it is shown.
- Odjezdy: some stops had a wrong name on the server. The app checks the names of your favourite stops once and corrects them.

## 1.6.0 — 2026-11-27
- Connections by public transport: in a place's detail the new "Spojení MHD" button finds a way from where you are to the place with the timetables of odjezdy.online (buses, trains, trams and metro across Czechia). It shows when to leave, the walk to the stop, the lines with the line number, direction and times, transfers, the walk to the place and when you arrive. Walking is an estimate along a straight line, and the app says that the accessibility of the way and of the stops is not verified. If a vehicle is marked as accessible in the timetable data, the app says so. The first search of the day can take up to a minute.
- New in the place menu and in the connection window: "Trasa pěšky v Mapy.com" opens a walking route in Mapy.com (Mapy.com cannot be opened in the public transport mode from outside).
- The connection is not available for days the timetables do not cover yet (the app says so).

## 1.5.1 — 2026-11-26
- [iOS] A place that OpenStreetMap lists as out of service now shows a clear notice in its detail: "listed as out of service in OpenStreetMap, status not verified". The place is not hidden and the app does not claim it is closed.
- [iOS] Odjezdy: stops nearby load in a single request and the platforms of one stop are merged, so the list is shorter and tidier. Stop names such as "Praha,,Hlavní nádraží" are now written correctly.

## 1.5.0 — 2026-11-26
- Getting there: a choice between walking and public transport next to the Navigate button. Walking is only offered where it makes sense (up to about 45 minutes), a longer trip offers public transport only. The times are estimates and the app says that the accessibility of the way is not verified.
- [iOS] The walking route is drawn right on the map along real paths, with the time and distance. For public transport the app shows an estimate and Maps then show the route with changes.
- [iOS] Odjezdy look more like the rest of the app: the same tab bar and bookmark icon as in Euroklíč, filters with a name and the yellow mark, softer cards and a smooth switch between the two modes. The stop sign, the line badges and the delay colours stay as they were.
- [iOS] Odjezdy: stops nearby load faster (one request instead of six).
- [iOS] The place detail sheet opens a bit higher so the Go button is always in view.

## 1.4.1 — 2026-11-26
- A new version notice: the app asks the server at most every 12 hours whether a newer version exists and, if so, shows a card at the top of More with a download button (Later hides it for that version). Beta builds are never prompted. It is an anonymous request, see PRIVACY.md.
- The place note from OpenStreetMap is no longer taken from disused places, so stations no longer show an outdated "closed" note (for example Praha hl.n.). The data are fixed on the server, no update is needed for that.

## 1.4.0 — 2026-11-25
- Optional anonymous usage measurement (More → Privacy). It is off by default, only counts which features are used and never collects location or personal data. Details are in PRIVACY.md.
- [iOS] A short welcome screen on first launch. You can open it again in More → How the app works.
- [iOS] Redesigned place detail: the note about the place (for example a long-term closure) is right under the title, the Navigate button is more compact, station accessibility comes before the departures, departures can be collapsed, and saving a place uses a bookmark.
- [iOS] A calmer map: one clear "Nearest toilet" button, the other actions (Add a place, Download map) are in a menu, and the Odjezdy switch is a secondary button. The map controls and the list of nearby places also hold up at the largest text sizes.
- [iOS] Odjezdy: a panel at the bottom of the map with stops nearby and their next departures (stops show up immediately, departures fill in as they load), transport filters with names and a checkmark, and search for a stop or vehicle.
- [iOS] More → Data transfer: export favorite places, favorite stops, votes and settings to a file and import them in another copy of the app, for example the beta. Statistics moved one level down.
- [iOS] Favorites have a clearer empty state.

## 1.3.0 — 2026-11-20
- Offline mode: without a connection the app runs from the downloaded places and the saved map, and says so at the top of the map. The map of an area can be downloaded in advance (the download button on the map). On iPhone this works with the Mapy.com map only.
- One-tap switch between Euroklíč and Odjezdy right on the map (no more digging through More). On Android there is also a home-screen shortcut: long-press the app icon → Departures.
- Adding a photo now offers three sources: take a photo, choose from the gallery, or choose from files.
- [Android] When adding a place, the map opens on your location, and the "Use my location" button moves the pin there.
- [iOS] The "Add a place" form is redesigned: the map opens on your location with a "My location" button, clearer photo and submit buttons.

## 1.2.2 — 2026-11-20
- [Android] The app is now in English and Czech. It follows the phone's language: Czech phones get Czech, everything else gets English.
- [Android] "What's new" is shown once after an update; the full history is in More → What's new.
- [Android] New Odjezdy mode (public transport), switch it in More → Odjezdy mode: live vehicle map with line numbers and a type filter, a vehicle card with delay, route, fleet number and vehicle details, stops with departures, stop search and favorite stops.
- [Android] Home-screen widget "Nearest toilet" (More → Home screen widget).
- [iOS] A short confirmation after voting or sending a comment, photo or report, and your vote on a place is remembered after a restart.
- [iOS] Clearer voting buttons ("Works" / "Doesn't work"), "No votes yet" is no longer green, warnings are easier to read, counts in the statistics are plain numbers.

## 1.2.1 — 2026-11-20
- [Android] The app is now available as a signed APK on GitHub Releases (EuroklicMapa.apk). It is not on Google Play or the App Store, so install it from the file.

## 1.2.0 — 2026-11-19
- [iOS] The app is now in English and Czech. It follows the phone's language: Czech phones get Czech, everything else gets English (including this changelog, widgets and permission prompts).
- [iOS] Distances use a decimal point in English and a comma in Czech.

## 1.1.0 — 2026-11-19
- [iOS] New Odjezdy mode (public transport): live vehicle positions on the map with the line number, transport type filter, a vehicle card with destination, delay and route, departures from stops, stop and vehicle search, favorite stops and service alerts. Switch it in More → App mode.
- [iOS] Widgets: Nearest toilet and Departures nearby (on the Home Screen and the Lock Screen).
- [iOS] Profile picture and name of the logged-in user in More.
- [iOS] Add a comment or photo to a place, report a problem and (for admins) the approval queue.
- [iOS] Address search on the Euroklíč map.

## 1.0.1 — 2026-11-19
- [iOS] A place's photo can be opened full screen (pinch with two fingers or double-tap to zoom).
- [iOS] Odjezdy: fixed loading of DÚK services (the operator sent times in a different format, so they were dropped) and added an operator switch.
- [iOS] Logging in with Discord and Google now returns to the app when finished (it used to stay on the web and not log you in).
- [iOS] The app has its own icon.
- [iOS] After an update the app shows what's new; the full list is in More → What's new.

## 1.0.0 — 2026-11-19
- [iOS] Place detail as a card over the map: a big Navigate button, live departures from the nearest stops (odjezdy.online), details, voting and comments.
- [iOS] Full-screen map centered on your location, with a panel of the nearest places.
- [iOS] Choice of base map: Mapy.com or Apple Maps (More → Map).
- [iOS] Dark mode and more readable links on a dark background.
- [iOS] Sources for SideStore, AltStore, Feather and LiveContainer are at euroklic.odjezdy.online.
