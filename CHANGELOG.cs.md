# Changelog

Změny v aplikaci **Euroklíč Mapa** (Android a iOS), nejnovější verze nahoře. Anglická verze je v `CHANGELOG.md`.

Při vydání verze (git tag `v*`) se text příslušné sekce (anglicky i česky) použije jako popis GitHub Release
a stejný soubor je zabalený i v aplikaci (Více → Co je nového; po aktualizaci se ukáže sám).
Nadpis sekce musí mít tvar `## <verze> — <datum>`, položky jsou odrážky `- `. Odrážka začínající
`[Android]` nebo `[iOS]` se ukáže jen v dané aplikaci (značka se skryje), odrážky bez značky v obou.

## 2.0.0 — 2026-12-29
- Nové ovládání celé aplikace: dole jsou jen tři záložky, Toalety, Doprava a Nastavení. Začíná se rovnou mapou. Seznam míst a hledání otevřete z ní, oblíbená místa najdete v Nastavení.
- Při prvním spuštění si vyberete, co chcete: toalety, dopravu, nebo obojí. Co vypnete, v aplikaci neuvidíte. Změnit to jde kdykoli v Nastavení.
- Krátká ukázka, jak aplikace funguje, včetně hlasu průvodce během jízdy. Spustí se, jen když ji potvrdíte, a znovu ji najdete v Nastavení → Jak aplikace funguje.
- Karta místa ukazuje nejdřív to nejdůležitější: jestli potřebujete Euroklíč, kde místo přesně je a otevírací dobu, pokud ji známe. Zbytek je pod „Více informací“.
- Hlasování je jasnější: „Jde odemknout“ a „Nejde odemknout“. Když to nejde, můžete po přihlášení vybrat důvod.
- Nahlášené problémy (klíč nefungoval, mimo provoz, místo tu není) se u místa ukážou s datem a bez jména toho, kdo je nahlásil.
- Hledání adresy ukáže místa v okolí té adresy a funguje i pro Rakousko, Německo, Polsko a Švýcarsko. Když adresu nenajde, řekne to.
- „Nejbližší WC“ už nikdy nenabídne výdejní místo klíčů místo toalety.
- Místa ze seznamu Euroklíč NRZP jsou označená jako oficiální zdroj.
- Odjezdy: u spojů je vidět, že jsou nízkopodlažní, pokud to dopravce uvádí. Když server odpovídá pomalu, aplikace už netvrdí, že jste offline.
- [Android] Uložená místa se ukážou hned po spuštění, nečeká se na server.
- [Android] Odjezdy ukazují, jestli spoj jede včas, nebo kolik minut má zpoždění.
- [Android] Lepší ovládání s velkým písmem a s telefonem otočeným na šířku.
- [iOS] Když aplikaci otevřete nebo se znovu připojíte k internetu, starší místa se sama aktualizují a uvidíte i nově nahlášené problémy. Dřív bylo potřeba seznam obnovit ručně.
- [iOS] Když se místa při prvním spuštění nestáhnou, mapa to řekne a nabídne „Zkusit znovu“.
- [iOS] U stanic s vlastní otevírací dobou WC se ukazuje ta, ne doba nádražní haly.
- [iOS] Mapa celé republiky už nezasekne aplikaci, když ji čte nástroj pro přístupnost. Při velkém oddálení čte ovládání a místa najdete v Seznamu.

## 1.7.6 — 2026-12-23
- Mapové podklady Mapy.com se už do telefonu neukládají, zakazují to jejich podmínky. Bez připojení proto uvidíte místa a jejich detaily, ale ne podklad mapy. Stažení mapy oblasti předem jsme odebrali a dříve uložené podklady aplikace po aktualizaci smaže.
- Mapa toalet: „Přidat místo“ má vlastní tlačítko.

