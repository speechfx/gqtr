package speechfx.groq;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;

@JsonIgnoreProperties(ignoreUnknown = true)
public record Segment(
    int id,
    double start,
    double end,
    String text,
    @JsonProperty("avg_logprob")       double avgLogprob,
    @JsonProperty("no_speech_prob")    double noSpeechProb,
    @JsonProperty("compression_ratio") double compressionRatio
) {}
