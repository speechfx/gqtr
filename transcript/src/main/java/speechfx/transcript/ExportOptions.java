package speechfx.transcript;

public final class ExportOptions {
    boolean includeStartTime = true, includeEndTime = true,
            includeTranscript = true, includeTranslation = false, plainTextMode = false;

    public ExportOptions includeStartTime(boolean v){ includeStartTime = v; return this; }
    public ExportOptions includeEndTime(boolean v){ includeEndTime = v; return this; }
    public ExportOptions includeTranscript(boolean v){ includeTranscript = v; return this; }
    public ExportOptions includeTranslation(boolean v){ includeTranslation = v; return this; }
    public ExportOptions plainTextMode(boolean v){ plainTextMode = v; return this; }
}
