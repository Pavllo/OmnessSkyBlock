# OmnessSkyBlock · izvješće o testovima

1. 1. 2027. · verzija 1.0.0 · JAR `dist/OmnessSkyBlock-1.0.0.jar`

SHA-256: `c2fb975acf86327b31fbffc692bc48e5fe7d9223e6d094dec1bf501a665ec260`

## Zaključak

Svi pokrenuti testovi na ovom JAR-u prolaze, ovaj put na Linuxu. **Jedno još nije provjereno:** kako sve izgleda u službenom Minecraft klijentu. To može samo čovjek, a popis je u odjeljku „Što treba pogledati”.

## Okruženje

| Što | Vrijednost |
|---|---|
| Računalo | Ubuntu 24.04, Intel Xeon 2,1 GHz, 4 jezgre, 16 GB. Gdje piše „Mac”: prethodni JAR na Apple M5, 16 GB, macOS 26.6 |
| Java | 21.0.13.1 |
| Server | Paper 1.21.11, build 133, offline način, samo 127.0.0.1, heap 2 GB, a 4 GB u mjerenju s 20 igrača |
| Baze | SQLite (sqlite-jdbc 3.55.0.0), pravi MySQL 8.4.7 lokalno |
| Vault | Vault 1.7.3 i EssentialsX 2.22.1, službena izdanja |
| Klijenti | mineflayer 4.39.1, automatski klijenti bez grafike |
| Jedinični testovi | JUnit 6.0.3, MockBukkit 4.116.3 |

Vrste dokaza:

- **Kod**: JUnit bez servera, `plugin/src/test`.
- **Baza**: prava SQLite ili MySQL baza.
- **Paper**: pravi server i automatski klijenti preko mreže.
- **Simulacija**: vanjski dio zamijenjen je testnim.

**PROŠAO** znači da je prošlo sve opisano u stupcu „Provjereno”. Dio iz stupca „Nije provjereno” ima status **NIJE POKRENUT**.

## Rezultati

