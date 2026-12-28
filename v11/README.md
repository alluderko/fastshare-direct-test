# NuvioCine V12.21 pre Nuvio TV 1.1.1

Experimentálny doplnok CS3 pre Android TV. Cez Testovať nastavíš účet a môžeš vyskúšať samostatný prehrávač. Voliteľne sprístupníš zdroje aj na kartách filmov a seriálov. V diagnostike tlačidla Testovať sa môže zobraziť nula streamov, keďže otvára nastavenia.

## Aktualizácia z V11 alebo V12

V časti Pluginy použi kruhovú šípku pri pôvodnom repozitári FastShare Direct. Na kartách aj v zozname poskytovateľov sa zobrazuje NuvioCine V12.21. Verziu môžeš skontrolovať aj cez Testovať. Identifikátor doplnku a URL repozitára ostali rovnaké.

## Ovládanie nastavení

Nad veľkým názvom sekcie je cesta od hlavnej ponuky. Šípka vpravo označuje podponuku, ktorú otvoríš tlačidlom OK alebo šípkou doprava. Šípkou doľava alebo tlačidlom Späť sa vrátiš o úroveň vyššie. Plný kruh označuje aktívny režim a svetlé podfarbenie označuje aktuálnu polohu ovládača. Prepínače meníš tlačidlom OK.

## Zdroje na kartách Nuvia

1. Otvor **NuvioCine → Testovať**. Prihlás sa cez **Účet Webshare** alebo **Účet FastShare** priamo na TV. Môžeš použiť oba účty. Samotný SKTorrent Online účet v doplnku nevyžaduje. QR kód nepotrebuješ.
2. Vyber **Zdroje v Nuviu → Zapnúť**. Funkcia je predvolene vypnutá. Rovnakým tlačidlom ju môžeš vypnúť.
3. Zavri okno. Otvor v Nuviu film alebo konkrétnu epizódu seriálu a medzi zdrojmi vyhľadaj NuvioCine. Prehrávanie aj prednačítanie môže čerpať kredit FastShare. Používaj iba obsah, ku ktorému máš oprávnenie.
4. Ak sa zdroje nezobrazia, otvor **Testovať → Diagnostika** a pozri si kód poslednej fázy. C0 znamená, že doplnok čaká na požiadavku. C1 až C3 označujú načítanie údajov z TMDB, C4 vyhľadávanie v pripojených službách, C5 prázdny zoznam a C6 prípravu zdrojov. C7 ukazuje počet odovzdaných zdrojov a časy v milisekundách. „Titul“ meria načítanie údajov o filme alebo seriáli, „hľadanie“ zahŕňa výber zhôd a „príprava“ zahŕňa zvyšné čakanie na stopy a odovzdanie odkazov. Pri staršom uloženom titule môže prvý čas chýbať. Vykreslenie zoznamu a čakanie na ostatné doplnky sú mimo tohto merania.

## SKTorrent Online (skúšobný zdroj)

V časti **Testovať → SKTorrent Online** je prepínač predvolene zapnutý. Pri zapnutých zdrojoch sa názov titulu a prípadné číslo epizódy vyhľadávajú aj na online.sktorrent.eu. Doplnok používa priame MP4 cez HTTPS s potvrdenou veľkosťou a podporou posunu. Nepoužíva P2P. Do histórie ukladá ID videa a veľkosť. Hviezdička označuje jazyk odvodený z názvu.

Pri dostupných výsledkoch FS alebo WS doplnok na SKT nečaká, okrem návratu k poslednému SKT (limit 1,7 s od začiatku). Pri prázdnom zozname je limit 4,5 s od začiatku. Oneskorený výsledok sa môže využiť pri ďalšom hľadaní do 90 s. Zoznam sa odovzdáva naraz. Rovnaké ID alebo URL SKT sa zobrazí raz. Pri rôznych názvoch bez spoločného odtlačku sa nedá spoľahlivo potvrdiť totožnosť obsahu.

Vo V12.19 pri HTTP 404 na detaile zopakuje SKT vyhľadávanie raz. Nový odkaz otvorí iba pri rovnakom ID, názve a dĺžke. Dočasná anonymná relácia AVS sa použije na pôvodnom serveri aj pri overení veľkosti a prehrávaní. Doplnok ju neukladá na disk. Na iné servery túto cookie neposiela.

