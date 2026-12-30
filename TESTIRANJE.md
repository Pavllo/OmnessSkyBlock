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
