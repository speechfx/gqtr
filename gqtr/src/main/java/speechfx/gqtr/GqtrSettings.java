package speechfx.gqtr;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.databind.ObjectMapper;
import speechfx.groq.Log;

// gqtr configuration, JSON, at ~/speechfx/gqtr/settings.json (a sample is
// auto-created if missing). Groq keys live separately in
// groq_keys.xml. CLI flags override these values.
@JsonIgnoreProperties(ignoreUnknown = true)
public record GqtrSettings(Models models, String defaultLanguage) {

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Models(String transcription, String translation) {}

    public static final String
        DEFAULT_ASR  = "whisper-large-v3",
        DEFAULT_TX   = "openai/gpt-oss-120b",
        DEFAULT_LANG = "English";

    public String asrModel(){ return models != null && models.transcription() != null ? models.transcription() : DEFAULT_ASR; }
    public String txModel(){  return models != null && models.translation()   != null ? models.translation()   : DEFAULT_TX; }
    public String language(){ return defaultLanguage != null ? defaultLanguage : DEFAULT_LANG; }

    public static Path path(){
        return Path.of(System.getProperty("user.home"), "speechfx", "gqtr", "settings.json");
    }

    // Loads settings; if the file is missing, writes a sample and continues with defaults.
    public static GqtrSettings loadOrCreate() {
        var p = path();
        if (!Files.exists(p)) {
            try { createSample(p); Log.info("created sample settings at " + p); }
            catch (IOException e){ Log.warn("could not create sample settings: " + e.getMessage()); }
            return defaults();
        }
        try {
            return new ObjectMapper().readValue(Files.readString(p, StandardCharsets.UTF_8), GqtrSettings.class);
        } catch (Exception e){
            Log.warn("could not parse " + p + " (" + e.getMessage() + "); using defaults");
            return defaults();
        }
    }

    static GqtrSettings defaults(){ return new GqtrSettings(new Models(DEFAULT_ASR, DEFAULT_TX), DEFAULT_LANG); }

    static void createSample(Path p) throws IOException {
        Files.createDirectories(p.getParent());
        Files.writeString(p, new ObjectMapper().writerWithDefaultPrettyPrinter().writeValueAsString(defaults()) + "\n", StandardCharsets.UTF_8);
    }
}
