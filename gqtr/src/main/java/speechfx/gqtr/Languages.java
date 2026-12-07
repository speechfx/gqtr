package speechfx.gqtr;

import java.util.Locale;

// Compares language names as Groq and the user write them: Whisper reports a name
// ("English", "Tamil"), --src-lang takes an ISO code ("ta"), and the target
// language may be either ("English", "en").
final class Languages {

    static boolean same(String a, String b){
        var x = iso(a);
        var y = iso(b);
        return x != null && x.equals(y);
    }

    // ISO-639 code for a name or code, or null when unknown.
    static String iso(String s){
        if (s == null || s.isBlank()) return null;
        var t = s.strip().toLowerCase(Locale.ROOT);
        for (var code : Locale.getISOLanguages()){
            var loc = Locale.of(code);
            if (t.equals(code) || t.equals(loc.getISO3Language())
                    || t.equals(loc.getDisplayLanguage(Locale.ENGLISH).toLowerCase(Locale.ROOT))) return code;
        }
        return null;
    }
}
