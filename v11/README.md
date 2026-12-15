# FastShare Direct V11.5 pre Nuvio TV 1.1.1

Experimentálny doplnok CS3 pre Android TV. Cez Testovať nastavíš účet a môžeš vyskúšať samostatný prehrávač. Voliteľne sprístupníš zdroje aj na kartách filmov a seriálov. V diagnostike tlačidla Testovať sa môže zobraziť nula streamov, keďže otvára nastavenia.

## Aktualizácia zo série V11

V časti Pluginy použi kruhovú šípku pri repozitári FastShare Direct V11. Skontroluj názov V11.5 pri poskytovateľovi aj na obrazovke po stlačení Testovať. Identifikátor doplnku a URL repozitára ostali rovnaké.

## Zdroje na kartách Nuvia

1. Otvor **FastShare Direct V11.5 → Testovať**. Pri hlásení „Relácia uložená“ už prihlasovanie vynechaj.
2. Vyber **Zapnúť zdroje v Nuviu → Zapnúť**. Funkcia je predvolene vypnutá. Rovnakým tlačidlom ju môžeš vypnúť.
3. Zavri okno. Otvor v Nuviu film alebo konkrétnu epizódu seriálu a medzi zdrojmi vyhľadaj FastShare. Prehrávanie aj prednačítanie môže čerpať kredit FastShare. Používaj iba obsah, ku ktorému máš oprávnenie.
4. Ak sa zdroje nezobrazia, vráť sa do Testovať a pozri si kód poslednej fázy. C0 znamená, že doplnok čaká na požiadavku. C1 až C3 označujú načítanie údajov z TMDB, C4 vyhľadávanie na FastShare, C5 žiadnu zhodu, C6 prípravu odkazov a C7 počet zdrojov odovzdaných Nuviu.

Pri aktívnej funkcii používa doplnok poskytovateľa TMDB v Nuviu. FastShare dostane názov titulu, prípadne aj číslo série a epizódy. Nájde najviac 12 zdrojov podľa názvov súborov, roku, dostupnej dĺžky a rozlíšenia. Uprednostňuje označenia SK a CZ. Zoradenie môže Nuvio zmeniť. Pri seriáloch sa vyžaduje zhodný údaj napríklad S01E02 alebo 1x02. Tituly dostupné iba pod preloženým názvom a neštandardne označené epizódy môžu chýbať. Správnosť údajov v názve súboru nemožno zaručiť.

## Stopy a zobrazenie

Na TV otvor **Testovať → Stopy a zobrazenie**. Zmena sa prejaví pri novom vyhľadaní zdrojov. Môžeš zapnúť aj zobrazenie pôvodného názvu súboru alebo upraviť filter RU/UA bez mobilu.

| Režim | Čo načíta |
| --- | --- |
| Rýchlo | Výsledky vyhľadávania, odhad jazyka z názvu a priemerný dátový tok z veľkosti a dĺžky. |
| Detail | Predvolený režim. Načíta verejné stránky najviac 12 nájdených súborov bez odosielania relácie FastShare. Na odpovede čaká najviac 2,4 s navyše. |
| Overiť stopy zo súborov | Po výslovnom zapnutí skúsi navyše prečítať hlavičky najviac štyroch kandidátov MKV, WebM, MP4, M4V alebo MOV pri každom hľadaní vrátane automatického. Na výsledky čaká najviac 4,3 s navyše. Môže čerpať kredit pred spustením videa. |

Kontrola hlavičky prečíta najviac päť blokov po 32 KiB na súbor, iba ak server odpovie požadovaným rozsahom. Nie je to odhad účtovaného kreditu. Pri neúplných záznamoch, časovom limite alebo neočakávanom formáte môže niektorý údaj chýbať. Výsledky sa uchovávajú v pamäti doplnku najviac hodinu. Ak odpoveď príde neskôr, údaje môžeš vidieť po obnovení zdrojov. Prvé vyhľadanie môže trvať dlhšie než pri V11.4.

