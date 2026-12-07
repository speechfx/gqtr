package speechfx.gqtr;

import speechfx.transcript.ExportableTranslation;

public record TxSeg(String text) implements ExportableTranslation {
    public String lang(){ return null; }
}
