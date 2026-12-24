package sk.fsd.v11;

import android.app.Activity;
import android.app.Dialog;
import android.content.res.ColorStateList;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.StateListDrawable;
import android.os.SystemClock;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.Window;
import android.view.WindowManager;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;
import java.util.Arrays;
import java.util.Locale;

final class SettingsView {
    private static final int BACKGROUND=0xff0a111c, PANEL=0xff131e2d, ROW=0xff192639,
        BORDER=0xff2e4056, TEXT=0xfff0f5ff, MUTED=0xffb4c5db, MINT=0xff73f2c2,
        INK=0xff052219;
    private static final String[] MODES={"Rýchlo","Detail súboru","Overenie stôp"};
    private static final String SAMPLE="Ukazka.S02E04.2160p.HDR10.HEVC.SK.CZ.EN.mkv";
    private enum Page { HOME, DISPLAY, MOBILE, CONFIRM }

    private final Activity activity;
    private final Panel.Pref prefs;
    private final Vault vault,ws;
    private boolean wsSaved;
    private final Dialog dialog;
    private final float scale;
    private final LinearLayout root, menu, detail;
    private final TextView section, footer;
    private TextView livePrimary, liveSecondary;
    private ImageView qr;
    private Dialog login;
    private Local web;
    private Bitmap image;
    private long expires;
    private int pairingRequest;
    private boolean pairing, accountSaved;
    private Page page=Page.HOME, previous;
    private int selected, previousSelection;
    private String confirmTitle, confirmMessage, confirmAction, alternateAction;
    private Runnable confirmed, alternate;

    SettingsView(Activity activity,Panel.Pref prefs,Vault vault){
        this.activity=activity;
        this.prefs=prefs;
        this.vault=vault;ws=new Vault(activity,true);
        android.util.DisplayMetrics metrics=new android.util.DisplayMetrics();
        activity.getWindowManager().getDefaultDisplay().getRealMetrics(metrics);
        scale=Math.min(metrics.widthPixels/1280f,metrics.heightPixels/720f);
        dialog=new Dialog(activity,android.R.style.Theme_Holo_NoActionBar_Fullscreen);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
        dialog.setOnKeyListener((d,key,event)->{
            if(key!=KeyEvent.KEYCODE_BACK||page==Page.HOME)return false;
            if(event.getAction()==KeyEvent.ACTION_UP)back();
            return true;
        });

        root=vertical();
        root.setBackgroundColor(BACKGROUND);
        root.setPadding(px(55),px(43),px(55),px(27));
        LinearLayout brand=new LinearLayout(activity);
        brand.setGravity(Gravity.CENTER_VERTICAL);
        root.addView(brand,new LinearLayout.LayoutParams(-1,px(51)));
        TextView title=label("FastShare Direct",42,TEXT,true);
        brand.addView(title,new LinearLayout.LayoutParams(0,-2,1));
        TextView version=label("V12.6",17,MINT,true);
        version.setPadding(px(15),px(7),px(15),px(7));
        version.setBackground(shape(PANEL,BORDER,8,1));
        brand.addView(version);
        section=label("",19,MUTED,false);
        root.addView(section,new LinearLayout.LayoutParams(-1,px(42)));

        LinearLayout columns=new LinearLayout(activity);
        root.addView(columns,new LinearLayout.LayoutParams(-1,0,1));
        menu=vertical();
        columns.addView(menu,new LinearLayout.LayoutParams(px(405),-1));
        detail=vertical();
        detail.setBackground(shape(PANEL,BORDER,21,1));
        detail.setPadding(px(32),px(26),px(32),px(20));
        LinearLayout.LayoutParams detailParams=new LinearLayout.LayoutParams(0,-1,1);
        detailParams.leftMargin=px(26);
        columns.addView(detail,detailParams);

        footer=label("",16,MUTED,false);
        footer.setGravity(Gravity.BOTTOM);
        root.addView(footer,new LinearLayout.LayoutParams(-1,px(33)));
        dialog.setContentView(root);
        dialog.setOnDismissListener(d->{
            Panel.ui.removeCallbacks(tick);
            if(login!=null)login.dismiss();
            if(web!=null)web.close();
            if(Panel.shown==dialog)Panel.shown=null;
        });
    }

