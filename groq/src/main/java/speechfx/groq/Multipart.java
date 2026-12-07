package speechfx.groq;

import module java.base;

// A multipart/form-data body, built in memory.
final class Multipart {
    final String boundary = "----speechfx" + UUID.randomUUID().toString().replace("-", "");
    final ByteArrayOutputStream out = new ByteArrayOutputStream();

    Multipart text(String name, String value){
        write("--" + boundary + "\r\nContent-Disposition: form-data; name=\"" + name + "\"\r\n\r\n" + value + "\r\n");
        return this;
    }

    Multipart file(String name, String filename, String type, byte[] data){
        write("--" + boundary + "\r\nContent-Disposition: form-data; name=\"" + name + "\"; filename=\"" + filename + "\"\r\nContent-Type: " + type + "\r\n\r\n");
        out.writeBytes(data);
        write("\r\n");
        return this;
    }

    byte[] body(){ write("--" + boundary + "--\r\n"); return out.toByteArray(); }
    String contentType(){ return "multipart/form-data; boundary=" + boundary; }

    void write(String s){ out.writeBytes(s.getBytes(StandardCharsets.UTF_8)); }
}
