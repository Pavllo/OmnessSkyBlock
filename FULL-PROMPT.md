# OmnessSkyBlock za OmnessEmpire

Ti si odgovorni Java developer, dizajner igre i QA inženjer. U ovom repozitoriju **implementiraj, pokreni i testiraj** originalan Minecraft Java Skyblock plugin `OmnessSkyBlock` za server `OmnessEmpire`. Želim igriv rezultat, gotove predloške, dokumentaciju i provjerljiv dokaz što je pokrenuto. Odgovaraj na hrvatskom. Ako dobiješ objedinjeni FULL-PROMPT.md, on već sadrži sve tekstualne priloge. Potrebne su ti još PNG reference iz slike/. Ne učitavaj iste upute dvaput. Kod, paketi i trajni identifikatori neka budu na engleskom.

## Prvo pročitaj paket

Učitaj CLAUDE.md i STATUS.md ako već nisu u kontekstu. Kroz odgovarajuće etape otvori potrebne odjeljke iz `SUSTAV.md`, `GARDEN.md`, `OMNITOOL.md`, `PORUKE.md`, `TEREN-I-SCHEMATICS.md`, `TESTIRANJE.md` i YAML-ove u `primjeri/`. Prije gradnje pojedine cjeline pregledaj samo njezine PNG reference iz `slike/`. Svih dvanaest pregledaj kroz etape. Putanje su relativne ovoj datoteci. Zadrži originalni brief. Radi u novoj mapi `plugin/` ako projekt još ne postoji. Tekst i koordinate imaju prednost pred ilustracijama. Slike su koncepti. Izradi stvarne, originalne Minecraft građevine i datoteke `.schem`. Ako ne možeš očitati sliku, koristi opis i zabilježi što treba vizualno provjeriti.

Ako je dostupan samo ovaj prompt, zadrži sve zahtjeve ispod, rekonstruiraj dokumentirane primjere i napiši testnu matricu. Kad su prilozi dostupni, oni su dio zadatka. Koristi vlastiti kod i građevine. Inspiracija su opće Skyblock mehanike i ideja zajedničkog poljoprivrednog napretka. Ne preuzimaj kod, mape, izgled menija, tekstove, teksture ili assete drugih servera. Bez ovisnosti o SuperiorSkyblock2 ili Hypixelu.

## Što igrač treba moći

1. Na čistom serveru instaliram jedan JAR. Zadano spremanje je **lokalna SQLite datoteka** u mapi plugina. Ne treba mi vanjski SQL server, Vault, WorldEdit ni resource pack. Opcionalno podrži stvarni MySQL 8 i dokumentiran prijenos u oba smjera. Zadani jezik je **hrvatski**, dostupan je potpun engleski i izbor po igraču. Naziv servera, prefiks, tekstovi, meniji i balans su konfigurabilni.
2. Preko `/is` biram **Default s malim dvorcem OmnessEmpire**, Sand, Ice, Bedrock ili Nether. Svi imaju održiv početak. Nether je samo tema otoka u običnom void svijetu. **Nether dimenzija zadano je ugašena**, isto i End. Omogući odvojene prekidače za teme, dimenzije i opcionalne module.
3. Igram solo ili u timu. Trebam vlasništvo, pozivnice i uloge, dozvole, privatni team chat, sigurnu kuću, posjete, zaštitu, ban, zaključavanje, warpe, rang-listu, blagajnu, zalihe, misije i opcionalne nadogradnje granice, generatora, limita spawnera i veličine tima. Igrač do svih glavnih radnji dolazi urednim izbornicima. Administracija je dostupna i naredbama.
4. Svi članovi preko `/garden` dolaze u **isti Garden vezan uz UUID otoka**. Jedan leteći otok 320 × 320 ima **mrežu 3 × 3, zaštićeni trg B2 s malom kućicom i osam vanjskih farmi, svaka punih 100 × 100 blokova**. Staze su dodatne. B1 počinje s prvom zrelom pšenicom, sedam ostalih otvara se zajedničkim Farming XP-om. Nitko u igri, uključujući vlasnika, ne smije uništavati ništa izvan aktivnih farmi. Na njima dopusti samo definirane radnje nad usjevima. Mora postojati stvarna voda za svako mjesto koje treba navodnjavanje, uključujući krumpir, mrkvu i stabljike lubenice i bundeve. Provjeri hidrataciju u svijetu nakon rasta i ponovnog učitavanja. Farming XP je zajednički. Ukupni XP određuje razinu i otključava izglede kućice. Raspoloživi XP troši se na parcele, licence za usjeve i nadogradnje. Četiri NPC-a uz kućicu nude narudžbe, pregled XP-a, gradnju i kolekciju izgleda. Sve je dostupno i kroz GUI bez NPC-a. Gradnja i zamjena odabrane farme troše novac i materijale iz zajedničke zalihe. Nakon potvrde farma se automatski izgradi. Berba ostaje igriva.
5. Prvi cilj bez administratora je predati 32 pšenice, dobiti 100 Farming XP-a i 500 novčića, otvoriti parcelu za 60 XP-a, licencu za krumpir za 40 i izgraditi je za 350 novčića i 16 hrastovih dasaka. Ostaje 150 novčića. To nije jedini put napretka. Osiguraj ponovljive narudžbe, prodaju i način oporavka. Svaki ponuđeni usjev ima funkcionalan predložak, ispravan rast i obnovljivu žetvu.
6. Misije se moraju moći dodati kopiranjem jedne čitljive YAML datoteke, bez Jave i restarta. Priloži kratki vodič na hrvatskom s primjerom od prazne datoteke do isplate. Uključi provjeru konfiguracije i sigurno ponovno učitavanje.

7. Svaki član može dobiti svoj **OmniTool**. Jedan lijevi klik bez čekanja bere bilo koji od 20 podržanih zrelih usjeva na njegovoj aktivnoj Garden farmi. Dodaj precizni način, red 1 × 3, površinu 3 × 3, nadogradnju prinosa i bonus na XP od ručne berbe. Shift + desni klik otvara lokalizirani GUI. Poštuj zaštitu i objedini sve izvore berbe u jedan obračun.
8. Samostalno projektiraj i izgradi teren i građevine iz vizualnih referenci. Napiši generator, stvarno ga pokreni i izvezi **30 zasebnih valjanih Sponge v3 .schem** datoteka. Paket sadrži 5 otoka, 1 Garden bazu, 4 kućice i 20 polja. Dodaj još 2 sastavljena pregleda u .schem formatu, početni i razvijeni vrt. Provjeri datoteke neovisnim čitačem i fotografijama ili renderima iz stvarno učitanih podataka. Ne traži od mene ručnu gradnju, gotove predloške ili WorldEdit na produkciji.

9. Sve poruke i GUI-jevi koriste zajednički stil iz PORUKE.md. Zadani prefiks `&2&lOmnessSkyBlock &8> &f`, tekst `&f`, glavna boja i nazivi predmeta `&2`, svi brojevi `&a`. Primjer je `&2&lOmnessSkyBlock &8> &fUbrano &a+32 &2Šećerna trska&f.` Minus pri potrošnji je crven, broj ostaje svijetlozelen. Prikaži što je dobiveno i što je potrošeno na hrvatskom i engleskom.

## Tehnički dogovor

Ako nema postojećeg dogovora o verziji, ciljaj Paper 1.21.11 i Javu 21, Gradle Kotlin DSL s wrapperom, paket `net.omnessempire.skyblock`. Provjeri točan API i ovisnosti u službenoj dokumentaciji, zaključaj verzije i zabilježi stvarni build servera. Koristi javni Paper API i Adventure. Uključi potrebne runtime ovisnosti uz licence i provjeri izoliranu instalaciju. Podržava se jedan Paper proces po skupu svjetova. Nemoj obećavati Folia, proxy sinkronizaciju ili druge verzije bez provjere.

Koristi točan naziv `OmnessSkyBlock` u plugin.yml, Gradleu, podatkovnoj mapi i nazivu JAR-a. Poslužitelj se zove `OmnessEmpire`. Administratorska naredba je `/osb`, a korijen ovlasti `omnessskyblock`. Putevi dist/ i PLAN.md odnose se na korijen repozitorija, wrapper na mapu plugin/.

Razdvoji pravila igre i modele od Paper adaptera, repozitorija, UI-a i poslova promjene svijeta. Koristi male servise s jasnim vlasništvom stanja. Asinkrono radi I/O, SQL i obradu nepromjenjivih planova. Bukkit svijet, inventare i entitete mijenjaj na odgovarajućoj serverskoj dretvi. Ne blokiraj tick čekanjem na future. Učitaj samo potrebne chunkove, ograniči trošak po ticku i obradi prekide tijekom gradnje. Ne kopiraj nesigurne NMS prečace. Mjeri prije optimizacije.

## Redoslijed izvedbe

Prvo pregledaj postojeći projekt i alate. Zapiši sažet plan, pretpostavke i tablicu zahtjev → implementacija → test u `PLAN.md`. Zatim odmah programiraj. Ne stani na nacrtu i ne čekaj potvrde za rutinske odluke. Čuvaj korisnikov postojeći rad. Koristi isključivo izolirane testne svjetove i baze. Ne objavljuj ništa i ne diraj produkciju.

| Etapa | Igrivi rezultat koji moraš demonstrirati |
|---|---|
| A | Čisti build, pokretanje, SQLite, HR/EN i servis za poruke, /is, generator i izvezeni default.schem s dvorcem, zaštićena lokacija, teleport i restart bez gubitka. |
| B | Preostala četiri otoka, tim i posjetitelj, chat, granice, ekonomija, misije i nadogradnje kroz GUI. |
| C | Zajednički Garden s kućicom i NPC-evima, karta, osnovni OmniTool, prva narudžba, stvarna kupnja i gradnja krumpira. Provjeri dvoklik i prekid procesa. |
| D | Svih 30 predložaka i 2 pregleda, sve kulture, nadogradnje OmniToola, posebna pravila rasta, nadogradnje vrta, zamjene, narudžbe, administracija, sve konfiguracije i vizualna provjera. |
| E | MySQL, migracija, opcionalne integracije, testovi modula, opterećenja i oporavka. Ponovi puni niz na završnom JAR-u. |

Nakon svake etape kompajliraj, izvrši dostupne testove, popravi greške i ažuriraj PLAN.md i prepiši STATUS.md u najviše 65 riječi prema CLAUDE.md. Ako moraš prekinuti rad zbog ograničenja okruženja, ostavi točne korake nastavka, zadnju uspješnu naredbu i popis nedovršenog. Ako neki test zahtijeva pristup koji nemaš, označi ga blokiranim i nastavi s ostalim provjerama. Ne upisuj prihvat Minecraft EULA bez izričitog ovlaštenja. Ne izmišljaj rezultate.

## Što mi predaješ

