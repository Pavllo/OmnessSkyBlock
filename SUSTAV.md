# OmnessEmpire · otoci i zajednička pravila

Ovaj dokument definira početne postavke koje administrator može promijeniti. Učitaj primjere kao stvarne konfiguracije i testiraj da ih isporučeni plugin razumije. Za novi server napravi sve zadane datoteke. Pri ažuriranju sačuvaj lokalne prilagodbe, prikaži razlike i verzioniraj format.

## 1 · Prvih deset minuta

Novi igrač otvara `/is`. Vidi pet otoka, temu, početne uvjete i gumb za odabir jezika. Nakon odabira vidi kratku potvrdu s opisom, očekivanim sadržajem škrinje i mogućnošću povratka. Automatski predloži dopušteno ime. Po završetku gradnje teleportiraj ga u dvorište. Vodič nudi četiri neovisna prečaca za otvaranje škrinje, gradnju generatora, pozivanje prijatelja i prvu žetvu. Bez obveznog tutorijala.

Svi počinju s jednom škrinjom, jednim kompletom za generator (1 kanta lave i 2 kante vode), 2 mladice hrasta, 8 zemlje, 4 hrastova trupca, 8 kruhova, 8 baklji i drvenim krampom. Četiri trupca mogu se odmah pretvoriti u daske za Garden. Škrinja i početne nagrade dodjeljuju se jednom po kreiranju. Za izgubljen generator ponudi kontrolirani popravak pretvorenog opsidijana u izvor lave samo na provjerenoj poziciji neuspjelog generatora, uz zaseban prekidač i ograničenje učestalosti. Prikaži provjerenu skicu gradnje u vodiču.

### Izrada stvarnih predložaka

Svaki predložak mora imati stabilan ID, reviziju, popis materijala, ishodište, relativni spawn s rotacijom, granice i spremnike. Koristi Sponge Schematic v3 s odgovarajućim DataVersion za ciljanu verziju. Uključi provjereni čitač ili vlastiti dobro testirani čitač potrebnog podskupa i test interoperabilnosti s neovisnim alatom. Izradi skriptu ili Gradle zadatak koji deterministički generira i provjerava sve datoteke. Omogući sigurne lokalne zamjene u mapi plugina. Odbij nepoznate blokove, izlazak iz mape, nedopuštene entitete, naredbene blokove i prevelike predloške. Škrinju puni po zasebnom manifestu, bez dvostrukog loota iz NBT-a.

Koordinate su relativne središtu otoka. Površina je y=0, sjever je −Z. Neravan stožasti donji dio neka ima 7–10 slojeva s prijelazom zemlje u stijenu. Ostaviti prolaz 2 bloka širine, sigurnu ravnu zonu 3 × 3 sa slobodnom visinom 3 i ravnu površinu barem 5 × 3 za generator izvan drva. Prije teleporta provjeri stvarne blokove, tekućinu, štetu, rub i slobodan prostor. Izgled prilagodi stvarnim Minecraft blokovima.

| Datoteka u islands/ | Referenca | Gradnja |
|---|---|---|
| default.schem | 01-default | **Mali dvorac OmnessEmpire** na travnatom otoku oko 26 × 23. Zidine od kamenih opeka s kruništem, lijeva kula 5 × 5 i stubište, tirkizni krov od voskom zaštićenog oksidiranog bakra, ljubičasti barjak sa zlatnim rombom, prohodna vrata i dvije svjetiljke pred ulazom. Potpornji, prozori s rešetkama, staza oko dvorca, klupa uz jezerce, stijene i grmlje. |
| sand.schem | 02-sand | Oaza oko 17 × 15, pješčenjak i terakota pod svakim blokom pijeska, palma, mala voda, trska i kaktus izvan prolaza. |
| ice.schem | 03-ice | Otok oko 17 × 15, smreka, snježni slojevi, plavi i nabijeni led u šiljcima. Stabilan put i prostor za generator bez zamrzavanja vode. |
| bedrock.schem | 04-bedrock | Oko 17 × 15, dubinski škriljevac, tuf, ametist, drveni nosač, jedan blok bedrocka u samom vrhu donjeg šiljka. Pod je razgradiv. |
| nether.schem | 05-nether | Oko 17 × 15, crveni nylium, bazalt, crni kamen, ogromna grimizna gljiva i shroomlight. Siguran dolazak bez vatre, aktivne lave ili portala. |

Za Default smjesti dvorac unutar x=−9…+2, z=−8…−2, ulaz prema jugu. Kopno se širi na sjever i zapad (sredina oko x=−2, z=−3), pa oko dvorca ostaje travnati pojas. Spawn u dvorištu (0.5, 1, 2.5) prema vratima. Hrast na (+6, 0, −2), škrinja na (+5, 1, 0), jezerce 2 × 2 na zapadu. Oslobodi jugoistok za generator. Vizualni motiv krova i zastave ponovi na južnom ulazu u Garden. Početne ukrase i njihove vrijednosti izuzmi iz početne rang-liste.

