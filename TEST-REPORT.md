# OmnessSkyBlock · izvješće o testovima

30. 12. 2026. · verzija 1.0.0 · JAR `dist/OmnessSkyBlock-1.0.0.jar`

SHA-256: `fadbd4fe05869095a38c50f8421b262a3a4bddefa6551f4f5321dfadb0320479`

## Zaključak

Svi pokrenuti testovi na ovom JAR-u prolaze. **Plugin nije potpuno testiran.** Nitko ga nije isprobao službenim Minecraft klijentom, a dijelovi nekih obveznih provjera nisu pokrenuti. Navedeni su u stupcu „Nije provjereno”.

## Okruženje

| Što | Vrijednost |
|---|---|
| Računalo | Apple M5, 16 GB, macOS 26.6 |
| Java | 21.0.13.1 |
| Server | Paper 1.21.11, build 133, offline način, samo 127.0.0.1, heap 2 GB |
| Baze | SQLite (sqlite-jdbc 3.55.0.0), pravi MySQL 8.4.7 lokalno |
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
| ENV-01 | Kod | Čista kopija commita `a4af9c2`, `./gradlew build assembleDistribution`: uspjeh za 30 s, isti SHA-256 i iste sheme. Dio zadataka došao je iz Gradle predmemorije | | PROŠAO | [JUnit](evidence/junit.txt) |
| ENV-02 | Paper | Zasebni svjetovi i baze, samo lokalna adresa, EULA uz odobrenje vlasnika | | PROŠAO | [reset.sh](plugin/clients/reset.sh) |
| UNIT-01 do UNIT-05 | Kod | Lokacije, cijene, rezervacije, misije, prijevodi. UNIT-04 i na Paperu | | PROŠAO | [JUnit](evidence/junit.txt) |
| DB-01, DB-02 | Baza | Iste provjere zasebno na SQLite i na MySQL 8: ponovno čitanje, istodobni zahtjevi | | PROŠAO | [JUnit](evidence/junit.txt) |
| DB-03 | Baza, Paper | Ugašen MySQL: 5 od 5 kupnji odbijeno s porukom, bez prelaska na SQLite, rad se nastavlja nakon povratka | | PROŠAO | [podaci](evidence/stage-e-data.txt) |
| ECO-01 | Simulacija | Osnovni tijek bez Vaulta. S testnim pružateljem: isplata jednom, odbijena, nejasna, nestanak pružatelja | Pravi Vault s pravim ekonomskim pluginom | PROŠAO | [Vault](evidence/stage-e-vault.txt) |
| RUN-01 | Paper | Prvi start, SQLite, hrvatski jezik, restart | | PROŠAO | [start](evidence/stage-a.txt), [restart](evidence/stage-a-restart.txt) |
| RUN-02 | Paper | 25 prekidača uključeno, isključeno, uključeno. Salda ostaju ista | Za 13 od njih provjereno je samo učitavanje, ne i ponašanje u igri. Nether i End nisu isprobani | PROŠAO | [prekidači](evidence/stage-d-switch.txt) |
| SCHEM-01 | Kod, Paper | 32 datoteke se učitavaju, oštećena se odbija bez troška | | PROŠAO | [admin](evidence/stage-d-gui-tool-skin-admin.txt), [popis](dist/SCHEMATICS-VERIFY.md) |
| SCHEM-02 | Paper | Pet otoka na Y=20, bez bedrocka, blok po blok jednaki datoteci, škrinja | | PROŠAO | [otoci](evidence/stage-b.txt), [teren](evidence/stage-e-terrain.txt) |
| SCHEM-03 | Paper | 20 kultura: gradnja, usporedba s datotekom, rast, žetva, podloga | Fotografije iz igre | PROŠAO | [kulture](evidence/stage-d.txt) |
| GARDEN-01, GARDEN-02 | Kod, Paper | 8 parcela 100 × 100, voda uz svaku oranicu, negativni test | | PROŠAO | [JUnit](evidence/junit.txt), [popis](dist/SCHEMATICS-VERIFY.md) |
| GARDEN-03 | Paper | Zemlja se ne može slomiti, dvije istodobne berbe daju jedan urod | Klip, uzimanje vode, gaženje i svaka vrsta parcele zasebno | PROŠAO | [prvi put](evidence/stage-c.txt) |
| PLAY-01 | Paper | Pozivnica, tim, chat, posjetitelj, izbacivanje | | PROŠAO | [tim](evidence/stage-b.txt) |
| PLAY-02, PLAY-03 | Paper | Put od prve žetve do gotove farme krumpira bez dodanih resursa | | PROŠAO | [prvi put](evidence/stage-c.txt) |
| PLAY-04 | Paper | Granica prije i poslije nadogradnje, generator, limit spawnera | | PROŠAO | [granice](evidence/stage-b.txt) |
| PLAY-05 | Paper | Klip, voda, eksplozija i lijevak preko granice | | PROŠAO | [granice](evidence/stage-b.txt) |
| GUI-01 | Paper | 22 prikaza na hrvatskom i 22 na engleskom | Izgled na zaslonu i snimke | PROŠAO | [izbornici](evidence/stage-d-gui-tool-skin-admin.txt) |
| GUI-02 | Paper | Dvoklik, Shift, tipke, druga ruka, povlačenje, oduzeto pravo prije potvrde | | PROŠAO | [izbornici](evidence/stage-d-gui-tool-skin-admin.txt) |
| XP-01 | Kod, Paper | 32 pšenice → 100 XP, B3 i licenca → 0 slobodnih, 64. berba +4, dnevni limit | | PROŠAO | [prvi put](evidence/stage-c.txt) |
| NPC-01 | Paper | Četiri vrtlara nakon restarta i ponovnog učitavanja, Mara otvara narudžbe | Klik na ostala tri, ozljeđivanje i premještanje | PROŠAO | [teren](evidence/stage-e-terrain.txt) |
| SKIN-01 | Kod, Paper | Pragovi, zamjena kućice blok po blok, vrtlari ostaju | Prekid servera usred zamjene kućice, igrač u kući | PROŠAO | [kućica](evidence/stage-d-gui-tool-skin-admin.txt) |
| MIG-01 | Baza, Paper | SQLite → MySQL → SQLite, puna meta se odbija | | PROŠAO | [podaci](evidence/stage-e-data.txt) |
| REC-01 | Paper | Server prekinut 0, 150, 700 i 2.500 ms nakon plaćanja, svaki put dva starta | | PROŠAO | [prekidi](evidence/rec-01.txt) |
| REC-02 | Paper | Obnova u novoj mapi, igrač i parcela B3 odgovaraju | Obnova kopije napravljene dok radi MySQL | PROŠAO | [podaci](evidence/stage-e-data.txt) |
| PERF-01, PERF-02 | Paper | Vidi mjerenja | Blokovi po ticku, broj chunkova, više od 4 igrača, prekid usred reda od 7 farmi | PROŠAO | [otoci i vrtovi](evidence/perf-islands.txt), [farme](evidence/perf-farms.txt) |
| TER-01 | Kod | Dva pokretanja bez predmemorije: svih 32 `.schem` jednako | | PROŠAO | [popis](dist/SCHEMATICS-VERIFY.md) |
| TER-02 | Paper | Probni predložak s oznakama kutova na −512 i 512: 0 razlika, i nakon restarta | | PROŠAO | [teren](evidence/stage-e-terrain.txt) |
| TER-03 | Paper | Sand po 40 blokova u ticku, bazen za alge po 200: 0 razlika, 0 otpalih predmeta | | PROŠAO | [teren](evidence/stage-e-terrain.txt) |
| TER-04 | Paper | Bambus → mrkva, alge → kaktus, cijeli volumen parcele | | PROŠAO | [kulture](evidence/stage-d.txt) |
| TER-05 | Paper | 12 biljaka ubranih usred gradnje ostaje mlado, i nakon restarta | | PROŠAO | [teren](evidence/stage-e-terrain.txt) |
| TOOL-01 | Paper | Svih 20 kultura jednim lijevim klikom | Desni klik na bobice | PROŠAO | [kulture](evidence/stage-d.txt) |
| TOOL-02 | Paper | Dva igrača i ponovljeni klikovi na istu biljku: jedan urod | Obje ruke, puna zaliha i zamjena nasada tijekom berbe | PROŠAO | [alat](evidence/stage-d-gui-tool-skin-admin.txt) |
| TOOL-03 | Paper | 1, 3, 9 i 4 biljke, mlade biljke i kanal netaknuti | Štand i neučitani chunk | PROŠAO | [alat](evidence/stage-d-gui-tool-skin-admin.txt) |
| TOOL-04 | Kod, Paper | Posudba, smrt, serijski broj, odlazak iz tima | Puni inventar na Paperu | PROŠAO | [alat](evidence/stage-d-gui-tool-skin-admin.txt) |
| TOOL-05 | Kod | Pragovi svake razine, bonus, dnevni limit | | PROŠAO | [JUnit](evidence/junit.txt) |
| MSG-01 | Kod, Paper | Stil i parametri svih tekstova, stil svakog otvorenog prozora | Izgled na zaslonu | PROŠAO | [JUnit](evidence/junit.txt) |
| MSG-02 | Paper | Prodaja, odbijena kupnja i nadogradnja jednake su promjeni salda i povijesti | Ograničenje poruka pri brzim zamasima | PROŠAO | [teren](evidence/stage-e-terrain.txt) |