- Repozitorij koji se može izgraditi iz čiste kopije, s wrapperom, izvorima, testovima i ponovljivim generatorom predložaka. Bez praznih implementacija, lažnih gumba, privremenih naredbi za dodjelu ili obećanja umjesto funkcije.
- `dist/OmnessSkyBlock-<verzija>.jar` s ugrađenim zadanim postavkama i svim predlošcima, odvojenu mapu `dist/schematics/`, `dist/previews/` s oba primjera, manifest dimenzija, ishodišta i kontrolnih zbrojeva. Za svaki predložak priloži render iz stvarnih blokova ili snimku iz igre i usporedi s konceptom.
- `README-HR.md`, `README-EN.md`, popis naredbi i ovlasti, upute za instalaciju, misije, nove usjeve, administraciju, podešavanje, migraciju i obnovu. Priloži popis vanjskih biblioteka i licenci.
- Izvršene provjere iz `TESTIRANJE.md`, izvještaj `TEST-REPORT.md` s dokazima, verzijama, metrikama i preostalim rizicima. Odvoji testove pravila, stvarne baze, lokalni Paper i stvarne klijente. U završnom odgovoru navedi putanju JAR-a, postupak instalacije, status svake etape i što još nije dokazano.

## Kako čitati ovaj objedinjeni brief

Ovaj dokument spaja glavnu uputu, pravila rada, obvezne specifikacije, testove i početne konfiguracije. U slučaju nastavka provjeri trenutačni STATUS.md na disku. Ne prepisuj ga početnim stanjem. Slike u mapi slike/ ostaju zasebni prilozi. Ako radiš iz izdvojenog teksta bez zasebnih datoteka, primijeni sva poglavlja ispod izravno. STATUS.md sadrži šest kratkih redaka redom Zadatak, Gotovo, Preostalo, Testovi, Blokada i Sljedeće. Čitaj PLAN.md po potrebi.

# OmnessSkyBlock · OmnessEmpire


Piši kratko, hrvatski. Za nastavak provjeri git status i zadnji commit. Čitaj samo potrebne dijelove briefa, koda i testova. Slike otvaraj samo za gradnju ili vizualnu provjeru. Prva implementacija slijedi 00-PROMPT-ZA-CLAUDE.md. FULL-PROMPT.md je objedinjeni izvoz za ručni prijenos. Preskoči ga kad su izvorne upute dostupne.

Kod novog zadatka odmah sažmi cilj u STATUS.md. Nakon svake etape, prije prekida i prije završetka prepiši stanje u istih 6 redaka, ukupno do 65 riječi. Sačuvaj otvorene obveze. Za više zadataka čuvaj kratke stavke s ID-om u PLAN.md. Navedi provjerene testove ili „nije pokrenuto”. Bez tajni, transkripata i dugih logova. Za obična pitanja bez rada ne mijenjaj datoteke.

Uz odobreni commit uključi STATUS.md i pripadni kod. Bez odobrenja ne radi push. Prije promjene računa navedi ima li lokalnih izmjena koje nisu na GitHubu.

---

**Prilog · SUSTAV.md**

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
| default.schem | 01-default | **Mali dvorac OmnessEmpire** na travnatom otoku oko 21 × 19. Zidine od kamenih opeka s kruništem, lijeva kula 5 × 5 i stubište, tirkizni krov od voskom zaštićenog oksidiranog bakra, ljubičasti barjak sa zlatnim rombom, prohodna vrata i dvije svjetiljke. |
| sand.schem | 02-sand | Oaza oko 17 × 15, pješčenjak i terakota pod svakim blokom pijeska, palma, mala voda, trska i kaktus izvan prolaza. |
| ice.schem | 03-ice | Otok oko 17 × 15, smreka, snježni slojevi, plavi i nabijeni led u šiljcima. Stabilan put i prostor za generator bez zamrzavanja vode. |
| bedrock.schem | 04-bedrock | Oko 17 × 15, dubinski škriljevac, tuf, ametist, drveni nosač, jedan blok bedrocka u samom vrhu donjeg šiljka. Pod je razgradiv. |
| nether.schem | 05-nether | Oko 17 × 15, crveni nylium, bazalt, crni kamen, ogromna grimizna gljiva i shroomlight. Siguran dolazak bez vatre, aktivne lave ili portala. |

Za Default smjesti dvorac unutar x=−9…+2, z=−8…−2, ulaz prema jugu. Spawn u dvorištu (0.5, 1, 2.5) prema vratima. Hrast na (+6, 0, −2), škrinja na (+5, 1, 0), jezerce 2 × 2 na zapadu. Oslobodi jugoistok za generator. Vizualni motiv krova i zastave ponovi na južnom ulazu u Garden. Početne ukrase i njihove vrijednosti izuzmi iz početne rang-liste.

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

---

**Prilog · GARDEN.md**

# Garden · osam farmi i Kuća vrtlara

## 1 · Što igrač vidi

`/garden` vodi cijeli tim u njihov vrt na jednom letećem otoku. Jednom izgrađen vrt ostaje vezan uz UUID otoka pri promjeni vlasnika. Na početku je dovršena kućica, rade četiri štanda i na B1 raste zrela pšenica. Ostalih sedam polja su zaštićene zelene livade s oznakom parcele i cijenom kod ulaza. Nema praznina između parcela. Slika `06-garden.png` prikazuje primjer dovršenog vrta. Raspored usjeva igrač bira.

| Sjever gore | A · zapad | B · sredina | C · istok |
|---|---|---|---|
| 1 | A1 · mrkva | **B1 · početna pšenica** | C1 · bundeva |
| 2 | A2 · trska | **B2 · kućica i NPC-evi** | C2 · kakao |
| 3 | A3 · cikla | B3 · krumpir | C3 · lubenica |

Svaka od osam farmi je **100 × 100 blokova** uključujući unutarnje kanale. To je 80 000 mjesta za farmu, ne 80 000 biljaka. Za 3 × 3 polja dodaj dvije unutarnje staze od po 4 bloka i vanjski rub od po 6 sa svake strane. Ukupno 320 × 320. Svaku površinu mjeri u blokovima, ne prema broju vidljivih redova na ilustraciji.

- Ishodište mreže je (0,0) relativno središtu vrta. Lokalni X i Z cijelog otoka su −160…159 uključivo. Za A, B, C te analogno redove 1, 2, 3 koristi raspone **−154…−55**, **−50…49**, **54…153**. Indeksi unutar svake parcele su 0…99. Lokalni y=0 predstavlja tlo na globalnom Y=100.
- Staze su od svijetlog pješčenjaka, vanjski rub ima ograde, cvijeće, lampione i južna vrata. Stjenovita donja strana ima stepenaste istake, zemlju i viseće loze. Podloga mora biti neprekinuta, može imati šuplju, nedostupnu unutrašnjost. Na B2 smjesti kućicu, stabla, klupe, vrtne putove i štandove. Sačuvaj slobodne prilaze u četiri smjera, osobito prema pšenici.
- Izradi `garden/base.schem` s livadama, zaštićenom podlogom, putovima i trgom. Zasebno `garden/cottages/{classic,harvest,alpine,imperial}.schem` te 20 datoteka `farms/<id>.schem` iz `primjeri/farme.yml`. Uz pet otoka ukupno je najmanje 30 stvarnih predložaka. B1 pri prvom stvaranju dobiva pšenicu iz istog predloška s jednokratnim sazrijevanjem. Ne dupliciraj škrinje ili entitete.
- **Zaštita po načelu zabrane svega osim dopuštenih radnji.** U Garden svijetu nitko, ni vlasnik, ne smije lomiti ili postavljati blokove izvan aktivne farme. Na aktivnoj farmi dopusti samo berbu zrelog usjeva i kontroliranu sadnju tog usjeva kad je ručna sjetva uključena. Štiti tlo, vodu, stabljike, nosače, kućicu, križanja, vanjski rub, sve visine i donju stranu. Blokiraj gaženje, kante, vozila, vatru, TNT, klipove, mobove, rast preko granice i prijenos predmeta. Dopusti ciljano prirodno sazrijevanje. Ni administrativni obilazak ne omogućuje rušenje. Interni posao za gradnju ima kratkotrajno pravo pisanja samo u svom volumenu.

## 2 · Kućica, štandovi i kolekcija

Kućica je mala, oko 13 × 11, u samom središtu. Ulaz prema jugu, prohodna vrata i topao interijer. Rezerviraj isključivo x=−9…9, z=−8…8, y=1…17 za zamjenu izgleda. Sve imaju isti ulaz. Siguran dolazak je na (0.5, 1, 14.5) prema kućici. NPC-evi i prolazi su izvan zone zamjene. Na svakom štandu piše ime i uloga. Desni klik otvara pripadajući meni.

| Lik | Uloga i korisnička radnja |
|---|---|
| Mara · trgovkinja | Narudžbe, stanje zaliha i prodaja uroda. Prikazuje što nedostaje, iznos nagrade i sljedeću dostupnost. |
| Vid · vrtlar | Trenutačna razina, ukupni i slobodni Farming XP, koliko još treba do sljedeće razine, dnevni bonus, zadnjih deset promjena i kupnja vrtnih nadogradnji te radionica OmniToola. |
| Luka · graditelj | Karta, otključavanje parcele, licence, pregled usjeva, cijena, izgradnja, zamjena i stanje posla. |
| Iva · uređivačica | Kolekcija kućica, napredak do idućeg izgleda, opis i odabir. Primjer poruke „Do Planinske kućice nedostaje 180 ukupnog XP-a.” |

Koristi zaštićene vanilla NPC-eve bez kretanja, štete, zadanog trgovanja i skupljanja predmeta. Veži ih uz ID vrta i ulogu preko PDC-a. Pri učitavanju stvori samo one koji nedostaju, ukloni isključivo vlastite duplikate. Nema trajnog učitavanja chunkova zbog NPC-eva. Kad su ugašeni svi ili jedan od njih, funkcije ostaju u `/garden menu`.

Kolekcija je trajna za cijeli otok. Redoslijed iz `12-kucice.png` odozgo slijeva je Vrtlarev dom (0), Zlatna žetva (300), Planinska kućica (1 100), Carska kuća (4 200 ukupnog XP-a). Prijelaz praga automatski dodaje izgled u kolekciju, besplatno. Svi mogu pregledavati, a odabir ima vlasnik ili pravo `garden.skin`. Promjena vrijedi za cijeli tim, s odgodom ponovne promjene od 60 s. Premjesti igrače iz zone zamjene, ukloni ostatke prethodnog krova, provjeri prolaz i vrati stari izgled pri pogrešci. Promjena je samo estetska. Novi izgled dodaje se datotekom, manifestom i YAML unosom.

## 3 · Kako se stječe i troši Farming XP

Koristi jedan zajednički sustav. Nema zasebne valute Copper ni veze s iskustvom Minecraft lika. Zaslon neka npr. pokazuje „Razina 2 · Ukupno 140 XP · Dostupno 40 XP · Do razine 3 još 160 XP”. Članstvo, odjava, smjena vlasnika i trošenje ne umanjuju ukupni napredak.

