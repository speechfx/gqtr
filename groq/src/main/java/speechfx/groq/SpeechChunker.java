package speechfx.groq;

import java.util.*;

// VAD silence-skip chunking: silences >= dropSil are DROPPED (never uploaded),
// leaving contiguous speech spans (short internal pauses kept for context).
// Long spans are split at the longest internal silence. Chunks stay in original
// time (plain offset later) — no concatenation, no timestamp remap headaches.
public final class SpeechChunker {
    private SpeechChunker(){}

    public static List<Interval> chunks(double total, List<Interval> silences,
                                        double dropSil, double targetSec, double maxSec){
        var kept = keptSpans(total, silences, dropSil);
        var out = new ArrayList<Interval>();
        for (var k : kept){
            if (k.len() <= maxSec){ out.add(k); continue; }
            var cur = k.start();
            while (k.end() - cur > maxSec){
                var cut = Chunker.bestCut(silences, cur + targetSec*0.5, cur + maxSec, cur + targetSec);
                if (cut <= cur || cut >= k.end()) cut = cur + maxSec;
                out.add(new Interval(cur, cut));
                cur = cut;
            }
            out.add(new Interval(cur, k.end()));
        }
        return out;
    }

    // Complement of the dropped (long) silences within [0,total].
    static List<Interval> keptSpans(double total, List<Interval> silences, double dropSil){
        var kept = new ArrayList<Interval>();
        var cur = 0.0;
        for (var s : silences){
            if (s.len() < dropSil) continue;
            if (s.start() > cur) kept.add(new Interval(cur, s.start()));
            cur = Math.max(cur, s.end());
        }
        if (cur < total) kept.add(new Interval(cur, total));
        return kept;
    }
}
