# OmnessSkyBlock

Skyblock i zajednički vrt za poslužitelj OmnessEmpire. Cilja Paper 1.21.11 i Javu 21, jedan Paper proces po skupu svjetova. Folia i proxy sinkronizacija nisu podržani.

## Instalacija

1. Zaustavi server i napravi kopiju.
2. Kopiraj `dist/OmnessSkyBlock-1.0.0.jar` u `plugins/`.
3. Pokreni server. Plugin sam stvara `plugins/OmnessSkyBlock/`, SQLite bazu i svjetove `omness_islands` i `omness_garden`.
4. Upiši `/osb validate`, zatim `/is`.

Ako želiš drugu visinu ili razmak otoka, promijeni `worlds` u `config.yml` prije prvog otoka. Poslije se to ne smije mijenjati.

Igrač na otok dolazi na Y=20, a vrt je na Y=100. Nijedan predložak ne sadrži bedrock.

Za do 8 igrača dovoljne su 2 GB memorije. Za 12 i više daj serveru barem 4 GB (`-Xms4G -Xmx4G`) i ostavi još oko 1 GB slobodno. S premalo memorije igra povremeno stane na pola sekunde. Mjereno je uz `view-distance=6`, a veća vidljivost traži više.

## Naredbe igrača

| Naredba | Što radi |
|---|---|
| `/is` | Glavni izbornik ili izbor otoka |
| `/is create [vrsta]` | Novi otok: default, sand, ice, bedrock, nether |
| `/is home`, `/is sethome` | Povratak i postavljanje doma |
| `/is info [igrač]`, `/is top` | Podaci o otoku i rang-lista |
| `/is team`, `invite`, `accept`, `decline`, `leave`, `kick` | Tim i pozivnice |
| `/is promote`, `demote`, `transfer`, `permissions` | Uloge, vlasništvo i prava |
| `/is lock`, `unlock`, `visit`, `ban`, `unban`, `expel` | Posjetitelji |
| `/is setwarp <naziv> [public\|private]`, `delwarp`, `warp` | Warpovi, najviše 10 |
| `/is bank`, `stock`, `missions`, `upgrades`, `settings` | Izbornici |
| `/is lang [hr\|en]`, `/is chat [poruka]`, `/tc [poruka]` | Jezik i timski razgovor |
| `/is disband`, `reset`, `confirm <kod>`, `cancel` | Brisanje uz kod i odgodu |
| `/is nether`, `/is end` | Samo kad su uključeni |
| `/garden` | Ulaz u vrt, pri prvom ulasku i njegova gradnja |
| `/garden menu`, `orders`, `xp`, `upgrades`, `skins`, `tool`, `home`, `help` | Izbornici vrta |
| `/omnitool` (`/ot`) | Radionica alata |

## Naredbe administratora

| Naredba | Što radi |
|---|---|
| `/osb` | Stanje i poslovi |
| `/osb validate`, `/osb reload` | Provjera i učitavanje postavki. Neispravne se ne primjenjuju |
| `/osb inspect <igrač>` | Podaci otoka i parcela |
| `/osb jobs`, `/osb retry <posao> [paid\|refused]` | Neuspjeli poslovi. Završetak uplate vrijedi samo za Vault |
| `/osb repair <igrač> <garden\|recount\|B3>` | Popravak vrta, farme ili bodova |
| `/osb coins`, `farming-xp <igrač> <iznos> <razlog>` | Promjena salda uz zapis |
| `/osb stock <igrač> <predmet> <iznos> <razlog>` | Promjena zaliha uz zapis |
| `/osb mission create <id>` | Isključeni predložak misije |
| `/osb schematic check [id]` | Provjera predložaka |
| `/osb backup`, `/osb migrate <sqlite\|mysql> <check\|run>` | Kopija i prijenos baze |
| `/osb audit`, `/osb bypass` | Zapis radnji i privremeno zaobilaženje zaštite |

## Ovlasti

`omnessskyblock.use` i `omnessskyblock.garden` imaju svi. `omnessskyblock.bypass` i `omnessskyblock.admin.*` ima op. Svaka administratorska naredba ima svoju ovlast, npr. `omnessskyblock.admin.reload`.

## Misije

Jedna datoteka u `plugins/OmnessSkyBlock/misije/` je jedna misija. Prevođenje koda nije potrebno.

1. `/osb mission create moja_misija`
2. Uredi datoteku, postavi `enabled: true`. Opis drži do 35 znakova.
3. `/osb validate`, zatim `/osb reload`.

Ciljevi: `MINE_GENERATED`, `HARVEST`, `DELIVER_STOCK`, `CRAFT`, `FISH`, `KILL`, `ORDER_COMPLETE`, `UNLOCK_PLOT`, `UPGRADE`. Ponavljanje: `ONCE`, `DAILY`, `WEEKLY`, `COOLDOWN`. Ako obrišeš misiju, napredak ostaje spremljen.

## Usjevi

Cijene, licence i isključivanje postojećih usjeva mijenjaju se u `farme.yml` bez prevođenja koda.

Za novi usjev:

1. Dodaj ga pod `crops` u `src/main/resources/farme.yml` s `family`, `product`, licencom i cijenom.
2. Ako mu ne odgovara postojeći raspored, dodaj raspored u `rules/FarmLayout.java` i pravilo berbe.
3. Pokreni `./gradlew generateSchematics verifySchematics test`.
4. Izgradi JAR. Uz njega dolazi i nova `farms/<id>.schem`.