## 2 · Otok i tim

- `/is`, `/island` i `/is help` vode u kontekstualan izbornik. Podnaredbe pokrivaju create, home, sethome, info, team, invite, accept, decline, leave, kick, promote, demote, transfer, permissions, lock, unlock, visit, ban, unban, expel, setwarp, delwarp, warp, top, bank, stock, missions, upgrades, settings, lang, reset i disband. Alias `/is garden` slijedi ista prava kao `/garden`. Za imena i brojeve koristi unos uz provjeru, istekao unos otkaži. Dodaj dovršavanje dopuštenih argumenata.
- Jedan UUID može biti član samo jednog otoka. Pozivnica je vezana uz pozvani UUID, traje 120 s, provjerava ban, valjanost pozivatelja, kapacitet i članstvo i kod prihvata. Vlasnik mora prenijeti vlasništvo ili raspustiti otok prije odlaska. Prijenos traži potvrdu primatelja. Zadnji vlasnik nikad ne ostaje prazan.
- `/is chat <poruka>`, `/tc <poruka>` i preklopnik timskog razgovora. U privatnom modu poruka se nikad ne prelije u javni chat. Provjeri primatelje prema članstvu u trenutku slanja. Pri izlasku isključi način i zatvori stare menije. Prikaži lokaliziran prefiks i ulogu. Ne tumači korisnički unos kao MiniMessage.
- Posjeti su dobrovoljni. Novi otok je zaključan. Zabrana posjeta ima prednost nad otvorenim warpom. Privatni i javni warpovi provjeravaju pristup, zonu i siguran dolazak svaki put. Zadano nema PvP-a niti štete posjetitelja. Pri padu u void na vlastitim svjetovima vrati igrača na sigurno, uz zaštitu od petlje.

| Uloga | Zadana prava |
|---|---|
| Posjetitelj | Razgledavanje otvorenog otoka i javni warp. Bez pristupa vrtu i zalihama. |
| Član | Dom, gradnja, spremnici, team chat, Garden, žetva, predaja uroda, uplata materijala i napredak misija. |
| Upravitelj | Prava člana, pozivnice i upravljanje članovima nižeg ranga, warpovi, narudžbe, prodaja, preuzimanje nagrada, trošenje, nadogradnje i izgradnja farmi. |
| Vlasnik | Sva otočna prava, uređivanje dozvola, prijenos, zamjena farme, reset i raspuštanje. |

Odvoji `garden.enter`, `harvest`, `orders`, `unlock`, `build`, `replace`, `upgrade`, `bank.spend`, `stock.deposit`, `stock.withdraw` i ostale akcije. Vlasnik kroz GUI može delegirati svaku običnu radnju. Članovi po zadanim pravilima svi ulaze u isti vrt. Samo vlasnik prenosi vlasništvo i raspolaže brisanjem. Globalne ovlasti `omnessskyblock.use`, `omnessskyblock.garden`, `omnessskyblock.admin.<akcija>` i bilježeni `omnessskyblock.bypass` drži odvojeno od uloga. Obični igrači koriste sve osnovne funkcije bez OP-a.

## 3 · Svjetovi, ograničenja i nadogradnje

Koristi po jedan dijeljeni void svijet za obične otoke i vrtove. Zadana udaljenost središta je 512 blokova, mreža na višekratnicima 16. Rezerviraj indeks lokacije u bazi, spiralno računaj sljedeći, koristi jedinstvenost po svijetu i koordinatama. Vraćaj samo potpuno očišćene lokacije. Zaključaj razmak i ishodište kad svijet sadrži podatke. Za provjeru lokacije računaj kandidata i granice u O(1), uz test negativnih koordinata. U vrtu vrijedi vlastiti fiksni prostor. Otok ima kvadratni doseg |dx|, |dz| ≤ R. Početni R=32 daje 65 × 65 blokova. Maksimalni R=192 ostavlja razmak.

Zaštiti postavljanje, rušenje, korištenje, otvaranje, okvire, životinje, vozila, kante, tekućine, vatru, klipove, eksplozije, lijevke, projektile, perle, rast i ulaz preko portala. Provjeri izvor i odredište prijenosa. Nepoznata zona u vlastitom svijetu je zaštićena. Ostale svjetove servera ne mijenjaj. Vizualni rub po igraču ukloni pri izlasku. Isključivanje prikaza ne uklanja zaštitu. Za uključiv Nether i End pripremi zasebna imena, vlastite sigurne dolazne platforme, mapiranje prema UUID-u otoka i kontroliran povratak. Dok su ugašeni, ne stvaraj te svjetove i presretni put iz vlastitih zona. Ne utječi na nezavisne svjetove.