V **Testovať → Diagnostika** stlač OK. Samostatný test na TV vyhľadá Elf (2003) a overí čítanie začiatku MP4 bez záznamu do histórie. SKT OK potvrdzuje prístup k dátam. Dekódovanie obrazu a zvuku overí až prehrávač.

**Testovať → Diagnostika** uvádza stav SKT pri odovzdaní výsledkov. Pri skúške 27. 12. 2026 fungovalo vyhľadanie titulu, ale otvorenie detailov vracalo HTTP 404. Vtedy doplnok položku vynechá. Prehrávanie SKT na fyzickej TV zatiaľ nie je potvrdené.

## Ako V12.21 vyberá zdroje

Pri seriáloch podporuje aj český a slovenský zápis spojky „a“ namiesto „&“. Ak súbor nemá značenie série a epizódy, samotné poradové číslo nestačí. Musí sedieť seriál, celý názov príbehu a dĺžka. Ak Webshare v zozname nevráti dĺžku, režimy Detail súboru a Overenie stôp ju preveria vo verejných údajoch súboru. V režime Rýchlo sa neoverené zhody vynechajú. Filmové zostrihy sa nepoužívajú ako jednotlivé epizódy.

Pri filme Lucy Shimmers and the Prince of Peace sa vynechá chybne pomenovaný súbor FastShare s ID 34714413 a veľkosťou 434389092 bajtov. Ostatné kópie sa posudzujú bežným spôsobom.

Doplnok používa údaje o titule z Nuvia. Podľa identifikátora načíta verejné slovenské a české stránky titulu na www.themoviedb.org a pri seriáli aj preklady vybranej epizódy. Každá pripojená služba dostane najviac štyri rozličné dopyty podľa dostupného hlavného, slovenského, českého a pôvodného názvu. Pri seriáli doplní číslo série a epizódy. Pre vyhľadávanie odstráni diakritiku, v podrobnom zobrazení zachová názov súboru. Vyhľadávanie cez mobilnú stránku v režime Testovať je naďalej manuálne a iba pre FastShare.

Doplnok vyraďuje konfliktné roky, iné série, epizódy, rozpoznané pokračovania, spojené epizódy, ukážky a bonusy. Film bez roku v názve potrebuje zhodnú dĺžku s odchýlkou najviac päť minút a názov dlhší ako tri znaky. Ďalšie verzie toho istého filmu môžu chýbať, najmä pri odlišnej dĺžke strihu.

| Údaj pre interné hodnotenie zhody | Body |
| --- | ---: |
| Hlavný názov alebo alternatívny názov | 40 alebo 35 |
| Zhodný rok | 25 |
| Rozdiel dĺžky do dvoch minút alebo do piatich minút | 20 alebo 10 |
| Zhodný názov epizódy | 15 |

Pri súboroch bez čísla série sa samostatné číslo nepovažuje za dôkaz zhody. Vyžaduje sa celý názov seriálu alebo podporovaný variant, presný názov príbehu a zodpovedajúca dĺžka. Pre animované seriály sa skúša aj skrátený názov s označením „animovaný“ v rámci pôvodného limitu dopytov.

Pri filmoch s číslom pokračovania na konci názvu skúša aj zápis II až XX alebo 2 až 20. Kontrola roku a dĺžky ostáva zachovaná.

Okrem S01E02 a 1x02 sa podporuje napríklad Season I Episode 2, séria 1 diel 2 a I (2). Pri odlišnom vysielacom číslovaní sa vyžaduje zhoda názvu seriálu a príbehu. Dvojdiel označuje pozíciu príbehu a prehráva sa od začiatku. Ak je známa aj dĺžka, kontroluje sa podľa počtu príbehov. Samotné S01E02-12 bez názvu príbehu nestačí. Starší slovník českých prekladov animovaného Mr. Beana dopĺňa názvy pre rovnaké pravidlá ako pri ostatných seriáloch.

Názov epizódy, ktorý jednoznačne patrí inému dielu v zozname Nuvia, môže súbor vyradiť. Neznámy preklad sám osebe neprekáža. Ak sa aspoň 80 % z minimálne piatich rôznych veľkostí súborov zhodne na dĺžke v rozmedzí 6 % od mediánu, doplnok vyradí dĺžky odlišné o viac ako 9 % a zároveň viac ako 100 sekúnd.

Webshare vráti na jeden dopyt najviac 200 videí. Doplnok porovná ich názvy pred výberom kandidátov na kontrolu detailov. Ďalšie strany nad tento limit automaticky nesťahuje.

