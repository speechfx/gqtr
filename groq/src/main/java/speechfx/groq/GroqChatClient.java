package speechfx.groq;

import java.io.IOException;
import java.util.concurrent.TimeUnit;
import com.fasterxml.jackson.databind.ObjectMapper;
import okhttp3.*;

// OpenAI-compatible Groq chat-completions client (used for translation via
// openai/gpt-oss-120b). Same multi-account key rotation + backoff as GroqClient.
public final class GroqChatClient {
    static final String URL = "https://api.groq.com/openai/v1/chat/completions";
    static final ObjectMapper JSON = new ObjectMapper();
    static final MediaType JSON_MT = MediaType.parse("application/json");

    final OkHttpClient http;
    final GroqKeys keys;

    public GroqChatClient(GroqKeys keys){
        this.keys = keys;
        this.http = new OkHttpClient.Builder()
                .connectTimeout(30, TimeUnit.SECONDS)
                .writeTimeout(2, TimeUnit.MINUTES)
                .readTimeout(5, TimeUnit.MINUTES)
                .build();
    }

    public String complete(String model, String system, String user, double temperature) throws IOException {
        var root = JSON.createObjectNode();
        root.put("model", model);
        root.put("temperature", temperature);
        var msgs = root.putArray("messages");
        if (system != null && !system.isBlank()) msgs.addObject().put("role","system").put("content", system);
        msgs.addObject().put("role","user").put("content", user);
        var body = RequestBody.create(JSON.writeValueAsBytes(root), JSON_MT);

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
                    if (resp.isSuccessful()) return extract(payload);
                    if (resp.code() == 429 || resp.code() >= 500){
                        Log.warn("key #"+(i+1)+" ("+keys.account(i)+") -> HTTP "+resp.code()+", rotating");
                        last = new IOException("HTTP "+resp.code()+": "+payload);
                        continue;
                    }
                    throw new IOException("Groq chat HTTP "+resp.code()+": "+payload);
                }
            }
        }
        throw last != null ? last : new IOException("all "+keys.size()+" keys exhausted");
    }

    static String extract(String payload) throws IOException {
        var choices = JSON.readTree(payload).get("choices");
        if (choices == null || !choices.isArray() || choices.isEmpty())
            throw new IOException("no choices in groq chat response: "+payload);
        return choices.get(0).path("message").path("content").asText("");
    }

    static void sleep(long ms){
        try { Thread.sleep(ms); } catch (InterruptedException e){ Thread.currentThread().interrupt(); }
    }
}