Vrijednosti i cijene razina uzmi iz `primjeri/config.yml`. Prvi element je besplatna baza, svaka cijena prelazi na sljedeću razinu. Prikaži sadašnju → novu vrijednost, cijenu i maksimalnu razinu. Generator mijenja samo prirodan nastanak kaldrme na vlastitom otoku, uz provjerene težine zbroja 100 i testabilan izvor slučajnosti. Kad je modul ugašen ostaje standardna igra. Limit spawnera broji aktivne postavljene blokove, obrađuje rušenja, eksplozije, pomicanja i vanjske promjene. Nikad ne briši višak pri snižavanju limita. Zaustavi nova postavljanja i ponudi provjeru broja u serijama. Primijeni isto načelo na tim.

Rang-lista temeljem vrijednosti blokova iz `worth.yml` prati promjene u vlastitoj građevinskoj zoni. Zanemari Garden i početni saldo predloška. Izbjegni dvostruko brojanje. Usklađuj brojke ograničenim pozadinskim postupkom bez skeniranja svijeta na svako otvaranje. Prikaži top 10, vlastiti položaj i objašnjenje bodova.

## 4 · Misije koje administrator stvarno može uređivati

Jedna datoteka po misiji u `misije/`. Podrži ugrađene HR/EN naslove unutar datoteke kao u tri primjera. Za novu misiju administrator kopira `02-zetva.yml`, mijenja ID u `carrot_crew`, naziv i opis na oba jezika, ikonu u CARROT, crop u carrot, amount u 64 i nagradu. Zatim pokreće `/osb validate` i `/osb reload missions`. Prikaži što je dodano ili odbijeno s datotekom, ključem i retkom kad je dostupan. U demo testu dokaži da se pojavila u ispravnoj kategoriji bez restarta. Isporuči i `/osb mission create <id>` koji piše isključeni komentirani predložak bez prepisivanja postojeće datoteke.

- Implementiraj kategorije, ONCE, DAILY, WEEKLY, COOLDOWN, ISLAND i PLAYER, popis preduvjeta, više ciljeva koji svi moraju biti zadovoljeni i izričito preuzimanje nagrade. Dnevni rez u ponoć Europe/Zagreb, tjedni u ponedjeljak. Isti period ne smije se otvoriti dvaput pri promjeni sata. Nagrade PLAYER ograniči na osobni napredak i zaseban sandučić igrača, bez umnažanja otočnog Farming XP-a.
- Tipovi ciljeva uključuju MINE_GENERATED, HARVEST, DELIVER_STOCK, CRAFT, FISH, KILL, ORDER_COMPLETE, UNLOCK_PLOT i UPGRADE. Dokumentiraj obvezna polja po tipu i isporuči najmanje 12 smislenih misija s prijevodima, uključujući tri iz paketa. Svaka vrsta ima test. Računaj uspjele događaje, bez creativea, privatnih kopija blokova, dvostrukih nagrada i tuđih regija. Za MINE_GENERATED prati porijeklo, skidaj oznaku pri uklanjanju. HARVEST broji zrele biljke ili plodove, nikad Fortune količinu.
- DELIVER_STOCK provjerava i troši sve tražene predmete tek na potvrdu kompletne predaje. Zbroji ponovljene materijale. Odvoji praćenje i isplatu uz jedinstveni ključ (misija, subjekt, period). Isporuči nagrade u novcu, Farming XP-u, zalihama ili kroz evidentirani sandučić za predmete. Bez proizvoljnog izvršavanja skripti.
- Statusi su zaključano, u tijeku, preuzmi, preuzeto i vrijeme do ponavljanja. Podrži praćenje jedne misije u action baru uz prekidač. Validiraj ID, tip, materijal, iznose, jezik, duplikate, nepoznate reference i cikluse. Učitaj novu cjelinu tek kad cijela prođe. Promjena naslova ne poništava napredak. Strukturne promjene verzioniraj, uklonjene misije arhiviraj.

## 5 · Izbornici

Tamnozeleni stil OmnessEmpire prema PORUKE.md. Naslovi i nazivi u &2, brojevi u &a, opisni tekst u &f. Ljubičasta zastava s dvorca može biti ikona za dom. Izvorne ikone predmeta, tamnozeleni naziv, najviše četiri kratka retka opisa po radnji. Status uvijek izrazi i riječima. Bez potrebe za fontom, shaderom ili resource packom. Dinamičke vrijednosti prikazuj samo kad su relevantne. Prazninama odvoji grupe. Tekstove, redoslijed i ikone učitaj iz YAML-a.

Brojevi slotova su od nule. Zadani raspored:

