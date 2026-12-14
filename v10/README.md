# FastShare Direct V10 pre Nuvio TV 1.1.1

Experimentálny doplnok CS3 pre zostavu Nuvio TV s podporou pluginov. Testuje lokálne nastavenia, QR kód a vyhľadávanie. Neobsahuje prihlasovanie ani prehrávanie.

## Inštalácia

1. V Nuviu otvor Nastavenia → Pluginy → Pridať repozitár.
2. Pridaj `https://raw.githubusercontent.com/alluderko/fastshare-direct-test/main/v10/repo.json`.
3. Pri FastShare Direct V10 zvoľ Testovať. Diagnostika môže uviesť 0 streamov. Úspech over podľa okna s QR kódom.
4. Mobilom na rovnakej dôveryhodnej Wi-Fi otvor QR kód a nechaj okno na TV otvorené. Vyskúšaj zmeniť filter a ulož ho. Jeho stav sa má zmeniť aj na TV. Vyskúšaj vyhľadávanie.
5. Zavri test a reštartuj Nuvio. Pri ďalšom teste má zostať rovnaký identifikátor boxu a stav filtra. QR kód sa má zmeniť.

## Čo sa ukladá a odosiela

Na TV sa ukladá náhodná šesťmiestna značka a prepínač. Nový test otvorí dočasnú lokálnu stránku cez HTTP na súkromnej IPv4 adrese s náhodnou cestou. Zatvorením okna alebo po štyroch minútach prístup skončí. Nezdieľaj aktívny QR kód. Stránka neslúži na prihlasovanie. Neposielaj cez ňu citlivé údaje. Vyhľadávanie odošle zadaný výraz na FastShare cez HTTPS. Zobrazuje jednu stránku výsledkov.

FastShare v testovanej odpovedi neposiela zoznam zvukových stôp. V10 skrýva len jednoznačné označenia v názve ako [Audio: RU only]. Samotná skratka jazyka na vyradenie nestačí. Pravidlo pre úplný zoznam audio stôp je pokryté samostatnými testami pre budúce použitie. Kombinácie RU alebo UA s iným jazykom ostávajú.

## Zostavenie

Na Linuxe s JDK 21, Pythonom 3, nástrojmi curl, zip a sha256sum spusti v priečinku v10:

```sh
bash dependencies.sh
bash build.sh
```

Súbory abi sú iba deklarácie pre kompilátor podľa Nuvio TV 1.1.1. Archív obsahuje iba vlastný kód doplnku a knižnicu QR Code generator od Project Nayuki v1.8.0 s licenciou MIT. Vstupný bod je v Kotline, lokálna stránka a pomocné triedy v Jave. Pri bežnom výbere videa vracia load prázdnu odpoveď. Tlačidlo Testovať vo verzii 1.1.1 volá priamo loadLinks a otvorí diagnostické okno.

Testy jazyka bežia počas zostavenia. Na lokálne overenie formulára s dočasným nastavením v pamäti spusti `java -cp "build/test:build/classes:../deps/json.jar" sk.fsd.v10.WebTest`. Adresa funguje iba na tom istom počítači, ukončenie klávesom Enter.
