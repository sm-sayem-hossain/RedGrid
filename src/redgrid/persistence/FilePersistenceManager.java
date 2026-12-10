package redgrid.persistence;

import java.io.*;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;

/**
 * Pure Java persistence manager using Object Serialization.
 * Syncs with the live RedGridServer on VPS when reachable, and always
 * maintains a local fallback copy in {@code ./data}.
 */
public final class FilePersistenceManager {

    private static final File DIR = new File("data");
    private static final String DEFAULT_SERVER = "https://5000-agrgd4tojxxomdkgbhvrd26e4u.instabox.tech";
    private static final String SERVER_URL = resolveServerUrl();
    private static final HttpClient HTTP = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(4))
            .build();

    static { if (!DIR.exists()) DIR.mkdirs(); }

    private FilePersistenceManager() {}

    private static String resolveServerUrl() {
        String prop = System.getProperty("redgrid.server");
        if (prop != null && !prop.isBlank()) return prop.replaceAll("/+$", "");
        String env = System.getenv("REDGRID_SERVER");
        if (env != null && !env.isBlank()) return env.replaceAll("/+$", "");
        return DEFAULT_SERVER;
    }

    public static <T extends Serializable> void write(String fileName, List<T> items) {
        byte[] bytes;
        try (ByteArrayOutputStream bos = new ByteArrayOutputStream();
             ObjectOutputStream out = new ObjectOutputStream(bos)) {
            out.writeObject(new ArrayList<>(items));
            bytes = bos.toByteArray();
        } catch (IOException e) {
            System.err.println("[RedGrid] could not serialize " + fileName + ": " + e.getMessage());
            return;
        }

        writeLocal(fileName, bytes);
        writeRemote(fileName, bytes);
    }

    @SuppressWarnings("unchecked")
    public static <T extends Serializable> List<T> read(String fileName) {
        byte[] remote = readRemote(fileName);
        if (remote != null) {
            try (ObjectInputStream in = new ObjectInputStream(new ByteArrayInputStream(remote))) {
                List<T> list = (ArrayList<T>) in.readObject();
                writeLocal(fileName, remote);
                return list;
            } catch (IOException | ClassNotFoundException | ClassCastException e) {
                System.err.println("[RedGrid] remote data invalid for " + fileName + ": " + e.getMessage());
            }
        }

        File f = new File(DIR, fileName);
        if (!f.exists()) return new ArrayList<>();
        try (ObjectInputStream in = new ObjectInputStream(new FileInputStream(f))) {
            Object obj = in.readObject();
            return (ArrayList<T>) obj;
        } catch (IOException | ClassNotFoundException | ClassCastException e) {
            System.err.println("[RedGrid] could not load " + fileName + ": " + e.getMessage());
            return new ArrayList<>();
        }
    }

    private static void writeLocal(String fileName, byte[] bytes) {
        File f = new File(DIR, fileName);
        File tmp = new File(DIR, fileName + ".tmp");
        try (FileOutputStream fos = new FileOutputStream(tmp)) {
            fos.write(bytes);
            if (!tmp.renameTo(f)) {
                f.delete();
                tmp.renameTo(f);
            }
        } catch (IOException e) {
            System.err.println("[RedGrid] could not save local " + fileName + ": " + e.getMessage());
        }
    }

    private static byte[] readRemote(String fileName) {
        if ("local".equalsIgnoreCase(SERVER_URL)) return null;
        try {
            HttpRequest req = HttpRequest.newBuilder()
                    .uri(URI.create(SERVER_URL + "/data?file=" + fileName))
                    .timeout(Duration.ofSeconds(5))
                    .GET()
                    .build();
            HttpResponse<byte[]> res = HTTP.send(req, HttpResponse.BodyHandlers.ofByteArray());
            if (res.statusCode() == 200) return res.body();
        } catch (Exception e) {
            System.err.println("[RedGrid] remote read failed (" + fileName + "), using local: " + e.getMessage());
        }
        return null;
    }

    private static void writeRemote(String fileName, byte[] bytes) {
        if ("local".equalsIgnoreCase(SERVER_URL)) return;
        try {
            HttpRequest req = HttpRequest.newBuilder()
                    .uri(URI.create(SERVER_URL + "/data?file=" + fileName))
                    .timeout(Duration.ofSeconds(5))
                    .header("Content-Type", "application/octet-stream")
                    .POST(HttpRequest.BodyPublishers.ofByteArray(bytes))
                    .build();
            HTTP.send(req, HttpResponse.BodyHandlers.discarding());
        } catch (Exception e) {
            System.err.println("[RedGrid] remote write failed (" + fileName + "): " + e.getMessage());
        }
    }

    /**
     * Opens a persistent Server-Sent Events (SSE) stream to the VPS server.
     * Whenever another client saves new data, the server pushes an event and
     * {@code onUpdate} runs immediately without polling.
     */
    public static void subscribe(Runnable onUpdate) {
        if ("local".equalsIgnoreCase(SERVER_URL)) return;
        Thread t = new Thread(() -> {
            while (true) {
                try {
                    HttpRequest req = HttpRequest.newBuilder()
                            .uri(URI.create(SERVER_URL + "/events"))
                            .GET()
                            .build();
                    HttpResponse<java.util.stream.Stream<String>> res =
                            HTTP.send(req, HttpResponse.BodyHandlers.ofLines());
                    if (res.statusCode() == 200) {
                        res.body().forEach(line -> {
                            if (line.startsWith("data: ")) {
                                onUpdate.run();
                            }
                        });
                    }
                } catch (Exception ignored) {
                    // reconnect silently if network drops
                }
                try { Thread.sleep(3000); } catch (InterruptedException e) { return; }
            }
        }, "redgrid-sse-listener");
        t.setDaemon(true);
        t.start();
    }

}