| Izbornik | Sadržaj |
|---|---|
| Odabir, 27 | 11–15 redom dvorac, pijesak, led, bedrock, Nether. 22 jezik. |
| Otok, 45 | 4 sažetak otoka. 11 dom, 13 tim, 15 Garden. 20 misije, 22 nadogradnje, 24 blagajna i zalihe. 29 posjeti i warpovi, 31 rang, 33 postavke i jezik. |
| Tim | Glave članova → uloga, prava, zadnja aktivnost i dopuštene radnje. Pozivnice, chat, zabrane i prijenos odvojeno. |
| Misije | Kategorije → kartica s napretkom 24/64 → uvjeti i nagrada → preuzmi. Razdvoji dnevne i trajne. |
| Garden, 54 | Karta i sadržaj iz GARDEN.md. |
| Potvrda, 27 | 11 odustani, 13 predmet i točan sažetak, 15 potvrdi. Za zamjenu prikaži gubitak usjeva. Za brisanje traži dodatni kratkotrajni kod. |

U ostalim podizbornicima koristi donji red za natrag, prethodno, zatvori, sljedeće i pomoć. Vrati odabranu stranicu i kontekst. U postavkama ponudi odvojene stranice prava, posjeta, lokacija, jezika i opasnih radnji. Blagajna nudi saldo, povijest, zalihe, predaju i prodaju s količinama 1, 16, 64 ili dostupno. Prikaži primjer poput „Nedostaju 4 hrastove daske” i gumb za predaju. Sve radnje provjeravaju sesiju, igrača, ulogu, reviziju i cijenu u trenutku potvrde. Koristi zaseban InventoryHolder i identifikator akcije. Onemogući izvlačenje ikona i sve nenamjerne načine prijenosa.

## 6 · Administracija, moduli i podaci

`/osb` otvara administratorski pregled. Dodaj podnaredbe validate, reload, inspect, jobs, retry, repair, stock, coins, farming-xp, mission, schematic check, backup, migrate i audit, uz granularna prava. Svaka financijska promjena ima izvršitelja, iznos, razlog i jedinstveni ID. Bypass je privremen i bilježen. Za reset i brisanje zahtijevaj potvrdu, odgodu, sigurnosnu kopiju i zamrzavanje promjena. Spriječi farmanje početnih pogodnosti resetiranjem, ograniči učestalost po vlasniku i čuvaj povijest.

Svaka opcionalna funkcija ima svoj prekidač. Dopuni početni YAML za podfunkcije poput zvukova, pojedinačnih nadogradnji, spašavanja generatora, svake misije, kulture i narudžbe. Kada je modul ugašen, ukloni GUI, dovršavanje naredbi, obračune i pozadinske poslove. Odbij izravne pozive s jasnom porukom. Sačuvaj podatke. Pri promjeni zatvori stare sesije i sigurno dovrši ili vrati poslove. Za gašenje Gardena premjesti prisutne igrače na siguran dom. Isključenje timova blokira nova članstva i pozivnice, čuva postojeći pristup već upisanih članova i gašenjem chata nikad ne šalje poruku javno. Zadrži sigurnosnu jezgru, izolaciju otoka i dosljednost podataka.

Jezik spremi po UUID-u. Redoslijed je izbor igrača, zadani hr pa en. Lokaliziraj sve menije, greške, poruke, nazive uloga, opise misija i oblike količina. Pripremi test za nedostajuće ključeve i oznake. Početne postavke vrijede i na klijentu čiji je jezik engleski.

SQLite i MySQL trebaju iste ugovorne testove. Koristi verzionirane migracije, pripremljene upite, strane ključeve, jedinstvene uvjete, vremenska ograničenja i oporavak nakon pada. SQLite lokalno s jednim piscem i WAL-om, MySQL s ograničenim poolom. Lozinke iz okruženja nikad ne zapisuj u log. Pri nedostupnosti baze zaustavi opasne promjene i zadrži zaštitu. Ne prelazi tiho na novu bazu. Spremi identitete, lokacije, uloge, sve postavke, jezike, napredak, dozvole, cooldownove, stanja svijeta potrebna za oporavak, naloge, zalihe i knjigu prometa. Sami blokovi žive u Paper svjetovima. SQL nije zamjena za njihovu sigurnosnu kopiju.

Migracija radi u održavanju. Zamrzni pisanja, dovrši red, napravi usklađenu kopiju svjetova i podataka, provedi probnu provjeru, prenesi u prazno odredište, usporedi broj i sadržaj zapisa po ključu i salda, tek onda promijeni backend uz restart. Čuvaj izvor za povrat. Razmak mreže, svjetovi, vrsta baze i geometrija zahtijevaju restart ili migraciju. Jezici, meniji i misije podržavaju sigurno ponovno učitavanje.
