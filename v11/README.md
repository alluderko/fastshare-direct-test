# FastShare Direct V11.3 pre Nuvio TV 1.1.1

Experimentálna verzia CS3 pre Android TV. Cieľom je samostatne overiť prehrávač, prihlásenie a prehratie autorizovaného súboru. V11.3 sa spúšťa cez tlačidlo Testovať a ponúka ExoPlayer z Nuvia aj systémový prehrávač Androidu v okne doplnku. Zatiaľ nepridáva zdroje ku kartám filmov v Nuviu. Hlásenie o nule streamov v diagnostike je očakávané.

## Aktualizácia zo série V11

V časti Pluginy použi kruhovú šípku pri repozitári FastShare Direct V11. Skontroluj názov V11.3 pri poskytovateľovi aj na obrazovke po stlačení Testovať. Identifikátor doplnku a URL repozitára ostali rovnaké.

## Postup

1. V Nastaveniach otvor Pluginy a pridaj repozitár `https://raw.githubusercontent.com/alluderko/fastshare-direct-test/main/v11/repo.json`. V10 môže zostať vypnutá.
2. Vyber FastShare Direct V11.3 → Testovať → Skúsiť ukážku bez účtu. Približne päťsekundový klip z developer.mozilla.org sa načíta celý do pamäte a overí prehrávanie H.264 bez účtu. Rýchlosť prenosu z FastShare overíš až s vlastným súborom.
3. Ak už vidíš „Relácia uložená“, pokračuj výberom videa. Prihlasovacie údaje zadávaj iba v dialógu na TV. Na stránke otvorenej z QR kódu sa nikdy neprihlasuj.
4. Mobilom na rovnakej dôveryhodnej Wi-Fi naskenuj aktuálny QR kód. Vyhľadaj vlastné video, na začiatok ideálne MP4 s H.264 a AAC. Pri výsledku stlač Vybrať na TV.
5. Na TV skontroluj názov, zvoľ Prehrať výber z mobilu a potom ExoPlayer. Tlačidlom Android môžeš samostatne spustiť systémový prehrávač. FastShare môže čerpať kredit. OK pozastaví prehrávanie, vľavo a vpravo posúvajú po 10 sekundách, hore mení zvukovú stopu, Späť ukončí video. Podporované formáty závisia od TV boxu.
6. V Testovať možno odstrániť miestnu reláciu. Urob to aj pred odinštalovaním doplnku. Odstránenie kópie z boxu nezruší reláciu na serveri.

## Kontrola plynulosti vo V11.3

Vyber súbor, ktorý predtým sekal. Počas prehrávania cez ExoPlayer stlač na ovládači šípku nadol. Druhým stlačením panel skryješ. Sleduj údaje aspoň 20 sekúnd, bez pretáčania a pauzy.

- Zásoba udáva, koľko sekúnd dopredu je video načítané. Ak počas sekania opakovane klesá k nule, skontroluj príjem a počet požiadaviek.
- Príjem je odhad priepustnosti počas čítania vrátane vytvárania spojení. Priemer pri názve videa je odhad podľa veľkosti súboru a dĺžky. Prenos sa v čase mení a čísla nemusia zachytiť krátke výpadky.
- Pokiaľ je zásoba vysoká a rastie počet vynechaných snímok alebo sa prestávajú zobrazovať ďalšie, problém môže byť v spracovaní obrazu. Pre porovnanie môžeš po stlačení Späť potvrdiť ten istý súbor vo voľbe Android. Každé prehrávanie a načítavanie dopredu môže čerpať kredit.
- Pri chybe stačí kód E alebo P a stav HTTP. E00 až E06 označujú chyby spustenia, ovládania či podpory stôp. Dlhšie E kódy sú čísla chýb Media3. P06 až P16 opisujú prenos, kontrolu adresy a rozsah súboru.

ExoPlayer má nastavený cieľ 4,5 s na štarte a 8,5 s po prerušení, načítavanie na 20 až 45 s a cieľovú veľkosť 8 až 32 MiB podľa dostupnej pamäte procesu. Skutočná zásoba závisí aj od dátového toku a dĺžky videa. Oba prehrávače používajú spoločný spôsob načítania s pamäťou na blízke posuny. Pri veľkom posune sa otvorí nový rozsah. Po skončení videa zostáva výber dostupný, kým nezatvoríš testovacie okno. Čas platnosti QR kódu beží aj počas prehrávania.

## Ochrana účtu a obmedzenia

