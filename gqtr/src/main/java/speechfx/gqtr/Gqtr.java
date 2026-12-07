package speechfx.gqtr;

import java.nio.file.*;
import java.util.*;
import java.util.concurrent.Callable;
import com.fasterxml.jackson.databind.ObjectMapper;
import picocli.CommandLine;
import picocli.CommandLine.*;
import speechfx.groq.*;
import speechfx.transcript.*;

@Command(name="gqtr", mixinStandardHelpOptions=true, versionProvider=GqtrVersion.class,
        footer={"", "gqtr install   put this gqtr.exe on your PATH (gqtr install --help)",
                "gqtr update    move to the newest release (gqtr update --help)"},
        description="Groq Whisper transcription + gpt-oss translation for a local media file; exports JSON/TXT/XLSX/SRT.")
public final class Gqtr implements Callable<Integer> {

    @Parameters(index="0", arity="0..1", description="Input media file (audio/video; any ffmpeg-readable format)")
    Path input;

    @Option(names={"-tr","--transcribe"}, description="Transcribe only (skip translation)")
    boolean transcribeOnly;
    @Option(names="--no-translate", description="Alias for --transcribe")
    boolean noTranslate;

    @Option(names={"-l","--lang","--to"}, description="Target translation language (default: settings / English)")
    String lang;
    @Option(names="--asr-model", description="Groq transcription model (default: settings / whisper-large-v3)")
    String asrModel;
    @Option(names="--tx-model", description="Groq translation model (default: settings / openai/gpt-oss-120b)")
    String txModel;
    @Option(names={"-k","--keys"}, description="Groq key file, .xml or .jsonl (default: ~/speechfx/keys/groq_keys.xml)")
    Path keysFile;

    @Option(names={"--src-lang","--from"}, description="Source audio language for ASR (ISO-639-1, e.g. te/hi/ta); improves accuracy and prevents long-form drop (default: auto-detect)")
    String srcLang;
    @Option(names="--asr-prompt-file", description="UTF-8 file whose text seeds the ASR prompt to bias spelling of names/terms")
    Path asrPromptFile;

    @Option(names="--srt", description="Also write .gqtr.srt")
    boolean srt;
    @Option(names="--plain-text", description="Also write .gqtr.plain.txt (no timestamps, line by line)")
    boolean plainText;
    @Option(names="--no-full-text", description="Do not write .gqtr.full.txt (the whole transcript as running text, then the whole translation; no timestamps)")
    boolean noFullText;
    @Option(names="--force-translate", description="Translate even when the audio is already in the target language")
    boolean forceTranslate;
    @Option(names="--no-start-time", description="Omit start time in TXT/XLSX")
    boolean noStart;
    @Option(names="--no-end-time", description="Omit end time in TXT/XLSX")
    boolean noEnd;
    @Option(names="--no-transcript", description="Omit source transcript in exports")
    boolean noTranscript;

    @Option(names="--cap-mb", description="Per-file upload cap MB before chunking (default ${DEFAULT-VALUE})")
    double capMb = 24;
    @Option(names="--max-chunk-sec", description="Max chunk length when chunking (default ${DEFAULT-VALUE})")
    double maxChunkSec = 720;
    @Option(names="--silence-db", description="Silence threshold dBFS (default ${DEFAULT-VALUE})")
    double silenceDb = -30;
    @Option(names="--min-silence", description="Min silence seconds to cut at (default ${DEFAULT-VALUE})")
    double minSilence = 0.5;

    @Option(names="--edit-settings", description="Create/open the gqtr settings file, then exit")
    boolean editSettings;

