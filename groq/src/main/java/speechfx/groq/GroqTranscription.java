package speechfx.groq;

import java.util.List;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

@JsonIgnoreProperties(ignoreUnknown = true)
public record GroqTranscription(
    String task,
    String language,
    double duration,
    String text,
    List<Segment> segments,
    List<Word> words
) {}