| ID | Vrsta | Provjereno | Nije provjereno | Status | Dokaz |
|---|---|---|---|---|---|
| ENV-01 | Kod | Čista kopija ovog izdanja iz gita na Linuxu, `./gradlew --no-build-cache build assembleDistribution`: uspjeh za 58 s, isti SHA-256, a sheme jednake onima izgrađenima na Macu | | PROŠAO | [JUnit](evidence/junit.txt) |
| ENV-02 | Paper | Zasebni svjetovi i baze, samo lokalna adresa, EULA uz odobrenje vlasnika | | PROŠAO | [reset.sh](plugin/clients/reset.sh) |
| UNIT-01 do UNIT-05 | Kod | Lokacije, cijene, rezervacije, misije, prijevodi. UNIT-04 i na Paperu | | PROŠAO | [JUnit](evidence/junit.txt) |
| DB-01, DB-02 | Baza | Iste provjere zasebno na SQLite i na MySQL 8: ponovno čitanje, istodobni zahtjevi | | PROŠAO | [JUnit](evidence/junit.txt) |
| DB-03 | Baza, Paper | Ugašen MySQL: 5 od 5 kupnji odbijeno s porukom, bez prelaska na SQLite, rad se nastavlja nakon povratka. MySQL ugašen usred gradnje i predaje predmeta, srušen usred 250 uplata i berbe (4 puta), izgubljen odgovor nakon spremanja (uplata, predaja, berba, farma, novi otok, brisanje otoka), pad servera dok baza ne radi: sve je upisano točno jednom | | PROŠAO | [podaci](evidence/stage-e-data.txt), [pad baze](evidence/stage-e-outage.txt), [JUnit](evidence/junit.txt) |
| DB-04 | Paper | Igra na MySQL-u umjesto SQLitea: otok, tim, granice, prvi put do farme krumpira, prekidi servera, red farmi, teren, izbornici, alat, kućica i administracija, 150 od 150 provjera | | PROŠAO | [mapa](evidence/mysql/) |
| ECO-01 | Simulacija, Paper | Osnovni tijek bez Vaulta. S testnim pružateljem: isplata jednom, odbijena, nejasna, nestanak pružatelja. Pravi Vault s EssentialsX-om: uplata jednom i uz dvoklik, premalo novca, ostatak do kraja, „1.5” odbijeno | | PROŠAO | [Vault](evidence/stage-e-vault.txt), [pravi Vault](evidence/eco-01-vault.txt) |
| RUN-01 | Paper | Prvi start, SQLite, hrvatski jezik, restart | | PROŠAO | [start](evidence/stage-a.txt), [restart](evidence/stage-a-restart.txt) |
| RUN-02 | Paper | 25 prekidača uključeno, isključeno, uključeno, salda ostaju ista. Svih 13 koji su prije bili samo učitani isprobano je u igri. Nether i End: zasebne platforme, prava, povratak, praznina, portali, restart unutra, bez zmaja | | PROŠAO | [prekidači](evidence/stage-d-switch.txt), [u igri](evidence/stage-d-switch-play.txt), [Nether i End](evidence/osb-03-nether-end.txt) |
| SCHEM-01 | Kod, Paper | 32 datoteke se učitavaju, oštećena se odbija bez troška | | PROŠAO | [admin](evidence/stage-d-gui-tool-skin-admin.txt), [popis](dist/SCHEMATICS-VERIFY.md) |
| SCHEM-02 | Paper | Pet otoka na Y=20, bez bedrocka, blok po blok jednaki datoteci, škrinja | | PROŠAO | [otoci](evidence/stage-b.txt), [teren](evidence/stage-e-terrain.txt) |
| SCHEM-03 | Paper | 20 kultura: gradnja, usporedba s datotekom, rast, žetva, podloga | Fotografije iz igre | PROŠAO | [kulture](evidence/stage-d.txt) |
| GARDEN-01, GARDEN-02 | Kod, Paper | 8 parcela 100 × 100, voda uz svaku oranicu, negativni test | | PROŠAO | [JUnit](evidence/junit.txt), [popis](dist/SCHEMATICS-VERIFY.md) |
| GARDEN-03 | Paper | Zemlja se ne može slomiti, dvije istodobne berbe daju jedan urod. Kopanje, postavljanje i izlijevanje na 7 vrsta tla za vlasnika i člana, uzimanje vode, gaženje, klip i voda | | PROŠAO | [prvi put](evidence/stage-c.txt), [vrt](evidence/stage-e-garden.txt) |
| PLAY-01 | Paper | Pozivnica, tim, chat, posjetitelj, izbacivanje | | PROŠAO | [tim](evidence/stage-b.txt) |
| PLAY-02, PLAY-03 | Paper | Put od prve žetve do gotove farme krumpira bez dodanih resursa | | PROŠAO | [prvi put](evidence/stage-c.txt) |
| PLAY-04 | Paper | Granica prije i poslije nadogradnje, generator, limit spawnera | | PROŠAO | [granice](evidence/stage-b.txt) |
| PLAY-05 | Paper | Klip, voda, eksplozija i lijevak preko granice | | PROŠAO | [granice](evidence/stage-b.txt) |
| GUI-01 | Paper | 22 prikaza na hrvatskom i 22 na engleskom | Izgled na zaslonu i snimke | PROŠAO | [izbornici](evidence/stage-d-gui-tool-skin-admin.txt) |
| GUI-02 | Paper | Dvoklik, Shift, tipke, druga ruka, povlačenje, oduzeto pravo prije potvrde | | PROŠAO | [izbornici](evidence/stage-d-gui-tool-skin-admin.txt) |
| XP-01 | Kod, Paper | 32 pšenice → 100 XP, B3 i licenca → 0 slobodnih, 64. berba +4, dnevni limit | | PROŠAO | [prvi put](evidence/stage-c.txt) |
| NPC-01 | Paper | Četiri vrtlara nakon restarta i ponovnog učitavanja, Mara otvara narudžbe. Sva četiri otvaraju pravi izbornik, ne trguju, ne mogu se ozlijediti, gurnuti ni vezati | | PROŠAO | [teren](evidence/stage-e-terrain.txt), [vrt](evidence/stage-e-garden.txt) |
| SKIN-01 | Kod, Paper | Pragovi, zamjena kućice blok po blok, vrtlari ostaju. Igrač u kućici premješten na sigurno. Server prekinut usred zamjene i opet odmah nakon popravka: 0 razlika | | PROŠAO | [kućica](evidence/stage-d-gui-tool-skin-admin.txt), [vrt](evidence/stage-e-garden.txt) |
| MIG-01 | Baza, Paper | SQLite → MySQL → SQLite, puna meta se odbija | | PROŠAO | [podaci](evidence/stage-e-data.txt) |
| REC-01 | Paper | Server prekinut 0, 150, 700 i 2.500 ms nakon plaćanja, svaki put dva starta. Isto i usred reda od sedam farmi: svaka plaćena jednom, 0 razlika. Nakon urednog gašenja red je prazan | | PROŠAO | [prekidi](evidence/rec-01.txt), [red farmi](evidence/rec-01-queue.txt) |
| REC-02 | Paper | Obnova u novoj mapi, igrač i parcela B3 odgovaraju. Vrijedi za kopiju sa SQLitea i za kopiju napravljenu dok radi MySQL | | PROŠAO | [podaci](evidence/stage-e-data.txt) |
| PERF-01, PERF-02 | Paper | Vidi mjerenja | | PROŠAO | Linux: [otoci, vrtovi i farme](evidence/perf-islands-linux.txt), [do 20 igrača](evidence/perf-players-linux.txt), [dulji rad](evidence/perf-soak-linux.txt). Mac, prethodni JAR: [otoci, vrtovi i farme](evidence/perf-islands.txt), [do 20 igrača](evidence/perf-players.txt), [dulji rad](evidence/perf-soak.txt) |
| TER-01 | Kod | Dva pokretanja bez predmemorije: svih 32 `.schem` jednako | | PROŠAO | [popis](dist/SCHEMATICS-VERIFY.md) |
| TER-02 | Paper | Probni predložak s oznakama kutova na −512 i 512: 0 razlika, i nakon restarta | | PROŠAO | [teren](evidence/stage-e-terrain.txt) |
| TER-03 | Paper | Sand po 40 blokova u ticku, bazen za alge po 200: 0 razlika, 0 otpalih predmeta | | PROŠAO | [teren](evidence/stage-e-terrain.txt) |
| TER-04 | Paper | Bambus → mrkva, alge → kaktus, cijeli volumen parcele | | PROŠAO | [kulture](evidence/stage-d.txt) |
| TER-05 | Paper | 12 biljaka ubranih usred gradnje ostaje mlado, i nakon restarta | | PROŠAO | [teren](evidence/stage-e-terrain.txt) |
| TOOL-01 | Paper | Svih 20 kultura jednim lijevim klikom. Desni klik na bobice alatom i rukom | | PROŠAO | [kulture](evidence/stage-d.txt), [vrt](evidence/stage-e-garden.txt) |
| TOOL-02 | Paper | Dva igrača i ponovljeni klikovi na istu biljku: jedan urod. Obje ruke, puna zaliha i zamjena nasada tijekom berbe | | PROŠAO | [alat](evidence/stage-d-gui-tool-skin-admin.txt), [vrt](evidence/stage-e-garden.txt) |
| TOOL-03 | Paper | 1, 3, 9 i 4 biljke, mlade biljke i kanal netaknuti. Štand ostaje cijel, neučitani chunk ne daje ništa | | PROŠAO | [alat](evidence/stage-d-gui-tool-skin-admin.txt), [vrt](evidence/stage-e-garden.txt) |
| TOOL-04 | Kod, Paper | Posudba, smrt, serijski broj, odlazak iz tima. Puni inventar: nema alata, ništa ne ispada, poruka | | PROŠAO | [alat](evidence/stage-d-gui-tool-skin-admin.txt), [vrt](evidence/stage-e-garden.txt) |
| TOOL-05 | Kod | Pragovi svake razine, bonus, dnevni limit | | PROŠAO | [JUnit](evidence/junit.txt) |
| MSG-01 | Kod, Paper | Stil i parametri svih tekstova, stil svakog otvorenog prozora | Izgled na zaslonu | PROŠAO | [JUnit](evidence/junit.txt) |
| MSG-02 | Paper | Prodaja, odbijena kupnja i nadogradnja jednake su promjeni salda i povijesti. Brzi zamasi: najviše jedna poruka u sekundi, zbroj jednak promjeni zalihe | | PROŠAO | [teren](evidence/stage-e-terrain.txt), [vrt](evidence/stage-e-garden.txt) |
| OSB-03 | Paper | Novi Default: dolazak na Y=20 ispred vrata, 0 razlika prema datoteci, bez bedrocka, hodom kroz vrata, kulu i zidine, 5 zastava, škrinja, mjesto za generator. Otok sa starog JAR-a ostaje isti, na ljestvici je, a reset daje novi | | PROŠAO | [otok](evidence/osb-03-nether-end.txt) |

