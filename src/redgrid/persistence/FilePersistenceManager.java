package redgrid.persistence;

import redgrid.model.*;
import redgrid.model.location.Address;

import java.io.*;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.LocalDate;
import java.util.*;

/**
 * Pure Java human-readable .txt persistence manager.
 * Syncs with the live RedGridServer on VPS when reachable, and always
 * maintains a local fallback copy in {@code ./data}.
 */
public final class FilePersistenceManager {

    private static final File DIR = new File("data");
    private static final String DEFAULT_SERVER = "https://5000-agrgd4tojxxomdkgbhvrd26e4u.instabox.tech";
    private static final String SERVER_URL = resolveServerUrl();
    private static final HttpClient HTTP = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(6))
            .build();

    /** Whether the last remote request reached the server (for the login status line). */
    private static volatile boolean lastRemoteOk = false;
    /** Auto-offline: set after a failed remote call, cleared when the server answers. */
    private static volatile boolean offline = false;
    private static volatile long lastRemoteAttempt = 0;
    private static final long RETRY_INTERVAL_MS = 20_000;

    static { if (!DIR.exists()) DIR.mkdirs(); }

    /** False after a failed remote read/write, true once the server answers again. */
    public static boolean lastSyncOk() { return lastRemoteOk; }

    /** True when the app is currently using local files only. */
    public static boolean isOffline() { return offline && !isLocalMode(); }

    /** True when the app is pinned to local-only storage (no remote server). */
    public static boolean isLocalMode() { return "local".equalsIgnoreCase(SERVER_URL); }

    /** Offline mode retries the server periodically so it can recover automatically. */
    private static boolean shouldTryRemote() {
        if (isLocalMode()) return false;
        if (!offline) return true;
        return System.currentTimeMillis() - lastRemoteAttempt >= RETRY_INTERVAL_MS;
    }

    private static void markRemoteOk() {
        offline = false;
        lastRemoteOk = true;
        lastRemoteAttempt = System.currentTimeMillis();
    }

    private static void markRemoteOffline() {
        offline = true;
        lastRemoteOk = false;
        lastRemoteAttempt = System.currentTimeMillis();
    }

    private FilePersistenceManager() {}

    private static String resolveServerUrl() {
        String prop = System.getProperty("redgrid.server");
        if (prop != null && !prop.isBlank()) return prop.replaceAll("/+$", "");
        String env = System.getenv("REDGRID_SERVER");
        if (env != null && !env.isBlank()) return env.replaceAll("/+$", "");
        return DEFAULT_SERVER;
    }

    public static <T extends Serializable> void write(String fileName, List<T> items) {
        String text = serializeToText(fileName, items);
        byte[] bytes = text.getBytes(StandardCharsets.UTF_8);
        writeLocal(fileName, bytes);
        // If the server write fails, keep a marker so the next startup pushes
        // this local copy instead of silently overwriting it with stale data.
        boolean synced = writeRemote(fileName, bytes);
        setDirty(fileName, !synced);
    }

    @SuppressWarnings("unchecked")
    public static <T extends Serializable> List<T> read(String fileName) {
        // A previous write never reached the server: local is newer. Keep it
        // and try to flush it up before anything can overwrite it.
        if (isDirty(fileName)) {
            File f = new File(DIR, fileName);
            if (f.exists()) {
                try {
                    byte[] local = java.nio.file.Files.readAllBytes(f.toPath());
                    if (writeRemote(fileName, local)) setDirty(fileName, false);
                    System.err.println("[RedGrid] keeping unsynced local " + fileName);
                    return (List<T>) deserializeFromText(fileName, new String(local, StandardCharsets.UTF_8));
                } catch (IOException ignored) {
                    // fall through to the normal path
                }
            }
        }

        byte[] remote = readRemote(fileName);
        if (remote != null) {
            writeLocal(fileName, remote);
            return (List<T>) deserializeFromText(fileName, new String(remote, StandardCharsets.UTF_8));
        }

        File f = new File(DIR, fileName);
        if (!f.exists()) return new ArrayList<>();
        try {
            byte[] bytes = java.nio.file.Files.readAllBytes(f.toPath());
            return (List<T>) deserializeFromText(fileName, new String(bytes, StandardCharsets.UTF_8));
        } catch (IOException e) {
            System.err.println("[RedGrid] could not load " + fileName + ": " + e.getMessage());
            return new ArrayList<>();
        }
    }

    private static void setDirty(String fileName, boolean dirty) {
        File marker = new File(DIR, fileName + ".dirty");
        try {
            if (dirty) {
                if (!marker.exists()) marker.createNewFile();
            } else if (marker.exists()) {
                marker.delete();
            }
        } catch (IOException e) {
            System.err.println("[RedGrid] could not update dirty marker for " + fileName + ": " + e.getMessage());
        }
    }

    private static boolean isDirty(String fileName) {
        return new File(DIR, fileName + ".dirty").exists();
    }

    // ---------- Text Serialization ----------

    private static String serializeToText(String fileName, List<?> items) {
        StringBuilder sb = new StringBuilder();
        for (Object obj : items) {
            if ("users.txt".equals(fileName) && obj instanceof User u) {
                sb.append("role=").append(u.getRole().name()).append('\n');
                sb.append("id=").append(safe(u.getId())).append('\n');
                sb.append("name=").append(safe(u.getName())).append('\n');
                sb.append("phone=").append(safe(u.getPhone())).append('\n');
                sb.append("password=").append(safe(u.getPassword())).append('\n');
                sb.append("district=").append(safe(u.getDistrict())).append('\n');
                if (u instanceof Donor d) {
                    sb.append("bloodGroup=").append(d.getBloodGroup() != null ? d.getBloodGroup().name() : "").append('\n');
                    sb.append("lastDonation=").append(d.getLastDonation() != null ? d.getLastDonation().toString() : "").append('\n');
                    sb.append("availableAsDonor=").append(d.isAvailableAsDonor()).append('\n');
                } else if (u instanceof Recipient r) {
                    sb.append("bloodGroup=").append(r.getBloodGroup() != null ? r.getBloodGroup().name() : "").append('\n');
                }
                if (u.getLocation() != null) {
                    sb.append("lat=").append(u.getLocation().lat()).append('\n');
                    sb.append("lng=").append(u.getLocation().lon()).append('\n');
                }
                if (u.getFullAddress() != null) {
                    Address a = u.getFullAddress();
                    sb.append("addrDistrict=").append(safe(a.getDistrict())).append('\n');
                    sb.append("addrUpazila=").append(safe(a.getUpazila())).append('\n');
                    sb.append("addrUnion=").append(safe(a.getUnion())).append('\n');
                    sb.append("addrPostcode=").append(safe(a.getPostcode())).append('\n');
                    sb.append("addrDetail=").append(safe(a.getHospitalOrDetail())).append('\n');
                }
                sb.append("---\n");
            } else if ("requests.txt".equals(fileName) && obj instanceof BloodRequest r) {
                sb.append("id=").append(safe(r.getId())).append('\n');
                sb.append("recipientId=").append(safe(r.getRecipientId())).append('\n');
                sb.append("recipientName=").append(safe(r.getRecipientName())).append('\n');
                sb.append("bloodGroup=").append(r.getBloodGroup().name()).append('\n');
                sb.append("bags=").append(r.getBags()).append('\n');
                sb.append("hospital=").append(safe(r.getHospital())).append('\n');
                sb.append("district=").append(safe(r.getDistrict())).append('\n');
                sb.append("urgent=").append(r.isUrgent()).append('\n');
                sb.append("status=").append(r.getStatus().name()).append('\n');
                if (r.getLocation() != null) {
                    sb.append("lat=").append(r.getLocation().lat()).append('\n');
                    sb.append("lng=").append(r.getLocation().lon()).append('\n');
                }
                Map<String, BloodRequest.Response> resps = r.responsesSnapshot();
                if (!resps.isEmpty()) {
                    StringBuilder resp = new StringBuilder();
                    resps.forEach((k, v) -> {
                        if (resp.length() > 0) resp.append(',');
                        resp.append(k).append(':').append(v.name());
                    });
                    sb.append("responses=").append(resp).append('\n');
                }
                sb.append("---\n");
            } else if ("records.txt".equals(fileName) && obj instanceof DonationRecord rec) {
                sb.append("id=").append(safe(rec.getId())).append('\n');
                sb.append("donorId=").append(safe(rec.getDonorId())).append('\n');
                sb.append("donorName=").append(safe(rec.getDonorName())).append('\n');
                sb.append("recipientName=").append(safe(rec.getRecipientName())).append('\n');
                sb.append("bloodGroup=").append(rec.getBloodGroup().name()).append('\n');
                sb.append("hospital=").append(safe(rec.getHospital())).append('\n');
                sb.append("district=").append(safe(rec.getDistrict())).append('\n');
                sb.append("date=").append(rec.getDate().toString()).append('\n');
                sb.append("---\n");
            }
        }
        return sb.toString();
    }

    private static List<Serializable> deserializeFromText(String fileName, String text) {
        List<Serializable> list = new ArrayList<>();
        if (text == null || text.isBlank()) return list;

        Map<String, String> map = new LinkedHashMap<>();
        for (String rawLine : text.split("\\R")) {
            String line = rawLine.trim();
            if (line.equals("---")) {
                if (!map.isEmpty()) {
                    Serializable obj = buildObject(fileName, map);
                    if (obj != null) list.add(obj);
                    map.clear();
                }
            } else if (!line.isEmpty()) {
                int idx = line.indexOf('=');
                if (idx > 0) {
                    map.put(line.substring(0, idx), line.substring(idx + 1));
                }
            }
        }
        if (!map.isEmpty()) {
            Serializable obj = buildObject(fileName, map);
            if (obj != null) list.add(obj);
        }
        return list;
    }

    private static Serializable buildObject(String fileName, Map<String, String> m) {
        try {
            if ("users.txt".equals(fileName)) {
                User.Role role = User.Role.valueOf(m.getOrDefault("role", "DONOR"));
                String id = m.get("id");
                String name = m.get("name");
                String phone = m.get("phone");
                String pass = m.get("password");
                String dist = m.getOrDefault("district", "—");
                User u;
                if (role == User.Role.ADMIN) {
                    u = new Admin(id, name, phone, pass, dist);
                } else if (role == User.Role.RECIPIENT) {
                    BloodGroup bg = parseGroup(m.get("bloodGroup"));
                    u = new Recipient(id, name, phone, pass, dist, bg);
                } else {
                    BloodGroup bg = parseGroup(m.get("bloodGroup"));
                    Donor d = new Donor(id, name, phone, pass, dist, bg);
                    String ld = m.get("lastDonation");
                    if (ld != null && !ld.isBlank()) d.setLastDonation(LocalDate.parse(ld));
                    d.setAvailableAsDonor(Boolean.parseBoolean(m.getOrDefault("availableAsDonor", "false")));
                    u = d;
                }
                if (m.containsKey("lat") && m.containsKey("lng")) {
                    u.setLocation(new GeoPoint(Double.parseDouble(m.get("lat")), Double.parseDouble(m.get("lng"))));
                }
                if (m.containsKey("addrDistrict")) {
                    u.setFullAddress(new Address(
                        m.getOrDefault("addrDistrict", ""),
                        m.getOrDefault("addrUpazila", ""),
                        m.getOrDefault("addrUnion", ""),
                        m.getOrDefault("addrPostcode", ""),
                        m.getOrDefault("addrDetail", "")));
                }
                return u;
            } else if ("requests.txt".equals(fileName)) {
                GeoPoint gp = (m.containsKey("lat") && m.containsKey("lng"))
                        ? new GeoPoint(Double.parseDouble(m.get("lat")), Double.parseDouble(m.get("lng")))
                        : null;
                BloodRequest r = new BloodRequest(
                        m.get("id"),
                        m.get("recipientId"),
                        m.get("recipientName"),
                        parseGroup(m.get("bloodGroup")),
                        Integer.parseInt(m.getOrDefault("bags", "1")),
                        m.get("hospital"),
                        m.getOrDefault("district", "—"),
                        gp,
                        Boolean.parseBoolean(m.getOrDefault("urgent", "false"))
                );
                r.setStatus(BloodRequest.Status.valueOf(m.getOrDefault("status", "OPEN")));
                String resp = m.get("responses");
                if (resp != null && !resp.isBlank()) {
                    for (String pair : resp.split(",")) {
                        String[] kv = pair.split(":", 2);
                        if (kv.length == 2) {
                            r.recordResponse(kv[0], BloodRequest.Response.valueOf(kv[1]));
                        }
                    }
                }
                return r;
            } else if ("records.txt".equals(fileName)) {
                return new DonationRecord(
                        m.get("id"),
                        m.get("donorId"),
                        m.get("donorName"),
                        m.get("recipientName"),
                        parseGroup(m.get("bloodGroup")),
                        m.get("hospital"),
                        m.getOrDefault("district", "—"),
                        LocalDate.parse(m.get("date"))
                );
            }
        } catch (Exception e) {
            System.err.println("[RedGrid] skipped malformed record in " + fileName + ": " + e.getMessage());
        }
        return null;
    }

    private static BloodGroup parseGroup(String s) {
        return (s == null || s.isBlank()) ? BloodGroup.O_POS : BloodGroup.valueOf(s);
    }

    private static String safe(String s) {
        return s == null ? "" : s.replace("\n", " ").replace("\r", " ");
    }

    // ---------- Local & Remote I/O ----------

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
        if (!shouldTryRemote()) return null;
        try {
            HttpRequest req = HttpRequest.newBuilder()
                    .uri(URI.create(SERVER_URL + "/data?file=" + fileName))
                    .timeout(Duration.ofSeconds(10))
                    .GET()
                    .build();
            HttpResponse<byte[]> res = HTTP.send(req, HttpResponse.BodyHandlers.ofByteArray());
            markRemoteOk();
            if (res.statusCode() == 200) return res.body();
        } catch (Exception e) {
            markRemoteOffline();
            System.err.println("[RedGrid] offline, using local " + fileName + ": " + e.getMessage());
        }
        return null;
    }

    /** Returns true only when the server confirmed the write. */
    private static boolean writeRemote(String fileName, byte[] bytes) {
        if (isLocalMode()) return true;
        // Offline: keep the local copy and a dirty marker; no network delay.
        if (!shouldTryRemote()) return false;
        try {
            HttpRequest req = HttpRequest.newBuilder()
                    .uri(URI.create(SERVER_URL + "/data?file=" + fileName))
                    .timeout(Duration.ofSeconds(10))
                    .header("Content-Type", "text/plain; charset=utf-8")
                    .POST(HttpRequest.BodyPublishers.ofByteArray(bytes))
                    .build();
            HttpResponse<Void> res = HTTP.send(req, HttpResponse.BodyHandlers.discarding());
            boolean ok = res.statusCode() >= 200 && res.statusCode() < 300;
            if (ok) {
                markRemoteOk();
            } else {
                markRemoteOffline();
                System.err.println("[RedGrid] remote write rejected (" + fileName + "): HTTP " + res.statusCode());
            }
            return ok;
        } catch (Exception e) {
            markRemoteOffline();
            System.err.println("[RedGrid] offline, saved " + fileName + " locally: " + e.getMessage());
            return false;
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
