FastShare Direct - diagnostika 0.1.0

Toto NIE JE hotovy FastShare doplnok. Testuje lokalne spustenie JS a
verejnu stranku FastShare, nie API ani prihlasenie. Vracia jedno otvorene
testovacie video Big Buck Bunny, nezavisle od vybraneho filmu.
Nepouziva ani neprenasa hesla, tokeny ani udaje o vybranom filme.

1. Vytvorte prazdny verejny GitHub repozitar (napr. fastshare-direct-test).
2. Nahrajte manifest.json a adresar providers/ do korena vetvy main.
3. V Nuvio TV -> Pluginy -> Pridat repozitar zadajte URL:
   https://raw.githubusercontent.com/VAŠE-MENO/fastshare-direct-test/main/manifest.json
   Nahraďte VAŠE-MENO svojim GitHub menom.
4. Zapnite poskytovatela FastShare Direct - diagnostika a spustite jeho test,
   ak je dostupny. Inak otvorte lubovolny film a zoznam zdrojov.
5. Zapiste HTTP stav z nazvu testovacieho zdroja a vysledok prehratia.
6. Po teste poskytovatela vypnite alebo odstrante repozitar.

HTTP 200 potvrdzuje len dostupnost verejnej webovej stranky.
HTTP 403 znamena odmietnutie tejto konkretnej poziadavky.
HTTP 0 alebo chyba siete moze znamenat problem pripojenia/DNS/TLS.

Kod bol overeny lokalnym testom s napodobenymi HTTP odpovedami.
Na Nuvio TV ani s realnym FastShare uctom zatial nebol odskusany.