## 1.7.5 — 2026-12-22
- Odjezdy: číslo vlaku je zase vidět u všech dopravců. Po změně na serveru chybělo zhruba u třetiny vlaků, hlavně v Jihočeském, Moravskoslezském, Zlínském a Královéhradeckém kraji.
- Mapy ukazují logo Mapy.com a odkaz na autory mapových podkladů, jak to vyžadují podmínky Mapy.com.

## 1.7.4 — 2026-12-19
- Plošiny, výtahy a bezbariérové vstupy se už neukazují jako toalety. Mají vlastní filtr „Plošiny a výtahy“, vlastní zelenomodrou značku a detail jasně říká, že to není toaleta a že místo nikdo neověřil. „Nejbližší toaleta“ je nikdy nevybere.
- Oznámení od autora: když se změní něco důležitého (třeba se přeruší rozdávání klíčů), nahoře v aplikaci se ukáže oznámení, které jde zavřít. Zavřené oznámení se už neukáže znovu.

## 1.7.3 — 2026-12-19
- Přehlednější obrazovky: na obou mapách je nahoře vlevo stejný přepínač „Toalety | Odjezdy“, takže je vidět, ve kterém režimu jste.
- Detail místa: jedno hlavní tlačítko místo dvou. Když se dá dojít pěšky, je to „Pěšky“; jinak „Spojení MHD“. Druhá možnost zůstává jako méně výrazné tlačítko a vzdálenost se už neopakuje.
- Mapa toalet [iOS]: „Přidat místo“ a offline mapa jsou v nabídce „…“ nahoře, tlačítko „Nejbližší WC“ se ukáže jen dokud není známá poloha (jinak nejbližší místa ukazuje panel dole).
- Obě mapy vypadají stejně: nahoře přepínač a tlačítko polohy, pod nimi vyhledávání a filtry ve stejném stylu (zapnutý filtr je modrý s fajfkou). Na mapě Odjezdů je hledání zastávky nebo vozidla nahoře jako u toalet a spodní panel má nadpis „Zastávky v okolí“.
- Odjezdy: vlak se už neukazuje dvakrát. Když jede v regionálním zdroji (DÚK, PID, IDOL…) se zpožděním a zastávkami, jeho kopie ze Správy železnic (bez zpoždění a zastávek) se schová.
- Odjezdy: vlak má na štítku linku nebo číslo vlaku, nikdy jméno vlaku. V kartě vozu je i „Vlak č. …“.
- Odjezdy: po přiblížení mapy je pod linkou autobusu nebo tramvaje malým tmavým štítkem i evidenční číslo vozu, aby se s linkou nepletlo. V kartě vozu je taky.

## 1.7.2 — 2026-12-03
- Průvodce během jízdy: mapa spojení. Jízda je nakreslená po silnici nebo po kolejích (jak ji dopočítá plánovač, není to trasa dopravce), chůze přerušovanou čarou, zastávky aktuálního úseku, cíl a vaše poloha. Tlačítko zapne sledování polohy mapou. Bez internetu zůstane čára a zastávky, chybí jen podkladová mapa.
- Průvodce během jízdy: za jízdy ukazuje, jak daleko a za jak dlouho je vaše zastávka („Do výstupu zhruba 1,2 km · zastávek: 7 · ~11 min“), a seznam zastávek s časy, projeté jsou zašedlé.
- Průvodce během jízdy: zpoždění se ukazuje u všech dopravců. Měří se podle polohy proti jízdnímu řádu zastávku po zastávce, do té doby se použije zpoždění z plánovače (jen PID). Očekávané časy v seznamu se o zpoždění posunou.
- Spojení: když plánovač hlásí, že jízdní řády pro ten den jsou jen částečné (typicky od 13. prosince), ukáže se varování v seznamu spojení i v průvodci.
- Průvodce [Android]: stálé oznámení ukazuje i vzdálenost do výstupu a zpoždění.

