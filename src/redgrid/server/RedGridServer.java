package redgrid.server;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;

import java.io.File;
import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.List;
import java.util.Set;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.Executors;

/**
 * Pure Java HTTP-backed persistence server for RedGrid.
 * Uses only built-in JDK classes (com.sun.net.httpserver.HttpServer) so it
 * requires zero external libraries and works behind HTTPS reverse proxies.
 */
public final class RedGridServer {

    private static final Set<String> ALLOWED_FILES = Set.of("users.dat", "requests.dat", "records.dat");
    private static final File DATA_DIR = new File(System.getProperty("redgrid.data.dir", "data"));
    private static final List<OutputStream> SUBSCRIBERS = new CopyOnWriteArrayList<>();

    public static void main(String[] args) throws IOException {
        int port = Integer.parseInt(System.getProperty("redgrid.port", "5000"));
        if (!DATA_DIR.exists()) DATA_DIR.mkdirs();

        HttpServer server = HttpServer.create(new InetSocketAddress("0.0.0.0", port), 0);
        server.createContext("/health", RedGridServer::handleHealth);
        server.createContext("/data", RedGridServer::handleData);
        server.createContext("/events", RedGridServer::handleEvents);
        server.setExecutor(Executors.newCachedThreadPool());
        server.start();

        System.out.println("[RedGridServer] Listening on port " + port + ", data dir: " + DATA_DIR.getAbsolutePath());
    }

    private static void handleHealth(HttpExchange ex) throws IOException {
        byte[] ok = "OK\n".getBytes();
        ex.sendResponseHeaders(200, ok.length);
        try (OutputStream os = ex.getResponseBody()) {
            os.write(ok);
        }
    }

    private static void handleData(HttpExchange ex) throws IOException {
        String file = queryParam(ex.getRequestURI().getQuery(), "file");
        if (file == null || !ALLOWED_FILES.contains(file)) {
            sendText(ex, 400, "Invalid file parameter");
            return;
        }

        Path target = DATA_DIR.toPath().resolve(file);
        String method = ex.getRequestMethod();

        if ("GET".equalsIgnoreCase(method)) {
            synchronized (RedGridServer.class) {
                if (!Files.exists(target)) {
                    ex.sendResponseHeaders(404, -1);
                    ex.close();
                    return;
                }
                byte[] bytes = Files.readAllBytes(target);
                ex.getResponseHeaders().set("Content-Type", "application/octet-stream");
                ex.sendResponseHeaders(200, bytes.length);
                try (OutputStream os = ex.getResponseBody()) {
                    os.write(bytes);
                }
            }
        } else if ("POST".equalsIgnoreCase(method)) {
            byte[] body = ex.getRequestBody().readAllBytes();
            synchronized (RedGridServer.class) {
                Path tmp = DATA_DIR.toPath().resolve(file + ".tmp");
                Files.write(tmp, body);
                Files.move(tmp, target, StandardCopyOption.REPLACE_EXISTING);
            }
            sendText(ex, 200, "SAVED");
            broadcast(file);
        } else {
            sendText(ex, 405, "Method Not Allowed");
        }
    }

    private static void handleEvents(HttpExchange ex) throws IOException {
        ex.getResponseHeaders().set("Content-Type", "text/event-stream");
        ex.getResponseHeaders().set("Cache-Control", "no-cache");
        ex.getResponseHeaders().set("Connection", "keep-alive");
        ex.sendResponseHeaders(200, 0);
        OutputStream os = ex.getResponseBody();
        os.write(": connected\n\n".getBytes(StandardCharsets.UTF_8));
        os.flush();
        SUBSCRIBERS.add(os);
    }

    private static void broadcast(String file) {
        byte[] msg = ("data: " + file + "\n\n").getBytes(StandardCharsets.UTF_8);
        for (OutputStream os : SUBSCRIBERS) {
            try {
                os.write(msg);
                os.flush();
            } catch (IOException e) {
                SUBSCRIBERS.remove(os);
            }
        }
    }

    private static String queryParam(String query, String key) {
        if (query == null) return null;
        for (String pair : query.split("&")) {
            String[] kv = pair.split("=", 2);
            if (kv.length == 2 && kv[0].equals(key)) return kv[1];
        }
        return null;
    }

    private static void sendText(HttpExchange ex, int status, String msg) throws IOException {
        byte[] bytes = msg.getBytes();
        ex.sendResponseHeaders(status, bytes.length);
        try (OutputStream os = ex.getResponseBody()) {
            os.write(bytes);
        }
    }
}
