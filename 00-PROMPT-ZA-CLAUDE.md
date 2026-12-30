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