- Po potvrdení na TV doplnok načíta https://fastshare.cloud/login. Na odoslanie formulára použije dočasné cookies z tejto stránky. Meno alebo e-mail a heslo odošle priamo na https://fastshare.cloud/sql.php v tele jednej požiadavky HTTPS POST. Heslo nevkladá do adresy URL.
- Ak odpoveď 302 alebo 303 neobsahuje reláciu na prehrávanie, doplnok môže nasledovať najviac tri presmerovania cez GET na vybrané stránky na https://fastshare.cloud. Vynechá parametre adresy aj fragment. Pri zmene domény alebo neznámej ceste sa zastaví. Po skončení pokusu vymaže dočasné cookies zo svojho zásobníka.
- Na prehrávanie sa vyžaduje relácia FASTSHARE platná pre dátové servery na fastshare.cloud. Pri aktualizácii ostáva rovnaké úložisko relácie a nastavení.
- V11.3 ukladá údaje relácie šifrované pomocou AES-GCM s kľúčom Android Keystore v rámci Nuvia. Neukladá heslo. Doplnky typu CS3 bežia v procese hostiteľskej aplikácie. Používaj iba dôveryhodné repozitáre. Pred odovzdaním TV boxu inej osobe vymaž reláciu.
- QR kód otvorí dočasnú lokálnu stránku HTTP na štyri minúty. Stránka môže vyhľadávať, meniť filter a navrhnúť video. Prehratie vyžaduje potvrdenie na TV. Kód nesprístupňuje prihlasovací formulár, cookie ani adresy súborov cez lokálne rozhranie. Identifikátor testu a filter sa zdieľajú s V10.
- Automatické skrytie ešte pred prehrávaním je možné iba pri výslovnom označení v názve. Pred spustením zvuku sa používa aj zoznam stôp, ktorý poskytol prehrávač. S aktívnym filtrom sa video iba s RU a/alebo UA zvukom zastaví. Ďalší alebo neznámy jazyk video ponechá. Na načítanie stôp sa už môžu preniesť dáta.
- Prihlásenie, Android Keystore, obraz, zvuk a posun treba potvrdiť na skutočnom zariadení. Hlásenie „Relácia uložená“ potvrdzuje lokálny záznam, nie jeho platnosť na serveri.

## Ak prihlásenie zlyhá

Stačí opísať krátky kód, napríklad `W12 · S1 · HTTP 302→200`. Nezdieľaj heslo, fotku s QR kódom ani údaje relácie. S1 znamená, že pre odoslanie formulára bol dostupný identifikátor dočasnej relácie. S0 znamená, že chýbal. Samotné presmerovanie nepotvrdzuje správnosť ani nesprávnosť hesla.

| Kód | Význam |
| --- | --- |
| W00, W01 | Neplatná adresa formulára alebo neočakávaný stav HTTP |
| W03, W04, W05 | Neplatná, obmedzená alebo nejednoznačná relácia na prehrávanie |
| W10 | Prihlasovacia stránka sa neotvorila, heslo sa neodoslalo |
| W11 | Chýbajúci alebo neplatný cieľ presmerovania |
| W12 | Návrat na prihlásenie bez relácie na prehrávanie |
| W13 | Web neposkytol reláciu na prehrávanie |
| W14, W16 | Presmerovanie mimo povolenej domény alebo na fastshare.cz |
| W15 | Cyklus alebo príliš veľa presmerovaní |
| W17, W18 | Neznáma cieľová stránka alebo neplatná hlavička cookies |
| W29 | Priveľa požiadaviek. Pokus zopakuj až neskôr. |

## Zostavenie a testy

V priečinku v11 na Linuxe s JDK 21, Pythonom 3, nástrojmi curl, zip, unzip a sha256sum použi tieto príkazy.

```sh
bash dependencies.sh
bash build.sh
```

Deklarácie v abi slúžia len na kompiláciu proti podpisom Nuvio TV 1.1.1. Media3 1.8.0 slúži iba na zostavenie. Balík neobsahuje kópie tried hostiteľa ani knižníc Media3. Knižnica QR Code generator od Project Nayuki v1.8.0 je súčasťou zdrojov pod licenciou MIT. Testy používajú fiktívne údaje, nekontaktujú prihlasovací server. Lokálnu stránku s nastavením v pamäti možno samostatne spustiť cez `java -cp "build/test:build/classes:../deps/json.jar" sk.fsd.v11.WebTest`. Zastavíš ju klávesom Enter.
