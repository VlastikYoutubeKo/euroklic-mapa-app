# Beta changelog

Změny v **beta** verzích aplikace **Euroklíč Mapa** (Android a iOS), nejnovější nahoře. Anglická verze je v `CHANGELOG.beta.md`.
Stabilní verze jsou v `CHANGELOG.cs.md`.

Beta se vydává tagem s příponou, např. `v1.4.0-beta.1` (nejdřív přidej její sekci sem i do anglického souboru).
Vyjde jako GitHub *pre-release* (nikdy ne „latest“, takže stabilní uživatele se netýká), text vydání se bere
z těchto souborů a uvede ji i iOS beta zdroj. Nadpis sekce `## <verze> — <datum>`, položky jsou odrážky `- `;
značky `[Android]` / `[iOS]` fungují stejně jako v `CHANGELOG.md`.

## 2.0.0-beta.3 — 2026-12-23
- Mapové podklady Mapy.com se už do telefonu neukládají, zakazují to jejich podmínky. Bez připojení proto uvidíte místa a jejich detaily, ale ne podklad mapy. Stažení mapy oblasti předem jsme odebrali a dříve uložené podklady aplikace po aktualizaci smaže.
- Mapa toalet: „Přidat místo“ má vlastní tlačítko.

## 2.0.0-beta.2 — 2026-12-22
- Odjezdy: číslo vlaku je zase vidět u všech dopravců. Po změně na serveru chybělo zhruba u třetiny vlaků, hlavně v Jihočeském, Moravskoslezském, Zlínském a Královéhradeckém kraji.
- Mapy ukazují logo Mapy.com a odkaz na autory mapových podkladů, jak to vyžadují podmínky Mapy.com.

## 2.0.0-beta.1 — 2026-12-22
- Nové ovládání celé aplikace: dole jsou jen tři záložky, Toalety, Doprava a Nastavení. Začíná se rovnou mapou; seznam míst, hledání i oblíbené zastávky otevřete z ní, oblíbená místa najdete v Nastavení.
- Při prvním spuštění si vyberete, co chcete: toalety, dopravu, nebo obojí. Co vypnete, v aplikaci neuvidíte. Změnit to jde kdykoli v Nastavení. Přihlášení není potřeba.
- Karta místa ukazuje nejdřív to nejdůležitější: jestli potřebujete Euroklíč, kde místo přesně je a otevírací dobu, pokud ji známe. Zbytek je pod „Více informací“.
- Hlasování je jasnější: „Jde odemknout“ a „Nejde odemknout“. Když to nejde, můžete po přihlášení vybrat důvod.
- Nahlášené problémy (klíč nefungoval, mimo provoz, místo tu není) se u místa ukážou hned, s datem a bez jména toho, kdo je nahlásil.
- Místa ze seznamu Euroklíč NRZP jsou označená jako oficiální zdroj.
- Hledání adresy funguje i pro Rakousko, Německo, Polsko a Švýcarsko.
- Odjezdy: u spojů je vidět, že jsou nízkopodlažní, pokud to dopravce uvádí. Zmizely nesrozumitelné zkratky u zastávek. Když server odpovídá pomalu, aplikace už netvrdí, že jste offline.
- [Android] Odjezdy ukazují, jestli spoj jede včas nebo o kolik minut má zpoždění.
- [Android] Opravený pád při přechodu z Dopravy do Nastavení.
- [Android] První spuštění: je vidět, že se místa teprve stahují, a přibylo tlačítko „Najít toalety poblíž mě“.
- [Android] Opravený text u žádosti o polohu: poloha se našemu serveru posílá jen k vyhledání míst, zastávek a spojení ve vašem okolí.
- [iOS] U stanic s vlastní otevírací dobou WC se ukazuje ta, ne doba nádražní haly.
- Je to beta s velkou změnou ovládání. Napište nám prosím, co vám nesedí nebo co nemůžete najít.

## 1.7.0-beta.1 — 2026-12-01
- Novinka: průvodce během jízdy. U spojení klepněte na „Průvodce během jízdy“ a „Spustit průvodce“. Aplikace sleduje polohu telefonu (i se zhasnutou obrazovkou) a upozorní vás před výstupem, u autobusu a tramvaje i na tlačítko STOP. Běží jen od spuštění do ukončení a polohu z průvodce nikam neposílá.
- Je to beta: vyzkoušejte ji prosím na skutečných jízdách a nespoléhejte jen na upozornění. Pod zemí poloha nefunguje, v metru proto připomínka vychází z jízdního řádu.
- Soukromí: opravené texty o poloze (od 1.6.0 hledání spojení posílá vaši polohu na odjezdy.online).

## 1.4.0-beta.1 — 2026-11-24
- První beta. Bety vychází před stabilní verzí, aby šly nové funkce vyzkoušet dřív; můžou obsahovat chyby.
- Dobrovolné anonymní měření používání (Více, ve výchozím stavu vypnuté). Počítá jen, které funkce se používají, nikdy polohu ani osobní údaje. Podrobnosti jsou v PRIVACY.md.
- [iOS] Beta je samostatná aplikace („Euroklíč β“, ikona s pruhem BETA), takže se nainstaluje vedle stabilní verze. V SideStore a dalších obchodech je jako druhá aplikace ve stejném zdroji.
- [iOS] Přenos dat mezi stabilní verzí a betou (Více → Přenos dat): v jedné appce exportujte oblíbená místa, oblíbené zastávky, hlasy a nastavení do souboru a v druhé ho naimportujte. Nic se nesmaže, oblíbené se jen doplní. Přihlášení se nepřenáší. Ve stabilní verzi bude export až od příští stabilní verze.
- [iOS] Odjezdy: panel dole na mapě s hledáním zastávky a zastávkami v okolí s nejbližšími odjezdy. Rozbalí se tažením úchytu nahoru nebo klepnutím na něj.
- [Android] Beta se nainstaluje přes stabilní verzi a data zůstanou.