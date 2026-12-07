package speechfx.groq;

import java.util.*;

// Turn silence gaps into chunk ranges: cut inside the best silence near the
// target length, never exceeding maxSec; hard-cut only if speech is continuous.
public final class Chunker {
    private Chunker(){}

    public static List<Interval> chunks(double total, List<Interval> silences,
                                        double targetSec, double maxSec){
        var out = new ArrayList<Interval>();
        var cur = 0.0;
        while (total - cur > maxSec){
            var cut = bestCut(silences, cur + targetSec * 0.5, cur + maxSec, cur + targetSec);
            if (cut < 0) cut = cur + maxSec;
            out.add(new Interval(cur, cut));
            cur = cut;
        }
        out.add(new Interval(cur, total));
        return out;
    }

    // Prefer the longest silence whose midpoint lands in [lo,hi], nudged toward ideal.
    static double bestCut(List<Interval> silences, double lo, double hi, double ideal){
        double best = -1, bestScore = -1;
        for (var s : silences){
            var m = s.mid();
            if (m < lo || m > hi) continue;
            var score = s.len() - Math.abs(m - ideal) * 0.01;
            if (score > bestScore){ bestScore = score; best = m; }
        }
        return best;
    }
}
