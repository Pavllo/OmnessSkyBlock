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
