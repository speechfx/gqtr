package speechfx.groq;

import module java.base;
import module java.net.http;

// One POST to Groq with the same retry rule for both endpoints: a rate limit or server error moves to the next key,
// and when every key failed that way the round repeats after a growing pause.
final class GroqHttp {
    static final HttpClient HTTP = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(30)).build();
    static final long[] BACKOFF_MS = {0, 2_000, 5_000, 15_000, 30_000};

    private GroqHttp(){}

    static String post(GroqKeys keys, String url, String contentType, byte[] body, Duration timeout, String what) throws IOException {
        IOException last = null;
        for (var round = 0; round < BACKOFF_MS.length; round++){
            if (BACKOFF_MS[round] > 0){
                Log.warn("all keys transient-failed; backoff " + BACKOFF_MS[round] / 1000 + "s (round " + (round + 1) + ")");
                sleep(BACKOFF_MS[round]);
            }
            for (var i = 0; i < keys.size(); i++){
                var req = HttpRequest.newBuilder(URI.create(url)).timeout(timeout)
                        .header("Authorization", "Bearer " + keys.key(i)).header("Content-Type", contentType)
                        .POST(HttpRequest.BodyPublishers.ofByteArray(body)).build();
                var resp = send(req);
                var code = resp.statusCode();
                if (code / 100 == 2) return resp.body();
                if (code == 429 || code >= 500){
                    Log.warn("key #" + (i + 1) + " (" + keys.account(i) + ") -> HTTP " + code + ", rotating");
                    last = new IOException("HTTP " + code + ": " + resp.body());
                    continue;
                }
                throw new IOException(what + " HTTP " + code + ": " + resp.body());
            }
        }
        throw last != null ? last : new IOException("all " + keys.size() + " keys exhausted");
    }

    static HttpResponse<String> send(HttpRequest req) throws IOException {
        try { return HTTP.send(req, HttpResponse.BodyHandlers.ofString()); }
        catch (InterruptedException e){ Thread.currentThread().interrupt(); throw new IOException("interrupted", e); }
    }

    static void sleep(long ms){
        try { Thread.sleep(ms); } catch (InterruptedException e){ Thread.currentThread().interrupt(); }
    }
}