Zbroj na ovom JAR-u: 445 od 445 provjera u igri sa SQLiteom, 150 od 150 s MySQL-om, 21 od 21 u mjerenju brzine, 8 od 8 u duljem radu i 13 od 13 u mjerenju s 20 igrača. JUnit: 62 od 62.

Na prethodnom JAR-u u logu je jednom ostao zapis `Palette index out of bounds` iz Paperova računanja svjetla (`StarLightEngine`). U njemu nema koda plugina, a plugin blokove postavlja samo službenim Bukkit pozivima. Može ostaviti krivo osvjetljenje u jednom chunku. Na ovom JAR-u nije se pojavio.

## Mjerenja

Novi chunkovi, zadane postavke (2.000 blokova i 2 ms po ticku), tri ponavljanja. Brzina gradnje u pluginu nije mijenjana, razlika je u računalu.

| Radnja | Linux, ovaj JAR | Mac, prethodni JAR |
|---|---|---|
| Jedan otok, s klikanjem izbornika | 2,6 do 4,3 s | 2,6 do 3,2 s |
| Tri otoka istodobno | do 7,4 s | do 3,1 s |
| Prvi ulazak u novi vrt | 8,1 do 8,3 s | 7,4 do 7,5 s |
| Cijeli novi vrt | 23,8 do 24,8 s | 21,4 do 21,5 s |
| Jedna farma 100 × 100 | 3,6 do 3,7 s | 3,6 do 3,7 s |
| Sedam farmi u redu, od vlastite narudžbe do kraja | 7,1 do 17,8 s | 7,3 do 17,6 s |
| Izbornik tijekom gradnje | 0,1 s | 0,1 s |

