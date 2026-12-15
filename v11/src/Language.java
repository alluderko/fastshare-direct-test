package sk.fsd.v11;

import java.util.*;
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
}