    public Integer call() throws Exception {
        if (editSettings){ openSettings(); return 0; }
        if (input == null){ Log.err("no input file (use -h for help)"); return 2; }
        if (!Files.isRegularFile(input)){ Log.err("no such file: " + input); return 2; }

        var settings = GqtrSettings.loadOrCreate();
        var asr = asrModel != null ? asrModel : settings.asrModel();
        var tx  = txModel  != null ? txModel  : settings.txModel();
        var targetLang = lang != null ? lang : settings.language();
        var wantTranslate = !(transcribeOnly || noTranslate);

        var keysPath = keysFile != null ? keysFile : GroqKeys.defaultPath();
        var keys = GroqKeys.load(keysPath);
        Log.info(keys.size() + " enabled key(s) from " + keysPath);

        var asrPrompt = asrPromptFile != null ? Files.readString(asrPromptFile).strip() : null;

        var t0 = System.nanoTime();
        var tr = Transcribe.run(new GroqClient(keys), input, asr, srcLang, asrPrompt, capMb, maxChunkSec, silenceDb, minSilence);
        var lines = toLines(tr);
        Log.info(String.format("transcribed: lang=%s, %d segments, %.1fs audio", tr.language(), lines.size(), tr.duration()));

        var spoken = srcLang != null && !srcLang.isBlank() ? srcLang : tr.language();
        var doTranslate = wantTranslate;
        if (doTranslate && !forceTranslate && Languages.same(spoken, targetLang)){
            Log.info("audio is " + spoken + ", same as the target " + targetLang + "; skipping translation (--force-translate to translate anyway)");
            doTranslate = false;
        }
        if (doTranslate && !lines.isEmpty()){
            Log.info("translating " + lines.size() + " lines -> " + targetLang + " (" + tx + ")");
            lines = Translator.translate(lines, targetLang, tx, new GroqChatClient(keys));
        }

        var result = new GqtrResult(input.getFileName().toString(), tr.language(), tr.duration(),
                asr, doTranslate ? tx : null, doTranslate ? targetLang : null, lines);
        writeOutputs(result, doTranslate);

        var dt = (System.nanoTime() - t0) / 1e9;
        Log.info(String.format("done in %.1fs -> %s.gqtr.{json,txt,xlsx%s%s%s}", dt, input.getFileName(),
                noFullText ? "" : ",full.txt", srt ? ",srt" : "", plainText ? ",plain.txt" : ""));
        return 0;
    }

    static List<GqtrLine> toLines(GroqTranscription tr){
        var out = new ArrayList<GqtrLine>();
        if (tr.segments() != null) for (var s : tr.segments())
            out.add(new GqtrLine(s.start(), s.end(), s.text() == null ? "" : s.text().strip(), null));
        return out;
    }

    void writeOutputs(GqtrResult result, boolean translated) throws Exception {
        var segs = result.lines().stream().map(Seg::new).toList();
        Files.writeString(sib(".gqtr.json"),
                new ObjectMapper().writerWithDefaultPrettyPrinter().writeValueAsString(result) + "\n");
        var o = new ExportOptions().includeStartTime(!noStart).includeEndTime(!noEnd)
                .includeTranscript(!noTranscript).includeTranslation(translated);
        TranscriptExporter.exportTxt(segs, sib(".gqtr.txt"), o);
        TranscriptExporter.exportXlsx(segs, sib(".gqtr.xlsx"), o);
        if (plainText){
            var p = new ExportOptions().includeTranscript(!noTranscript).includeTranslation(translated).plainTextMode(true);
            TranscriptExporter.exportTxt(segs, sib(".gqtr.plain.txt"), p);
        }
        if (srt) TranscriptExporter.exportSrt(segs, sib(".gqtr.srt"), o);
        if (!noFullText) Files.writeString(sib(".gqtr.full.txt"), FullText.of(result, translated));
    }

    Path sib(String suffix){ return input.resolveSibling(input.getFileName() + suffix); }

    void openSettings() throws Exception {
        var p = GqtrSettings.path();
        if (!Files.exists(p)){ GqtrSettings.createSample(p); Log.info("created " + p); }
        var os = System.getProperty("os.name").toLowerCase();
        try {
            if (os.contains("win")) new ProcessBuilder("cmd","/c","start","",p.toString()).start();
            else if (os.contains("mac")) new ProcessBuilder("open", p.toString()).start();
            else new ProcessBuilder("xdg-open", p.toString()).start();
            Log.info("opened settings: " + p);
        } catch (Exception e){ Log.warn("open failed; edit manually: " + p); }
    }

    public static void main(String[] a){
        // POI pulls log4j2-api; point it at the bundled simple factory so it
        // doesn't print "could not find a logging implementation" to stderr.
        System.setProperty("log4j2.loggerContextFactory", "org.apache.logging.log4j.simple.SimpleLoggerContextFactory");
        System.exit(execute(a));
    }

    // Dispatched on the first argument only, so every other command line parses exactly as before.
    static int execute(String[] a){
        var command = switch (a.length == 0 ? "" : a[0]) {
            case "install" -> new CommandLine(new InstallCmd()).setCommandName("gqtr install");
            case "update" -> new CommandLine(new UpdateCmd()).setCommandName("gqtr update");
            default -> null;
        };
        return command == null ? new CommandLine(new Gqtr()).execute(a)
                : command.execute(Arrays.copyOfRange(a, 1, a.length));
    }
}
