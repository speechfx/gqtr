package speechfx.groq;

import module java.base;
import com.fasterxml.jackson.databind.ObjectMapper;

// OpenAI-compatible Groq chat completions (translation with openai/gpt-oss-120b), with the same key rotation as GroqClient.
public final class GroqChatClient {
    static final String URL = "https://api.groq.com/openai/v1/chat/completions";
    static final ObjectMapper JSON = new ObjectMapper();

    final GroqKeys keys;

    public GroqChatClient(GroqKeys keys){ this.keys = keys; }

    public String complete(String model, String system, String user, double temperature) throws IOException {
        var root = JSON.createObjectNode();
        root.put("model", model);
        root.put("temperature", temperature);
        var msgs = root.putArray("messages");
        if (system != null && !system.isBlank()) msgs.addObject().put("role","system").put("content", system);
        msgs.addObject().put("role","user").put("content", user);
        return extract(GroqHttp.post(keys, URL, "application/json", JSON.writeValueAsBytes(root), Duration.ofMinutes(5), "Groq chat"));
    }

    static String extract(String payload) throws IOException {
        var choices = JSON.readTree(payload).get("choices");
        if (choices == null || !choices.isArray() || choices.isEmpty())
            throw new IOException("no choices in groq chat response: "+payload);
        return choices.get(0).path("message").path("content").asText("");
    }
}
