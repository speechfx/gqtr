package speechfx.groq;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import datapotter.datahelper.Data;

@JsonIgnoreProperties(ignoreUnknown = true)
@Data
public final class GroqKey extends GroqKey_A {
    boolean enabled;
    String account;
    String key;
}
