# OmnessSkyBlock · pokretanje u Claude Codeu

## Prvi zadatak

1. Raspakiraj ZIP. Otvori `PREGLED.html` ako želiš pregledati otoke i isprobati primjer kupnje. Slike ostavi u susjednoj mapi `slike/`.
2. Kao korijen novog Git repozitorija koristi mapu koja neposredno sadrži `CLAUDE.md`, `STATUS.md` i skrivenu mapu `.claude/`. U postojeći repozitorij prenesi sadržaj te mape i spoji postojeće upute i postavke bez prepisivanja. U Git uključi i `.gitignore`. Za rad preko drugog računala spremi i pošalji na GitHub svoju radnu granu.
3. Otvori taj korijen u Claude Codeu. Pregledaj lokalni hook i odobri ga samo ako mu vjeruješ. Za hook trebaju Git i Python 3. Upiši `/memory` za provjeru učitanih uputa i `/hooks` za provjeru aktivnih pravila. Zalijepi kratki prompt ispod.

```text
Izradi i testiraj OmnessSkyBlock za OmnessEmpire prema 00-PROMPT-ZA-CLAUDE.md. Slijedi CLAUDE.md. Uključi OmniTool i stvarnu izradu terena te .schem datoteka prema OMNITOOL.md i TEREN-I-SCHEMATICS.md. Kreni s etapom A i nastavi do završnih provjera. Kod novog zadatka, nakon svake etape i prije završetka ažuriraj STATUS.md u najviše 65 riječi. Detalje drži u PLAN.md. Navedi stvarno pokrenute testove i blokade. Ne radi push bez mog odobrenja.
```

Cjelovita verzija za ručni prijenos je `FULL-PROMPT.md`. Ona već sadrži sve specifikacije, testove i YAML primjere. Ako Claude Code ima pristup ovoj mapi, koristi kraći početni prompt iznad. U oba slučaja Claude treba pristup mapi `slike/`. PNG-ovi se čitaju po potrebi. Ne učitavaj objedinjeni tekst uz pojedinačne dokumente.

## Nastavak na drugom računu

Na istom računalu otvori istu radnu mapu. Na drugom računalu prvo preuzmi granu koja sadrži i izmjene koda i pripadajući status. Provjeri zadnji commit. Ako GitHub sadrži samo stariji commit, lokalne promjene neće se automatski prenijeti. Ne treba ti stari razgovor.

```text
Nastavi OmnessSkyBlock iz STATUS.md. Provjeri git status i zadnji commit. Ako se razlikuju od bilješke, prvo uskladi stanje s kodom. Pročitaj samo sljedeći relevantan dio PLAN.md i specifikacije. Odradi sljedeći nedovršeni korak, testiraj i ažuriraj STATUS.md.
```

Za novi zadatak dovoljno je napisati „OSB-02 · Dodaj [funkciju]. Gotovo je kad [provjera].” Claude mora sačuvati ostale otvorene obveze u PLAN.md. Primjer kratkog statusa nakon hipotetskog zadatka:

```text
Zadatak: OSB-02 Dodati Planinsku kućicu.
Gotovo: Predložak i hrvatski naziv.
Preostalo: Engleski naziv, prag i test zamjene.
Testovi: Samo provjera YAML-a.
Blokada: Nema.
Sljedeće: Dodati EN prijevod i SKIN-01.
```

## Što radi automatizacija

Claude Code učitava kratki CLAUDE.md i uvezeni STATUS.md. Claude piše sažetak prema uputi. Skripta u `.claude/hooks/status.py` na početku upita pamti lokalne sažetke metapodataka repozitorija i sadržaja statusa. Pri normalnom završetku, ako su se datoteke promijenile, a status nije ili ne zadovoljava oblik, traži od Claudea jednu ispravku. Ne provjerava istinitost navoda. Ne sprema razgovore, ne poziva zaseban model i ne izvršava git add, commit ili push. Iznenadni prekid, kvar ili ograničenje računa mogu preskočiti završnu provjeru. Zato upiši napredak i na početku svake etape.

Običan Claude chat s poveznicom na GitHub možda ima samo pristup čitanju. U tom slučaju priloži CLAUDE.md, STATUS.md i traženu specifikaciju, zatraži novi sadržaj statusa i spremi ga uz odgovarajuće promjene. Lokalna provjera radi u Claude Codeu s aktivnim hookovima. Ako je potreban pristup repozitoriju s drugog računa, taj račun mora imati odgovarajuća prava. Ne dijeli tajne ili ključeve.

Za štednju konteksta nemoj pri svakom nastavku ubacivati cijeli ZIP, PNG-ove, PROMPTI-SLIKE.md, PREGLED.html, sve testne logove ili tuđi izvorni kod. Ovaj način štedi ponavljanje konteksta, ali ne jamči određenu potrošnju tokena. Izvještaji i plan ostaju dostupni na zahtjev.

Službene upute za [memoriju projekta](https://code.claude.com/docs/en/memory) i [Claude Code hookove](https://code.claude.com/docs/en/hooks). Predložena kombinacija servera i Jave slijedi [Paperovu tablicu verzija](https://docs.papermc.io/paper/getting-started/).
