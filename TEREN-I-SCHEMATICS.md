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