Zbroj na Paperu: 316 od 316 provjera iz zadnjeg pokretanja svake skripte, uz 15 od 15 mjerenja iz prvog dijela PERF-a. JUnit: 51 od 51.

## Mjerenja

Tri ponavljanja, najviše četiri igrača istodobno, novi chunkovi, zadane postavke (2.000 blokova i 2 ms po ticku).

| Radnja | Trajanje |
|---|---|
| Jedan otok, s klikanjem izbornika | 2,8 do 3,2 s |
| Tri otoka istodobno | do 3,4 s |
| Prvi ulazak u novi vrt | 23,7 do 25,5 s |
| Cijeli novi vrt | 57 do 64 s |
| Jedna farma 100 × 100 | 7,5 s |
| Sedam farmi u redu, od vlastite narudžbe do kraja | 10,5 do 42,8 s |
| Izbornik tijekom gradnje | 0,1 s |

| Opterećenje servera | Vrijednost |
|---|---|
| TPS | 19,95 do 20 |
| Tick, 95 % u zadnjih 10 s | do 17,8 ms, uz farme do 2,6 ms |
| Najduži tick | 60,2 ms, pri gradnji prvog vrta |
| Najduži korak gradnje | 7 ms, uz postavku od 2 ms |
| Memorija procesa | do 2.192 MB |

