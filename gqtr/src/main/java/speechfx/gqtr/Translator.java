package speechfx.gqtr;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.regex.Pattern;
import speechfx.groq.*;

// Index-tagged translation via Groq chat (gpt-oss-120b). The model silently drops
// some [n] entries on large batches, so this runs multiple passes
// pass 1 translates everything, later passes re-request only
// the lines still missing a translation — in smaller batches — until none remain
// or a pass makes no progress. Empty source lines are never counted as missing.
public final class Translator {
    private Translator(){}
    static final int FIRST_BATCH = 25, RETRY_BATCH = 8, MAX_PASSES = 4;
    static final double TEMPERATURE = 0.1;
    static final Pattern MARK = Pattern.compile("\\[(\\d+)\\]");

    public static List<GqtrLine> translate(List<GqtrLine> lines, String lang, String model,
                                           GroqChatClient chat) throws IOException {
        var system = systemPrompt(lang);
        var out = new ArrayList<>(lines);
        var pending = pendingIndices(out);
        var total = pending.size();

        for (var pass = 1; pass <= MAX_PASSES && !pending.isEmpty(); pass++){
            var batch = pass == 1 ? FIRST_BATCH : RETRY_BATCH;
            var filled = translatePass(out, pending, system, model, chat, batch);
            var still = pendingIndices(out);
            Log.info(String.format("translation pass %d: filled %d, %d/%d still missing",
                    pass, filled, still.size(), total));
            if (filled == 0) break;                 // no progress -> stop retrying
            pending = still;
        }
        if (!pending.isEmpty())
            Log.warn(pending.size() + "/" + total + " line(s) left untranslated after " + MAX_PASSES + " passes");
        return out;
    }

    // Original-line indices that still need a translation (non-blank source, no translation yet).
    static List<Integer> pendingIndices(List<GqtrLine> out){
        var idx = new ArrayList<Integer>();
        for (var i = 0; i < out.size(); i++){
            var l = out.get(i);
            if (l.translation() == null && l.text() != null && !l.text().isBlank()) idx.add(i);
        }
        return idx;
    }

    // Translate the given original indices in batches; write results back into `out`. Returns count filled.
    static int translatePass(List<GqtrLine> out, List<Integer> indices, String system,
                             String model, GroqChatClient chat, int batchSize) throws IOException {
        var filled = 0;
        for (var s = 0; s < indices.size(); s += batchSize){
            var e = Math.min(s + batchSize, indices.size());
            var batch = indices.subList(s, e);
            var reply = chat.complete(model, system, buildUser(out, batch), TEMPERATURE);
            var map = parseIndexed(reply);
            for (var j = 0; j < batch.size(); j++){
                var tr = map.get(j + 1);
                if (tr != null && !tr.isBlank()){
                    var oi = batch.get(j);
                    out.set(oi, out.get(oi).withTranslation(tr));
                    filled++;
                }
            }
        }
        return filled;
    }

    // Number the batch locally 1..k (mapped back to original indices by the caller).
    static String buildUser(List<GqtrLine> out, List<Integer> batch){
        var sb = new StringBuilder();
        for (var j = 0; j < batch.size(); j++){
            var t = out.get(batch.get(j)).text().replaceAll("\\s+", " ").trim();
            sb.append("[").append(j + 1).append("] ").append(t).append("\n");
        }
        return sb.toString();
    }

    // Split the reply at [n] markers so a translation spanning multiple lines stays intact.
    static Map<Integer,String> parseIndexed(String reply){
        var map = new LinkedHashMap<Integer,String>();
        if (reply == null) return map;
        var m = MARK.matcher(reply);
        var nums = new ArrayList<Integer>();
        var textStart = new ArrayList<Integer>();
        var markStart = new ArrayList<Integer>();
        while (m.find()){ nums.add(Integer.parseInt(m.group(1))); textStart.add(m.end()); markStart.add(m.start()); }
        for (var i = 0; i < nums.size(); i++){
            var to = i + 1 < nums.size() ? markStart.get(i + 1) : reply.length();
            map.put(nums.get(i), reply.substring(textStart.get(i), to).trim());
        }
        return map;
    }

    static String systemPrompt(String lang){
        return resource("/prompts/translate-system.txt").replace("{LANG}", lang);
    }

    static String resource(String path){
        try (var in = Translator.class.getResourceAsStream(path)){
            if (in == null) throw new IOException("resource not found: " + path);
            return new String(in.readAllBytes(), StandardCharsets.UTF_8).trim();
        } catch (IOException e){ throw new UncheckedIOException(e); }
    }
}