Po kontrole zhody doplnok uprednostní SK, potom CZ a EN, vyššie rozlíšenie, parametre zvuku preferovanej stopy, body za zhodu, pôvod informácie o jazyku a priemerný dátový tok. Pri rovnakom ID ponechá jedinú položku. V rámci jednej služby odhaduje kópie podľa zhodného normalizovaného názvu, veľkosti v bajtoch, známej dĺžky, rozlíšenia a prípony. Tento odhad môže byť nepresný. Pre podrobnosti vyberie najviac 12 kandidátov vrátane jednej dostupnej 4K verzie. Po overení stôp zoradí výsledky znovu. Nuvio môže výsledné poradie zmeniť.

Preklady sa načítavajú súbežne s hľadaním. Po nájdení aspoň štyroch kandidátov čaká doplnok na ostatné dopyty spravidla do 0,2 s, pri jednom až troch do 0,5 s. Ak druhá služba ešte neodpovedala, počká do 0,7 s. Pri neoverenej dĺžke filmu bez roku ponechá do 1,1 s a pri chýbajúcom poslednom zdroji do 1,7 s. Celkový limit čakania na vyhľadávanie je 9 s. Načítanie titulu v Nuviu a režim kontroly stôp majú vlastné časy. **Pri malom počte výsledkov obnov zdroje po chvíli kruhovou šípkou.** Pomalšie verejné dopyty môžu medzitým dobehnúť. Pri výpadku prekladov funguje hlavný názov. Neštandardné označenie, chýbajúci rok, preklad či chybné údaje môžu viesť k zámene alebo chýbajúcemu výsledku.

Verejné odpovede z vyhľadávania sa uchovávajú v pamäti najviac dve minúty, preklady najviac šesť hodín. Vypnutie zdrojov vymaže tieto vyrovnávacie pamäte. Doplnenie prekladov na pozadí samotné nespúšťa overovanie stôp ani prehrávanie.

V12.21 prehľadáva pripojené služby súbežne. Po overení dostupnosti a filtrovaní zlučuje aj kópie z rôznych služieb. Ak sú k dispozícii oba odtlačky SHA-256, musia sa spolu s počtom bajtov zhodovať. Inak porovná celý normalizovaný názov vrátane prípony a presný počet bajtov. Rozpor v známych dĺžkach, rozlíšení, video kodeku, HDR alebo porovnávaných stopách bráni zlúčeniu. Pri chýbajúcich údajoch je zhoda odhad. Doplnok kvôli porovnaniu nesťahuje video. Na konci riadka s technickými údajmi uvádza každú službu raz (🔵 FS, 🟠 WS, 🟢 SKT). Prehráva z prvej uvedenej služby, pričom uprednostní naposledy prehrávaný zdroj daného titulu či epizódy.

## Stopy a zobrazenie

Na TV otvor **Testovať → Stopy a zobrazenie**. Zmena sa prejaví pri novom vyhľadaní zdrojov. V tej istej ponuke môžeš upraviť filter RU/UA bez mobilu.

Variant C zobrazí rozlíšenie, HDR a video kodek podľa dostupnosti, na samostatnom druhom riadku zvukové stopy s kanálmi, ďalej titulky a potom veľkosť, dátový tok a dĺžku. Prepínač **Formát a FPS** pridá samostatný riadok s dostupnými údajmi. Predvolene je vypnutý. Položky **Zvukové kodeky** a **Názov súboru** sa prepínajú samostatne tlačidlom OK. Vpravo uvidíš náhľad na ukážkovom súbore. Pri aktualizácii sa prevezme doterajšia voľba zobrazenia názvu súboru.

V12.21 používa priamo textové údaje o obraze bez spúšťania odznakov Fusion. Pôvodný balík zostáva dostupný pre staršie verzie. Nastavenia samotného Nuvia doplnok nemení.

Prvé štyri verejné detaily sa môžu načítať už počas čakania na preklady. Čakanie na prioritné detaily sa počíta od zadania požiadavky vrátane času, ktorý sa prekrýva s vyhľadávaním. Po prvej užitočnej odpovedi býva rezerva na ďalšie prioritné údaje 180 ms, na posledný zdroj 600 ms. Pre povinné overenie dĺžky platí samostatný limit. Pomalšie zdroje zostávajú v zozname s dostupnými údajmi. Chýbajúce údaje sa môžu objaviť po obnovení. Platené kontroly hlavičiek sa začnú až po výbere kandidátov.