## 1.7.1 — 2026-12-02
- Průvodce během jízdy: upozornění se teď říkají i nahlas jako v navigaci (hudba se na chvíli ztlumí, funguje i se zhasnutou obrazovkou). Hlas jde v průvodci vypnout.
- Průvodce [iOS]: živá aktivita na zamčené obrazovce a v Dynamic Island ukazuje linku, další zastávku a kdy se blíží váš výstup.
- Průvodce: před nástupem řekne, že máte dojít na zastávku, a při přestupu, že máte přejít na další zastávku. Dřív ukázal jen „Nastupte na zastávce …“.
- Průvodce [Android]: stálé oznámení ukazuje další zastávku a kolik jich zbývá.

## 1.7.0 — 2026-12-01
- Nově, zkušebně: průvodce během jízdy. U spojení klepněte na „Průvodce během jízdy“ a „Spustit průvodce“. Aplikace pak sleduje polohu telefonu (i se zhasnutou obrazovkou) a upozorní vás před výstupem. U autobusu, tramvaje a trolejbusu připomene tlačítko STOP po odjezdu ze zastávky před vaší. V metru, kde poloha nefunguje, vychází připomínka z jízdního řádu a je jen odhad. Průvodce běží jen od spuštění do ukončení a polohu nikam neposílá. Nespoléhejte prosím jen na upozornění a sledujte hlášení ve vozidle.
- Opravené texty o soukromí: od 1.6.0 aplikace posílá vaši polohu na odjezdy.online, aby našla spojení, zastávky a odjezdy ve vašem okolí. Text u oprávnění k poloze i zásady soukromí to teď říkají.

## 1.6.1 — 2026-11-27
- Spojení MHD: nové pokyny krok za krokem v obyčejných větách (pěšky k zastávce, do které linky a kdy nastoupit, kde vystoupit). U autobusu, tramvaje a trolejbusu připomenou tlačítko STOP u zastávky na znamení. Když plánovač zná aktuální zpoždění, ukáže se.
- Odjezdy: server měl u části zastávek cizí název. Aplikace jednou zkontroluje názvy oblíbených zastávek a opraví je.

## 1.6.0 — 2026-11-27
- Spojení MHD: v detailu místa nové tlačítko „Spojení MHD“ najde cestu z vaší polohy k místu podle jízdních řádů odjezdy.online (autobusy, vlaky, tramvaje i metro po celé ČR). Ukáže, kdy vyjít, pěšky k zastávce, linky s číslem, směrem a časy, přestupy, pěšky k místu a kdy dorazíte. Chůze je odhad vzdušnou čarou a aplikace říká, že bezbariérovost cesty ani zastávek není ověřená. Pokud je spoj v datech jízdních řádů označen jako bezbariérový, aplikace to napíše. První hledání dne může trvat až minutu.
- Nově v menu místa i v okně se spojením: „Trasa pěšky v Mapy.com“ otevře pěší trasu v Mapy.com (Mapy.com zvenku v režimu MHD otevřít nejdou).
- Pro dny, na které jízdní řády ještě nejsou, spojení nejde a aplikace to řekne.

## 1.5.1 — 2026-11-26
- [iOS] Místo, které OpenStreetMap vede jako vyřazené z provozu, má v detailu jasné upozornění: „v OpenStreetMap vedeno jako vyřazené, stav neověřen“. Místo se neskrývá a aplikace netvrdí, že je zavřené.
- [iOS] Odjezdy: zastávky v okolí se načítají jedním dotazem a nástupiště jedné zastávky jsou sloučená, takže je seznam kratší a přehlednější. Názvy zastávek jako „Praha,,Hlavní nádraží“ se už píšou správně.