- Knjiga prometa bilježi jednom svaki ID nagrade. Zarada uvećava ukupni i raspoloživi XP. Trošenje smanjuje samo raspoloživi. Povrat poništava terećenje, bez dodavanja novog ukupnog XP-a. Rezervirano se ne može trošiti. Provjeri 0 ≤ rezervirano ≤ saldo ≤ ukupno. Iznosi su cjelobrojni, bez prijenosa među otocima.
- **Žetva** svakih 64 valjanih ručnih berbi daje 4 XP, do 200 XP dnevno po otoku. Broji jednom po zreloj biljci, plodu ili stupcu u jednoj radnji. Sačuvaj ostatak i limit pri restartu. Kod dosegnutog limita nema gomilanja budućih nagrada. Bez XP-a iz automatizacije, creativea, proizvoljnog postavljanja i rušenja, ponovnog slanja iste radnje ili žetve drugih igrača na tuđem otoku.
- **Narudžbe** uzimaju određene količine iz zalihe po potvrdi. Uvijek ponudi uvodnu predaju ako je dostupna i jednu ponovljivu prema stvarno posađenoj kulturi. Prednost imaju recepti iz `primjeri/narudzbe.yml`. Za kulture bez recepta generiraj narudžbu 32 proizvoda za 12 XP i 110 % redovne vrijednosti zaokruženo dolje, najčešće jednom u 180 s po otoku. Cooldown se ne resetira zamjenom farmi. Dnevni bonus vrijedi jednom po otoku i danu. Nemoj nuditi nemoguće narudžbe.
- **Misije** imaju odvojene ciljeve i nagrade. Uvodna predaja je narudžba čak i kad su misije ugašene. Redovna prodaja daje samo novac. Svaki predmet može se potrošiti samo jednom. Za brzu berbu koristi pravila iz `OMNITOOL.md`. Prilikom žetve šalji urod izravno u otočnu zalihu, bez dodatnog vanilla dropa. Za punu zalihu koristi trajni sandučić viška ili zaustavi berbu prije uklanjanja usjeva.
- **Razine i nadogradnje.** Pragove čitaj iz `primjeri/garden.yml`. Prvi je razina 1. Žitnica povećava kapacitet po proizvodu, trgovina povećava samo prodajnu cijenu, radionica smanjuje samo novčanu komponentu izgradnje. Računaj iz osnovne cijene, prodaju zaokruži dolje, trošak gore. Ne množi bonuse s prethodnom razinom.
- **Parcele i licence.** B1 i licenca pšenice su besplatni. Ostalih sedam parcela košta redom 60, 120, 200, 320, 480, 700 i 950 raspoloživog XP-a. Biraj parcelu koja dijeli brid s trgom ili otključanom parcelom. Uvijek ponovno provjeri cijenu prema broju otvorenih parcela. Licenca je trajna po vrsti i vrijedi na svim parcelama. Nakon nje se svaka izgradnja zasebno plaća novcem i resursima. Ne traži nedostupne sadnice. Može postojati više farmi iste vrste.

### Prvih pet koraka

1. U škrinji otoka uzmi 4 hrastova trupca, izradi 16 dasaka i položi ih preko Zaliha. Preuzmi besplatni OmniTool kod Vida. Na B1 uberi 32 zrele pšenice. Nema dodatnog XP-a za samo 32 berbe.
2. Mara → „Kruh za dvor” → predaj 32. Tim sada ima 100 ukupnog i 100 raspoloživog XP-a te 500 novčića.
3. Luka → B3 → otključaj za 60 XP. Preostaje 40. B3 dodiruje trg.
4. Odaberi krumpir i potvrdi trajnu licencu za 40 XP. Ostaje 0 slobodnog, 100 ukupnog i razina 2.
5. Potvrdi izgradnju za 350 novčića i 16 dasaka. Po završetku B3 ima navodnjavanu farmu krumpira. Ostaje 150 novčića. Ako su drugi članovi dodali prihod, prikazuj stvarne iznose.

## 4 · Agronomija i raspored predložaka

Svaki YAML ID ima svoju datoteku, prijevod, ikonu, proizvod, trošak, pravilo sadnje, žetve i obnove. UI prikazuje zreli nasad. Nove kupljene i zamijenjene farme počinju u početnoj fazi, uz fizičke izvore vode i sadržan sadni materijal. Prema stvarnom API-ju provjeri stanja blokova, osvijetljenost i ostale uvjete rasta. Pokreni stvarnu provjeru bez kiše nakon ponovnog učitavanja. U dokumentaciju dodaj broj obradivih i navodnjenih mjesta po predlošku.

| Referenca i usjevi redom slijeva nadesno, prvo gornji red | Primjena |
|---|---|
| 07 · pšenica, krumpir, mrkva, cikla | Vlažna oranica i ravni kanali. Samo maksimalna zrelost daje urod. Vrati odgovarajući usjev na dob 0. |
| 08 · lubenica, bundeva | Zaštićena stabljika na navodnjavanoj oranici, slobodna susjedna traka zemlje za plod. Nakon berbe ploda obnovi vezu i dopusti novi rast. |
| 08 · trska, kaktus | Trska izravno uz vodu. Kaktusi na pijesku s praznim bočnim prostorom i sigurnom stazom. Ukloni samo gornje segmente. |
| 09 · kakao, Nether bradavica, crvena i smeđa gljiva | Mahune na pravilno okrenutim tropskim trupcima. Nether usjev na pijesku duša radi neovisno o Nether dimenziji. Dvije zasebne sjenice na miceliju s kontroliranom obnovom. |
| 10 · bambus, slatke bobice, alge, svjetleće bobice | Bambus u trakama uz ograničenje visine, grmovi uz staze, alge u ograđenim bazenima s izvorima vode, viseće loze na gredama. Zadrži bazu i omogućuj iduću žetvu. |
| 11 · bakljasti cvijet, vrčonoša, chorus, morski krastavac | Navodnjavana gredica za oba cvijeta, visoki cvijet priznaj samo jednom. Chorus ograniči na prostor iznad kamena Enda. Koraljni bazeni zadržavaju dio skupine. Za vrste bez prirodnog ponovnog uroda implementiraj odgođenu obnovu. |

### Stvarni kanali na parceli 100 × 100

Raspored za navodnjavane gredice je precizan. Lokalno za z od 0 do 99, na y=0 postavi izvore vode na x = **4, 12, 20, 28, 36, 45, 54, 63, 71, 79, 87, 95**. Ostalo je vlažna oranica. To su 1 200 izvora i 8 800 mjesta za sadnju prije dodataka. Mostići iznad kanala ne smiju ukloniti izvore. Ispod je čvrst zatvoren sloj, a na krajevima nepropusni rub staze.

Za lubenicu i bundevu ponovi deset puta niz širine deset blokova `P S S P V P S S P H` duž X. P je zemlja ispod budućeg ploda sa slobodnim prostorom iznad, S je stabljika na oranici, V je kanal, H je hodnik. Za trsku ponovi `T V T H` 25 puta. Kontroliraj da se rast ili voda ne preliju u susjedno polje.

Validator mora pronaći stvarni izvor vode unutar iste parcele za svaku potrebnu oranicu na istom y uz |Δx| ≤ 4 i |Δz| ≤ 4. Za trsku zahtijevaj izravan bočni kontakt između podloge i vode. Ne oslanjaj se samo na početni moisture. Suha polja ili trska bez kanala zaustavljaju objavu predloška. Pokušaj uzimanja vode kantom, gaženja i lomljenja mosta mora biti odbijen.

## 5 · Izvedba i oporavak

`/garden` teleportira, `/garden menu` otvara kartu. Na karti s 54 mjesta slotovi 12–14, 21–23 i 30–32 odgovaraju mreži, 22 je kućica. Slot 4 prikazuje XP. Slotovi 45, 46, 47, 48, 49, 50, 51, 52, 53 redom su natrag, narudžbe, zalihe, licence, zatvori, nadogradnje, kućica, pomoć, povratak na otok. Dodaj prečace `/garden plots|orders|xp|upgrades|tool|skins|home`. Pojedinosti parcele nude teleport na sigurnu stazu, kupnju ili zamjenu. Potvrda pokazuje sve troškove i izričito upozorava da preostala žetva nestaje. Pri zamjeni nikad ne uzimaj drugu licencu za već otključan usjev. Zamjena ne donosi povrat prijašnjih troškova. Isključi duple zahtjeve.

Stanja polja su LOCKED → EMPTY → BUILDING → ACTIVE. Pri zamjeni ACTIVE → BUILDING → ACTIVE. Privremeno stanje RECOVERY za nedovršene promjene. Zaključaj baš tu parcelu, serijaliziraj promjene salda otoka s revizijom i jedinstvenim ID-em operacije. Prije rezervacije provjeri materijale, licencu, verziju cijene, dozvole, kapacitet reda i granice. Zapiši prethodno stanje i snimku uključujući faze rasta. Rezervaciju i nalog spremi u jednoj transakciji. Zatim provedi ograničenu gradnju, provjeri stvarne blokove, naplati rezervaciju jednom i otvori parcelu. Kod pada nastavi prema trajnom zapisu ili vrati stanje i oslobodi rezervaciju jednom. Ne vraćaj novac za dovršeni posao. Za neodređeni vanjski prijenos preko Vaulta traži usklađivanje. Zadano koristi samo internu otočnu blagajnu. Vault je opcionalan most za uplatu s potvrdom. Uplate materijala iz inventara bilježi uz provjeru ostatka, prihvaćaj samo obične predmete bez posebnih podataka i obradi prekid između inventara i baze.

Za velike otoke koristi predloške podijeljene po chunkovima, ograničen broj učitanih chunkova i globalni proračun iz configa. Prvo pripremi siguran B2, pristup i B1. Ne teleportiraj na nedovršenu površinu. Gradi ostatak u serijama iza zaštićene granice i prikaži napredak. Ne učitavaj stalno svih 400 chunkova vrta. Poslove rasporedi pravedno po otocima. Koristi kompaktne podatke, preskoči prazni zrak pri prvoj gradnji, ali očisti ostatke pri zamjeni samo unutar dopuštenog volumena. Nema skeniranja svih 80 000 pozicija po ticku. Koristi prirodan rast gdje radi i ograničeni red po dospijeću i učitanom chunku za posebne kulture. Dogovoreni početni brojevi su za mjerenje, ne obećanje TPS-a.

Ako se izgubi sav urod, B1 se uvijek može besplatno vratiti na mladu pšenicu, uz potvrdu i odgodu. Ne ponovi početnu zrelu žetvu ili uvodnu nagradu. Ručna sjetva koristi kontrolirani alat na pripadajućim praznim ćelijama. Kada je kultura isključena, postojeći nasad sačuvaj i omogući sigurnu zamjenu. Ako je pšenica isključena, zahtijevaj drugi valjani početni usjev i prilagodi uvodnu narudžbu.

Kad je XP ugašen ukloni XP troškove i pragove, sačuvaj knjigu, a uključene izglede učini dostupnima dok traje taj način. Kad su novac ili resursi ugašeni ukloni samo pripadajući dio cijene. Nemoj automatski zamijeniti farmu ni kad je besplatna. Bez narudžbi zadrži prodaju i XP od žetve. Ako nijedan izvor potrebne valute nije moguć, odbij nevaljanu konfiguraciju i objasni što treba omogućiti. Kad su moduli ugašeni sakrij povezane ciljeve i ne briši povijest. Sve iznose iz primjera provjeri i prilagodi nakon mjerenja vremena do kupnje i prihoda po minuti svih kultura.

---

**Prilog · OMNITOOL.md**

# OmniTool · jedan alat za svih 20 kultura

OmniTool mora od prvog korištenja trenutačno ubrati svaki zreli podržani usjev u aktivnom vrtu igračeva tima. Igrač ne mora mijenjati alat za bundevu, trsku ili krumpir. Izvan Gardena predmet nema učinak i ne može se koristiti kao obična motika. Obična dopuštena ručna berba ostaje dostupna i bez alata. Ako administrator ugasi alat, njegove nadogradnje i podaci ostaju sačuvani.

## Preuzimanje i kontrole

