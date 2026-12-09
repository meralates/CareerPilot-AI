package com.careerpilot.job.fetch;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import javax.net.ssl.SSLParameters;
import javax.net.ssl.SSLSocket;
import javax.net.ssl.SSLSocketFactory;

/**
 * Doğrulanmış IP adresine doğrudan soket açan minimal HTTP/1.1 istemcisi. HTTPS'te SNI gönderilir ve sunucu
 * sertifikasının ana makine adı doğrulanır (bağlantı IP'ye yapılsa da kimlik doğrulaması ad üzerindendir).
 * Toplam süre ve gövde boyutu sınırlıdır; chunked yanıt desteklenir.
 */
final class PinnedHttpTransport implements PageTransport {

    static final String USER_AGENT = "CareerPilotAI-JobReader/1.0 (user-initiated single page read)";
    private static final int CONNECT_TIMEOUT_MS = 5_000;
    private static final long TOTAL_TIMEOUT_MS = 10_000;
    private static final int MAX_HEADER_BYTES = 32 * 1024;

    @Override
    public RawResponse get(URI uri, List<InetAddress> pinned, int maxBytes) throws IOException {
        boolean https = "https".equalsIgnoreCase(uri.getScheme());
        int port = uri.getPort() == -1 ? (https ? 443 : 80) : uri.getPort();
        String host = uri.getHost();
        long deadline = System.nanoTime() + TOTAL_TIMEOUT_MS * 1_000_000L;
        IOException last = null;
        for (InetAddress address : pinned) {
            try (Socket plain = new Socket()) {
                plain.connect(new InetSocketAddress(address, port), CONNECT_TIMEOUT_MS);
                plain.setSoTimeout((int) Math.max(1, Math.min(TOTAL_TIMEOUT_MS, remainingMs(deadline))));
                Socket socket = plain;
                if (https) {
                    SSLSocket ssl = (SSLSocket) ((SSLSocketFactory) SSLSocketFactory.getDefault())
                            .createSocket(plain, host, port, true);
                    SSLParameters params = ssl.getSSLParameters();
                    params.setEndpointIdentificationAlgorithm("HTTPS");
                    ssl.setSSLParameters(params);
                    ssl.startHandshake();
                    socket = ssl;
                }
                return exchange(socket, uri, host, port, https, maxBytes, deadline);
            } catch (IOException ex) {
                last = ex;
            }
        }
        throw last != null ? last : new IOException("no address");
    }

    private RawResponse exchange(Socket socket, URI uri, String host, int port, boolean https, int maxBytes,
            long deadline) throws IOException {
        String path = uri.getRawPath() == null || uri.getRawPath().isEmpty() ? "/" : uri.getRawPath();
        if (uri.getRawQuery() != null) {
            path += "?" + uri.getRawQuery();
        }
        boolean defaultPort = port == (https ? 443 : 80);
        String request = "GET " + path + " HTTP/1.1\r\nHost: " + host + (defaultPort ? "" : ":" + port)
                + "\r\nUser-Agent: " + USER_AGENT
                + "\r\nAccept: text/html,application/xhtml+xml,text/plain;q=0.9,*/*;q=0.1"
                + "\r\nAccept-Encoding: identity\r\nConnection: close\r\n\r\n";
        socket.getOutputStream().write(request.getBytes(StandardCharsets.US_ASCII));
        socket.getOutputStream().flush();
        InputStream in = socket.getInputStream();

        String statusLine = readLine(in, deadline);
        String[] parts = statusLine.split(" ", 3);
        if (parts.length < 2 || !parts[0].startsWith("HTTP/")) {
            throw new IOException("bad status line");
        }
        int status;
        try {
            status = Integer.parseInt(parts[1]);
        } catch (NumberFormatException ex) {
            throw new IOException("bad status code");
        }
        Map<String, String> headers = new HashMap<>();
        int headerBytes = 0;
        for (String line = readLine(in, deadline); !line.isEmpty(); line = readLine(in, deadline)) {
            headerBytes += line.length();
            if (headerBytes > MAX_HEADER_BYTES) {
                throw new IOException("headers too large");
            }
            int colon = line.indexOf(':');
            if (colon > 0) {
                headers.putIfAbsent(line.substring(0, colon).trim().toLowerCase(Locale.ROOT),
                        line.substring(colon + 1).trim());
            }
        }
        byte[] body = headers.getOrDefault("transfer-encoding", "").toLowerCase(Locale.ROOT).contains("chunked")
                ? readChunked(in, maxBytes, deadline)
                : readCapped(in, maxBytes, deadline);
        return new RawResponse(status, headers, body);
    }

    private byte[] readChunked(InputStream in, int maxBytes, long deadline) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        while (out.size() < maxBytes) {
            String sizeLine = readLine(in, deadline);
            int semi = sizeLine.indexOf(';');
            int size;
            try {
                size = Integer.parseInt((semi >= 0 ? sizeLine.substring(0, semi) : sizeLine).trim(), 16);
            } catch (NumberFormatException ex) {
                throw new IOException("bad chunk size");
            }
            if (size == 0) {
                break;
            }
            int remaining = size;
            byte[] buffer = new byte[8192];
            while (remaining > 0 && out.size() < maxBytes) {
                checkDeadline(deadline);
                int n = in.read(buffer, 0, Math.min(buffer.length, remaining));
                if (n < 0) {
                    throw new IOException("truncated chunk");
                }
                out.write(buffer, 0, Math.min(n, maxBytes - out.size()));
                remaining -= n;
            }
            if (remaining > 0) {
                break; // üst sınıra ulaşıldı
            }
            readLine(in, deadline); // chunk sonu CRLF
        }
        return out.toByteArray();
    }

    private byte[] readCapped(InputStream in, int maxBytes, long deadline) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        byte[] buffer = new byte[8192];
        while (out.size() < maxBytes) {
            checkDeadline(deadline);
            int n = in.read(buffer, 0, Math.min(buffer.length, maxBytes - out.size()));
            if (n < 0) {
                break;
            }
            out.write(buffer, 0, n);
        }
        return out.toByteArray();
    }

    private String readLine(InputStream in, long deadline) throws IOException {
        StringBuilder sb = new StringBuilder();
        while (true) {
            checkDeadline(deadline);
            int c = in.read();
            if (c < 0) {
                if (sb.length() == 0) {
                    throw new IOException("unexpected end of stream");
                }
                break;
            }
            if (c == '\n') {
                break;
            }
            if (c != '\r') {
                sb.append((char) c);
            }
            if (sb.length() > MAX_HEADER_BYTES) {
                throw new IOException("line too long");
            }
        }
        return sb.toString();
    }

    private static void checkDeadline(long deadline) throws IOException {
        if (System.nanoTime() > deadline) {
            throw new IOException("timeout");
        }
    }

    private static long remainingMs(long deadline) {
        return (deadline - System.nanoTime()) / 1_000_000L;
    }
}