| Režim | Čo načíta |
| --- | --- |
| Rýchlo | Výsledky vyhľadávania, odhad jazyka z názvu a priemerný dátový tok z veľkosti a dĺžky. |
| Detail súboru | Predvolený režim. Načíta verejné stránky najviac 12 nájdených súborov bez odosielania relácie FastShare. Na prioritné odpovede čaká spravidla do 1,25 s, na posledný zdroj do 1,7 s, pri povinnom overení dĺžky do 2,4 s. |
| Overenie stôp | Po výslovnom zapnutí skúsi navyše prečítať hlavičky najviac štyroch kandidátov z FastShare vo formátoch MKV, WebM, MP4, M4V alebo MOV pri každom hľadaní vrátane automatického. Na výsledky čaká najviac 2,8 s navyše. Môže čerpať kredit pred spustením videa. |

Kontrola hlavičky prečíta najviac päť blokov po 32 KiB na súbor, iba ak server odpovie požadovaným rozsahom. Nie je to odhad účtovaného kreditu. Pri neúplných záznamoch, časovom limite alebo neočakávanom formáte môže niektorý údaj chýbať. Výsledky sa uchovávajú v pamäti doplnku najviac hodinu. Ak odpoveď príde neskôr, údaje môžeš vidieť po obnovení zdrojov. Prvé vyhľadanie môže trvať dlhšie než pri V11.4.

- Obe služby používajú spoločný zápis jazykov a kanálov. Pri jednotlivých stopách doplnok zachováva poradie aj opakovaný jazyk. Značky môžu byť chybné. Doplnok nerozpoznáva jazyk podľa hlasu.
- Ak chýba jazyková značka, doplnok skúsi prečítať názov stopy. Pri jednom neznámom jazyku a rovnakom počte stôp odpočíta z verejného zoznamu všetky známe jazyky. Jediný zostávajúci jazyk priradí k chýbajúcej stope. Pri nejasnom priradení ukáže ďalšie známe jazyky samostatne.
- **5.1** alebo **7.1** sa zobrazí pri známom rozložení zo súboru alebo pri jedinej zodpovedajúcej stope podľa detailu. Ak poznáme len počet kanálov, uvidíš napríklad **6 kan.** Pri zapnutých zvukových kodekoch sa známy kodek uvedie pri zodpovedajúcej stope.
- Hviezdička pri jazykoch alebo titulkoch znamená odhad z názvu súboru. Nerozpoznaný jazyk sa zobrazí ako **Neznámy**. Ak služba uvádza jediný údaj o zvuku pri viacerých jazykoch bez priradenia ku stope, uvedie sa oddelene.
- Dátový tok je priemer z veľkosti súboru a jeho dĺžky. Keď dĺžka chýba, môže sa zobraziť dátový tok videa z verejného detailu. Chýbajúci údaj o titulkoch neznamená, že titulky neexistujú.
- Na kartách streamov sa hodnotenia neopakujú. Pre hodnotenia v detaile filmu otvor v Nuviu **Nastavenia → Integrácie → MDBList hodnotenia** a nastav vlastný API kľúč. Údaje z TMDB sa naďalej používajú pri výbere správneho titulu.
- Filter skryje výsledok, iba ak má doplnok úplný zoznam zvukových stôp zo súboru a všetky sú spoľahlivo označené RU alebo UA. Ďalší jazyk, neznáma stopa či neúplné údaje výsledok ponechajú. Titulky sa pri filtrovaní zvuku nepočítajú. Na kartách prepínaš zvuk v Nuviu.

## Posledný zdroj

Po obnovení zoznamu sa **🟢 NAPOSLEDY** zaradí na prvé miesto v spoločnom zozname, pokiaľ je súbor stále medzi zhodami a prejde filtrami. Nuvio môže výsledky ďalej triediť. V12.21 spočíta aj kratšie prenosy tej istej karty do 1 MiB. Po prestávke dlhšej ako 30 sekúnd sa neúplné počítadlo vynuluje. Ide o odhad začatia prehrávania. Väčšie prednačítanie sa môže započítať. Otvorenie zoznamu a overenie hlavičiek samy záznam nevytvoria.

Ak chýba posledný súbor a ešte prebieha hľadanie, doplnok počká najviac 1,7 s od prvých výsledkov v rámci pôvodného limitu. Ak Nuvio využije uložený zoznam, obnov zdroje kruhovou šípkou. V časti **Testovať → Diagnostika** stav C7 uvádza, či pri poslednom hľadaní chýbal záznam, či súbor nebol medzi výsledkami alebo či bol prvý.

