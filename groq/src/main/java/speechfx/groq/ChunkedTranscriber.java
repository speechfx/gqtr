package speechfx.groq;

import java.nio.file.*;
import java.util.*;

public final class ChunkedTranscriber {
    final GroqClient client; final String model, lang, initialPrompt; final boolean keepFlac, words;
    final double silenceDb, minSilence, maxChunkSec, dropSilence, capMb;

    public ChunkedTranscriber(GroqClient client, String model, String lang, String initialPrompt,
                              boolean keepFlac, boolean words, double silenceDb, double minSilence,
                              double maxChunkSec, double dropSilence, double capMb){
        this.client = client; this.model = model; this.lang = lang; this.initialPrompt = initialPrompt;
        this.keepFlac = keepFlac; this.words = words; this.silenceDb = silenceDb;
        this.minSilence = minSilence; this.maxChunkSec = maxChunkSec; this.dropSilence = dropSilence; this.capMb = capMb;
    }

    public GroqTranscription run(Path input, double dur) throws Exception {
        var v0 = System.nanoTime();
        var silences = SilenceDetector.detect(input, silenceDb, minSilence);
        var tVad = (System.nanoTime()-v0)/1e9;
        var target = maxChunkSec * 0.9;
        var chunks = new ArrayList<>(dropSilence > 0
                ? SpeechChunker.chunks(dur, silences, dropSilence, target, maxChunkSec)
                : Chunker.chunks(dur, silences, target, maxChunkSec));
        var kept = chunks.stream().mapToDouble(Interval::len).sum();
        Log.info(String.format("VAD %.1fs -> %d silence gaps -> %d chunk(s); %.0fs speech%s",
                tVad, silences.size(), chunks.size(), kept,
                dropSilence > 0 ? String.format(" (dropped %.0fs dead-air)", dur-kept) : ""));

        var parts = new ArrayList<GroqTranscription>();
        var prompt = initialPrompt;                       // #1: carry context across seams
        double tExtract = 0, tAsr = 0;
        for (var i = 0; i < chunks.size(); i++){
            var c = chunks.get(i);
            var cf = input.resolveSibling(input.getFileName()+".chunk"+i+".flac");
            var e0 = System.nanoTime();
            Audio.extractFlac(input, c.start(), c.end(), cf);
            tExtract += (System.nanoTime()-e0)/1e9;
            if (Files.size(cf) > capMb * 1_048_576 && c.len() > 2){
                var halves = CappedChunks.split(c, silences);
                Log.warn(String.format("chunk %d is %.2fMB, over the %.1fMB cap; splitting it", i+1, Files.size(cf)/1_048_576.0, capMb));
                chunks.set(i, halves.get(0));
                chunks.add(i+1, halves.get(1));
                Files.delete(cf);
                i--;
                continue;
            }
            Log.info(String.format("chunk %d/%d [%.1f-%.1fs] %.2fMB -> Groq",
                    i+1, chunks.size(), c.start(), c.end(), Files.size(cf)/1_048_576.0));
            var a0 = System.nanoTime();
            var pt = client.transcribe(cf, model, lang, prompt, words);
            tAsr += (System.nanoTime()-a0)/1e9;
            parts.add(pt);
            prompt = tail(pt.text());
            if (!keepFlac) Files.deleteIfExists(cf);
        }
        Log.info(String.format("perf: vad=%.1fs  ffmpeg-extract=%.1fs  groq-asr=%.1fs (%.0fx realtime)",
                tVad, tExtract, tAsr, dur/Math.max(tAsr,0.01)));
        return Merge.stitch(chunks, parts);
    }

    // Tail of previous chunk -> next chunk's prompt. Groq caps the prompt at 896
    // UTF-8 BYTES (Tamil = 3 bytes/char), so trim by byte budget, not char count.
    static String tail(String text){
        if (text == null) return null;
        var t = text.strip();
        var max = 800; var bytes = 0; var i = t.length();
        while (i > 0){
            var ch = t.charAt(i-1);
            var b = ch < 0x80 ? 1 : ch < 0x800 ? 2 : 3;
            if (bytes + b > max) break;
            bytes += b; i--;
        }
        return t.substring(i);
    }
}