Igrači dolaze po četiri, odmah stvaraju otok i vrt, a ostali beru, hodaju i otvaraju izbornike. Linux ima 4 GB memorije za server, a Mac je imao 2 GB:

| Igrača | TPS | Tick, medijan | Tick, 95 % | Najduži tick | Mac, medijan | Mac, najduži tick |
|---:|---:|---:|---:|---:|---:|---:|
| 4 | 20 | 4,2 ms | 6,2 ms | 41,4 ms | 3,9 ms | 22,8 ms |
| 8 | 20 | 7,6 ms | 11,0 ms | 81,4 ms | 5,6 ms | 29,5 ms |
| 12 | 20 | 10,9 ms | 14,8 ms | 85,5 ms | 4,5 ms | 354,7 ms |
| 16 | 20 | 14,7 ms | 19,4 ms | 102,4 ms | 5,2 ms | 413,8 ms |
| 20 | 20 | 19,0 ms | 24,7 ms | 139,1 ms | 6,3 ms | 19,5 ms |

Novi otok uz druge igrače: 2,6 do 3,4 s, a odmah nakon pokretanja servera 4,5 do 12,9 s. Kad četiri igrača istodobno prvi put ulaze u vrt, čekaju 18 do 62 s, jer se grade najviše dva vrta odjednom.