Na boxe sa uchová najviac 80 záznamov s číselným identifikátorom titulu, prípadnou sériou a epizódou, identifikátorom súboru a jeho veľkosťou. Údaje zdieľajú používatelia doplnku na rovnakom zariadení. Vymažeš ich cez **Stopy a zobrazenie → Vymazať históriu** alebo vypnutím zdrojov. Pozíciu pokračovania naďalej spravuje Nuvio.

## Prehrávanie na boxe

Prehrávač Nuvia dostane dočasnú adresu pre konkrétny súbor cez 127.0.0.1 na tom istom boxe. Relácia sa neodovzdáva v odkaze ani v hlavičkách pre Nuvio. Odkazy nezdieľaj, umožňujú na tom istom zariadení čítať príslušné video. Po 20 minútach nečinnosti, vypnutí funkcie či reštarte aplikácie obnov zoznam zdrojov. Odkazy nie sú určené na prenášanie prehrávania do ďalšieho zariadenia. Táto integrácia vyžaduje overenie na skutočnom TV boxe.

## Samostatné prehrávanie cez Testovať

1. V Nastaveniach otvor Pluginy a pridaj repozitár `https://raw.githubusercontent.com/alluderko/fastshare-direct-test/main/v11/repo.json`. V10 môže zostať vypnutá.
2. Vyber NuvioCine → Testovať → Skúsiť ukážku. Približne päťsekundový klip z developer.mozilla.org sa načíta celý do pamäte a overí prehrávanie H.264 bez účtu. Rýchlosť prenosu z FastShare overíš až s vlastným súborom.
3. Ak je účet uložený, pokračuj výberom videa. Prihlasovacie údaje zadávaj iba v dialógu na TV. Na stránke otvorenej z QR kódu sa nikdy neprihlasuj.
4. Otvor **Prehrať z mobilu**. Mobilom na rovnakej dôveryhodnej Wi-Fi naskenuj aktuálny QR kód. Vyhľadaj vlastné video, na začiatok ideálne MP4 s H.264 a AAC. Pri výsledku stlač Vybrať na TV.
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
- Webshare používa [Web API](https://webshare.cz/apidoc/). Prihlásenie cez salt a login uloží samostatnú šifrovanú reláciu. Verejné dopyty search a file_info neobsahujú token. Odkaz file_link sa vyžiada až pri čítaní videa. Prístup závisí od účtu a dostupnosti súboru. Dočasný odkaz sa pri posune používa opakovane najviac minútu. Reláciu odstrániš v položke Účet Webshare.
- Údaje z file_info sú informatívne. Webshare nepotvrdzuje úplnosť zoznamu zvuku, samotný detail preto nespôsobí skrytie RU/UA. Pri chýbajúcom roku filmu sa vyžaduje overenie dĺžky. Režim Rýchlo preto môže ponúknuť menej výsledkov.
- Pre prihlásenie Webshare sa používajú upravené triedy Md5Crypt a B64 z Apache Commons Codec 1.17.1. Licencia a oznámenie sú v third-party/codec a v balíku CS3.
- Na prehrávanie z FastShare sa vyžaduje relácia FASTSHARE platná pre dátové servery na fastshare.cloud. Pri aktualizácii ostáva rovnaké úložisko relácie a nastavení.
- V12.21 ukladá údaje relácie šifrované pomocou AES-GCM s kľúčom Android Keystore v rámci Nuvia. Neukladá heslo. Doplnky typu CS3 bežia v procese hostiteľskej aplikácie. Používaj iba dôveryhodné repozitáre. Pred odovzdaním TV boxu inej osobe vymaž reláciu.
- QR kód otvorí dočasnú lokálnu stránku HTTP na štyri minúty. Stránka môže vyhľadávať, meniť filter a navrhnúť video. Prehratie vyžaduje potvrdenie na TV. Kód nesprístupňuje prihlasovací formulár, cookie ani adresy súborov cez lokálne rozhranie. Identifikátor testu a filter sa zdieľajú s V10.
- V režime Testovať vidíš výsledky mobilného vyhľadávania aj pri zapnutom filtri. Pri príprave prehrávania sa overí zoznam stôp, ktorý poskytol prehrávač. S aktívnym filtrom sa video iba s RU a/alebo UA zvukom zastaví. Ďalší alebo neznámy jazyk video ponechá. Na načítanie stôp sa už môžu preniesť dáta.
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