## 1.5.0 — 2026-11-26
- Cesta k místu: u tlačítka Navigovat je volba mezi pěšky a MHD. Pěšky se nabídne jen tam, kde to dává smysl (do zhruba 45 minut), u delší cesty je jen MHD. Časy jsou odhady a aplikace říká, že bezbariérovost cesty není ověřená.
- [iOS] Trasa pěšky se kreslí přímo na mapě po skutečných cestách, s časem a vzdáleností. U MHD aplikace ukáže odhad a trasu s přestupy pak ukážou Mapy.
- [iOS] Odjezdy víc připomínají zbytek aplikace: stejná lišta záložek a ikona záložky jako v Euroklíči, filtry s názvem a žlutou značkou, měkčí karty a plynulé přepnutí mezi oběma režimy. Cedule zastávky, štítky linek a barvy zpoždění zůstaly beze změny.
- [iOS] Odjezdy: zastávky v okolí se načítají rychleji (jeden dotaz místo šesti).
- [iOS] List s detailem místa se otevírá o něco výš, ať je tlačítko Vyrazit pořád vidět.

## 1.4.1 — 2026-11-26
- Upozornění na novou verzi: aplikace se nejvýš jednou za 12 hodin zeptá serveru, jestli existuje novější verze, a když ano, ukáže nahoře ve Více kartu s tlačítkem ke stažení („Později“ ji pro tu verzi schová). Betaverze se na nic neptá. Jde o anonymní dotaz, viz PRIVACY.md.
- Poznámka k místu z OpenStreetMap se už nebere z vyřazených míst, takže u nádraží (například Praha hl.n.) už není zastaralá poznámka o zavření. Data jsou opravená na serveru, kvůli tomu nemusíte aktualizovat.

## 1.4.0 — 2026-11-25
- Dobrovolné anonymní měření používání (Více → Soukromí). Ve výchozím stavu je vypnuté, počítá jen, které funkce se používají, a nikdy nesbírá polohu ani osobní údaje. Podrobnosti jsou v PRIVACY.md.
- [iOS] Krátká úvodní obrazovka při prvním spuštění. Znovu ji otevřete ve Více → Jak aplikace funguje.
- [iOS] Přepracovaný detail místa: poznámka k místu (například dlouhodobé uzavření) je hned pod názvem, tlačítko Navigovat je kompaktnější, přístupnost stanice je před odjezdy, odjezdy jdou sbalit a místo se ukládá záložkou.
- [iOS] Klidnější mapa: jedno výrazné tlačítko „Nejbližší WC“, ostatní akce (Přidat místo, Stáhnout mapu) jsou v menu a přepínač Odjezdy je vedlejší tlačítko. Ovládání mapy i seznam nejbližších míst fungují i při největší velikosti písma.
- [iOS] Odjezdy: panel dole na mapě se zastávkami v okolí a jejich nejbližšími odjezdy (zastávky se ukážou hned, odjezdy se doplní, jak se načtou), filtry dopravy s názvem a fajfkou a hledání zastávky nebo vozidla.
- [iOS] Více → Přenos dat: oblíbená místa, oblíbené zastávky, hlasy a nastavení se dají exportovat do souboru a naimportovat v jiné kopii aplikace, například v betě. Statistiky jsou o úroveň níž.
- [iOS] Oblíbené mají srozumitelnější prázdný stav.

## 1.3.0 — 2026-11-20
- Offline režim: bez připojení aplikace funguje ze stažených míst a uložené mapy a nahoře na mapě to napíše. Mapu oblasti jde stáhnout předem (tlačítko stažení na mapě). Na iPhonu to funguje jen s mapou Mapy.com.
- Rychlé přepnutí mezi Euroklíčem a Odjezdy přímo na mapě (už ne přes Více). Na Androidu je i zástupce na ploše: dlouhé podržení ikony → Odjezdy.
- U přidání fotky jsou teď tři zdroje: vyfotit, vybrat z galerie nebo vybrat ze souborů.
- [Android] Při přidávání místa se mapa otevře na vaší poloze a tlačítko „Použít moji polohu“ tam přesune značku.
- [iOS] Formulář „Přidat místo“ je přepracovaný: mapa se otevře na vaší poloze s tlačítkem „Moje poloha“, přehlednější tlačítka fotky a odeslání.