Vlastite predloške stavi u `plugins/OmnessSkyBlock/schematics/` na istu putanju, npr. `islands/sand.schem`. Imaju prednost pred ugrađenima. Ako na otoku pomakneš dolazak ili škrinju, dodaj i `manifest.json` s novim točkama. Zatim pokreni `/osb schematic check`.

## Podešavanje

| Datoteka | Sadržaj |
|---|---|
| `config.yml` | Baza, svjetovi, uključene značajke, nadogradnje otoka, brzina gradnje |
| `farme.yml`, `garden.yml`, `omnitool.yml` | Usjevi, vrt i alat |
| `narudzbe.yml`, `misije/` | Narudžbe i misije |
| `poruke.yml`, `menus.yml` | Svi tekstovi, boje, mjesta gumba i ikone |
| `worth.yml` | Bodovi za rang-listu |

Gradnju ograničavaju `jobs.global-max-blocks-per-tick` i `global-budget-ms`. Ako server zaostaje, smanji ih. Veće vrijednosti skraćuju čekanje. Otoci i farme na koje igrač čeka idu prije ostatka tuđih vrtova.

Vault je isključen (`features.vault-bridge`). Kad ga uključiš, služi samo za uplatu serverskog novca u blagajnu otoka. Upisuje se cijeli iznos, npr. `1500` ili `1.500`. Iznos `1.5` se odbija. Isprobano s Vaultom 1.7.3 i EssentialsX 2.22.1.

`/is reset` je isključen (`features.reset`). Kad ga uključiš, vrijedi tek nakon `starter.recreate-cooldown-hours` od stvaranja otoka.

Nether i End uključuju se pod `worlds` u `config.yml`, uz ponovno pokretanje. Tada se pojave i u glavnom izborniku.

### Stil teksta

Zlatna je za naslove i vrijednosti, bijela za tekst, siva za crte i podnaslove. Zelena znači dostupno, crvena zaključano. U `poruke.yml` red s `~` označava mjesto gdje plugin dodaje podatke. Poruka u jednom redu dobiva prefiks. Poruka s više redova dobiva prazan red prije i poslije.

## Prijenos SQLite → MySQL

1. Izradi praznu bazu i korisnika. Podatke za prijavu stavi u varijable okoline `OMNESS_DB_USER` i `OMNESS_DB_PASSWORD`, ne u datoteku.
2. Upiši `host`, `port` i `database` u `config.yml`, a `storage.type` ostavi na `sqlite`. Ponovno pokreni server.
3. `/osb migrate mysql check`, zatim `/osb migrate mysql run`. Plugin prvo radi kopiju, prenosi i uspoređuje svaki zapis. Promjene ostaju zaključane.
4. Postavi `storage.type: mysql` i ponovno pokreni server.

Obrnuti smjer je isti, uz `sqlite`. Stara datoteka `data/omness.db` mora se prije toga premjestiti, jer odredište mora biti prazno.

## Obnova iz kopije

`/osb backup` sprema bazu, svjetove i postavke u `plugins/OmnessSkyBlock/backups/<vrijeme>/`.

1. Zaustavi server i spremi sadašnje stanje na drugo mjesto.
2. Vrati mape iz `worlds/` na mjesto odakle su kopirane. Na Paperu 1.21.11 to može biti `<glavni svijet>/dimensions/minecraft/`.
3. Vrati YAML datoteke i `misije/` u `plugins/OmnessSkyBlock/`.
4. Kopiraj `data.db` u `plugins/OmnessSkyBlock/data/omness.db`. Uz MySQL prvo pokreni sa `sqlite`, pa ponovi prijenos u praznu bazu.
5. Pokreni server, upiši `/osb inspect <igrač>` i provjeri vrt.

Bazu i svjetove uvijek vraćaj zajedno.

## Kad baza nije dostupna

Kupnje, uplate, berba i novi otoci tada se odbijaju uz poruku, a ništa se ne mijenja. Zaštita otoka i vrta i dalje vrijedi. `/osb` prikazuje stanje, a plugin svakih 5 sekundi provjerava radi li baza opet.

- Započeta gradnja i već predani predmeti čekaju i spremaju se jednom kad se baza vrati. Padne li u međuvremenu i server, to se dogodi pri sljedećem pokretanju.
- Ako je baza spremila promjenu, a njezin se odgovor izgubio, igrač prvo vidi poruku o grešci. Potvrda stiže čim baza opet radi, a naručena gradnja tada počinje sama. Uplata preko Vaulta u tom se slučaju poništava i novac se ne uzima.
- Nakon pada servera Minecraft vraća svijet na zadnje spremanje. Biljke ubrane poslije toga opet su zrele, a urod ostaje u zalihama.

## Izgradnja

```bash
cd plugin && ./gradlew build assembleDistribution
```

Treba Java 21. Rezultat je u `dist/`: JAR, `schematics/`, `previews/`, `renders/` i `SCHEMATICS-VERIFY.md`. Zadatak prepisuje cijelu mapu `dist/`. MySQL testovi rade samo kad je postavljen `OSB_MYSQL_PORT`.

Otoke crta `src/generator/`. Isti izvor uvijek daje iste datoteke.

Rezultati provjera su u [TEST-REPORT.md](TEST-REPORT.md), a biblioteke u [LICENCE-BIBLIOTEKA.md](LICENCE-BIBLIOTEKA.md).
