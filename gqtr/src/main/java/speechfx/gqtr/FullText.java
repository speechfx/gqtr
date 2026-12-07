package speechfx.gqtr;

import java.util.List;
import java.util.function.Function;

// The .gqtr.full.txt export: the whole transcript as running text, then the whole
// translation, no timestamps. Segments join into one paragraph; a pause of
// PARAGRAPH_GAP_SEC or more between two segments starts a new paragraph.
final class FullText {
    static final double PARAGRAPH_GAP_SEC = 2.0;

    static String of(GqtrResult r, boolean translated){
        var sb = new StringBuilder();
        sb.append("----- Transcript").append(r.language() != null ? " (" + r.language() + ")" : "").append(" -----\n\n");
        sb.append(paragraphs(r.lines(), GqtrLine::text));
        if (translated){
            sb.append("\n\n----- Translation (").append(r.targetLanguage()).append(") -----\n\n");
            sb.append(paragraphs(r.lines(), GqtrLine::translation));
        }
        return sb.append('\n').toString();
    }

    static String paragraphs(List<GqtrLine> lines, Function<GqtrLine, String> text){
        var sb = new StringBuilder();
        GqtrLine prev = null;
        for (var l : lines){
            var t = text.apply(l);
            if (t == null || (t = t.strip()).isEmpty()) continue;
            if (prev != null) sb.append(l.start() - prev.end() >= PARAGRAPH_GAP_SEC ? "\n\n" : " ");
            sb.append(t);
            prev = l;
        }
        return sb.toString();
    }
}