- Vid → Radionica → Preuzmi, `/omnitool`, `/ot` i `/garden tool` vode na isti izbornik. Svi članovi imaju besplatan osnovni alat. Otvaranje izbornika ne smije automatski stvoriti dodatnu kopiju. U slučaju punog inventara prikaži gumb za naknadno preuzimanje.
- Lijevi klik na usjev iz glavne ruke odmah pokreće kontroliranu berbu, uključujući tvrde plodove bez čekanja animacije lomljenja. Desni klik na zrele bobice koristi isti obračun. Shift + desni klik otvara radionicu, a desni klik u zrak mijenja trenutno dostupni način. Prikaži promjenu u action baru. Spriječi istodobno preoravanje i aktivaciju druge ruke.
- Igrač uvijek može ponovno odabrati precizno branje. Nema pasivne berbe, automatskog držanja chunkova ni branja cijele parcele jednim klikom. Jedan prihvaćeni zamah daje najviše devet **zasebnih biljaka**, uz dvije serverske kvačice između prihvaćenih zamaha prema konfiguraciji. Prvi klik djeluje odmah.
- Predmet je neuništiva dijamantna motika sa sjajem i opisom načina, osobnog broja uspješnih berbi i sljedeće nadogradnje. Identitet provjeri preko vlastitih PDC polja za vlasnika, otok, serijski ID i aktivno izdanje, te zapisa u bazi. Ime i lore nisu vjerodajnica. Ne dopusti trgovinu, kovanje, grindstone, izradu, umetanje u spremnike ni preuzimanje tuđeg alata. Na smrt ili gubitak ponudi siguran povrat. Ponovno izdavanje poništava prethodni serijski ID. Spriječi dupliciranje pri dohvatu i povratu iz inventara nakon smrti.
- Vodi napredak po paru (islandUUID, playerUUID). Izlaskom iz tima alat prestaje raditi. Povratak u isti tim može obnoviti napredak. Na novom otoku počinje ispočetka. Spremi odabrani način, nadogradnje, osobne berbe i stanje izdavanja u oba backenda.

## Radionica

Za GUI od 45 slotova postavi alat u 4, širinu u 11, prinos u 13, iskustvo u 15, način u 20, osobnu statistiku u 22, povrat u 24 i navigaciju na dno. Prikaži sadašnju vrijednost, sljedeću, cijenu i uvjet koji nedostaje. Nadogradnje su pojedinačno isključive. Vrijednosti učitaj iz `primjeri/omnitool.yml`.

| Grana | Razina 0 | Sljedeće razine |
|---|---|---|
| Širina | Jedna biljka | Tri u redu, zatim devet na površini 3 × 3. |
| Obilje | Bez bonusa | 5 %, 10 %, 15 % šanse za jedan dodatni glavni proizvod po biljci. |
| Iskustvo | 4 XP na 64 berbe prema zadanim postavkama | +1 ili +2 XP na svakih 64 osobne valjane berbe tim alatom. |

Osobni broj berbi služi kao uvjet i ne troši se. Cijena se plaća jednom iz timske blagajne i raspoloživog Farming XP-a. Za trošenje trebaju `bank.spend` i `garden.tool.upgrade`. Član bez prava može poslati zahtjev upravitelju ili vlasniku. Potvrda prikazuje primatelja, razinu i cijenu. Ponovno provjeri članstvo, prava, iznos i prethodnu razinu. Bonus prinosa ne daje dodatnu misiju, napredak ili XP. Bonus XP-a koristi zaseban osobni brojač od kupnje, bez retroaktivne isplate. Osnovni i dodatni XP od berbe zajedno ulaze u dnevni limit otoka od 200. Bonusi ne djeluju na narudžbe. Ako je sustav XP-a isključen, sakrij granu iskustva i ukloni XP trošak. Primijeni ista pravila i za novac.

## Pravila po vrsti

Za svaki klik odredi jednu logičku biljku. Zrela meta je obvezna. Način reda uzima metu i dva susjeda po smjeru reda iz manifesta. Kvadrat radi u ravnini X/Z oko mete. Za mahune i viseće biljke koristi mrežu nasada i smjer nosača iz manifesta. Ako više susjednih točaka pripada istoj biljci, obračunaj je jednom. Nikad ne prelazi granicu parcele, ne preskači do udaljenije biljke ako susjed nije zreo. Ne dohvaćaj neučitane chunkove radi bonusa širine.

- Za pšenicu, krumpir, mrkvu, ciklu, Nether bradavice, kakao, bakljasti cvijet i vrčonošu provjeri zrelost prema stvarnom stanju usjeva. Visoki cvijet ima jedan korijen. Za kakao sačuvaj orijentaciju.
- Za lubenicu i bundevu ukloni samo plod. Matična biljka ostaje. Vrati valjano stanje stabljike i dopusti novi rast. Dodijeli proizvod iz `farme.yml`.
- Trska, bambus, kaktus i alge ostavljaju najniži živi segment. Ukloni zreli dio odozgo prema dolje uz kontrolu fizike. Voda kod algi ostaje. Priznaj jedan događaj po stupcu, uz količinu prema ubranim segmentima.
- Za slatke i svjetleće bobice ukloni samo plodove. Crvena i smeđa gljiva dobivaju kontroliranu obnovu. Chorus ima jedan ID po korijenu i kontrolirano uklanjanje grana. Za morske krastavce zadrži barem jednu jedinku i živu podlogu.
- Automatska ponovna sadnja slijedi pravilo vrta. Pri ručnoj sjetvi ponudi sadnju na odgovarajućem praznom mjestu bez rušenja infrastrukture. Ne dopuštaj nezaštićeni vanilla drop zajedno s isplatom iz plugina.

## Jedinstveni obračun

Sve događaje klika, početka lomljenja, interakcije i stvarnog lomljenja vodi kroz istu provjeru. Poštuj zabrane drugih dodataka. Zaključaj identitet biljke na temelju vrta, revizije farme, korijena i ciklusa rasta. Ponovo provjeri stanje prije promjene. Dva igrača, dvije ruke ili dva događaja istog klika ne smiju dobiti dvostruki urod. Prihvaćaj samo valjane berbe u survival načinu. Zbroji proizvode, misije, XP i statistiku po zamahu. Isključi dodatnu Fortune isplatu. Ne radi SQL upit za svaki blok na glavnoj dretvi. Predvidi povrat pri pogrešci i usklađivanje nedovršenih obračuna nakon prekida. Puna zaliha bez mjesta u sandučiću zaustavlja berbu prije uklanjanja biljke.

Na brzu berbu sažmi stvaran prinos u jednu action bar poruku u sekundi. Nakon posljednjeg klika pošalji i preostali zbroj. Koristi stil iz PORUKE.md. Kupnja, otključavanje i odbijanje imaju točno jednu privatnu poruku po radnji.

---

**Prilog · PORUKE.md**

# Jedan vizualni stil za cijeli OmnessSkyBlock

Zadani prefiks svake poruke u chatu je `&2&lOmnessSkyBlock &8> &f`. Glavna je boja tamnozelena **&2**, sav običan tekst bijeli **&f**, a **svaki broj koji plugin prikaže mora biti &a**. Vrijedi za hrvatski i engleski, uključujući ekonomiju, timove, administraciju, misije, greške, pomoć, Garden, OmniTool, NPC-eve, naslove, obavijesti i sav lore. Konzola može ukloniti boje radi čitljivosti. Ne mijenjaj tuđe poruke.

| Dio | Stil |
|---|---|
| Prefiks, proizvodi, valute, nagrade, alat, imena nadogradnji, komande i nazivi igrača | &2, samo prefiks podebljan |
| Broj, iznos, postotak, obje strane razlomka, koordinate, trajanje, razina, cijena | &a, uključujući grupiranje tisućica i decimalni dio |
| Dobitak | Riječ koja kaže što se dogodilo i zeleni znak + uz svijetlozeleni iznos |
| Trošak, predaja, oduzimanje | Opis radnje, crveni znak − i odmah zatim broj u &a. Iznos iz predloška je apsolutna vrijednost. |
| Nedostaje | Pokaži točnu razliku u &a bez minusa. Upozorenje se može označiti crvenim znakom. Bez poruke o terećenju ako ga nije bilo. |
| Preostali tekst i interpunkcija | &f nakon svakog istaknutog dijela. &8 za razdjelnike, &7 samo za sekundarnu pomoć. |

### Primjeri izlaza u konfiguracijskom zapisu

```text
&2&lOmnessSkyBlock &8> &fUbrano &a+32 &2Šećerna trska&f.
&2&lOmnessSkyBlock &8> &fPredano &c−&a32 &2Pšenica&f. Nagrada &a+500 &2novčića &fi &a+100 &2Farming XP&f.
&2&lOmnessSkyBlock &8> &fOtključana parcela &2B&a3 &fza &c−&a60 &2Farming XP&f.
&2&lOmnessSkyBlock &8> &fIzgrađena farma &2Krumpir &fna parceli &2B&a3&f. Trošak &c−&a350 &2novčića &fi &c−&a16 &2hrastovih dasaka&f.
&2&lOmnessSkyBlock &8> &fNedostaje &a4 &2hrastove daske&f.
&2&lOmnessSkyBlock &8> &fPoboljšanje &2Obilje &fdosegnulo je razinu &a1&f. Trošak &c−&a1.000 &2novčića &fi &c−&a60 &2Farming XP&f.
&2&lOmnessSkyBlock &8> &2Temelji carstva &a24&f/&a64&f.
&2&lOmnessSkyBlock &8> &fHarvested &a+32 &2Sugar Cane&f.
```

Izradi jedan servis za poruke, lokalizirane komponente i brojeve. Učitaj zajednički `style` i HR/EN ključeve iz `primjeri/poruke.yml` kao polazište. Dopuni sve ključeve za stvarne radnje, tipove predmeta i jezične oblike. Podrži administratorske `&` kodove u pouzdanim predlošcima i pretvori ih u Adventure komponente. Klijent ne smije vidjeti sirovi kod. Komponente sastavljaj po tipovima vrijednosti. Nikad ne parsiraj ime otoka, igrača ili sadržaj chata kao boje, MiniMessage ili naredbe. Za doslovni korisnički tekst sačuvaj sadržaj. Ne koristi globalnu zamjenu brojki nakon dodavanja boja. Ona bi oštetila same kodove. Brojevi u oznakama parcela i dimenzijama kao &2B&a3 i &a3 &f× &a3 moraju također biti istaknuti.

Dodaj prefiks automatski jednom po chat poruci. U action baru, naslovu, karticama inventara i loreu koristi istu paletu u kraćem obliku bez ponavljanja prefiksa u svakom retku. Za debit/credit prikaži samo stvarno provedene promjene, u pregledu kupnje prikaži cijenu kao neutralan iznos. U slučaju povrata koristi „Vraćeno” i plus. Kad je modul ugašen izbaci pripadajući dio poruke zajedno s veznikom. Podrži hrvatske padeže i brojčane oblike prema kontekstu. Ponuđene poruke su primjeri, a sve promjenjive brojke moraju dolaziti iz stvarnog stanja ili konfiguracije.

---

**Prilog · TEREN-I-SCHEMATICS.md**

# Obvezan zadatak za Claude Code · generiranje terena i predložaka

