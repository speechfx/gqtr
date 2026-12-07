package speechfx.gqtr;

import java.nio.file.*;
import speechfx.groq.*;

// Full-file vs silence-chunked transcription decision (FLAC ~0.0305 MB/s bounds
// the fit under the per-file cap). Mirrors the moved lib's GroqTranscribe flow.
public final class Transcribe {
    private Transcribe(){}
    static final double MB_PER_SEC_FLAC = 0.0305;

    public static GroqTranscription run(GroqClient client, Path input, String model, String langHint,
            String initialPrompt, double capMb, double maxChunkSec, double silenceDb, double minSilence) throws Exception {
        var dur = Audio.durationSeconds(input);
        var chunk = dur > 0 && dur > capMb / MB_PER_SEC_FLAC;
        Log.info(String.format("input ~%.1fs; %s mode (%s)", dur, chunk ? "chunked" : "full-file", model));
        if (chunk){
            return new ChunkedTranscriber(client, model, langHint, initialPrompt, false, false,
                    silenceDb, minSilence, maxChunkSec, 0, capMb).run(input, dur);
        }
        var flac = input.resolveSibling(input.getFileName() + ".16k.flac");
        Audio.toFlac16kMono(input, flac);
        try {
            if (Files.size(flac) > capMb * 1_048_576)
                return new ChunkedTranscriber(client, model, langHint, initialPrompt, false, false,
                        silenceDb, minSilence, Math.min(maxChunkSec, dur / 2), 0, capMb).run(input, dur);
            return client.transcribe(flac, model, langHint, initialPrompt, false);
        }
        finally { Files.deleteIfExists(flac); }
    }
}
