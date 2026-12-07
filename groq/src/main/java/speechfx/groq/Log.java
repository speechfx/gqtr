package speechfx.groq;

public final class Log {
    private Log(){}
    public static void info(String m){ System.err.println("[info] "+m); }
    public static void warn(String m){ System.err.println("[warn] "+m); }
    public static void err (String m){ System.err.println("[err ] "+m); }
}