Na kraju je osam farmi aktivno, ništa nije ostalo rezervirano i red je prazan. Brojke vrijede za ovo računalo, ne za hosting. Prvi ulazak u vrt može se ubrzati većim `jobs.global-max-blocks-per-tick` i `jobs.global-budget-ms`, ali to nije mjereno.

## Pronađeno i riješeno

- DB-03 je jednom pao jer igrač nije dobio poruku. Automatski klijent kliknuo je prije nego što prozor prima klikove. Test sada čeka, a kupnja je ponovljena pet puta.
- Usporedba terena najprije je pala jer trava ispod punog bloka s vremenom postaje zemlja. To je pravilo Minecrafta. Usporedba se zato radi bez nasumičnog rasta.
- Mjerenje sedam farmi najprije je imalo samo jednu narudžbu. Klijent je zatvorio izbornik u istom ticku u kojem je potvrdio, a tada plugin namjerno odustaje bez naplate.
- Prvi broj otpalih predmeta obuhvaćao je i obični svijet. Sada se broje samo svjetovi plugina.

Plugin zbog ovih stavki nije mijenjan, pa svi rezultati vrijede za isti JAR.

## Odstupanja od briefa

- Dolazak na otok je na Y=20 i nijedan predložak nema bedrock, prema zahtjevu vlasnika.
- Brojevi i naslovi su zlatni umjesto zelenih iz `PORUKE.md`, prema novom stilu teksta.

## Preostali rizici

- Izgled izbornika, chata i terena u službenom klijentu nitko nije vidio.
- Nisu isprobani drugi pluginovi, proxy, više od četiri igrača ni višesatni rad.
- MySQL je isprobavan samo na istom računalu, bez mrežnog kašnjenja.

## Ponavljanje

```bash
cd plugin && ./gradlew build assembleDistribution
```

Skripte za Paper su u `plugin/clients/`: `all.sh one`, `all.sh two`, `all.sh three`, zatim `perf.js` samostalno. Traže lokalni Paper u `plugin/run/` i alate u `.tools/`, a te dvije mape nisu u repozitoriju.
