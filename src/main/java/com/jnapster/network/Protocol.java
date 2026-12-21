package com.jnapster.network;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;

public final class Protocol {

    public static final String MAGIC = "JNAPSTER";
    public static final String HELLO = "HELLO";
    public static final String SEARCH = "SEARCH";
    public static final String GET = "GET";
    public static final String STATS = "STATS";
    public static final String RESULT = "RESULT";
    public static final String END = "END";
    public static final String OK = "OK";
    public static final String ERR = "ERR";
    public static final String SEP = "\t";
    public static final int TIMEOUT_MS = 8000;

    private Protocol() {
    }

    public static String clean(String value) {
        return value.replace('\t', ' ').replace('\n', ' ').replace('\r', ' ');
    }

    public static String readLine(InputStream in) throws IOException {
        ByteArrayOutputStream buffer = new ByteArrayOutputStream();
        int b;
        while ((b = in.read()) != -1) {
            if (b == '\n') {
                return buffer.toString(StandardCharsets.UTF_8);
            }
            if (b != '\r') {
                buffer.write(b);
            }
            if (buffer.size() > 65536) {
                throw new IOException("Line too long");
            }
        }
        return buffer.size() == 0 ? null : buffer.toString(StandardCharsets.UTF_8);
    }

    public static void writeLine(OutputStream out, String line) throws IOException {
        out.write((line + "\n").getBytes(StandardCharsets.UTF_8));
    }
}
