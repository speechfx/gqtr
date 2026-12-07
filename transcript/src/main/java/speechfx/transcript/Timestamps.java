package speechfx.transcript;

// Timestamp formatting/parsing for exports. Produces stable
// HH:MM:SS.mmm (standard) and HH:MM:SS,mmm (SRT). Parses colon-separated
// or plain-second strings; returns the original on failure.
public final class Timestamps {
    private Timestamps(){}

    public static String standard(double sec){
        var ms = Math.round(sec * 1000);
        var h = ms / 3_600_000; ms %= 3_600_000;
        var m = ms / 60_000;    ms %= 60_000;
        var s = ms / 1000;      ms %= 1000;
        return String.format("%02d:%02d:%02d.%03d", h, m, s, ms);
    }

    public static String srt(double sec){ return standard(sec).replace('.', ','); }

    // Parses "HH:MM:SS.mmm", "MM:SS.mmm", "SS.mmm", "123.4", and the colon-before-ms
    // variant "HH:MM:SS:mmm" (4 colon groups -> last group is milliseconds). -1 if unparseable.
    public static double parse(String t){
        if (t == null) return -1;
        t = t.trim().replace(',', '.');
        if (t.isEmpty()) return -1;
        try {
            var parts = t.split(":");
            if (parts.length >= 4){                 // H:M:S:mmm — last group is milliseconds
                var sec = 0.0;
                for (var i = 0; i < parts.length - 1; i++) sec = sec * 60 + Double.parseDouble(parts[i]);
                return sec + Double.parseDouble(parts[parts.length - 1]) / 1000.0;
            }
            var sec = 0.0;
            for (var p : parts) sec = sec * 60 + Double.parseDouble(p);
            return sec;
        } catch (NumberFormatException e){ return -1; }
    }

    public static String normalize(String t){
        var s = parse(t);
        return s < 0 ? t : standard(s);
    }

    public static String normalizeSrt(String t){
        var s = parse(t);
        return s < 0 ? "00:00:00,000" : srt(s);
    }
}
