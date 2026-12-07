package speechfx.groq;

import module java.base;
import com.fasterxml.jackson.databind.ObjectMapper;

public final class GroqClient {
    static final String URL = "https://api.groq.com/openai/v1/audio/transcriptions";
    static final ObjectMapper JSON = new ObjectMapper();

    final GroqKeys keys;

    public GroqClient(GroqKeys keys){ this.keys = keys; }

    public GroqTranscription transcribe(Path audio, String model, String lang,
                                        String prompt, boolean words) throws IOException {
        return transcribe(Files.readAllBytes(audio), audio.getFileName().toString(), model, lang, prompt, words);
    }

    public GroqTranscription transcribe(byte[] audio, String filename, String model, String lang,
                                        String prompt, boolean words) throws IOException {
        var mp = new Multipart().file("file", filename, mediaFor(filename), audio)
                .text("model", model).text("response_format", "verbose_json")
                .text("timestamp_granularities[]", "segment").text("temperature", "0");
        if (words) mp.text("timestamp_granularities[]", "word");
        if (lang != null && !lang.isBlank()) mp.text("language", lang);
        if (prompt != null && !prompt.isBlank()) mp.text("prompt", prompt);
        var payload = GroqHttp.post(keys, URL, mp.contentType(), mp.body(), Duration.ofMinutes(10), "Groq");
        return JSON.readValue(payload, GroqTranscription.class);
    }

    static String mediaFor(String name){
        var n = name.toLowerCase();
        if (n.endsWith(".wav")) return "audio/wav";
        if (n.endsWith(".mp3")) return "audio/mpeg";
        if (n.endsWith(".m4a") || n.endsWith(".mp4")) return "audio/mp4";
        if (n.endsWith(".ogg")) return "audio/ogg";
        return "audio/flac";
    }
}
