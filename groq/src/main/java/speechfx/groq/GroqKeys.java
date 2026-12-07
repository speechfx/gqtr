package speechfx.groq;

import module java.base;
import module java.xml;
import com.fasterxml.jackson.databind.ObjectMapper;

// The usable Groq keys, in file order: ~/speechfx/keys/groq_keys.xml, or a .jsonl file with one key per line.
public final class GroqKeys {
    static final ObjectMapper JSON = new ObjectMapper();
    final List<GroqKey> keys;

    GroqKeys(List<GroqKey> keys){ this.keys = keys; }

    public static GroqKeys load(Path file) throws Exception {
        var all = file.toString().toLowerCase().endsWith(".jsonl") ? jsonl(file) : xml(file);
        var usable = all.stream().filter(k -> k.enabled && k.key != null && !k.key.isBlank()).toList();
        if (usable.isEmpty()) throw new IllegalStateException("no enabled groq keys in " + file);
        return new GroqKeys(usable);
    }

    static List<GroqKey> xml(Path file) throws Exception {
        var factory = DocumentBuilderFactory.newInstance();
        factory.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
        var nodes = factory.newDocumentBuilder().parse(file.toFile()).getElementsByTagName("groq_key");
        return IntStream.range(0, nodes.getLength()).mapToObj(i -> (org.w3c.dom.Element) nodes.item(i)).map(e -> {
            var k = new GroqKey();
            k.enabled = !"n".equalsIgnoreCase(e.getAttribute("enabled"));
            k.account = e.getAttribute("account");
            k.key = e.getTextContent().strip();
            return k;
        }).toList();
    }

    static List<GroqKey> jsonl(Path file) throws IOException {
        var out = new ArrayList<GroqKey>();
        var skipped = 0;
        for (var line : Files.readAllLines(file)) {
            var t = line.strip();
            if (t.isEmpty() || t.startsWith("#") || t.startsWith("//")) continue;
            try { out.add(JSON.readValue(t, GroqKey.class)); }
            catch (Exception badLine){ skipped++; }
        }
        if (skipped > 0) Log.warn(skipped + " corrupted/unparseable line(s) skipped in " + file);
        return out;
    }

    /** Keys the caller already holds (account, key) pairs, in the order given; blank keys are dropped. */
    public static GroqKeys of(List<String[]> accountAndKey){
        var usable = accountAndKey.stream().filter(p -> p[1] != null && !p[1].isBlank()).map(p -> { var k = new GroqKey(); k.enabled = true; k.account = p[0]; k.key = p[1].strip(); return k; }).toList();
        if (usable.isEmpty()) throw new IllegalStateException("no groq keys given");
        return new GroqKeys(usable);
    }

    public static Path defaultPath(){
        return Path.of(System.getProperty("user.home"), "speechfx", "keys", "groq_keys.xml");
    }

    public int size(){ return keys.size(); }
    public String key(int i){ return keys.get(i).key.trim(); }
    public String account(int i){ return keys.get(i).account == null ? "" : keys.get(i).account; }
}
