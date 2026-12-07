package speechfx.groq;

import java.io.*;
import java.nio.*;
import java.nio.file.Path;
import java.util.*;

// Java-native silence detection over 16kHz mono PCM (streaming-friendly: same
// frame loop works on a file (via ffmpeg decode) or a live mic/stream PCM feed).
public final class SilenceDetector {
    static final int SR = 16000, FRAME = 480; // 30 ms frames
    private SilenceDetector(){}

    public static List<Interval> detect(Path input, double thresholdDb, double minSilenceSec)
            throws IOException, InterruptedException {
        var p = new ProcessBuilder("ffmpeg","-v","error","-i",input.toString(),
                "-ac","1","-ar",String.valueOf(SR),"-f","s16le","-").start();
        try (var in = new BufferedInputStream(p.getInputStream())) {
            var sil = scan(in, thresholdDb, minSilenceSec);
            p.waitFor();
            return sil;
        }
    }

    // Core streaming scan: reads s16le frames, marks runs below threshold as silence.
    public static List<Interval> scan(InputStream in, double thresholdDb, double minSilenceSec)
            throws IOException {
        var sil = new ArrayList<Interval>();
        var buf = new byte[FRAME * 2];
        long frame = 0; var silStart = -1.0; int n;
        while ((n = readFrame(in, buf)) > 0) {
            var t = frame * (double) FRAME / SR;
            if (frameDb(buf, n) < thresholdDb) { if (silStart < 0) silStart = t; }
            else { close(sil, silStart, t, minSilenceSec); silStart = -1; }
            frame++;
        }
        close(sil, silStart, frame * (double) FRAME / SR, minSilenceSec);
        return sil;
    }

    static void close(List<Interval> sil, double s, double e, double min){
        if (s >= 0 && e - s >= min) sil.add(new Interval(s, e));
    }

    static double frameDb(byte[] b, int n){
        var bb = ByteBuffer.wrap(b, 0, n).order(ByteOrder.LITTLE_ENDIAN);
        var samples = n / 2; double sumSq = 0;
        for (var i = 0; i < samples; i++){ double s = bb.getShort(); sumSq += s * s; }
        var rms = Math.sqrt(sumSq / Math.max(1, samples));
        return 20 * Math.log10(Math.max(rms, 1e-9) / 32768.0);
    }

    static int readFrame(InputStream in, byte[] buf) throws IOException {
        int off = 0, r;
        while (off < buf.length && (r = in.read(buf, off, buf.length - off)) > 0) off += r;
        return off;
    }
}