## 1.2.2 — 2026-11-20
- [Android] Aplikace je teď česky i anglicky. Řídí se jazykem telefonu: v češtině česky, ve všech ostatních jazycích anglicky.
- [Android] „Co je nového“ se po aktualizaci ukáže samo, celá historie je v Více → Co je nového.
- [Android] Nový režim Odjezdy (veřejná doprava), přepíná se v Více → Režim Odjezdy: živá mapa vozidel s čísly linek a filtrem typu, karta vozidla se zpožděním, trasou, evidenčním číslem a údaji o voze, zastávky s odjezdy, hledání zastávek a oblíbené zastávky.
- [Android] Widget „Nejbližší WC“ na plochu (Více → Widget na plochu).
- [iOS] Krátké potvrzení po odeslání hlasu, komentáře, fotky nebo hlášení a hlas u místa se pamatuje i po restartu.
- [iOS] Přehlednější tlačítka hlasování („Funguje“ / „Nefunguje“), „Zatím bez hlasů“ už není zeleně, čitelnější upozornění a ve statistikách jsou čísla bez slova „míst“.

## 1.2.1 — 2026-11-20
- [Android] Aplikace je teď ke stažení jako podepsané APK na GitHub Releases (EuroklicMapa.apk). Není na Google Play ani v App Store, instaluje se ze souboru.

## 1.2.0 — 2026-11-19
- [iOS] Aplikace je teď česky i anglicky. Řídí se jazykem telefonu: v češtině česky, ve všech ostatních jazycích anglicky (včetně tohoto seznamu změn, widgetů a žádostí o oprávnění).
- [iOS] Vzdálenosti se v angličtině píšou s tečkou, v češtině s čárkou.

## 1.1.0 — 2026-11-19
- [iOS] Nový režim Odjezdy (veřejná doprava): živé polohy vozidel na mapě s číslem linky, filtr typů dopravy, karta vozidla se směrem, zpožděním a trasou, odjezdy ze zastávek, hledání zastávek i vozidel, oblíbené zastávky a aktuality. Přepíná se v Více → Režim aplikace.
- [iOS] Widgety: Nejbližší WC a Odjezdy poblíž (na ploše i na zamčené obrazovce).
- [iOS] Profilová fotka a jméno přihlášeného uživatele v Více.
- [iOS] Přidání komentáře a fotky k místu, nahlášení problému a (pro správce) fronta ke schválení.
- [iOS] Hledání adres na mapě Euroklíče.

## 1.0.1 — 2026-11-19
- [iOS] Fotku místa lze rozkliknout na celou obrazovku (přiblížení dvěma prsty nebo dvojitým klepnutím).
- [iOS] Odjezdy: opraveno načítání spojů DÚK (dopravce posílal čas v jiném tvaru, takže se zahazovaly) a přidán přepínač dopravců.
- [iOS] Přihlášení přes Discord a Google se teď po dokončení vrátí zpět do aplikace (dřív zůstalo na webu a nepřihlásilo).
- [iOS] Aplikace má vlastní ikonu.
- [iOS] Po aktualizaci se ukáže, co je nového; celý seznam změn je v Více → Co je nového.

## 1.0.0 — 2026-11-19
- [iOS] Detail místa jako karta nad mapou: velké tlačítko Navigovat, živé odjezdy z nejbližších zastávek (odjezdy.online), podrobnosti, hlasování a komentáře.
- [iOS] Mapa na celou obrazovku, vycentrovaná na vaši polohu, s panelem nejbližších míst.
- [iOS] Podkladová mapa je na výběr: Mapy.com nebo Apple Maps (Více → Mapa).
- [iOS] Tmavý režim a čitelnější odkazy na tmavém pozadí.
- [iOS] Zdroje pro SideStore, AltStore, Feather a LiveContainer najdete na euroklic.odjezdy.online.
