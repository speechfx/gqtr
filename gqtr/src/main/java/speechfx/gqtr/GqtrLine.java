package speechfx.gqtr;

import com.fasterxml.jackson.annotation.JsonInclude;

// One transcript line in gqtr's own JSON format. Times are seconds.
// translation is null until (and unless) the translation pass runs.
@JsonInclude(JsonInclude.Include.NON_NULL)
public record GqtrLine(double start, double end, String text, String translation) {
    public GqtrLine withTranslation(String tr){ return new GqtrLine(start, end, text, tr); }
}
