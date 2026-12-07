package speechfx.gqtr;

import speechfx.transcript.*;

// Adapts a GqtrLine to the shared exporter's read-contract.
public record Seg(GqtrLine line) implements ExportableSegment {
    public String starttime(){ return Timestamps.standard(line.start()); }
    public String endtime(){ return Timestamps.standard(line.end()); }
    public String text(){ return line.text(); }
    public ExportableTranslation translation(){
        return line.translation() == null ? null : new TxSeg(line.translation());
    }
}