Sam izradi blok po blok stvarne trodimenzionalne otoke, Garden, kućice i farme. Pregledaj priložene reference iz `slike/` pri izradi odgovarajuće skupine. Iz njih preuzmi siluetu, raspored, paletu i orijentire. Prema SUSTAV.md i GARDEN.md odluči točne koordinate. Slike nisu teksture za plohe ili nacrt u mjerilu. Ne prihvaćam prazne ravnine, jednu generičku građevinu u pet boja ili datoteku koja samo upućuje na sliku. Izgradi i nevidljive strane, oslonce, krovove, unutrašnjost, otvore, prostor za kretanje i donju stranu. Sve mora biti funkcionalno bez ručnog WorldEdit rada korisnika.

## Isporuka i izvori

Izradi Java alat za generiranje u repozitoriju. Dodaj Gradle zadatke `generateSchematics`, `verifySchematics`, `renderSchematics` i `assembleDistribution`. Poveži ih s izgradnjom i testovima. Pokreni ih, pregledaj rezultate, popravi greške i ponovi. Za istu verziju, seed i konfiguraciju rezultat mora imati isti sadržaj. Središte, pomak, lokacije škrinja, ulaz, smjer reda i stanja biljaka moraju biti eksplicitni podaci. Izvori generatora i upute za izmjenu dio su isporuke. Predloške generiraj pri izgradnji paketa. Pri pokretanju servera koristi provjerene pripremljene datoteke.

| Izlaz ispod dist/schematics/ | Slika iz slike/ | Obvezni elementi |
|---|---|---|
| islands/default.schem | 01-default.png | Asimetrična travnata litica, kameni dvorac OmnessEmpire, bakreni krov, zastava, hodnik, stablo, škrinja, lokva i rasvjeta. |
| islands/sand.schem | 02-sand.png | Slojevita pustinja s palmom, plitkom oazom, trskom i stabilnim pijeskom. |
| islands/ice.schem | 03-ice.png | Smreka, snježne terase, izbočeni vrhovi i ledenice. |
| islands/bedrock.schem | 04-bedrock.png | Kamenolom, ametist, drveni nosači, jedan bedrock na dnu. |
| islands/nether.schem | 05-nether.png | Grimizna krošnja s rasvjetom, bazaltna rebra i viseća vegetacija, bez portala. |
| garden/base.schem | 06-garden.png | Jedna cjelina 320 × 320 sa stjenovitim dnom, devet povezanih zona, livadama, stazama, ogradom, ulazom, trgom i četiri štanda. Rezerviraj čist prostor za kućicu. |
| farms/{id}.schem | 07-polja.png | wheat, potato, carrot, beetroot |
| farms/{id}.schem | 08-vrijeze.png | melon, pumpkin, sugar_cane, cactus |
| farms/{id}.schem | 09-posebne.png | cocoa, nether_wart, red_mushroom, brown_mushroom |
| farms/{id}.schem | 10-vrt.png | bamboo, sweet_berries, kelp, glow_berries |
| farms/{id}.schem | 11-rijetke.png | torchflower, pitcher_plant, chorus, sea_pickle |
| garden/cottages/{id}.schem | 12-kucice.png | classic, harvest, alpine, imperial. Svaki je zasebna građevina na istom ishodištu. |

Sva imena usjeva i kućica provjeri s YAML-om. Svaki ID znači jednu datoteku. Ukupno 30 produkcijskih predložaka u distribuciji i kao resursi u JAR-u. U `dist/previews/` isporuči dodatno:

- `garden-start.schem` s kućicom classic, dovršenim trgom, sedam livada i zrelom pšenicom na B1.
- `garden-developed.schem` s istom kućicom i svih osam zrelih kultura prema slici 06 i tablici u GARDEN.md. Trg se nikad ne pretvara u farmu.

Ta dva primjera sastavi iz istih slojeva kao server. Ne lijepi razvijeni vrt pri izradi novog vrta. NPC-eve stvara plugin prema sidrima, bez živih NPC-eva u NBT-u. Izvezi manifest za svih 32 datoteke s relativnom putanjom, vrstom, ID-em, revizijom, seedom, veličinom X/Y/Z, pomakom, brojem blokova bez zraka, korištenim materijalima, kontrolnim zbrojem i relevantnim sidrima.

## Kako izgraditi teren

1. Koristi vlastiti void generator i nepromjenjiv plan bloka s lokalnim koordinatama. Za male otoke počni višekutnim obrisom i nepravilnim terasama. Svaki dublji sloj sužavaj asimetrično uz nekoliko dužih rebara. Ne ostavljaj lebdeći pijesak, nezaštićenu lavu ili rupe u hodnim površinama. Osiguraj prolazan ulaz u dvorac i dovoljno prostora za generator na svih pet početaka. Pokušaj svaku temu u survivalu.
2. Garden ima čist presjek na y=0, čvrst zatvoren sloj na y=−1 i nedostupnu stjenovitu ljusku niže. Gornja ploha mora ostati precizno kvadratna. Razbij ravne donje bridove stepenastim kamenim rebrima različite duljine, zemljom, bršljanom i nekoliko duljih šiljaka. Sve zadrži unutar 320 × 320. Spremi geometriju sjevernog prilaza B1 i otvorenih putova oko kućice. Štandovi imaju nadstrešnice u četiri boje, pristup za desni klik i sidra iz garden.yml.
3. Postavljaj farmu veličine 100 × 100 s lokalnim ishodištem u sjeverozapadnom kutu, bez prelaska ispod y=0 ili izvan njezinih X/Z granica. Bazene gradi iznad nepropusnog dna. Manifest ograničava maksimalnu visinu rasta i prostor koji se čisti pri zamjeni. Provjeri hidrataciju i bočnu vodu prema GARDEN.md. Pri izradi i zamjeni gradi redom oslonce, nepropusne rubove, izvore vode, usjeve, dekoracije, zatim provjeri fiziku. Obnova prethodne farme pri pogrešci čuva stvarne faze rasta.
4. Izglede kućice gradi kao zamjenjivi volumen 19 × 17 × 17 po X/Y/Z s ulazom na jugu. Sidro je centar trga na tlu. Briši samo x=−9…9, y=1…17, z=−8…8. Sačuvaj pod, štandove, igrače i NPC-eve. Ulazno krilo mora se moći koristiti i zatvarati bez prava lomljenja blokova. Usuglasi površinu poda i prag sa svim stilovima.
5. Ograniči trošak po ticku i broj učitanih chunkova prema configu. Podijeli velike operacije na ponovljive korake s trajnom revizijom i zapisom dovršenih regija. Za praznu lokaciju preskoči zrak. Pri zamjeni ukloni ostatke stare strukture i blokiraj zakašnjele poslove prethodne revizije. Odvojeno mjeri hladnu i toplu gradnju. Bez prekida glavne dretve radi cijelog učitavanja ili spremanja predloška.

## Format i dokaz

