# OmnessSkyBlock · plan i stanje

Plugin za Paper 1.21.11 i Javu 21, paket `net.omnessempire.skyblock`, izvor u `plugin/`. Teren nastaje iz koda, a spremanje ide kroz jednu dretvu i transakcije. MySQL i Vault su opcionalni.

## Pretpostavke i odstupanja

- **Zahtjev vlasnika od 30. 12. 2026.** ima prednost pred briefom: igrač na otok dolazi na Y=20, a nijedan predložak ni kod ne postavlja `minecraft:bedrock`. Umjesto njega stoji `grass_block`. Otok i dalje nosi naziv „Bedrock”. Vrt ostaje na Y=100.
- Visina je postavka `worlds.island-spawn-y`. Mijenja se samo prije prvih otoka.
- Brojevi i naslovi su zlatni umjesto zelenih iz `PORUKE.md`, prema OSB-02. `StyleTest` čuva pravila stila.
- Automatski klijenti (mineflayer) nisu službeni Minecraft klijent. Izvještaj ih vodi odvojeno.

## Zadaci

| ID | Etapa | Sadržaj | Stanje |
|---|---|---|---|
| OSB-01 | A–E | Cijela izrada i provjera | Gotovo, osim provjera navedenih u TEST-REPORT.md |
| OSB-A | A | Build, start, SQLite, poruke, /is, Default, restart | Gotovo |
| OSB-B | B | Ostali otoci, tim, chat, granice, ekonomija, misije, nadogradnje | Gotovo |
| OSB-C | C | Vrt, NPC, OmniTool, prva narudžba, gradnja krumpira, prekidi | Provjereno na Paperu |
| OSB-D | D | 30 predložaka i 2 pregleda, sve kulture, administracija | Provjereno na Paperu |
| OSB-E | E | MySQL, migracija, moduli, opterećenje, oporavak | Provjereno na Paperu, i pravi Vault. Službeni klijent nije |
| OSB-02 | – | Novi stil svih tekstova: zlatna, bijela i siva, odjeljci u loreu. Mijenja se samo izgled. Primjeri poslani 30. 12. 2026. | Upisano i provjereno na Paperu |
| OSB-03 | – | Default otok: kopno 26 × 23 pa je dvorac bliže sredini, više detalja. Dolazak, škrinja i mjesto za generator isti. | Spojeno i provjereno na Paperu |
| OSB-04 | – | Dovršavanje: brži prvi ulazak u vrt i traka napretka, stavke „Nije provjereno”, ispravci iz TEST-REPORT.md | Gotovo |
| OSB-05 | – | Siguran oporavak kad baza padne usred rada, igra provjerena i na MySQL-u, testne skripte i na Linuxu, uzrok zastoja od 0,4 s | Gotovo |

## Zahtjev → izvedba → provjera

| Zahtjev | Izvedba | Provjera |
|---|---|---|
| Jedinstvene lokacije | `rules/SpiralGrid`, `data/Store.create` | `RulesTest`, `StorageTest` (UNIT-01) |
| Cijene, rezervacije, povrat | `game/Game` | `GameTest` (UNIT-02, XP-01, TOOL-05) |
| Misije iz YAML-a | `config/Settings`, `game/Game` | `ConfigTest`, `GameTest` (UNIT-03, UNIT-04) |
| HR i EN poruke | `msg/Messages`, `poruke.yml` | `ConfigTest` (UNIT-05, MSG-01) |
| SQLite i MySQL | `data/*` | `StorageTest`, `MySqlTest` (DB-01 do DB-03, MIG-01), igra na MySQL-u: `clients/all.sh five` (DB-04) |
| Predlošci | `src/generator`, `schem/*` | `verifySchematics`, `TerrainTest` (TER-01, SCHEM-01, GARDEN-01/02) |
| Otoci, tim, zaštita | `world/IslandService`, `listener/*` | `clients/a.js`, `clients/b.js` |
| Vrt, NPC, alat | `world/GardenService`, `world/HarvestService` | `clients/c.js`, `clients/d.js` |
| Pad baze usred rada | `data/Database`, `data/Store`, `OmnessSkyBlock.settle` | `StorageTest`, `MySqlTest`, `clients/o.js` (DB-03) |
| Prekid rada | `world/Jobs`, `data/HarvestJournal` | `clients/rec.js`, `clients/q.js` (REC-01), `clients/k.js` (SKIN-01) |
| Nether, End, zamjena JAR-a, novi dvorac | `world/IslandService`, `world/Worlds` | `clients/h.js` (RUN-02, OSB-03) |
| Zaštita vrta, vrtlari, rijetki slučajevi alata | `listener/GardenListener`, `world/HarvestService` | `clients/k.js` |
| Prekidači u igri | `config/Settings` | `clients/s.js` (RUN-02) |
| Vault | `world/Vault` | `clients/r.js` (ECO-01) |
| Teren, spora gradnja, usporedba blokova | `world/Jobs`, `schem/*` | `clients/e.js` (TER-02, TER-03, TER-05) |
| Opterećenje | `world/Jobs` | `clients/perf.js`, `clients/n.js` (PERF-01, PERF-02) |
