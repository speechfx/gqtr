package speechfx.groq;

import java.io.IOException;
import java.nio.file.Path;

public final class Audio {
    private Audio(){}

    public static Path toFlac16kMono(Path input, Path out) throws IOException, InterruptedException {
        run("ffmpeg","-y","-i",input.toString(),"-ac","1","-ar","16000","-c:a","flac",out.toString());
        return out;
    }

    public static double durationSeconds(Path input) throws IOException, InterruptedException {
        var s = runCapture("ffprobe","-v","error","-show_entries","format=duration",
                "-of","default=noprint_wrappers=1:nokey=1", input.toString());
        try { return Double.parseDouble(s.trim()); } catch (NumberFormatException e){ return -1; }
    }

    // Extract [start,end] as 16kHz mono FLAC (fast seek before -i, duration after).
    public static Path extractFlac(Path input, double start, double end, Path out)
            throws IOException, InterruptedException {
        run("ffmpeg","-y","-ss",fmt(start),"-i",input.toString(),"-t",fmt(end-start),
                "-ac","1","-ar","16000","-c:a","flac",out.toString());
        return out;
    }

    static String fmt(double s){ return String.format(java.util.Locale.ROOT, "%.3f", s); }

    // Decode [start, start+dur] to 16kHz mono float32 samples (for the local aligner).
    public static float[] decodeFloatPcm(Path input, double start, double dur)
            throws IOException, InterruptedException {
        var cmd = dur > 0
            ? new String[]{"ffmpeg","-v","error","-ss",fmt(start),"-i",input.toString(),"-t",fmt(dur),
                           "-ac","1","-ar","16000","-f","f32le","-"}
            : new String[]{"ffmpeg","-v","error","-i",input.toString(),
                           "-ac","1","-ar","16000","-f","f32le","-"};
        var p = new ProcessBuilder(cmd).start();
        var bytes = p.getInputStream().readAllBytes();
        p.waitFor();
        var bb = java.nio.ByteBuffer.wrap(bytes).order(java.nio.ByteOrder.LITTLE_ENDIAN);
        var out = new float[bytes.length / 4];
        for (var i = 0; i < out.length; i++) out[i] = bb.getFloat();
        return out;
    }

    // Decode a time window [ss, ss+dur] of any file to 16kHz mono s16le PCM bytes.
    public static byte[] decodeWindowS16le(Path file, double ss, double dur)
            throws IOException, InterruptedException {
        var p = new ProcessBuilder("ffmpeg","-v","error","-ss",fmt(ss),"-i",file.toString(),
                "-t",fmt(dur),"-ac","1","-ar","16000","-f","s16le","-").start();
        var bytes = p.getInputStream().readAllBytes();
        p.waitFor();
        return bytes;
    }

    // Encode raw 16kHz mono s16le PCM (in memory) to a FLAC file on disk.
    public static void pcmS16leToFlac(byte[] pcm, Path out) throws IOException, InterruptedException {
        var p = new ProcessBuilder("ffmpeg","-y","-v","error","-f","s16le","-ar","16000","-ac","1",
                "-i","pipe:0","-c:a","flac", out.toString()).redirectErrorStream(true).start();
        try (var os = p.getOutputStream()){ os.write(pcm); }
        var err = new String(p.getInputStream().readAllBytes());
        if (p.waitFor() != 0) throw new IOException("flac encode failed: "+err);
    }

    static void run(String... cmd) throws IOException, InterruptedException {
        var p = new ProcessBuilder(cmd).redirectErrorStream(true).start();
        var out = new String(p.getInputStream().readAllBytes());
        if (p.waitFor() != 0) throw new IOException("command failed: "+String.join(" ",cmd)+"\n"+out);
    }

    static String runCapture(String... cmd) throws IOException, InterruptedException {
        var p = new ProcessBuilder(cmd).start();
        var out = new String(p.getInputStream().readAllBytes());
        p.waitFor();
        return out;
    }
}