Koristi [Sponge Schematic Specification v3](https://github.com/SpongePowered/Schematic-Specification/blob/master/versions/schematic-3.md). Provjeri stvarni ciljni DataVersion. Zapiši GZip-komprimirani NBT, neimenovani korijen s compoundom Schematic, Version 3, dimenzije, Offset, paletu stanja i VarInt podatke blokova, odgovarajuće BlockEntities za zastave i spremnike. Pri izvozu zapiši svaki blok volumena uključujući zrak. Pri lijepljenju primijeni pomak jednom. Uz ograničenja formata provjeri sve materijale i stanja na ciljnom Paperu. JAR treba raditi bez instaliranog WorldEdita. Za provjeru formata koristi neovisan čitač samo u testnom okruženju.

Pokreni u mapi plugin/ `./gradlew clean generateSchematics verifySchematics renderSchematics test build assembleDistribution` i potrebne integracijske zadatke. Za svaki rezultat iz ponovno učitanog .schem napravi prikaz odozgo i iz kuta. Za otoke i vrt dodaj donju stranu. Za farme pokaži raspored i detalj redova, vodu, novu sadnju i zrelo stanje. Otvori rendere, usporedi s odgovarajućim referencama i ispravi vidljiva odstupanja. U izvještaju pridruži svakoj datoteci sliku, provjeru čitanja, test u svijetu i status. PNG iz ove mape ne koristi kao dokaz generiranja. Ako neki test ne možeš pokrenuti, navedi njegov ID i prepreku.

---

**Prilog · TESTIRANJE.md**

# OmnessSkyBlock · Plan prihvatnih testova za Claude Code

Provedi ove provjere na izgrađenom dodatku. Ovo je specifikacija budućih testova. Svaki ID zadrži u izvještaju i poveži s testnom metodom, skriptom ili ponovljivim ručnim postupkom. Cijene, veličine i ograničenja pročitaj iz isporučene konfiguracije. Uz zadane vrijednosti provjeri i barem jednu prilagođenu konfiguraciju.

## 1. Priprema okruženja

- **ENV-01** Iz čistog radnog stabla pokreni izgradnju i testove kroz priloženi wrapper. Zabilježi reviziju koda, verzije Jave, Papera i ovisnosti te SHA-256 završnog JAR-a. Na poslužitelj kopiraj upravo taj JAR.
- **ENV-02** Koristi privremene svjetove, zasebne baze i lokalni testni poslužitelj dostupan samo na računalu za testiranje. Minecraft EULA smije se prihvatiti samo uz izričito ovlaštenje. Bez njega pokreni ostale provjere i navedi što čeka odobrenje. Sačuvaj početne konfiguracije i postupak ponavljanja testova.

## 2. Jedinični testovi

- **UNIT-01** Generiraj dugačak niz lokacija. Provjeri jedinstvenost, rezervacije pri istodobnom stvaranju, negativne koordinate, granice susjednih otoka i sigurno oslobađanje lokacije nakon pogreške.
- **UNIT-02** Za svaku kupnju provjeri točan iznos, manjak jedne jedinice svake valute ili resursa, negativne vrijednosti i preljev brojeva. Odbijanje mora ostaviti stanje nepromijenjenim. Ponovljena potvrda istog zahtjeva proizvodi jedan učinak.
- **UNIT-03** Uz kontrolirani sat provjeri uvjete misija, zadnji korak, prelazak dana za ponovljive misije te dvostruku naplatu nagrade. Pokrij istodobne doprinose dvaju članova i pokušaj brojanja istog događaja dvaput.
- **UNIT-04** Učitaj valjanu korisničku misiju bez kompilacije. Zatim provjeri dupli ID, nepoznati cilj, ciklički preduvjet i nevaljanu nagradu. Dijagnostika navodi datoteku i problematično polje. Neuspješno ponovno učitavanje čuva zadnju valjanu konfiguraciju.
- **UNIT-05** Usporedi ključeve i zamjenske oznake hrvatskog i engleskog prijevoda. Provjeri rezervni prijevod za nedostajući ključ i ispravan prikaz znakova č, ć, ž, š i đ.

## 3. Integracija s pohranom i ekonomijom

Provedi DB-01 do DB-03 dvaput, jednom sa stvarnom SQLite datotekom i jednom s privremenom instancom MySQL 8. Rezultate prikaži zasebno.

- **DB-01** Na praznoj bazi primijeni migracije dvaput. Kreiraj dva otoka i spremi članove, uloge, jezik, domove, napredak misija, nadogradnje, novac, Farming XP, zalihe, parcele i usjeve. Zatvori veze, ponovno učitaj i usporedi sva polja po identifikatorima.
- **DB-02** Sinkroniziraj dva zahtjeva za istu zaključanu parcelu. Nakon završetka postoji jedno otključavanje, jedno terećenje i dosljedan prikaz za oba igrača. Ponovi za kupnju farme i preuzimanje nagrade.
- **DB-03** Prekini dostupnost pohrane tijekom promjene stanja. Provjeri jasnu grešku, izostanak lažne potvrde i siguran oporavak. Kod nedostupnog MySQL-a provjeri da se ne stvara paralelna lokalna ekonomija.
- **ECO-01** Bez Vaulta odigraj puni osnovni tijek. Ako je uključen Vault, provjeri stvarnog pružatelja ekonomije, nestanak pružatelja i odbijenu isplatu. Nejasan rezultat vanjske naplate mora ostati evidentiran za provjeru bez slijepog ponavljanja terećenja.

## 4. Stvarni Paper i predlošci

- **RUN-01** Pokreni čisti Paper sa zadanim postavkama. Provjeri uspješnu registraciju dodatka, naredbi i slušača, lokalni zapis u SQLite, hrvatski jezik i isključen pristup Netheru kroz dodatak. Nakon urednog gašenja i novog pokretanja potvrdi trajnost podataka.
- **RUN-02** Za svaki opcionalni modul ponovi slijed uključeno → isključeno → uključeno. Poštuj zahtijeva li promjena ponovno pokretanje. Dok je modul ugašen, provjeri da nestanu njegovi gumbi, prestanu pozadinski poslovi i budu blokirane izravne naredbe. Misije ne smiju zahtijevati nedostupan cilj. Nakon uključivanja usporedi prethodni napredak.
- **SCHEM-01** Učitaj svaku isporučenu datoteku `.schem` stvarnim učitavačem. Provjeri materijale, dimenzije, ishodište, granice i slobodan prostor za igrača. Oštećeni predložak mora dati razumljivu pogrešku bez gubitka novca ili zauzete lokacije.
- **SCHEM-02** Stvori Default, Sand, Ice, Bedrock i Nether na odvojenim lokacijama. Provjeri sigurnost dolaska, sadržaj škrinje, održiv početak igre i izostanak prelijevanja tekućina na susjedne lokacije. Razlikuj tematski izgled od pristupa dimenziji Nether. Posebno provjeri zadano skrivanje svih isključenih opcija.
- **SCHEM-03** Na zasebnoj testnoj parceli za svaki podržani usjev provjeri podlogu, svjetlost, vodu gdje je potrebna, rast, žetvu i novi ciklus. Krumpir mora dati novu sadnju, a stabljike dinje i bundeve moraju imati slobodno mjesto za plod. Snimi stanje prije i nakon žetve te provjeri granice nakon ponovnog učitavanja chunkova.
- **GARDEN-01** Izmjeri otok u svijetu i usporedi ga s kartom izbornika. Jedan leteći otok mora imati osam zasebnih poljoprivrednih parcela oko trga B2. Za svaku izračunaj širinu i duljinu kao `max − min + 1`. Obje su točno 100 blokova. Osam površina pokriva ukupno 80 000 različitih vodoravnih pozicija uključujući unutarnje navodnjavanje. Trg i razdjelne staze ne ulaze u tu površinu. Provjeri svaki kut, krajnji red, položaje jedan blok izvan granica i prijelaze između chunkova, uključujući negativne koordinate.
- **GARDEN-02** Provjeri svaki predložak i stvarno postavljenu farmu. Za svaki blok obrađene zemlje koji zahtijeva navodnjavanje, uključujući podlogu stabljika, mora postojati voda u istoj parceli na istoj visini Y uz `|Δx| ≤ 4` i `|Δz| ≤ 4`. U negativnom testu ukloni jedini dostupni izvor. Validator mora označiti sve nepokrivene koordinate. Provjeri da (4, 4) zadovoljava pravilo, a (5, 0) i (0, 5) ne. Za svaku stabljiku trske posebno provjeri prikladnu podlogu i vodu uz jednu od četiri bočne strane te podloge. Dijagonala nije dovoljna. Nakon učitavanja i rasta bez kiše provjeri rubove i priloži izvještaj s brojem provjerenih i neispravnih pozicija po usjevu.
- **GARDEN-03** Kao vlasnik i član pokušaj ukloniti ili postaviti blok na trgu, stazi, rubu, ispod farme te na zaključanoj, praznoj, aktivnoj i nedovršenoj parceli. Pokušaj uzeti vodu, utabati zemlju, slomiti stabljiku, pobrati nezreo usjev i premjestiti infrastrukturu klipom. Sve mora biti spriječeno. Na aktivnoj farmi dopusti samo predviđenu berbu ovlaštenom igraču. Istodobna berba istog ploda mora dati samo jedan urod. Provjeri obnovu nasada i da zaštita dopušta redovni rast unutar granica.

## 5. Igranje, tim i sučelje

Koristi tri ovlaštena klijenta. A je vlasnik, B član, C posjetitelj drugog otoka. Testove provedi bez administratorskih ovlasti igrača.

- **PLAY-01** A stvara otok, poziva B i šalje timsku poruku. B je prima, C je ne vidi. Nakon izbacivanja B gubi pristup chatu, gradnji, kupnjama i starim otvorenim izbornicima.
- **PLAY-02** A i B preko `/garden` stižu na zajednički trg tima B2 u sredini mreže 3 × 3. Pješice mogu doći do početne farme pšenice na B1, sjeverno od trga. Ostalih sedam parcela je zaključano. Provjeri da B2 nikada ne nudi kupnju ni sadnju, čak ni nakon otključavanja svih osam farmi. C ne smije mijenjati usjeve, spremnike ni sredstva tima.
- **PLAY-03** Bez administrativnog dodavanja resursa odigraj put od prve žetve do prve dodatne farme. Zabilježi svaki korak i stanje prije i poslije. Farming XP otključava parcelu i vrstu usjeva. Kupnja troši novac i potrebne resurse iz otočne zalihe. Farma se postavlja automatski unutar odabrane parcele. Susjedna polja ostaju netaknuta.
- **PLAY-04** Provjeri granicu otoka prije i nakon nadogradnje, promjenu sastava generatora i pokušaj postavljanja spawnera preko limita. Ponovi s isključenim nadogradnjama. Provjeri da se osnovni Skyblock može igrati bez Gardena i misija.
- **PLAY-05** Pokušaj prijeći granicu gradnjom, klipom, kantom vode, eksplozijom i mehanizmom za prijenos predmeta. Usporedi blokove i sadržaj spremnika na obje strane. Zaštita mora poštovati postavke otoka i ograničenja uloge. Provjeri da dodatak ne mijenja pravila običnog svijeta izvan vlastitog područja.
- **GUI-01** S hrvatskim i engleskim klijentom otvori svaki izbornik. Provjeri povratak, listanje, preduvjete, cijenu, nedostatak sredstava, odustajanje i potvrdu. Snimi početni izbornik, tim, misije, nadogradnje, kartu vrta i kupnju na oba jezika.
- **GUI-02** Isprobaj brzi dvoklik, Shift-klik, povlačenje, brojčane tipke, zamjenu s drugom rukom i zatvaranje tijekom kupnje. Nijedna ikona ne smije završiti u inventaru. Promijeni ovlasti između otvaranja i potvrde te provjeri ponovnu provjeru prava.

- **XP-01** Sa svježim timom provjeri 32 pšenice → 100 ukupnog i 100 slobodnog XP-a → B3 i krumpir → 100 ukupnog i 0 slobodnog, razina 2 i 150 novčića. Zatim dovrši 64. berbu i provjeri +4, nastavak nakon restarta, dnevni limit i promjenu dana. Povrat ne uvećava ukupni XP.
- **NPC-01** Svaki od četiri NPC-a otvara pravi GUI. Nakon ponovljenog učitavanja chunka i restarta postoji samo jedan NPC svake uloge. Provjeri ponašanje bez NPC-eva. Vlasnik, član i posjetitelj ne mogu ih micati, ozlijediti, trgovati kroz vanilla sučelje ili im uzeti opremu.
- **SKIN-01** Na pragu svakog izgleda provjeri −1, točno i +1 XP. Nakon trošenja XP-a kolekcija ostaje. Provjeri četiri predloška, zaključanu opciju, neovlašteni klik, odgodu, sigurnost igrača u kući i prekid usred zamjene. Usporedi okolne blokove, NPC-eve, zalihe, parcele i ulaz prije i poslije.
- **MIG-01** Prenesi SQLite → MySQL → nova SQLite. Usporedi sav sadržaj, ukupan i raspoloživ XP, revizije, povijest uplata i kolekciju. Prekini prijenos prije provjere i dokaži da se izvor može nastaviti koristiti.

## 6. Prekid rada i opterećenje

- **REC-01** U izoliranoj kopiji zaustavi proces nakon rezervacije, nakon terećenja, usred postavljanja i neposredno prije potvrde dovršetka. Nakon svakog prekida pokreni server dvaput. Prihvatljiv je jedan dovršen posao ili siguran povrat uz uklanjanje djelomičnih promjena. Usporedi zapis operacije, saldo, zalihe i stvarne blokove.
- **REC-02** Izradi sigurnosnu kopiju međusobno usklađenih podataka i svjetova za oba načina pohrane. Obnovi je u novoj testnoj mapi. Potvrdi da se igrači mogu vratiti na svoje otoke, da nema dvostruko preuzetih nagrada i da stanje parcela odgovara usjevima u svijetu.
- **PERF-01** Izmjeri mirovanje, pojedinačno stvaranje i istodobno stvaranje više otoka i farmi. Odvoji hladne i već učitane chunkove. Ponovi isti scenarij najmanje triput. Zabilježi hardver, memoriju, broj klijenata, trajanje, TPS, p95 i maksimum MSPT-a, vrijeme do sigurnog dolaska, duljinu reda i greške. Provjeri završava li red bez zaglavljenih rezervacija. Objavi stvarne brojke i granice mjerenja.
- **PERF-02** Usporedi postavljanje jedne farme 100 × 100 s izgradnjom svih osam parcela pune veličine. U pripremljenom vrtu istodobno pošalji sedam valjanih zahtjeva za ostale farme dok tim bere pšenicu na B1. Mjeri vrijeme čekanja i izgradnje za svaki posao, broj promijenjenih blokova po ticku, potrošnju vremena glavne dretve, učitane chunkove i vršnu memoriju. Usporedi mjerenja s konfiguriranim ograničenjima. Provjeri da se posao dijeli na serije, da klijenti mogu koristiti izbornike, da nema učitavanja cijelog otoka pri svakoj žetvi te da se privremeno zadržani chunkovi oslobađaju. Ponovi s prekidom rada usred reda prema REC-01. Na kraju prebroji osam aktivnih farmi, provjeri sve rubove i potvrdi da su trg, staze i postojeća farma ostali očuvani.

### OmnessSkyBlock · Generiranje terena i predložaka

- **TER-01** Pokreni generator dvaput iz praznih izlaznih mapa s istim postavkama i sjemenom. U dist/previews provjeri oba dodatna sastavljena primjera i njihov sadržaj, uz odvojene provjere svih osam kultura na razvijenom vrtu. Usporedi popis svih 30 obveznih predložaka u izvoru, JAR-u i distribuciji. Neovisnim čitačem usporedi uređene popise koordinata, stanja blokova i podatke blokovnih entiteta. Različit redoslijed palete ne smije promijeniti rezultat. Provjeri da kontrolni zbrojevi iz manifesta odgovaraju isporučenim datotekama.
- **TER-02** Izradi asimetričan probni predložak s pomakom ishodišta, različitim oznakama kutova i stepenicama okrenutima na sjever. Postavi ga preko granice dvaju chunkova na negativnim koordinatama. Usporedi svaki blok s neovisnim izračunom. Provjeri da nema zamjene osi, zrcaljenja ni dvostrukog pribrajanja pomaka.
- **TER-03** Pri izgradnji Sand otoka i bazena za alge ograniči seriju na nekoliko blokova. Između serija dopusti simulaciju svijeta. Nakon dovršetka i ponovnog učitavanja provjeri oslonce pijeska, cjelovitost stakla i razinu izvora. Prebroji otpale predmete, padajuće blokove i tekućinu izvan bazena. Očekuje se nula.
- **TER-04** Zamijeni visoku farmu bambusa niskom farmom mrkve, a potom vodeni bazen suhim kaktusima. Provjeri svaki sloj prethodnog volumena, uključujući prostor koji je u novom predlošku zrak. Ne smiju ostati stabljike, staklo, voda ni zakazane obnove stare kulture. Usporedi zaštitni sloj ispod parcele prije i poslije.
- **TER-05** Uspori gradnju osnovnog vrta. Čim se otvori pristup B1, uberi označene biljke pšenice i zabilježi položaje. Nakon izgradnje ostatka vrta i restarta potvrdi da kasnije serije nisu vratile početni zreli nasad. Tijekom ove provjere zaustavi prirodni rast u izoliranom testnom svijetu.

### OmniTool, poruke i nadogradnje

- **TOOL-01** Za svih 20 kultura na stvarnom Paperu potvrdi trenutačnu berbu jednim lijevim klikom bez zadržavanja, uključujući bundevu i lubenicu. Provjeri proizvod, očekivani prinos, nezreli primjerak, korijen, zaštitu vode, automatsku i ručnu obnovu te sljedeći ciklus. Isprobaj i desni klik na bobice.
- **TOOL-02** Simuliraj istodobni zamah dvaju igrača, obje ruke i preklapanje događaja istog klika na istoj biljci. Dokaz mora pokazati jedan prinos, jedan napredak i jednu XP evidenciju. Ponovi za višeblokovnu biljku, punu zalihu, otkazani događaj, prekid posla i zamjenu nasada.
- **TOOL-03** Na zrelom kvadratu mrkve provjeri točno 1, 3 i 9 biljaka po načinu. U kutu 3 × 3 pokriva najviše 4 položaja na vlastitom polju. Testiraj rub s kanalom, drugi usjev, nezrelu biljku, istu vrstu preko granice, neučitani chunk i štand. Nema dodatnog učitavanja ili mijenjanja zaštićenih blokova.
- **TOOL-04** Isprobaj puni inventar, smrt, gubitak, povrat, zastarjelu kopiju, pokušaj posudbe, prijelaz u drugi tim i gašenje modula. Ponovi učitavanje iz oba backenda. U svakom trenutku valjana je najviše jedna aktivna serija po igraču i otoku.
- **TOOL-05** Za svaku razinu testiraj točan prag i jednu radnju ispod praga. Provjeri zahtjev člana, dvostruku potvrdu upravitelja, cijenu, odbijanje i povrat. Fiksiraj slučajnost za prinos. Za 64 osobne berbe na razini iskustva 2 očekuj ukupno 6 XP pri praznom zajedničkom brojaču i dovoljnom preostalom dnevnom limitu. Za saldo dnevne zarade 199 očekuj samo 1 XP.
- **MSG-01** Na oba jezika provjeri sve predloške. Usporedi tipove i nazive parametara, komponente boja, podebljanje, prefiks točno jednom, plus, minus i reset. Pokrij B3, 3 × 3, 1.000, 24/64, iznose nula, velike brojeve, pad iznosa i korisničke nazive koji sadrže kodove boja. Brojevi uvijek imaju &a. Ne smiju ostati sirovi kodovi u pouzdanim predlošcima ili ključevi prijevoda.
- **MSG-02** Izvedi predaju uroda, neuspjelu kupnju, uspješnu kupnju, povrat i nadogradnju. Usporedi prikazane iznose s knjigom prometa. S više brzih zamaha provjeri ograničenje poruka, konačni zbroj i isključene značajke. Snimi chat, action bar i radionicu na HR i EN.

## 7. Dokaz i odluka o isporuci

U `TEST-REPORT.md` za svaki ID navedi okruženje, postupak, očekivani i opaženi ishod, status i relativnu poveznicu na dokaz. Koristi oznake **PROŠAO**, **PAO**, **BLOKIRAN** ili **NIJE POKRENUT**. Priloži izvještaje testova, zapisnike bez tajni, snimke zaslona i tablicu mjerenja. Nakon popravka ponovi neuspjele i povezane testove na završnom JAR-u. Jasno razdvoji simulaciju od stvarnog poslužitelja. Ne tvrdi da je izdanje potpuno testirano dok nedostaju obvezne provjere.

---

# Konfiguracijski primjeri za implementaciju

Tretiraj ih kao ulaz u stvarne testove. Polja poveži s implementacijom. Dopuni nedostajuće poruke, lokalizacije, stilove, recepte, ikone i međusobno ovisne postavke.

## primjeri/config.yml

```yaml
# Polazište za implementaciju. Dodatne postavke dokumentiraj u isporučenom pluginu.
schema-version: 1
server-name: OmnessEmpire
language: {default: hr, fallback: en, allow-player-choice: true}
storage:
  type: sqlite
  sqlite: {file: data/omness.db}
  mysql:
    host: localhost
    port: 3306
    database: omness
    user-env: OMNESS_DB_USER
    password-env: OMNESS_DB_PASSWORD
    tls: true
worlds:
  islands: omness_islands
  garden: omness_garden
  nether: {enabled: false, name: omness_nether}
  end: {enabled: false, name: omness_end}
  spacing: 512
  ground-y: 100
  start-radius: 32
  max-radius: 192
templates: {default: true, sand: true, ice: true, bedrock: true, nether: true}
features:
  teams: true
  team-chat: true
  visits: true
  warps: true
  ranking: true
  mission-system: true
  island-upgrades: true
  border-display: true
  ore-generator: true
  spawner-limit: true
  garden: true
  omnitool: true
  garden-npcs: true
  cottage-skins: true
  garden-harvest-xp: true
  garden-orders: true
  garden-farming-xp: true
  garden-upgrades: true
  garden-auto-replant: true
  garden-selling: true
  resource-costs: true
  coins: true
  vault-bridge: false
  sounds: true
  particles: true
  void-rescue: true
  reset: false
upgrades:
  radius: {enabled: true, values: [32, 48, 80, 128, 192], coins: [1000, 4000, 12000, 30000]}
  team-size: {enabled: true, values: [4, 6, 8, 12], coins: [1500, 5000, 15000]}
  spawners: {enabled: true, values: [2, 4, 8, 16], coins: [3000, 9000, 24000]}
  generator:
    enabled: true
    coins: [2000, 8000, 20000]
    weights:
      - {COBBLESTONE: 100}
      - {COBBLESTONE: 90, COAL_ORE: 10}
      - {COBBLESTONE: 80, COAL_ORE: 12, IRON_ORE: 8}
      - {COBBLESTONE: 74, COAL_ORE: 12, IRON_ORE: 10, GOLD_ORE: 4}
jobs:
  max-active: 2
  global-max-blocks-per-tick: 2000
  global-budget-ms: 2
  max-pending: 64
  timeout-seconds: 180
  chunk-requests-in-flight: 8
daily-timezone: Europe/Zagreb
```

## primjeri/farme.yml

```yaml
# Svi iznosi su po otoku. Novac je u cijelim novčićima, sell po predmetu.
# Predložak je farms/<id>.schem. Dobivaš ga s pluginom.
# Za prvu pšenicu na B1 i njezinu sigurnu obnovu vrijede posebna pravila.
plots:
  protected-hub: B2
  starter: B1
  starter-crop: wheat
  outer-margin: 6
  unlock-farming-xp: [60, 120, 200, 320, 480, 700, 950]
  edge-adjacency: true
  size: 100
  path-width: 4
crops:
  wheat:
    enabled: true
    name: {hr: "Pšenica", en: "Wheat"}
    family: rows
    product: WHEAT
    license-farming-xp: 0
    build: {coins: 200, materials: {OAK_PLANKS: 8}}
    sell: 3
  potato:
    enabled: true
    name: {hr: "Krumpir", en: "Potato"}
    family: rows
    product: POTATO
    license-farming-xp: 40
    build: {coins: 350, materials: {OAK_PLANKS: 16}}
    sell: 2
  carrot:
    enabled: true
    name: {hr: "Mrkva", en: "Carrot"}
    family: rows
    product: CARROT
    license-farming-xp: 40
    build: {coins: 350, materials: {OAK_PLANKS: 16}}
    sell: 2
  beetroot:
    enabled: true
    name: {hr: "Cikla", en: "Beetroot"}
    family: rows
    product: BEETROOT
    license-farming-xp: 50
    build: {coins: 400, materials: {OAK_PLANKS: 16, COBBLESTONE: 8}}
    sell: 4
  melon:
    enabled: true
    name: {hr: "Lubenica", en: "Melon"}
    family: fruit
    product: MELON_SLICE
    license-farming-xp: 90
    build: {coins: 650, materials: {OAK_PLANKS: 24, COBBLESTONE: 16}}
    sell: 1
  pumpkin:
    enabled: true
    name: {hr: "Bundeva", en: "Pumpkin"}
    family: fruit
    product: PUMPKIN
    license-farming-xp: 90
    build: {coins: 650, materials: {OAK_PLANKS: 24, COBBLESTONE: 16}}
    sell: 5
  sugar_cane:
    enabled: true
    name: {hr: "Šećerna trska", en: "Sugar cane"}
    family: canals
    product: SUGAR_CANE
    license-farming-xp: 100
    build: {coins: 750, materials: {OAK_PLANKS: 24, COBBLESTONE: 24}}
    sell: 3
  cactus:
    enabled: true
    name: {hr: "Kaktus", en: "Cactus"}
    family: columns
    product: CACTUS
    license-farming-xp: 110
    build: {coins: 850, materials: {OAK_PLANKS: 24, COBBLESTONE: 32}}
    sell: 4
  cocoa:
    enabled: true
    name: {hr: "Kakao", en: "Cocoa"}
    family: logs
    product: COCOA_BEANS
    license-farming-xp: 140
    build: {coins: 1100, materials: {OAK_PLANKS: 32, COBBLESTONE: 24}}
    sell: 4
  nether_wart:
    enabled: true
    name: {hr: "Nether bradavica", en: "Nether wart"}
    family: soul
    product: NETHER_WART
    license-farming-xp: 160
    build: {coins: 1350, materials: {OAK_PLANKS: 32, COBBLESTONE: 48}}
    sell: 5
  red_mushroom:
    enabled: true
    name: {hr: "Crvena gljiva", en: "Red mushroom"}
    family: shed
    product: RED_MUSHROOM
    license-farming-xp: 130
    build: {coins: 950, materials: {OAK_PLANKS: 32, COBBLESTONE: 16}}
    sell: 6
  brown_mushroom:
    enabled: true
    name: {hr: "Smeđa gljiva", en: "Brown mushroom"}
    family: shed
    product: BROWN_MUSHROOM
    license-farming-xp: 130
    build: {coins: 950, materials: {OAK_PLANKS: 32, COBBLESTONE: 16}}
    sell: 6
  bamboo:
    enabled: true
    name: {hr: "Bambus", en: "Bamboo"}
    family: grove
    product: BAMBOO
    license-farming-xp: 100
    build: {coins: 800, materials: {OAK_PLANKS: 16, COBBLESTONE: 40}}
    sell: 1
  sweet_berries:
    enabled: true
    name: {hr: "Slatke bobice", en: "Sweet berries"}
    family: bush
    product: SWEET_BERRIES
    license-farming-xp: 120
    build: {coins: 900, materials: {OAK_PLANKS: 32, COBBLESTONE: 24}}
    sell: 3
  kelp:
    enabled: true
    name: {hr: "Alge", en: "Kelp"}
    family: water
    product: KELP
    license-farming-xp: 170
    build: {coins: 1500, materials: {OAK_PLANKS: 32, COBBLESTONE: 64}}
    sell: 3
  glow_berries:
    enabled: true
    name: {hr: "Svjetleće bobice", en: "Glow berries"}
    family: vines
    product: GLOW_BERRIES
    license-farming-xp: 180
    build: {coins: 1600, materials: {OAK_PLANKS: 48, COBBLESTONE: 48}}
    sell: 7
  torchflower:
    enabled: true
    name: {hr: "Bakljasti cvijet", en: "Torchflower"}
    family: flower
    product: TORCHFLOWER
    license-farming-xp: 200
    build: {coins: 1900, materials: {OAK_PLANKS: 48, COBBLESTONE: 64}}
    sell: 8
  pitcher_plant:
    enabled: true
    name: {hr: "Vrčonoša", en: "Pitcher plant"}
    family: tall_flower
    product: PITCHER_PLANT
    license-farming-xp: 220
    build: {coins: 2000, materials: {OAK_PLANKS: 48, COBBLESTONE: 72}}
    sell: 9
  chorus:
    enabled: true
    name: {hr: "Chorus", en: "Chorus"}
    family: chorus
    product: CHORUS_FRUIT
    license-farming-xp: 250
    build: {coins: 2400, materials: {OAK_PLANKS: 64, COBBLESTONE: 96}}
    sell: 10
  sea_pickle:
    enabled: true
    name: {hr: "Morski krastavac", en: "Sea pickle"}
    family: reef
    product: SEA_PICKLE
    license-farming-xp: 250
    build: {coins: 2400, materials: {OAK_PLANKS: 64, COBBLESTONE: 96}}
    sell: 10
```

## primjeri/garden.yml

```yaml
# Sve vrijednosti pripadaju otoku, čak i kad igra samo jedan član.
xp:
  level-thresholds: [0, 100, 300, 650, 1100, 1800, 2800, 4200, 6000, 8500]
  harvest: {units: 64, reward: 4, daily-cap: 200}
  currency-label: "Farming XP"
  allow-transfer: false
npcs:
  mara: {enabled: true, role: ORDERS, x: -14, z: 8}
  vid: {enabled: true, role: PROGRESS, x: 14, z: 8}
  luka: {enabled: true, role: BUILDER, x: -12, z: 19}
  iva: {enabled: true, role: COTTAGE, x: 12, z: 19}
cottage:
  switch-cooldown-seconds: 60
  styles:
    classic: {enabled: true, min-total-xp: 0}
    harvest: {enabled: true, min-total-xp: 300}
    alpine: {enabled: true, min-total-xp: 1100}
    imperial: {enabled: true, min-total-xp: 4200}
upgrades:
  granary:
    enabled: true
    capacity-per-product: [16384, 32768, 65536, 131072]
    farming-xp: [80, 200, 500]
  sales:
    enabled: true
    bonus-percent: [0, 5, 10, 15]
    farming-xp: [150, 400, 900]
  workshop:
    enabled: true
    construction-discount-percent: [0, 5, 10, 15]
    farming-xp: [120, 300, 700]
```

## primjeri/misije/01-kamen.yml

```yaml
# Kopiraj datoteku pod novim imenom, promijeni id i prilagodi cilj i nagradu.
# Stabilni id čuva napredak neovisno o naslovu ili prijevodu.
id: stone_mason
enabled: true
category: island
name: {hr: "Temelji carstva", en: "Foundations of the Empire"}
description:
  hr: "Iskopajte 64 bloka kaldrme iz generatora na svom otoku."
  en: "Mine 64 blocks of cobblestone from your island generator."
icon: COBBLESTONE
scope: ISLAND
repeat: ONCE
requires: []
objectives:
  - {type: MINE_GENERATED, material: COBBLESTONE, amount: 64, area: ISLAND}
rewards:
  coins: 250
  stock: {OAK_PLANKS: 8}
```

## primjeri/misije/02-zetva.yml

```yaml
id: potato_crew
enabled: true
category: garden
name: {hr: "Zlatni gomolji", en: "Golden tubers"}
description:
  hr: "U vlastitom vrtu uberite 48 zrelih biljaka krumpira."
  en: "Harvest 48 mature potato plants in your garden."
icon: POTATO
scope: ISLAND
repeat: DAILY
requires: []
objectives:
  - {type: HARVEST, crop: potato, amount: 48, area: GARDEN, mature: true}
rewards: {farming-xp: 25, coins: 120}
```

## primjeri/misije/03-graditelji.yml

```yaml
id: castle_expansion
enabled: true
category: island
name: {hr: "Kraljevska obnova", en: "Royal restoration"}
description:
  hr: "Skupite materijal za obnovu. Predajte 32 bloka kaldrme i 16 hrastovih dasaka."
  en: "Supply the restoration. Deliver 32 cobblestone and 16 oak planks."
icon: STONE_BRICKS
scope: ISLAND
repeat: ONCE
requires: [stone_mason]
objectives:
  - {type: DELIVER_STOCK, material: COBBLESTONE, amount: 32}
  - {type: DELIVER_STOCK, material: OAK_PLANKS, amount: 16}
rewards: {coins: 500}
```

## primjeri/narudzbe.yml

```yaml
# Sve narudžbe troše zalihe navedene u needs. Prva narudžba nije misija.
orders:
  first_wheat:
    enabled: true
    name: {hr: "Kruh za dvor", en: "Bread for the court"}
    repeat: ONCE
    needs: {WHEAT: 32}
    rewards: {farming-xp: 100, coins: 500}
  miller:
    enabled: true
    name: {hr: "Mlinareva narudžba", en: "The miller's order"}
    repeat: COOLDOWN
    cooldown-seconds: 120
    needs: {WHEAT: 64}
    rewards: {farming-xp: 12, coins: 220}
  cellar:
    enabled: true
    name: {hr: "Zimska zaliha", en: "Winter stores"}
    repeat: COOLDOWN
    cooldown-seconds: 180
    needs: {POTATO: 96}
    rewards: {farming-xp: 18, coins: 250}
  harvest_fair:
    enabled: true
    name: {hr: "Sajam plodova", en: "Harvest fair"}
    repeat: DAILY
    needs: {MELON_SLICE: 128, PUMPKIN: 24}
    rewards: {farming-xp: 70, coins: 650}
```

## primjeri/omnitool.yml

```yaml
# Uključuje se preko features.omnitool u config.yml.
item: DIAMOND_HOE
unbreakable: true
owner-bound: true
starting-mode: SINGLE
allowed-area: OWN_GARDEN
min-ticks-per-swing: 2
actionbar-interval-ticks: 20
max-targets-per-swing: 9
upgrades:
  coverage:
    enabled: true
    modes: [SINGLE, ROW_3, SQUARE_3]
    steps:
      - {personal-harvests: 256, coins: 750, farming-xp: 40}
      - {personal-harvests: 2048, coins: 3500, farming-xp: 180}
  bounty:
    enabled: true
    extra-one-chance-percent: [0, 5, 10, 15]
    steps:
      - {personal-harvests: 512, coins: 1000, farming-xp: 60}
      - {personal-harvests: 2048, coins: 2500, farming-xp: 120}
      - {personal-harvests: 8192, coins: 6000, farming-xp: 240}
  insight:
    enabled: true
    bonus-xp-per-64: [0, 1, 2]
    steps:
      - {personal-harvests: 1024, coins: 1500, farming-xp: 75}
      - {personal-harvests: 4096, coins: 4000, farming-xp: 160}
```

## primjeri/poruke.yml

```yaml
# Zajednički stil. U ovom primjeru {naziv:tip} označava obaveznu tipsku vrijednost.
style:
  prefix: "&2&lOmnessSkyBlock &8> &f"
  text: "&f"
  number: "&a"
  item: "&2"
  currency: "&2"
  player: "&2"
  action: "&2"
  positive: "&a+"
  negative: "&c−"
  warning: "&c"
  separator: "&8"
  muted: "&7"
hr:
  harvest: "Ubrano {amount:gain} {product:item}."
  xp: "Dobiveno {amount:gain} {xp:currency}. Dostupno {available:number} {xp:currency}."
  paid: "Potrošeno {amount:cost} {unit:currency}."
  built: "Izgrađena farma {crop:item} na parceli {plot:id}. Trošak {coins:cost} {money:currency} i {stock:cost} {material:item}."
  order: "Predano {quantity:cost} {product:item}. Nagrada {coins:gain} {money:currency} i {xpAmount:gain} {xp:currency}."
  missing: "Nedostaje {quantity:number} {unit:item}."
  plot: "Otključana parcela {plot:id} za {price:cost} {xp:currency}."
  upgrade: "Poboljšanje {upgrade:item} dosegnulo je razinu {level:number}. Trošak {price:cost} {money:currency} i {xpCost:cost} {xp:currency}."
  progress: "{mission:item} {done:number}/{total:number}."
  cooldown: "Pokušaj ponovno za {seconds:number} s."
  locked: "Parcela {plot:id} je zaključana."
  switch: "{tool:item} · {mode:item} · {size:number} × {size:number}"
  help: "Otvori vrt naredbom {command:action}."
  team: "[Tim] {sender:player} > {message:plain}"
en:
  harvest: "Harvested {amount:gain} {product:item}."
  xp: "Earned {amount:gain} {xp:currency}. Available {available:number} {xp:currency}."
  paid: "Spent {amount:cost} {unit:currency}."
  built: "Built {crop:item} on plot {plot:id}. Cost {coins:cost} {money:currency} and {stock:cost} {material:item}."
  order: "Delivered {quantity:cost} {product:item}. Reward {coins:gain} {money:currency} and {xpAmount:gain} {xp:currency}."
  missing: "Missing {quantity:number} {unit:item}."
  plot: "Unlocked plot {plot:id} for {price:cost} {xp:currency}."
  upgrade: "{upgrade:item} reached level {level:number}. Cost {price:cost} {money:currency} and {xpCost:cost} {xp:currency}."
  progress: "{mission:item} {done:number}/{total:number}."
  cooldown: "Try again in {seconds:number} s."
  locked: "Plot {plot:id} is locked."
  switch: "{tool:item} · {mode:item} · {size:number} × {size:number}"
  help: "Open the garden with {command:action}."
  team: "[Team] {sender:player} > {message:plain}"
```

## Kreni s radom

Primijeni ovaj brief. Provjeri radnu mapu, alate, postojeći kod i stanje zadatka, pa implementiraj prvu nedovršenu etapu. Nastavi kroz sve etape. Predaj stvarni JAR, 30 predložaka, 2 sastavljena vrta, rendere, izvještaj provjera i ažuriran STATUS.md.
