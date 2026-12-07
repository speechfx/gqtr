package speechfx.transcript;

// Minimal read-contract a transcript line must satisfy to be exported.
// Rich and slim segment types both implement this.
public interface ExportableSegment {
    String starttime();
    String endtime();
    String text();
    ExportableTranslation translation();
}
