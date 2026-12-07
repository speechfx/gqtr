package speechfx.gqtr;

import java.util.List;
import com.fasterxml.jackson.annotation.JsonInclude;

// gqtr's raw output document (written as {input}.gqtr.json).
@JsonInclude(JsonInclude.Include.NON_NULL)
public record GqtrResult(
    String source,
    String language,
    double durationSeconds,
    String asrModel,
    String translationModel,
    String targetLanguage,
    List<GqtrLine> lines
) {}
