# FastShare Direct V11.1 pre Nuvio TV 1.1.1

Experimentálna verzia CS3 pre Android TV. Cieľom je samostatne overiť prehrávač, prihlásenie a prehratie autorizovaného súboru. V11.1 sa spúšťa cez tlačidlo Testovať a používa systémový prehrávač Androidu v okne doplnku. Zatiaľ nepridáva zdroje ku kartám filmov v Nuviu. Hlásenie o nule streamov v diagnostike je očakávané.

## Aktualizácia z V11

V časti Pluginy použi kruhovú šípku pri repozitári FastShare Direct V11. Skontroluj názov V11.1 pri poskytovateľovi aj na obrazovke po stlačení Testovať. Identifikátor doplnku a URL repozitára ostali rovnaké.

## Postup

1. V Nastaveniach otvor Pluginy a pridaj repozitár `https://raw.githubusercontent.com/alluderko/fastshare-direct-test/main/v11/repo.json`. V10 môže zostať vypnutá.
2. Vyber FastShare Direct V11.1 → Testovať → Skúsiť ukážku bez účtu. Približne päťsekundový klip z developer.mozilla.org overí prehrávanie H.264 bez prístupu k účtu.
3. Po ukážke otvor znovu Testovať. Prihlasovacie údaje zadávaj iba v dialógu na TV. Na stránke otvorenej z QR kódu sa nikdy neprihlasuj.
4. Mobilom na rovnakej dôveryhodnej Wi-Fi naskenuj aktuálny QR kód. Vyhľadaj vlastné video, na začiatok ideálne MP4 s H.264 a AAC. Pri výsledku stlač Vybrať na TV.
5. Na TV skontroluj názov, zvoľ Prehrať výber z mobilu a potvrď. FastShare môže čerpať kredit. OK pozastaví prehrávanie, vľavo a vpravo posúvajú po 10 sekundách, hore mení zvukovú stopu, Späť ukončí video. Podporované formáty závisia od TV boxu.
6. V Testovať možno odstrániť miestnu reláciu. Urob to aj pred odinštalovaním doplnku. Odstránenie kópie z boxu nezruší reláciu na serveri.

## Ochrana účtu a obmedzenia

- Doplnok po potvrdení na TV odošle meno alebo e-mail a heslo na cieľ formulára z https://fastshare.cloud/login v tele jednej požiadavky HTTPS POST. Heslo nevkladá do URL, nenasleduje presmerovania a neskúša ďalšie prihlásenie. Spracuje iba odpoveď na vlastné prihlásenie. Vyžaduje reláciu FASTSHARE platnú pre dátové servery na fastshare.cloud. Prihlásenie so skutočným účtom a kompatibilita webovej relácie s prehrávaním zatiaľ nie sú potvrdené.
- V11.1 ukladá údaje relácie šifrované pomocou AES-GCM s kľúčom Android Keystore v rámci Nuvia. Neukladá heslo. Doplnky typu CS3 bežia v procese hostiteľskej aplikácie. Používaj iba dôveryhodné repozitáre. Pred odovzdaním TV boxu inej osobe vymaž reláciu.
- QR kód otvorí dočasnú lokálnu stránku HTTP na štyri minúty. Stránka môže vyhľadávať, meniť filter a navrhnúť video. Prehratie vyžaduje potvrdenie na TV. Kód nesprístupňuje prihlasovací formulár, cookie ani adresy súborov cez lokálne rozhranie. Identifikátor testu a filter sa zdieľajú s V10.
- Automatické skrytie ešte pred prehrávaním je možné iba pri výslovnom označení v názve. Pred spustením zvuku sa používa aj zoznam stôp, ktorý poskytol prehrávač. S aktívnym filtrom sa video iba s RU a/alebo UA zvukom zastaví. Ďalší alebo neznámy jazyk video ponechá. Na načítanie stôp sa už môžu preniesť dáta.
- Prihlásenie, Android Keystore, obraz, zvuk a posun treba potvrdiť na skutočnom zariadení. Hlásenie „Relácia uložená“ potvrdzuje lokálny záznam, nie jeho platnosť na serveri.

## Ak prihlásenie zlyhá

Pošli iba kód W a prípadný HTTP stav. Nezdieľaj heslo, QR kód ani údaje relácie. Kód W01 označuje neočakávaný stav HTTP. W02 znamená chýbajúcu reláciu, W03 neplatnú alebo expirovanú reláciu, W04 obmedzenie na inú doménu alebo cestu a W05 nejednoznačnú odpoveď. W29 znamená obmedzenie počtu požiadaviek. V takom prípade pokus neopakuj hneď.

## Zostavenie a testy

V priečinku v11 na Linuxe s JDK 21, Pythonom 3, nástrojmi curl, zip a sha256sum spusti:

```sh
bash dependencies.sh
bash build.sh
```

Deklarácie v abi slúžia len na kompiláciu proti podpisom Nuvio TV 1.1.1. Balík neobsahuje kópie tried hostiteľa. Knižnica QR Code generator od Project Nayuki v1.8.0 je súčasťou zdrojov pod licenciou MIT. Testy používajú fiktívne údaje, nekontaktujú prihlasovací server. Lokálnu stránku s nastavením v pamäti možno samostatne spustiť cez `java -cp "build/test:build/classes:../deps/json.jar" sk.fsd.v11.WebTest`. Zastavíš ju klávesom Enter.
