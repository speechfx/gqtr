package speechfx.groq;

public record Interval(double start, double end) {
    public double len(){ return end - start; }
    public double mid(){ return (start + end) / 2; }
}
