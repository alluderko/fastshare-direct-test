package sk.fsd.v11;

import java.util.*;
import java.util.regex.*;
import java.text.Normalizer;

public final class Language {
    private static String norm(String input) {
        return Normalizer.normalize(input, Normalizer.Form.NFD).replaceAll("\\p{M}+", "").toLowerCase(Locale.ROOT);
    }
    private static final Set<String> restricted = new HashSet<>(Arrays.asList(
      "ru","rus","russian","rusky","rustina","rustiny","ua","uk","ukr","ukrainian","ukrajinsky","ukrajincina","ukrajinstina"));
    // A nonempty, complete list of audio tracks is the only authoritative
    // input. Unknown languages, incomplete lists and subtitles never veto a file.
    public static boolean hide(Collection<String> audio, boolean complete) {
        if (!complete || audio == null || audio.isEmpty()) return false;
        for (String code:audio) {
            if (code==null || !restricted.contains(norm(code.trim()).split("[-_]",2)[0])) return false;
        }
        return true;
    }
    private static final Pattern ONLY = Pattern.compile("(?i)^(?:ru|rus|russian|ua|ukr|ukrainian)(?:[ +/,.-]+(?:ru|rus|russian|ua|ukr|ukrainian))*$");
    // Bare release tags aren't proof. Accept explicit, bracketed audio-only labels.
    private static final Pattern LABEL = Pattern.compile("[\\[(]\\s*(?:audio\\s*[:=]?\\s*([a-z +/,.-]+)\\s+only|only audio\\s*[:=]\\s*([a-z +/,.-]+)|(?:iba|len|pouze) zvuk\\s*[:=]\\s*([a-z +/,.-]+))\\s*[\\])]");
    public static boolean exclusiveLabel(String filename) {
        String s=norm(filename).replace('_',' ');
        Matcher m=LABEL.matcher(s);
        if (!m.find()) return false;
        String langs=m.group(1)!=null?m.group(1):m.group(2)!=null?m.group(2):m.group(3);
        if (!ONLY.matcher(langs.trim()).matches()) return false;
        String rest=s.substring(0,m.start())+" "+s.substring(m.end());
        return !Pattern.compile("\\b(?:[a-z]{2,3}|multi\\d*|dual|audio|dabing|original|english|slovak|czech|german|french|spanish|italian|polish|hungarian|japanese|korean|chinese)\\b").matcher(rest.replaceFirst("\\.[a-z0-9]{2,5}$","")).find();
    }
}