    Dialog show(){
        dialog.show();
        Window window=dialog.getWindow();
        window.addFlags(WindowManager.LayoutParams.FLAG_FULLSCREEN);
        window.setLayout(-1,-1);
        window.getDecorView().setSystemUiVisibility(
            View.SYSTEM_UI_FLAG_FULLSCREEN|View.SYSTEM_UI_FLAG_HIDE_NAVIGATION|View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY);
        navigate(Page.HOME,(vault.saved()||ws.saved())?(prefs.cards()?2:1):3);
        tick.run();
        return dialog;
    }

    private final Runnable tick=new Runnable(){
        public void run(){
            if(!dialog.isShowing())return;
            if(!Panel.active(activity)){dialog.dismiss();return;}
            refresh();
            Panel.ui.postDelayed(this,800);
        }
    };

    private int px(float n){return Math.max(1,Math.round(n*scale));}

    private LinearLayout vertical(){
        LinearLayout layout=new LinearLayout(activity);
        layout.setOrientation(LinearLayout.VERTICAL);
        return layout;
    }

    private TextView label(String value,int size,int color,boolean bold){
        TextView text=new TextView(activity);
        text.setText(value);
        text.setTextColor(color);
        text.setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX,px(size));
        text.setTypeface(Typeface.create(bold?"sans-serif-medium":"sans-serif",Typeface.NORMAL));
        return text;
    }

    private GradientDrawable shape(int fill,int border,int radius,int stroke){
        GradientDrawable background=new GradientDrawable();
        background.setColor(fill);
        background.setCornerRadius(px(radius));
        background.setStroke(px(stroke),border);
        return background;
    }

    private StateListDrawable rowBackground(){
        StateListDrawable background=new StateListDrawable();
        background.addState(new int[]{android.R.attr.state_pressed},shape(0xffbbffe9,Color.WHITE,12,3));
        background.addState(new int[]{android.R.attr.state_focused},shape(MINT,0xffd5fff1,12,3));
        background.addState(new int[]{},shape(ROW,BORDER,12,1));
        return background;
    }

    private static ColorStateList rowText(int normal){
        return new ColorStateList(new int[][]{
            {android.R.attr.state_pressed},{android.R.attr.state_focused},{}
        },new int[]{INK,INK,normal});
    }

    private void row(String name,String value,Runnable action){
        row(name,value,null,action);
    }

    private void switchRow(String name,boolean enabled,Runnable action){
        row(name,enabled?"ÁNO":"NIE",enabled,action);
    }

    private void row(String name,String value,Boolean switchEnabled,Runnable action){
        final int index=menu.getChildCount();
        LinearLayout item=new LinearLayout(activity);
        item.setId(View.generateViewId());
        item.setGravity(Gravity.CENTER_VERTICAL);
        item.setPadding(px(14),0,px(14),0);
        item.setFocusable(true);
        item.setClickable(true);
        item.setContentDescription(value.isEmpty()?name:name+", "+value);
        item.setBackground(rowBackground());
        TextView cursor=label("›",27,TEXT,true);
        cursor.setTextColor(rowText(MUTED));
        cursor.setDuplicateParentStateEnabled(true);
        item.addView(cursor,new LinearLayout.LayoutParams(px(23),-2));
        TextView title=label(name,21,TEXT,true);
        title.setTextColor(rowText(TEXT));
        title.setDuplicateParentStateEnabled(true);
        title.setSingleLine(true);
        item.addView(title,new LinearLayout.LayoutParams(0,-2,1));
        if(switchEnabled!=null){
            TextView track=label(switchEnabled?"●":"○",18,switchEnabled?INK:MUTED,true);
            track.setGravity(Gravity.CENTER_VERTICAL|(switchEnabled?Gravity.RIGHT:Gravity.LEFT));
            track.setPadding(px(5),0,px(5),0);
            track.setBackground(shape(switchEnabled?MINT:BACKGROUND,switchEnabled?INK:BORDER,15,2));
            item.addView(track,new LinearLayout.LayoutParams(px(47),px(26)));
        }else if(!value.isEmpty()){
            TextView status=label(value,15,MINT,true);
            status.setTextColor(rowText(MINT));
            status.setDuplicateParentStateEnabled(true);
            status.setPadding(px(10),0,0,0);
            item.addView(status);
        }
        LinearLayout.LayoutParams params=new LinearLayout.LayoutParams(-1,px(55));
        if(index>0)params.topMargin=px(8);
        menu.addView(item,params);
        item.setOnFocusChangeListener((view,focused)->{
            if(focused){selected=index;context();}
        });
        item.setOnClickListener(v->action.run());
    }

    private void navigate(Page target,int focus){
        page=target;
        selected=focus;
        accountSaved=vault.saved();wsSaved=ws.saved();
        menu.removeAllViews();
        switch(target){
            case HOME:
                section.setText("Nastavenia pre TV");
                row("Prehrať z mobilu","",()->{startMobile();navigate(Page.MOBILE,0);});
                switchRow("Zdroje v Nuviu",prefs.cards(),this::cards);
                row("Stopy a zobrazenie","",()->navigate(Page.DISPLAY,mode()));
                row("Účet FastShare",vault.saved()?"ULOŽENÝ":"",()->account(vault));
                row("Účet Webshare",ws.saved()?"ULOŽENÝ":"",()->account(ws));
                row("Skúsiť ukážku","",()->Panel.launch(activity,vault,dialog,new Fast.Video("Ukážka",Reader.DEMO,-1),false,true));
                row("Diagnostika","",()->context());
                row("Zavrieť nastavenia","",dialog::dismiss);
                break;
            case DISPLAY:
                section.setText("Stopy a zobrazenie");
                row("Rýchlo",modeState(0),()->setMode(0));
                row("Detail súboru",modeState(1),()->setMode(1));
                row("Overenie stôp",modeState(2),()->setMode(2));
                switchRow("Zvukové kodeky",prefs.audioCodecs(),()->{
                    prefs.cardDisplay(!prefs.audioCodecs(),prefs.filename());
                    navigate(Page.DISPLAY,3);
                });
                switchRow("Názov súboru",prefs.filename(),()->{
                    prefs.cardDisplay(prefs.audioCodecs(),!prefs.filename());
                    navigate(Page.DISPLAY,4);
                });
                switchRow("Filter RU/UA",prefs.filter(),()->{
                    if(!prefs.save(!prefs.filter()))Panel.error(activity,"Zmenu filtra sa nepodarilo uložiť.");
                    navigate(Page.DISPLAY,5);
                });
                row("Vymazať históriu","",()->confirm("Vymazať históriu?",
                    "Vymažú sa označenia naposledy prehrávaných zdrojov na tomto zariadení.",
                    "Vymazať",()->{prefs.clearRecent();Toast.makeText(activity,"História je vymazaná.",Toast.LENGTH_SHORT).show();}));
                row("Späť","",this::back);
                break;
            case MOBILE:
                section.setText("Prehrávanie z mobilu");
                row("Prehrať výber z mobilu","",this::play);
                row("Obnoviť QR kód","",()->{renewMobile();context();});
                row("Späť","",this::back);
                break;
            case CONFIRM:
                section.setText("Potvrdenie");
                row("Späť","",this::back);
                row(confirmAction,"",()->finishConfirmation(confirmed));
                if(alternate!=null)row(alternateAction,"",()->finishConfirmation(alternate));
                break;
        }
        for(int i=0;i<menu.getChildCount();i++){
            View item=menu.getChildAt(i);
            item.setNextFocusUpId(menu.getChildAt(Math.max(0,i-1)).getId());
            item.setNextFocusDownId(menu.getChildAt(Math.min(menu.getChildCount()-1,i+1)).getId());
            item.setNextFocusLeftId(item.getId());
            item.setNextFocusRightId(item.getId());
        }
        if(!menu.getChildAt(focus).requestFocus())context();
    }

    private void back(){
        if(page==Page.CONFIRM)navigate(previous,previousSelection);
        else if(page==Page.DISPLAY)navigate(Page.HOME,2);
        else if(page==Page.MOBILE)navigate(Page.HOME,0);
        else dialog.dismiss();
    }

    private void context(){
        detail.removeAllViews();
        livePrimary=null;
        liveSecondary=null;
        qr=null;
        footer.setText(page==Page.HOME?"↑ ↓  Pohyb     •     OK  Otvoriť     •     Späť  Zavrieť":
            "↑ ↓  Pohyb     •     OK  Vybrať     •     Späť  Predchádzajúca ponuka");
        switch(page){
            case DISPLAY: preview();break;
            case MOBILE: mobile();break;
            case CONFIRM:
                heading("POTVRDENIE",confirmTitle);
                paragraph(confirmMessage);
                break;
            case HOME: homeContext();break;
        }
        refresh();
    }

    private void heading(String category,String title){
        TextView tag=label(category,15,MINT,true);
        tag.setLetterSpacing(.10f);
        detail.addView(tag);
        TextView heading=label(title,35,TEXT,true);
        heading.setPadding(0,px(8),0,px(11));
        detail.addView(heading);
    }

    private void paragraph(String content){
        detail.addView(label(content,21,MUTED,false));
    }

    private TextView statusLine(int color){
        TextView status=label("",19,color,true);
        status.setPadding(0,px(15),0,0);
        detail.addView(status);
        return status;
    }

    private void homeContext(){
        switch(selected){
            case 0:
                heading("MOBIL A TV","Výber cez mobil");
                paragraph("Pripoj mobil k rovnakej Wi-Fi ako TV. Stlač OK a naskenuj QR kód. Po výbere videa na mobile spustíš prehrávanie na TV.");
                livePrimary=statusLine(MINT);
                break;
            case 1:
                heading("NUVIO","Zdroje v Nuviu");
                paragraph("Po zapnutí sa zdroje z pripojených účtov zobrazia pri tituloch v Nuviu.");
                livePrimary=statusLine(MINT);
                liveSecondary=statusLine(MUTED);
                break;
            case 2:
                preview();
                break;
            case 3:
                heading("ÚČET","Prihlásenie na TV");
                paragraph("TV odošle prihlasovacie údaje priamo na FastShare cez HTTPS a uloží zašifrovanú reláciu.");
                livePrimary=statusLine(MINT);
                break;
            case 4:
                heading("ÚČET","Webshare");
                paragraph(ws.saved()?"Stlačením OK môžeš odpojiť Webshare.":"Prihlás sa priamo na TV a zapni Zdroje v Nuviu. Prehrávanie závisí od oprávnení účtu Webshare.");
                livePrimary=statusLine(MINT);
                break;
            case 5:
                heading("UKÁŽKOVÉ VIDEO","Vyskúšaj prehrávanie");
                paragraph("Krátka ukážka sa prehrá v ExoPlayeri bez účtu FastShare.");
                break;
            case 6:
                heading("DIAGNOSTIKA","Posledný stav");
                paragraph("Stav vyhľadávania v Nuviu a namerané časy.");
                livePrimary=statusLine(MINT);
                liveSecondary=statusLine(MUTED);
                break;
            default:
                heading("NASTAVENIA","Návrat do Nuvia");
                paragraph("Stlač OK alebo Späť na ovládači.");
                break;
        }
    }

    private void badge(LinearLayout line,String title,int fill,int color){
        TextView text=label(title,17,color,true);
        text.setGravity(Gravity.CENTER);
        text.setPadding(px(11),0,px(11),0);
        text.setBackground(shape(fill,fill,6,1));
        LinearLayout.LayoutParams params=new LinearLayout.LayoutParams(-2,px(31));
        params.rightMargin=px(10);
        line.addView(text,params);
    }

    private void preview(){
        int savedMode=mode();
        int previewMode=page==Page.DISPLAY&&selected<3?selected:savedMode;
        heading("NÁHĽAD VÝSLEDKU","Karta zdroja v Nuviu");
        paragraph("Ukážkové údaje · "+MODES[previewMode]+
            (previewMode==savedMode?" (aktívny režim)":" (náhľad režimu)"));

        MediaInfo web=new MediaInfo(), file=null;
        if(previewMode>0){
            web.audio.addAll(Arrays.asList("SK","CZ","EN"));
            web.subs.add("SK");
            web.video="HEVC";
            web.hdr="HDR10";
            web.sound="E-AC-3";
            web.layout="5.1";
            web.fps="24 fps";
        }
        if(previewMode==2){
            file=new MediaInfo();
            file.audio.addAll(web.audio);
            file.subs.addAll(web.subs);
            file.video="HEVC";
            file.codecs.addAll(Arrays.asList("E-AC-3","AAC","E-AC-3"));
            file.layouts.addAll(Arrays.asList("5.1","2.0","5.1"));
        }
        Fast.Video video=new Fast.Video(SAMPLE,"sample=0",6_420_000_000L,2700);
        Cards.Pick sample=new Cards.Pick(video,2160,0,"",SAMPLE);
        sample.episode="S02E04";
        CardText.render(sample,web,file,prefs.audioCodecs(),prefs.filename());

        LinearLayout card=vertical();
        card.setBackground(shape(BACKGROUND,BORDER,14,1));
        card.setPadding(px(21),px(16),px(21),px(18));
        LinearLayout.LayoutParams params=new LinearLayout.LayoutParams(-1,-2);
        params.topMargin=px(20);
        params.bottomMargin=px(16);
        detail.addView(card,params);
        LinearLayout badges=new LinearLayout(activity);
        badges.setGravity(Gravity.CENTER_VERTICAL);
        badge(badges,"4K UHD",0xffffcf76,0xff3d2707);
        badge(badges,"HDR10",0xffe6c6fb,0xff372245);
        badge(badges,"HEVC",0xff2e4359,TEXT);
        TextView fusion=label("Odznaky Fusion",15,MUTED,false);
        badges.addView(fusion);
        card.addView(badges);
        TextView name=label(sample.name,22,TEXT,true);
        name.setPadding(0,px(9),0,0);
        card.addView(name);
        TextView meta=label(sample.label,18,MUTED,false);
        meta.setPadding(0,px(7),0,0);
        meta.setLineSpacing(px(3),1f);
        card.addView(meta);

        String description;
        if(page==Page.HOME||selected<3){
            description=previewMode==0?"Označenie jazyka vychádza z názvu súboru. Kodeky zvuku sa v tomto režime nenačítavajú.":
                previewMode==1?"Jazyky a technické údaje pochádzajú z verejného detailu súboru.":
                "TV číta hlavičky až štyroch súborov pri novom hľadaní. FastShare môže účtovať kredit.";
        }else if(selected==3){
            description="Kodeky sa zobrazia pri zdroji, ak sú dostupné. Zmena sa prejaví v ukážke aj vo výsledkoch.";
        }else if(selected==4){
            description="Pridá pôvodný názov súboru pod technické údaje.";
        }else if(selected==5){
            description="Skryje iba overené zdroje s výlučne RU/UA zvukom. Neznáma stopa alebo ďalší jazyk zdroj ponechá.";
        }else if(selected==6){
            description="Odstráni označenia naposledy prehrávaných zdrojov na tejto TV.";
        }else{
            description="Návrat do hlavných nastavení.";
        }
        paragraph(description);
    }

    private void mobile(){
        heading("MOBIL A TV","Naskenuj QR kód");
        LinearLayout pairing=new LinearLayout(activity);
        pairing.setGravity(Gravity.TOP);
        LinearLayout.LayoutParams pairingParams=new LinearLayout.LayoutParams(-1,-2);
        pairingParams.topMargin=px(12);
        detail.addView(pairing,pairingParams);
        qr=new ImageView(activity);
        qr.setImageBitmap(image);
        qr.setContentDescription("QR kód na výber videa v mobile");
        pairing.addView(qr,new LinearLayout.LayoutParams(px(225),px(225)));
        LinearLayout instructions=vertical();
        LinearLayout.LayoutParams instructionsParams=new LinearLayout.LayoutParams(0,-2,1);
        instructionsParams.leftMargin=px(23);
        pairing.addView(instructions,instructionsParams);
        instructions.addView(label("Použi rovnakú Wi-Fi ako TV. Na mobile vyber video a potvrď prehrávanie na TV.",21,MUTED,false));
        livePrimary=label("",19,MINT,true);
        livePrimary.setPadding(0,px(15),0,0);
        instructions.addView(livePrimary);
        liveSecondary=statusLine(TEXT);
        liveSecondary.setMaxLines(2);
        liveSecondary.setEllipsize(TextUtils.TruncateAt.END);
    }

    private void refresh(){
        if(page==Page.MOBILE){
            long remaining=Math.max(0,(expires-SystemClock.elapsedRealtime()+999)/1000);
            qr.setVisibility(image!=null&&remaining>0?View.VISIBLE:View.GONE);
            if(qr.getVisibility()==View.GONE){
                LinearLayout instructions=(LinearLayout)((LinearLayout)qr.getParent()).getChildAt(1);
                LinearLayout.LayoutParams params=(LinearLayout.LayoutParams)instructions.getLayoutParams();
                if(params.leftMargin!=0){params.leftMargin=0;instructions.setLayoutParams(params);}
            }
            if(pairing)livePrimary.setText("Pripravujem QR kód…");
            else if(web==null)livePrimary.setText("Lokálna sieť je nedostupná. Skontroluj Wi-Fi a obnov QR kód.");
            else if(remaining==0)livePrimary.setText("Platnosť QR kódu vypršala. Vyber Obnoviť QR kód.");
            else livePrimary.setText(String.format(Locale.ROOT,"Platnosť QR  %d:%02d",remaining/60,remaining%60));
            Fast.Video pending=prefs.pending;
            liveSecondary.setText(pending==null?"Zatiaľ nie je vybrané video.":"Vybrané video  ·  "+pending.title);
            return;
        }
        if(page!=Page.HOME)return;
        if(accountSaved!=vault.saved()||wsSaved!=ws.saved()){
            navigate(Page.HOME,selected);
            return;
        }
        switch(selected){
            case 0:
                livePrimary.setText(prefs.pending==null?"Box "+prefs.marker():"Výber z mobilu je pripravený");
                break;
            case 1:
                livePrimary.setText(prefs.cards()?"Zdroje sú zapnuté":"Zdroje sú vypnuté");
                liveSecondary.setText(prefs.cards()?prefs.report():"Stačí účet FastShare alebo Webshare.");
                break;
            case 3:
                livePrimary.setText(vault.saved()?"Relácia je uložená v TV":"Relácia zatiaľ nie je uložená");
                break;
            case 4:
                livePrimary.setText(ws.saved()?"Webshare je pripojený":"Webshare zatiaľ nie je pripojený");
                break;
            case 6:
                livePrimary.setText("FastShare "+(vault.saved()?"✓":"–")+"   ·   Webshare "+(ws.saved()?"✓":"–"));
                liveSecondary.setText(prefs.cards()?prefs.report():"Zdroje v Nuviu sú vypnuté.");
                break;
            default:
                break;
        }
    }

    private void startMobile(){
        if(!pairing&&(web==null||SystemClock.elapsedRealtime()>=expires))renewMobile();
    }

    private void renewMobile(){
        if(web!=null)web.close();
        web=null;
        image=null;
        pairing=true;
        final int request=++pairingRequest;
        new Thread(()->{
            Local attempt=null;
            Bitmap generated=null;
            try{
                attempt=new Local(Panel.lan(),prefs);
                generated=Panel.bitmap(attempt.link());
                attempt.start();
            }catch(Exception e){
                if(attempt!=null)attempt.close();
                attempt=null;
            }
            final Local server=attempt;
            final Bitmap code=generated;
            Panel.ui.post(()->{
                if(request!=pairingRequest||!dialog.isShowing()){
                    if(server!=null)server.close();
                    return;
                }
                pairing=false;
                web=server;
                image=server==null?null:code;
                expires=SystemClock.elapsedRealtime()+240000;
                if(page==Page.MOBILE)context();
            });
        },"FSD-mobile-pairing").start();
    }

    private int mode(){return Math.max(0,Math.min(2,prefs.metadata()));}
    private String modeState(int index){return mode()==index?"AKTÍVNY":"";}

    private void setMode(int index){
        if(index!=2){
            prefs.metadata(index);
            navigate(Page.DISPLAY,index);
        }else if(!vault.saved()){
            Panel.error(activity,"Najprv sa prihlás do FastShare.");
        }else if(mode()!=2){
            confirm("Čítať hlavičky videí?",
                "Pri každom novom hľadaní môže TV pred prehrávaním načítať časti až štyroch súborov. FastShare môže účtovať kredit. TV doplní chýbajúci jazyk, ak sa stopy a detail FastShare jednoznačne zhodujú.",
                "Zapnúť overenie",()->{prefs.metadata(2);navigate(Page.DISPLAY,2);});
        }
    }

    private void cards(){
        if(prefs.cards()){
            confirm("Vypnúť zdroje v Nuviu?",
                "Vypnutie vymaže históriu zdrojov na tejto TV a obnoví režim Detail súboru.",
                "Vypnúť zdroje",()->{prefs.cards(false);navigate(Page.HOME,1);});
        }else if(!vault.saved()&&!ws.saved()){
            navigate(Page.HOME,3);
            Toast.makeText(activity,"Vyber účet FastShare alebo Webshare.",Toast.LENGTH_LONG).show();
        }else{
            confirm("Zapnúť zdroje v Nuviu?",
                "TV načíta názvy titulov z TMDB a vyhľadá zdroje v pripojených úložiskách. Prehrávanie aj prednačítanie môžu čerpať kredit. Zvuk si vyberieš v Nuviu.",
                "Zapnúť zdroje",()->{prefs.cards(true);navigate(Page.HOME,1);});
        }
    }

    private void signIn(){
        login=Panel.login(activity,vault,dialog);
    }

    private void account(Vault account){
        if(!account.saved()){
            login=Panel.login(activity,account,dialog);
        }else{
            confirm("Odstrániť reláciu z TV?",
                "Odpojí sa účet "+(account.webshare?"Webshare":"FastShare")+" na tejto TV.","Odstrániť reláciu",
                ()->new Thread(()->{
                    try{
                        account.forget();
                        if(!vault.saved()&&!ws.saved())prefs.cards(false);
                        else {Bridge.stop();Details.clear();Lookup.live.clear();}
                        Panel.ui.post(()->{if(dialog.isShowing()&&page==Page.HOME)navigate(Page.HOME,selected);});
                    }catch(Exception e){
                        Panel.ui.post(()->Panel.error(activity,"Odstránenie sa nepodarilo."));
                    }
                },"FSD-account-remove").start());
        }
    }

    private void play(){
        Fast.Video selectedVideo=prefs.pending;
        if(selectedVideo==null){
            Toast.makeText(activity,"Naskenuj QR kód a vyber súbor.",Toast.LENGTH_SHORT).show();
        }else if(!vault.saved()){
            signIn();
        }else{
            confirm("Prehrať na TV?",selectedVideo.title+"\n\nPrehrávanie môže čerpať kredit FastShare.",
                "ExoPlayer",()->Panel.launch(activity,vault,dialog,selectedVideo,prefs.filter(),true),
                "Android",()->Panel.launch(activity,vault,dialog,selectedVideo,prefs.filter(),false));
        }
    }

    private void confirm(String title,String message,String action,Runnable run){
        confirm(title,message,action,run,null,null);
    }

    private void confirm(String title,String message,String action,Runnable run,String alternative,Runnable other){
        previous=page;
        previousSelection=selected;
        confirmTitle=title;
        confirmMessage=message;
        confirmAction=action;
        confirmed=run;
        alternateAction=alternative;
        alternate=other;
        navigate(Page.CONFIRM,0);
    }

    private void finishConfirmation(Runnable run){
        back();
        run.run();
    }
}
