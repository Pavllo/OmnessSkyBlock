# Jedan vizualni stil za cijeli OmnessSkyBlock

Zadani prefiks svake poruke u chatu je `&2&lOmnessSkyBlock &8> &f`. Glavna je boja tamnozelena **&2**, sav običan tekst bijeli **&f**, a **svaki broj koji plugin prikaže mora biti &a**. Vrijedi za hrvatski i engleski, uključujući ekonomiju, timove, administraciju, misije, greške, pomoć, Garden, OmniTool, NPC-eve, naslove, obavijesti i sav lore. Konzola može ukloniti boje radi čitljivosti. Ne mijenjaj tuđe poruke.

| Dio | Stil |
|---|---|
| Prefiks, proizvodi, valute, nagrade, alat, imena nadogradnji, komande i nazivi igrača | &2, samo prefiks podebljan |
| Broj, iznos, postotak, obje strane razlomka, koordinate, trajanje, razina, cijena | &a, uključujući grupiranje tisućica i decimalni dio |
| Dobitak | Riječ koja kaže što se dogodilo i zeleni znak + uz svijetlozeleni iznos |
| Trošak, predaja, oduzimanje | Opis radnje, crveni znak − i odmah zatim broj u &a. Iznos iz predloška je apsolutna vrijednost. |
| Nedostaje | Pokaži točnu razliku u &a bez minusa. Upozorenje se može označiti crvenim znakom. Bez poruke o terećenju ako ga nije bilo. |
| Preostali tekst i interpunkcija | &f nakon svakog istaknutog dijela. &8 za razdjelnike, &7 samo za sekundarnu pomoć. |

### Primjeri izlaza u konfiguracijskom zapisu

```text
&2&lOmnessSkyBlock &8> &fUbrano &a+32 &2Šećerna trska&f.
&2&lOmnessSkyBlock &8> &fPredano &c−&a32 &2Pšenica&f. Nagrada &a+500 &2novčića &fi &a+100 &2Farming XP&f.
&2&lOmnessSkyBlock &8> &fOtključana parcela &2B&a3 &fza &c−&a60 &2Farming XP&f.
&2&lOmnessSkyBlock &8> &fIzgrađena farma &2Krumpir &fna parceli &2B&a3&f. Trošak &c−&a350 &2novčića &fi &c−&a16 &2hrastovih dasaka&f.
&2&lOmnessSkyBlock &8> &fNedostaje &a4 &2hrastove daske&f.
&2&lOmnessSkyBlock &8> &fPoboljšanje &2Obilje &fdosegnulo je razinu &a1&f. Trošak &c−&a1.000 &2novčića &fi &c−&a60 &2Farming XP&f.
&2&lOmnessSkyBlock &8> &2Temelji carstva &a24&f/&a64&f.
&2&lOmnessSkyBlock &8> &fHarvested &a+32 &2Sugar Cane&f.
```

Izradi jedan servis za poruke, lokalizirane komponente i brojeve. Učitaj zajednički `style` i HR/EN ključeve iz `primjeri/poruke.yml` kao polazište. Dopuni sve ključeve za stvarne radnje, tipove predmeta i jezične oblike. Podrži administratorske `&` kodove u pouzdanim predlošcima i pretvori ih u Adventure komponente. Klijent ne smije vidjeti sirovi kod. Komponente sastavljaj po tipovima vrijednosti. Nikad ne parsiraj ime otoka, igrača ili sadržaj chata kao boje, MiniMessage ili naredbe. Za doslovni korisnički tekst sačuvaj sadržaj. Ne koristi globalnu zamjenu brojki nakon dodavanja boja. Ona bi oštetila same kodove. Brojevi u oznakama parcela i dimenzijama kao &2B&a3 i &a3 &f× &a3 moraju također biti istaknuti.

Dodaj prefiks automatski jednom po chat poruci. U action baru, naslovu, karticama inventara i loreu koristi istu paletu u kraćem obliku bez ponavljanja prefiksa u svakom retku. Za debit/credit prikaži samo stvarno provedene promjene, u pregledu kupnje prikaži cijenu kao neutralan iznos. U slučaju povrata koristi „Vraćeno” i plus. Kad je modul ugašen izbaci pripadajući dio poruke zajedno s veznikom. Podrži hrvatske padeže i brojčane oblike prema kontekstu. Ponuđene poruke su primjeri, a sve promjenjive brojke moraju dolaziti iz stvarnog stanja ili konfiguracije.