- **SK / CZ ✓** znamená slovenskú a českú zvukovú stopu podľa jazykových značiek priamo v súbore. Značky môžu byť chybné. Doplnok nerozpoznáva jazyk podľa hlasu.
- **SK / CZ (názov)** je iba odhad z názvu súboru. Jazyk bez značky pochádza z verejného detailu. Otáznik znamená nerozpoznaný jazyk.
- Ďalšie riadky môžu uvádzať kontajner, kodek, počet snímok za sekundu, veľkosť, dĺžku, titulky a dátový tok. Technické parametre zvuku z webu nemusia platiť pre každú stopu. Chýbajúci údaj o titulkoch neznamená, že titulky neexistujú.
- Filter skryje súbory označené výlučne RU a/alebo UA. Ďalší alebo neznámy jazyk zvuku súbor ponechá. Titulky sa pri hodnotení jazyka zvuku nepočítajú. Bez metadát sa pre filtrovanie používa iba výslovná značka výlučného zvuku v názve. Na kartách prepínaš zvuk v Nuviu.

## Prehrávanie na boxe

Prehrávač Nuvia dostane dočasnú adresu pre konkrétny súbor cez 127.0.0.1 na tom istom boxe. Relácia sa neodovzdáva v odkaze ani v hlavičkách pre Nuvio. Odkazy nezdieľaj, umožňujú na tom istom zariadení čítať príslušné video. Po 20 minútach nečinnosti, vypnutí funkcie či reštarte aplikácie obnov zoznam zdrojov. Odkazy nie sú určené na prenášanie prehrávania do ďalšieho zariadenia. Táto integrácia vyžaduje overenie na skutočnom TV boxe.

## Samostatné prehrávanie cez Testovať

1. V Nastaveniach otvor Pluginy a pridaj repozitár `https://raw.githubusercontent.com/alluderko/fastshare-direct-test/main/v11/repo.json`. V10 môže zostať vypnutá.
2. Vyber FastShare Direct V11.5 → Testovať → Skúsiť ukážku bez účtu. Približne päťsekundový klip z developer.mozilla.org sa načíta celý do pamäte a overí prehrávanie H.264 bez účtu. Rýchlosť prenosu z FastShare overíš až s vlastným súborom.
3. Ak už vidíš „Relácia uložená“, pokračuj výberom videa. Prihlasovacie údaje zadávaj iba v dialógu na TV. Na stránke otvorenej z QR kódu sa nikdy neprihlasuj.
4. Mobilom na rovnakej dôveryhodnej Wi-Fi naskenuj aktuálny QR kód. Vyhľadaj vlastné video, na začiatok ideálne MP4 s H.264 a AAC. Pri výsledku stlač Vybrať na TV.
5. Na TV skontroluj názov, zvoľ Prehrať výber z mobilu a potom ExoPlayer. Tlačidlom Android môžeš samostatne spustiť systémový prehrávač. FastShare môže čerpať kredit. OK pozastaví prehrávanie, vľavo a vpravo posúvajú po 10 sekundách, hore mení zvukovú stopu, Späť ukončí video. Podporované formáty závisia od TV boxu.
6. V Testovať možno odstrániť miestnu reláciu. Urob to aj pred odinštalovaním doplnku. Odstránenie kópie z boxu nezruší reláciu na serveri.

## Kontrola plynulosti v samostatnom prehrávači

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
- V11.5 ukladá údaje relácie šifrované pomocou AES-GCM s kľúčom Android Keystore v rámci Nuvia. Neukladá heslo. Doplnky typu CS3 bežia v procese hostiteľskej aplikácie. Používaj iba dôveryhodné repozitáre. Pred odovzdaním TV boxu inej osobe vymaž reláciu.
- QR kód otvorí dočasnú lokálnu stránku HTTP na štyri minúty. Stránka môže vyhľadávať, meniť filter a navrhnúť video. Prehratie vyžaduje potvrdenie na TV. Kód nesprístupňuje prihlasovací formulár, cookie ani adresy súborov cez lokálne rozhranie. Identifikátor testu a filter sa zdieľajú s V10.
- V režime Testovať je automatické skrytie ešte pred prehrávaním možné iba pri výslovnom označení v názve. Pred spustením zvuku sa používa aj zoznam stôp, ktorý poskytol prehrávač. S aktívnym filtrom sa video iba s RU a/alebo UA zvukom zastaví. Ďalší alebo neznámy jazyk video ponechá. Na načítanie stôp sa už môžu preniesť dáta.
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
