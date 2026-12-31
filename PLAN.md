# OmnessSkyBlock · plan i stanje

Plugin za Paper 1.21.11 i Javu 21, paket `net.omnessempire.skyblock`, izvor u `plugin/`. Teren nastaje iz koda, a spremanje ide kroz jednu dretvu i transakcije. MySQL i Vault su opcionalni.

## Pretpostavke i odstupanja

- **Zahtjev vlasnika od 30. 12. 2026.** ima prednost pred briefom: igrač na otok dolazi na Y=20, a nijedan predložak ni kod ne postavlja `minecraft:bedrock`. Umjesto njega stoji `grass_block`. Otok i dalje nosi naziv „Bedrock”. Vrt ostaje na Y=100.
- Visina je postavka `worlds.island-spawn-y`. Mijenja se samo prije prvih otoka.
- Automatski klijenti (mineflayer) nisu službeni Minecraft klijent. Izvještaj ih vodi odvojeno.

## Zadaci

| ID | Etapa | Sadržaj | Stanje |
|---|---|---|---|
| OSB-01 | A–E | Cijela izrada i provjera | U tijeku |
| OSB-A | A | Build, start, SQLite, poruke, /is, Default, restart | Gotovo |
| OSB-B | B | Ostali otoci, tim, chat, granice, ekonomija, misije, nadogradnje | Gotovo |
| OSB-C | C | Vrt, NPC, OmniTool, prva narudžba, gradnja krumpira, prekidi | Provjereno na Paperu |
| OSB-D | D | 30 predložaka i 2 pregleda, sve kulture, administracija | Provjereno na Paperu |
| OSB-E | E | MySQL, migracija, moduli, opterećenje, oporavak | Migracija i Vault provjereni, DB-03 ima jedan pad, opterećenje nije pokrenuto |
| OSB-02 | – | Novi stil svih tekstova: zlatna, bijela i siva, odjeljci u loreu. Mijenja se samo izgled. Primjeri poslani 30. 12. 2026. | Upisano i provjereno na Paperu |
| OSB-03 | – | Default otok: kopno prošireno na 26 × 23 pa je dvorac bliže sredini, više detalja. Spawn, škrinja i mjesto za generator isti. | verifySchematics prošao, na Paperu nije provjereno |

## Zahtjev → izvedba → provjera

| Zahtjev | Izvedba | Provjera |
|---|---|---|
| Jedinstvene lokacije | `rules/SpiralGrid`, `data/Store.create` | `RulesTest`, `StorageTest` (UNIT-01) |
| Cijene, rezervacije, povrat | `game/Game` | `GameTest` (UNIT-02, XP-01, TOOL-05) |
| Misije iz YAML-a | `config/Settings`, `game/Game` | `ConfigTest`, `GameTest` (UNIT-03, UNIT-04) |
| HR i EN poruke | `msg/Messages`, `poruke.yml` | `ConfigTest` (UNIT-05, MSG-01) |
| SQLite i MySQL | `data/*` | `StorageTest`, `MySqlTest` (DB-01 do DB-03, MIG-01) |
| Predlošci | `src/generator`, `schem/*` | `verifySchematics`, `TerrainTest` (TER-01, SCHEM-01, GARDEN-01/02) |
| Otoci, tim, zaštita | `world/IslandService`, `listener/*` | `clients/a.js`, `clients/b.js` |
| Vrt, NPC, alat | `world/GardenService`, `world/HarvestService` | `clients/c.js`, `clients/d.js` |
| Prekid rada | `world/Jobs`, `data/HarvestJournal` | `clients/rec.js` (REC-01) |
