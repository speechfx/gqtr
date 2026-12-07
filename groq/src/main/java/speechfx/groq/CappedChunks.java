package speechfx.groq;

import module java.base;

// Silence gaps predict a chunk's length, not its FLAC size: a chunk that comes out over the upload cap is cut in two.
public final class CappedChunks {
    private CappedChunks(){}

    public static List<Interval> split(Interval c, List<Interval> silences){
        var half = c.len() / 2;
        var cut = Chunker.bestCut(silences, c.start() + half * 0.5, c.end() - half * 0.5, c.start() + half);
        if (cut < 0) cut = c.start() + half;
        return List.of(new Interval(c.start(), cut), new Interval(cut, c.end()));
    }
}
