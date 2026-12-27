package sk.fsd.v11;
import java.util.*;
import java.util.regex.*;

// Czech TV edits pair stories in a different order than the original series.
// Match the actual story, never convert a broadcast number arithmetically.
final class AnimatedBean {
    static boolean applies(Cards.Target t){
        return t.season>0&&(t.year==2002||t.year==0)&&
            (t.year==2002&&t.key.equals("mr bean")||
             t.key.matches("mr bean (?:the )?(?:animated(?: series)?|animovan[a-z]*(?: [a-z]+)*)"));
    }
    private static final Map<String,String> titles=new HashMap<>();
    private static void title(String en,String cz){titles.put(Cards.norm(en),Cards.norm(cz));}
    static {
        title("In the Wild","V divočině");title("Missing Teddy","Hledá se medvídek");
        title("No Parking","Místo k parkování");title("Mime Games","Mim a mimoň");
        title("Spring Clean","Jarní úklid");title("Birthday Bear","Méďovy narozeniny");
        title("The Mole","Krtek");title("Roadworks","Práce na silnici");title("The Sofa","Sofa");
        title("Nurse","Sestro");title("Dead Cat","A je po kočce");title("Gadget Kid","Malý technik");
        title("The Visitor","Návštěva");title("Goldfish","Zlatá rybka");title("Inventor","Vynálezce");
        title("Car Trouble","Potíže s autem");title("Restaurant","Restaurace");
        title("Hot Date","Žhavé rande");title("Wanted","Zatykač");title("Big TV","Velká televize");
        title("Keyboard Capers","Klavírní klání");title("Camping","Táboření");title("Chocks Away","Na plný plyn");
        title("Super Trolley","Super vozík");title("Magpie","Straka");title("Cat-Sitting","Kočka na hlídání");
        title("The Bottle","Láhev");title("Hopping Mad","Žáby a žabař");title("A Grand Invitation","Honorace");
        title("A Royal Makeover","Královská výzdoba");title("SuperMarrow","Super dýně");
        title("The Ball","Míček");title("Toothache","Bolest zubů");title("In the Pink","V růžové");
        title("Dinner for Two","Večeře pro dva");title("Treasure","Poklad");title("Homeless","Bez domova");
        title("Game Over","Konec hry");title("Special Delivery","Zvláštní zásilka");
        title("A Dog's Life","Psí život");title("Big Stink","Velký puch");
        title("Birthday Bother","Prokleté přání");title("Bed Bean","Vysněná postel");
        title("Spa Day","Den v lázních");title("Charity Bean","Charita podle Beana");
        title("Bean Encore","Potlesk pro Beana");title("Haunted House","Strašidelný dům");
        title("Running on Empty","S prázdnou nádrží");title("Bean Bug","Akce blecha");
        title("The Big Freeze","Krutý mráz");title("Scrapper Cleans Up","Rváč vítězem");
        title("Coach Trip","Výlet pro seniory");title("Save That Tree","Zachraňte strom");
        title("For Sale","Dům na prodej");title("A Car for Irma","Bourák pro Irmu");title("Trophy Bean","Vítěz bez trofeje");
    }
    private static final Pattern EDIT=Pattern.compile("mr bean (?:nove )?animovane pribehy (?:[ivx]+ [0-9]{1,3}|s[0-9]{2}e[0-9]{2} [0-9]{2} [0-9]{4} cz dab [0-9]{3,4}p) (.+)");
    static Match identify(Cards.Target t,String filename,long seconds){
        if(!applies(t)||t.episodeNames.isEmpty())return null;
        String raw=filename.substring(0,filename.lastIndexOf('.')).replaceFirst("(?i) *[(][0-9]{3,4}p_.*$","");
        String[] parts=raw.split(" +[-–] +");
        if(parts.length>2&&Cards.norm(parts[0]).equals("mr bean"))
            parts=Arrays.copyOfRange(parts,2,parts.length);
        if(parts.length>2)return null;
        Matcher edit=EDIT.matcher(Cards.norm(raw));
        if(!edit.matches())return null;
        String second=parts.length==2?Cards.norm(parts[1]):"";
        String all=edit.group(1);
        if(!second.isEmpty()&&!all.endsWith(" "+second))return null;
        String first=second.isEmpty()?all:all.substring(0,all.length()-second.length()-1);
        if(seconds>0&&(seconds<480||seconds>(second.isEmpty()?900:1620)||!second.isEmpty()&&seconds<960))return null;
        for(String name:t.episodeNames){
            String key=titles.getOrDefault(name,name);
            boolean joined=!second.isEmpty()&&titles.entrySet().stream().anyMatch(e->
                e.getValue().equals(first)&&name.startsWith(e.getKey()+" ")&&
                second.equals(titles.get(name.substring(e.getKey().length()+1))));
            if(joined||key.equals(first)||key.equals(second)||name.equals(all)){
                int part=joined||second.isEmpty()||name.equals(all)?0:key.equals(first)?1:2;
                return new Match(part==0?90:70,Cards.norm(raw).contains(" cz dab ")?" cz ":" ",part);
            }
        }
        return null;
    }
}