Dulji rad s 8 igrača i 2 GB memorije, 15 minuta: TPS 20, memorija nakon čišćenja 743, 809 i 741 MB, nitko nije ispao. Prethodni JAR radio je na Macu 30 minuta, između 728 i 784 MB bez rasta.

Gradnja ne prelazi 2.000 blokova po ticku ni 12 učitanih chunkova. Najduži korak bio je 72 ms uz postavku od 2 ms, a u to ulaze i Javine pauze.

**Zastoj od 350 do 430 ms je razjašnjen.** Na Linuxu su snimljena dva uzroka. Nijedan nije korak gradnje:

- **Premalo memorije.** S 2 GB se kod 12 igrača memorija počne puniti do vrha, a kad se pridruže igrači od 13. do 16. Java zaustavi igru na 0,66 s dok je čisti. S 4 GB i 20 igrača toga nema: TPS je 20, a najduži tick 139 ms. Memoriju pune učitani chunkovi oko igrača, a podaci plugina zauzimaju 0,1 MB.
- **Prvi igrač nakon pokretanja servera.** Jedan tick od 0,37 s, a bez plugina 0,28 s. Kod drugog igrača 0,03 s.

Zastoji s Maca tome odgovaraju: dva su bila kod 12 i 16 igrača s 2 GB, dok se ništa nije gradilo, a treći u minuti kad je ušao prvi igrač. Na samom Macu uzrok nije snimljen.

Dokaz je [ispis čišćenja memorije](evidence/perf-gc.txt). Brojke vrijede za ova računala, ne za hosting.

## Ispravljeno kad baza padne usred rada (OSB-05)

Isti test pokrenut je i na prethodnom JAR-u. [Ispis](evidence/osb-05-prije.txt) potvrđuje da su greške stvarne: od uplate 7 novčića ostao je samo zapis u povijesti, farma dovršena tijekom prekida ostala je zaključana, a 48 predanih dasaka nije stiglo u zalihe.

- Kad se veza s MySQL-om prekine usred promjene, ostatak promjene spremio bi se kroz novu vezu, pa bi u bazi ostala polovica. Sada se odbija cijela.
- Kad bi baza spremila uplatu, a odgovor se izgubio, plugin je nastavio sa starim stanjem. Sljedeća promjena prebrisala bi uplatu. Sada se stanje nakon greške prvo ponovno čita iz baze.
- Farma, vrt, kućica i otok dovršeni dok baza ne radi čekaju je i spremaju se jednom. Prije se gradnja poništavala ili ostajala zaključana.
- Predani predmeti upisuju se čim baza proradi. Prije su čekali ponovno pokretanje servera.
- Kad se odgovor izgubi, igrač vidi „Baza nije odgovorila. Potvrda stiže ako je promjena spremljena”. Kad baza proradi, stiže potvrda, a gradnja, novi otok i odbrojavanje brisanja nastavljaju sami.
- Dok baza ne radi, radnje se odbijaju odmah i ne čekaju istek veze. `/osb` prikazuje stanje, a kraj prekida zapisan je u logu.
- Provjera vrta nakon pada servera nije se na MySQL-u mogla spremiti: oznaka joj je bila dulja od 64 znaka, koliko MySQL prima. Nakon takve provjere nije uspijevao ni prijenos sa SQLitea na MySQL. Oznaka je sada kraća, a stare ne smetaju prijenosu.
- Podatak koji baza odbije više se ne računa kao pad baze.
- Nakon prijenosa na drugu bazu ne upisuje se više ništa u staru, a drugi prijenos prije ponovnog pokretanja se odbija.

