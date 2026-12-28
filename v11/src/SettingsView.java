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
    private final TextView path, section, footer;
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
    private String sktTest="";
    private Thread sktWorker;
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
        root=vertical();
        root.setBackgroundColor(BACKGROUND);
        root.setPadding(px(55),px(30),px(55),px(27));
        path=label("",19,MINT,true);
        path.setSingleLine(true);
        path.setGravity(Gravity.CENTER_VERTICAL);
        root.addView(path,new LinearLayout.LayoutParams(-1,px(31)));
        LinearLayout brand=new LinearLayout(activity);
        brand.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams header=new LinearLayout.LayoutParams(-1,px(58));
        header.bottomMargin=px(14);
        root.addView(brand,header);
        section=label("",40,TEXT,true);
        section.setSingleLine(true);
        brand.addView(section,new LinearLayout.LayoutParams(0,-2,1));
        TextView version=label(Release.VERSION,17,MINT,true);
        version.setPadding(px(15),px(7),px(15),px(7));
        version.setBackground(shape(PANEL,BORDER,8,1));
        brand.addView(version);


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
        dialog.setOnKeyListener((d,key,event)->{
            if(key==KeyEvent.KEYCODE_DPAD_RIGHT){
                View current=menu.getFocusedChild();
                if(current==null||current.getTag()!=Kind.SUBMENU)return false;
                if(event.getAction()==KeyEvent.ACTION_UP&&!event.isCanceled())current.performClick();
                return true;
            }
            if(page==Page.HOME||(key!=KeyEvent.KEYCODE_BACK&&key!=KeyEvent.KEYCODE_DPAD_LEFT))return false;
            if(event.getAction()==KeyEvent.ACTION_UP&&!event.isCanceled())back();
            return true;
        });

        dialog.setContentView(root);
        dialog.setOnDismissListener(d->{
            Panel.ui.removeCallbacks(tick);
            if(sktWorker!=null)sktWorker.interrupt();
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

    private enum Kind { SUBMENU, MODE, SWITCH, ACTION, BACK, INFO }

    private void row(String name,String value,Runnable action){
        row(Kind.ACTION,name,value,false,action);
    }

    private void submenu(String name,Runnable action){
        row(Kind.SUBMENU,name,"",false,action);
    }

    private void backRow(){
        row(Kind.BACK,"Späť na "+(page==Page.CONFIRM?"predošlú ponuku":"hlavnú ponuku"),"",false,this::back);
    }

    private void modeRow(int index){
        boolean active=mode()==index;
        row(Kind.MODE,MODES[index],active?"AKTÍVNY":"",active,()->setMode(index));
    }

    private void switchRow(String name,boolean enabled,Runnable action){
        row(Kind.SWITCH,name,enabled?"ÁNO":"NIE",enabled,action);
    }

    private TextView marker(String symbol,int color){
        TextView mark=label(symbol,26,color,true);
        mark.setTextColor(rowText(color));
        mark.setDuplicateParentStateEnabled(true);
        mark.setGravity(Gravity.CENTER_VERTICAL);
        return mark;
    }

    private void row(Kind kind,String name,String value,boolean enabled,Runnable action){
        final int index=menu.getChildCount();
        LinearLayout item=new LinearLayout(activity);
        item.setId(View.generateViewId());
        item.setGravity(Gravity.CENTER_VERTICAL);
        item.setPadding(px(14),0,px(14),0);
        item.setFocusable(true);
        item.setTag(kind);
        String description=kind==Kind.SUBMENU?name+", podponuka":value.isEmpty()?name:name+", "+value;
        item.setContentDescription(description);
        item.setBackground(rowBackground());
        if(kind==Kind.BACK)item.addView(marker("←",MINT),new LinearLayout.LayoutParams(px(37),-2));
        if(kind==Kind.MODE)item.addView(marker(enabled?"●":"○",enabled?MINT:MUTED),new LinearLayout.LayoutParams(px(34),-2));
        TextView title=label(name,21,TEXT,true);
        title.setTextColor(rowText(TEXT));
        title.setDuplicateParentStateEnabled(true);
        title.setSingleLine(true);
        item.addView(title,new LinearLayout.LayoutParams(0,-2,1));
        if(kind==Kind.SUBMENU){
            item.addView(marker("›",MINT),new LinearLayout.LayoutParams(px(20),-2));
        }else if(kind==Kind.SWITCH){
            TextView track=label(enabled?"●":"○",18,enabled?INK:MUTED,true);
            track.setGravity(Gravity.CENTER_VERTICAL|(enabled?Gravity.RIGHT:Gravity.LEFT));
            track.setPadding(px(5),0,px(5),0);
            track.setBackground(shape(enabled?MINT:BACKGROUND,enabled?INK:BORDER,15,2));
            item.addView(track,new LinearLayout.LayoutParams(px(47),px(26)));
        }else if(!value.isEmpty()){
            TextView status=label(value,15,MINT,true);
            status.setTextColor(rowText(MINT));
            status.setDuplicateParentStateEnabled(true);
            status.setPadding(px(10),0,0,0);
            item.addView(status);
        }
        LinearLayout.LayoutParams params=new LinearLayout.LayoutParams(-1,px(page==Page.HOME||page==Page.DISPLAY?49:55));
        if(index>0)params.topMargin=px(6);
        menu.addView(item,params);
        item.setOnFocusChangeListener((view,focused)->{
            if(focused){selected=index;context();}
        });
        if(action!=null)item.setOnClickListener(v->action.run());
    }

    private void navigate(Page target,int focus){
        page=target;
        selected=focus;
        accountSaved=vault.saved();wsSaved=ws.saved();
        menu.removeAllViews();
        String trail="NuvioCine";
        if(target!=Page.HOME)trail+="   /   Nastavenia";
        if(target==Page.CONFIRM){
            if(previous==Page.DISPLAY)trail+="   /   Stopy a zobrazenie";
            if(previous==Page.MOBILE)trail+="   /   Prehrávanie z mobilu";
        }
        path.setText(trail);
        switch(target){
            case HOME:
                section.setText("Nastavenia pre TV");
                submenu("Prehrať z mobilu",()->{startMobile();navigate(Page.MOBILE,0);});
                switchRow("Zdroje v Nuviu",prefs.cards(),this::cards);
                submenu("Stopy a zobrazenie",()->navigate(Page.DISPLAY,mode()));
                row("Účet FastShare",vault.saved()?"ULOŽENÝ":"",()->account(vault));
                row("Účet Webshare",ws.saved()?"ULOŽENÝ":"",()->account(ws));
                row("Skúsiť ukážku","",()->Panel.launch(activity,vault,dialog,new Fast.Video("Ukážka",Reader.DEMO,-1),false,true));
                row(Kind.INFO,"Diagnostika","TEST SKT",false,this::testSkt);
                switchRow("SKTorrent Online",prefs.skt(),()->{
                    prefs.skt(!prefs.skt());
                    navigate(Page.HOME,7);
                });
                row("Zavrieť nastavenia","",dialog::dismiss);
                break;
            case DISPLAY:
                section.setText("Stopy a zobrazenie");
                for(int i=0;i<MODES.length;i++)modeRow(i);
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
                switchRow("Formát a FPS",prefs.format(),()->{
                    prefs.format(!prefs.format());
                    navigate(Page.DISPLAY,7);
                });
                backRow();
                break;
            case MOBILE:
                section.setText("Prehrávanie z mobilu");
                row("Prehrať výber z mobilu","",this::play);
                row("Obnoviť QR kód","",()->{renewMobile();context();});
                backRow();
                break;
            case CONFIRM:
                section.setText("Potvrdenie");
                backRow();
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
        Kind kind=(Kind)menu.getChildAt(selected).getTag();
        String hint;
        switch(kind){
            case SUBMENU: hint="OK alebo →  Otvoriť";break;
            case MODE: hint=selected==mode()?"Aktívny režim":"OK  Vybrať režim";break;
            case SWITCH: hint="OK  Prepnúť";break;
            case BACK: hint="OK  Vrátiť sa";break;
            case INFO: hint="OK  Otestovať SKTorrent Online";break;
            default: hint=page==Page.CONFIRM?"OK  Potvrdiť":"OK  Vykonať";
        }
        footer.setText("↑ ↓  Pohyb     •     "+hint+"     •     "+
            (page==Page.HOME?"Späť  Zavrieť":"← alebo Späť  Predchádzajúca ponuka"));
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
                paragraph("Po zapnutí sa zdroje zo zapnutých služieb zobrazia pri tituloch v Nuviu.");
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
                paragraph("OK otestuje SKTorrent Online na filme Elf (2003) bez prihlásenia. Overí dostupnosť MP4 bez spustenia filmu a zápisu do histórie.");
                livePrimary=statusLine(MINT);
                liveSecondary=statusLine(MUTED);
                break;
            case 7:
                heading("ZDROJ","SKTorrent Online");
                paragraph("Vyhľadáva názvy filmov a epizód na online.sktorrent.eu. Do spoločného zoznamu pridá dostupné videá bez torrentového klienta. 🟢 SKT");
                break;
            default:
                heading("NASTAVENIA","Návrat do Nuvia");
                paragraph("Stlač OK alebo Späť na ovládači.");
                break;
        }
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
        sample.last=true;
        sample.detail=web;
        CardText.render(sample,web,file,prefs.audioCodecs(),prefs.filename());

        LinearLayout card=vertical();
        card.setBackground(shape(BACKGROUND,BORDER,14,1));
        card.setPadding(px(21),px(16),px(21),px(18));
        LinearLayout.LayoutParams params=new LinearLayout.LayoutParams(-1,-2);
        params.topMargin=px(20);
        params.bottomMargin=px(16);
        detail.addView(card,params);
        if(prefs.format())CardText.format(sample);
        TextView name=label(sample.name,21,TEXT,true);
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
            description=selected==7?"Zobrazí formát súboru a dostupnú snímkovú frekvenciu na samostatnom riadku.":"Návrat do hlavných nastavení.";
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

    private void testSkt(){
        if(sktWorker!=null)return;
        sktTest="SKT · testujem spojenie…";
        refresh();
        sktWorker=new Thread(()->{
            String result=Skt.test();
            Panel.ui.post(()->{
                sktWorker=null;
                if(dialog.isShowing()){
                    sktTest=result;
                    if(page==Page.HOME&&selected==6)refresh();
                }
            });
        },"NuvioCine-SKT-test");
        sktWorker.start();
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
                liveSecondary.setText(prefs.cards()?prefs.report():"Zapni SKTorrent Online alebo pripoj účet.");
                break;
            case 3:
                livePrimary.setText(vault.saved()?"Relácia je uložená v TV":"Relácia zatiaľ nie je uložená");
                break;
            case 4:
                livePrimary.setText(ws.saved()?"Webshare je pripojený":"Webshare zatiaľ nie je pripojený");
                break;
            case 6:
                livePrimary.setText("FastShare "+(vault.saved()?"✓":"–")+"   ·   Webshare "+(ws.saved()?"✓":"–")+"   ·   SKT "+(prefs.skt()?"✓":"–"));
                liveSecondary.setText(sktTest.isEmpty()?(prefs.cards()?prefs.report():"Zdroje v Nuviu sú vypnuté."):sktTest);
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
        }else if(!vault.saved()&&!ws.saved()&&!prefs.skt()){
            navigate(Page.HOME,3);
            Toast.makeText(activity,"Vyber účet FastShare alebo Webshare.",Toast.LENGTH_LONG).show();
        }else{
            confirm("Zapnúť zdroje v Nuviu?",
                "TV načíta názvy titulov z TMDB a vyhľadá zdroje v zapnutých službách vrátane SKTorrent Online, ak je povolený. Prehrávanie aj prednačítanie môžu čerpať kredit. Zvuk si vyberieš v Nuviu.",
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
                        if(!vault.saved()&&!ws.saved()&&!prefs.skt())prefs.cards(false);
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
