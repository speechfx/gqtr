package speechfx.groq;

import java.util.*;

// Stitch per-chunk transcriptions into one, offsetting each chunk's timestamps.
public final class Merge {
    private Merge(){}

    public static GroqTranscription stitch(List<Interval> chunks, List<GroqTranscription> parts){
        var segs = new ArrayList<Segment>();
        var words = new ArrayList<Word>();
        var text = new StringBuilder();
        var dur = 0.0; var lang = (String) null; var id = 0;
        for (var i = 0; i < parts.size(); i++){
            var pt = parts.get(i);
            if (pt == null) continue;
            var off = chunks.get(i).start();
            if (lang == null) lang = pt.language();
            dur = Math.max(dur, chunks.get(i).end());
            if (pt.segments() != null) for (var s : pt.segments())
                segs.add(new Segment(id++, s.start()+off, s.end()+off, s.text(),
                        s.avgLogprob(), s.noSpeechProb(), s.compressionRatio()));
            if (pt.words() != null) for (var w : pt.words())
                words.add(new Word(w.word(), w.start()+off, w.end()+off));
            var t = pt.text() == null ? "" : pt.text().strip();
            if (!t.isEmpty()){ if (text.length() > 0) text.append(' '); text.append(t); }
        }
        return new GroqTranscription("transcribe", lang, dur, text.toString(),
                segs, words.isEmpty() ? null : words);
    }
}
