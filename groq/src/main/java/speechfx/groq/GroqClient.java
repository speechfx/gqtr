package speechfx.groq;

import java.io.IOException;
import java.nio.file.*;
import java.util.concurrent.TimeUnit;
import com.fasterxml.jackson.databind.ObjectMapper;
import okhttp3.*;

public final class GroqClient {
    static final String URL = "https://api.groq.com/openai/v1/audio/transcriptions";
    static final ObjectMapper JSON = new ObjectMapper();

    final OkHttpClient http;
    final GroqKeys keys;

    public GroqClient(GroqKeys keys){
        this.keys = keys;
        this.http = new OkHttpClient.Builder()
                .connectTimeout(30, TimeUnit.SECONDS)
                .writeTimeout(5, TimeUnit.MINUTES)
                .readTimeout(10, TimeUnit.MINUTES)
                .build();
    }

    public GroqTranscription transcribe(Path audio, String model, String lang,
                                        String prompt, boolean words) throws IOException {
        return transcribe(Files.readAllBytes(audio), audio.getFileName().toString(), model, lang, prompt, words);
    }

    public GroqTranscription transcribe(byte[] audio, String filename, String model, String lang,
                                        String prompt, boolean words) throws IOException {
        var mb = new MultipartBody.Builder().setType(MultipartBody.FORM)
                .addFormDataPart("file", filename, RequestBody.create(audio, mediaFor(filename)))
                .addFormDataPart("model", model)
                .addFormDataPart("response_format", "verbose_json")
                .addFormDataPart("timestamp_granularities[]", "segment")
                .addFormDataPart("temperature", "0");
        if (words) mb.addFormDataPart("timestamp_granularities[]", "word");
        if (lang != null && !lang.isBlank()) mb.addFormDataPart("language", lang);
        if (prompt != null && !prompt.isBlank()) mb.addFormDataPart("prompt", prompt);
        var body = mb.build();

        var backoffMs = new long[]{0, 2_000, 5_000, 15_000, 30_000};
        IOException last = null;
        for (var round = 0; round < backoffMs.length; round++){
            if (backoffMs[round] > 0){
                Log.warn("all keys transient-failed; backoff "+(backoffMs[round]/1000)+"s (round "+(round+1)+")");
                sleep(backoffMs[round]);
            }
            for (var i = 0; i < keys.size(); i++){
                var req = new Request.Builder().url(URL)
                        .header("Authorization", "Bearer "+keys.key(i)).post(body).build();
                try (var resp = http.newCall(req).execute()){
                    var payload = resp.body() != null ? resp.body().string() : "";
                    if (resp.isSuccessful())
                        return JSON.readValue(payload, GroqTranscription.class);
                    if (resp.code() == 429 || resp.code() >= 500){
                        Log.warn("key #"+(i+1)+" ("+keys.account(i)+") -> HTTP "+resp.code()+", rotating");
                        last = new IOException("HTTP "+resp.code()+": "+payload);
                        continue;
                    }
                    throw new IOException("Groq HTTP "+resp.code()+": "+payload);
                }
            }
        }
        throw last != null ? last : new IOException("all "+keys.size()+" keys exhausted");
    }

    static MediaType mediaFor(String name){
        var n = name.toLowerCase();
        if (n.endsWith(".wav")) return MediaType.parse("audio/wav");
        if (n.endsWith(".mp3")) return MediaType.parse("audio/mpeg");
        if (n.endsWith(".m4a") || n.endsWith(".mp4")) return MediaType.parse("audio/mp4");
        if (n.endsWith(".ogg")) return MediaType.parse("audio/ogg");
        return MediaType.parse("audio/flac");
    }

    static void sleep(long ms){
        try { Thread.sleep(ms); } catch (InterruptedException e){ Thread.currentThread().interrupt(); }
    }
}
