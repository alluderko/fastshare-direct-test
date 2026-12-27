package sk.fsd.v11;
import java.util.*;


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
        title("No Pets","Domácí mazlíčci");title("Ray of Sunshine","Sluneční paprsek");
        title("A Day in Bed","Den v posteli");title("Cat Chaos","Hledá se Rváč");title("Stick It","Co frčí");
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
    // Offline aliases for existing Czech releases. No file matching or numbering here.
    static void aliases(Cards.Target t){
        if(!applies(t))return;
        t.alias("Mr Bean animovane pribehy");
        t.alias("Mr Bean nove animovane pribehy");
        for(String name:new ArrayList<>(t.episodeNames)){
            String translated=titles.get(name);
            if(translated!=null)t.episodeNames.add(translated);
            for(Map.Entry<String,String> e:titles.entrySet())if(name.startsWith(e.getKey()+" ")){
                String other=titles.get(name.substring(e.getKey().length()+1));
                if(other!=null)t.episodeNames.add(e.getValue()+" "+other);
            }
        }
    }
}