## Ispravljeno prije (OSB-04)

- Uplata „1.5” čitala se kao 15. Sada se odbija, a `1.500` i dalje znači 1500.
- `/is reset` unutar 24 h obrisao bi otok, a novi ne bi stvorio. Rok se sada provjerava prije brisanja.
- Nakon dva pada servera zaredom kućica je mogla nestati. Pregled nakon pada sada se ponavlja dok ne prođe bez promjene.
- Novi otok čekao je dok se ne dovrše tuđi vrtovi, pa je uz više igrača istekao rok u testu. Poslovi na koje igrač čeka sada idu prvi.
- Izbornici s glavama igrača pri svakom otvaranju tražili su skinove od Mojanga. Sada najviše jednom na sat po igraču.
- Prvi ulazak u vrt je brži, uz traku napretka. Nether i End imaju gumb u glavnom izborniku. `/osb` prikazuje najveći broj blokova i chunkova.

## Napomene o testovima

- Skripte sada rade i na Linuxu. Na macOS-u nakon tih izmjena nisu ponovno pokrenute.
- Na sporijem računalu nekoliko je provjera čitalo odgovor ili izbornik prije nego što je stigao, pa sada čekaju na njega. Nijedna provjera nije uklonjena ni ublažena.
- Skripta koja se sruši sada se broji kao pala provjera. Prije se brojilo samo ono što je stigla provjeriti. U dokazima prethodnog izdanja nema srušenih skripti.
- Skripta `rec.js` je tražila prazan red odmah nakon drugog pada. Zbog ponovljenog pregleda to više ne vrijedi, pa se prazan red traži nakon urednog gašenja.
- Trava ispod punog bloka s vremenom postaje zemlja, pa se teren uspoređuje bez nasumičnog rasta.
- Jedno pokretanje prekinulo je spavanje računala. Ti rezultati su odbačeni i sve je ponovljeno.

## Odstupanja od briefa

- Dolazak na otok je na Y=20 i nijedan predložak nema bedrock, prema zahtjevu vlasnika.
- Brojevi i naslovi su zlatni umjesto zelenih iz `PORUKE.md`, prema novom stilu teksta.

## Što treba pogledati

U službenom klijentu 1.21.11, oko 10 minuta:

1. Glavni izbornik, uplata i karta vrta: čitljivost, boje, ikone.
2. Novi Default otok: dvorac, zastave, rubovi.
3. Prvi ulazak u vrt: traka napretka i poruke.
4. Vrt: kućica u sva četiri izgleda, štandovi, barem tri farme.
5. Slike iz igre za SCHEM-03 i GUI-01.

## Preostali rizici

- Osim Vaulta i EssentialsX-a nisu isprobani drugi pluginovi ni proxy.
- Više od 20 igrača i višesatni rad nisu mjereni. Na ovom JAR-u dulji je rad trajao 15 minuta. Klijenti su radili na istom računalu kao server.
- MySQL je isprobavan samo na istom računalu, bez mrežnog kašnjenja.

## Ponavljanje

```bash
cd plugin && ./gradlew build assembleDistribution
```

Skripte za Paper su u `plugin/clients/`: `all.sh one`, `two`, `three`, `four` i `five` (MySQL), zatim samostalno `perf.js`, `n.js steps` i `n.js soak 30`. Za dio skupine `four` trebaju stariji JAR (`OSB_OLD_JAR`) i Vault s EssentialsX-om (`OSB_VAULT`). Traže lokalni Paper u `plugin/run/` i alate u `.tools/`, a te dvije mape nisu u repozitoriju. Alate priprema `setup.sh` (treba zsh, Node, Python 3 i Javu 21), a testnu bazu pokreće `mysql.sh start`.
