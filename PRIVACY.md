# Soukromí

Euroklíč Mapa je nezávislý projekt. Ve zkratce: **aplikace bez tvého souhlasu nic nepočítá ani neodesílá o tom, jak ji používáš.**
Úplné zásady jsou na webu: <https://euroklic.odjezdy.online/soukromi.php>, podmínky použití na
<https://euroklic.odjezdy.online/podminky>.

## Poloha

Poloha slouží k seřazení míst podle vzdálenosti a k vycentrování mapy. Aplikace funguje i bez povolené polohy.
Souřadnice se z telefonu posílají jen k vyhledání toho, co si zobrazíš v okolí:

- **seznam míst:** poslední známá poloha jde na `euroklic.odjezdy.online`, aby poslal místa v okolí (do 500 km);
- **Odjezdy a widget:** poloha nebo střed mapy jde na `app.odjezdy.online`, aby poslal zastávky, vozidla a odjezdy v okolí;
- **Spojení MHD:** když ho otevřeš, jde na `app.odjezdy.online` tvoje poloha a souřadnice cíle;
- **odkazy do map** (Navigovat, Mapy.com): po klepnutí dostane souřadnice mapová aplikace nebo web, který se otevře.

Požadavky jdou bez účtu a bez ID zařízení (server jako každý web vidí IP adresu).

## Průvodce během jízdy

Průvodce sleduje polohu **jen po klepnutí na „Spustit průvodce“** a jen do jeho ukončení (nejdéle 3 hodiny, po
poslední jízdě se sledování vypne samo), i se zhasnutou obrazovkou. **Poloha z průvodce se nikam neposílá**,
vyhodnocuje se v telefonu a neukládá se. Oprávnění k poloze „vždy“ aplikace nežádá: na iPhonu stačí „při používání
aplikace“ (systém ukazuje indikátor polohy), na Androidu běží služba na popředí se stálým oznámením.
Upozornění na výstup jsou místní oznámení; nahlas je říká hlasový výstup telefonu (jde vypnout) a na iPhonu je stav
i na zamčené obrazovce (živá aktivita). Obojí se děje jen v telefonu, nic se neposílá. Kód: `Models/RideTracker.swift`, `Services/RideGuideStore.swift`
(iOS) a `rideguide/` (Android).

## Dobrovolné anonymní měření

V nastavení (Více → Soukromí) je přepínač **„Pomoci vylepšit aplikaci anonymním měřením“**.
**Ve výchozím stavu je vypnutý.** Dokud ho nezapneš, aplikace neodešle žádnou statistiku.

Když ho zapneš, aplikace pošle na `https://euroklic.odjezdy.online/api_app_event.php` jen tři údaje:

```json
{"event": "place_open", "platform": "android", "version": "1.3.0"}
```

- `event` je jedna z těchto událostí: `app_open` (otevření aplikace), `place_open` (otevření místa),
  `navigate` (klepnutí na Navigovat), `search` (hledání adresy), `vote` (hlas u místa), `place_add` (přidání místa),
  `comment_add` (komentář), `report` (nahlášení problému), `mode_departures` (přepnutí na režim Odjezdy).
- `platform` je `android` nebo `ios`, `version` je číslo verze aplikace.

**Co se neposílá:** poloha, hledaný text, název ani ID místa, obsah komentáře, ID účtu, ID zařízení, reklamní ID, IP adresa
se neukládá, žádné cookies ani přihlašovací údaje. Požadavek jde mimo přihlášení a mimo ostatní komunikaci aplikace.

Server uchovává pouze **denní počty** (den, událost, platforma, verze). Z nich nejde poznat jednotlivý člověk ani zařízení.
Chyby při odeslání se ignorují. Měření lze kdykoli vypnout stejným přepínačem.

Kód měření je v repu: `app/src/main/java/cz/euroklicmapa/data/analytics/Analytics.kt` (Android)
a `ios/EuroklicMapa/Services/Analytics.swift` (iOS).

## Kontrola nové verze

Aplikace se instaluje ze souboru, takže se sama neaktualizuje. Proto se nejvýš jednou za 12 hodin zeptá serveru
`https://euroklic.odjezdy.online/api_app_version.php` na číslo nejnovější stabilní verze. Je to obyčejný dotaz bez
účtu, bez ID zařízení a bez jakýchkoli dat o tobě (server jako každý web vidí jen to, že se někdo zeptal). Když je
verze vyšší než tvoje, ukáže se ve Více karta s odkazem na stažení; „Později“ ji pro tu verzi schová.
Betaverze se na novou verzi neptá. Kód: `data/update/UpdateChecker.kt` (Android) a `Services/UpdateChecker.swift` (iOS).

## Ostatní komunikace

Aplikace stahuje seznam míst z `euroklic.odjezdy.online` a dlaždice mapy z Mapy.com (na iPhonu volitelně Apple Maps). Dlaždice se do telefonu neukládají. Mapa v průvodci během jízdy na iPhonu si od Apple Maps vyžádá trasu pěšky po chodnících, Apple přitom dostane začátek a konec té cesty (zastávku a cíl, ne vaši polohu).
Přihlášení (Discord nebo Google) je dobrovolné a potřebuješ ho jen k přidání místa, komentáře, fotky nebo nahlášení.
Když nahlásíš, že klíč nefunguje, místo je mimo provoz nebo tam není, důvod a datum se u místa hned veřejně ukážou, bez tvého
jména a nejdéle na 30 dní. Poznámku a tvoje jméno vidí jen moderátoři.
