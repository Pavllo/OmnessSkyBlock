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
