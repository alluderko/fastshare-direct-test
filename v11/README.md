# FastShare Direct V11.2 pre Nuvio TV 1.1.1

Experimentálna verzia CS3 pre Android TV. Cieľom je samostatne overiť prehrávač, prihlásenie a prehratie autorizovaného súboru. V11.2 sa spúšťa cez tlačidlo Testovať a používa systémový prehrávač Androidu v okne doplnku. Zatiaľ nepridáva zdroje ku kartám filmov v Nuviu. Hlásenie o nule streamov v diagnostike je očakávané.

## Aktualizácia z V11 alebo V11.1

V časti Pluginy použi kruhovú šípku pri repozitári FastShare Direct V11. Skontroluj názov V11.2 pri poskytovateľovi aj na obrazovke po stlačení Testovať. Identifikátor doplnku a URL repozitára ostali rovnaké.

## Postup

1. V Nastaveniach otvor Pluginy a pridaj repozitár `https://raw.githubusercontent.com/alluderko/fastshare-direct-test/main/v11/repo.json`. V10 môže zostať vypnutá.
2. Vyber FastShare Direct V11.2 → Testovať → Skúsiť ukážku bez účtu. Približne päťsekundový klip z developer.mozilla.org overí prehrávanie H.264 bez prístupu k účtu.
3. Po ukážke otvor znovu Testovať. Prihlasovacie údaje zadávaj iba v dialógu na TV. Na stránke otvorenej z QR kódu sa nikdy neprihlasuj.
4. Mobilom na rovnakej dôveryhodnej Wi-Fi naskenuj aktuálny QR kód. Vyhľadaj vlastné video, na začiatok ideálne MP4 s H.264 a AAC. Pri výsledku stlač Vybrať na TV.
5. Na TV skontroluj názov, zvoľ Prehrať výber z mobilu a potvrď. FastShare môže čerpať kredit. OK pozastaví prehrávanie, vľavo a vpravo posúvajú po 10 sekundách, hore mení zvukovú stopu, Späť ukončí video. Podporované formáty závisia od TV boxu.
6. V Testovať možno odstrániť miestnu reláciu. Urob to aj pred odinštalovaním doplnku. Odstránenie kópie z boxu nezruší reláciu na serveri.

## Ochrana účtu a obmedzenia

- Po potvrdení na TV doplnok načíta https://fastshare.cloud/login. Na odoslanie formulára použije dočasné cookies z tejto stránky. Meno alebo e-mail a heslo odošle priamo na https://fastshare.cloud/sql.php v tele jednej požiadavky HTTPS POST. Heslo nevkladá do adresy URL.
- Ak odpoveď 302 alebo 303 neobsahuje reláciu na prehrávanie, doplnok môže nasledovať najviac tri presmerovania cez GET na vybrané stránky na https://fastshare.cloud. Vynechá parametre adresy aj fragment. Pri zmene domény alebo neznámej ceste sa zastaví. Po skončení pokusu vymaže dočasné cookies zo svojho zásobníka.
- Na prehrávanie sa vyžaduje relácia FASTSHARE platná pre dátové servery na fastshare.cloud. Prihlásenie so skutočným účtom a kompatibilita webovej relácie s prehrávaním zatiaľ nie sú potvrdené.
- V11.2 ukladá údaje relácie šifrované pomocou AES-GCM s kľúčom Android Keystore v rámci Nuvia. Neukladá heslo. Doplnky typu CS3 bežia v procese hostiteľskej aplikácie. Používaj iba dôveryhodné repozitáre. Pred odovzdaním TV boxu inej osobe vymaž reláciu.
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

V priečinku v11 na Linuxe s JDK 21, Pythonom 3, nástrojmi curl, zip a sha256sum spusti:

```sh
bash dependencies.sh
bash build.sh
```

Deklarácie v abi slúžia len na kompiláciu proti podpisom Nuvio TV 1.1.1. Balík neobsahuje kópie tried hostiteľa. Knižnica QR Code generator od Project Nayuki v1.8.0 je súčasťou zdrojov pod licenciou MIT. Testy používajú fiktívne údaje, nekontaktujú prihlasovací server. Lokálnu stránku s nastavením v pamäti možno samostatne spustiť cez `java -cp "build/test:build/classes:../deps/json.jar" sk.fsd.v11.WebTest`. Zastavíš ju klávesom Enter.
