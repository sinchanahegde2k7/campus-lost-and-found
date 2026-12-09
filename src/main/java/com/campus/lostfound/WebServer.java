package com.campus.lostfound;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Base64;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executors;

/**
 * Lightweight HTTP server built with Java's standard com.sun.net.httpserver.HttpServer.
 * Serves the web frontend and JSON APIs without any external web frameworks.
 */
public class WebServer {

    private final LostFoundManager manager = new LostFoundManager();
    private final Map<String, User> sessions = new ConcurrentHashMap<>();
    private final int port;

    public WebServer(int port) {
        this.port = port;
    }

    public void start() throws IOException {
        HttpServer server = HttpServer.create(new InetSocketAddress(port), 0);
        server.setExecutor(Executors.newFixedThreadPool(8));

        // API routes
        server.createContext("/api/register", ex -> handleApi(ex, this::handleRegister));
        server.createContext("/api/login", ex -> handleApi(ex, this::handleLogin));
        server.createContext("/api/logout", ex -> handleApi(ex, this::handleLogout));
        server.createContext("/api/me", ex -> handleApi(ex, this::handleMe));
        server.createContext("/api/stats", ex -> handleApi(ex, this::handleStats));
        server.createContext("/api/items/update", ex -> handleApi(ex, this::handleUpdateItem));
        server.createContext("/api/items/resolve", ex -> handleApi(ex, this::handleResolveItem));
        server.createContext("/api/items", ex -> handleApi(ex, this::handleItems));
        server.createContext("/api/my-items", ex -> handleApi(ex, this::handleMyItems));
        server.createContext("/api/matches", ex -> handleApi(ex, this::handleMatches));
        server.createContext("/api/claims", ex -> handleApi(ex, this::handleClaims));
        server.createContext("/api/my-claims", ex -> handleApi(ex, this::handleMyClaims));
        server.createContext("/api/admin/claims/approve", ex -> handleApi(ex, this::handleApproveClaim));
        server.createContext("/api/admin/claims/reject", ex -> handleApi(ex, this::handleRejectClaim));
        server.createContext("/api/admin/claims", ex -> handleApi(ex, this::handleAdminClaims));
        server.createContext("/api/admin/items/return", ex -> handleApi(ex, this::handleMarkReturned));
        server.createContext("/api/admin/items/delete", ex -> handleApi(ex, this::handleDeleteItem));

        // Uploaded images and static frontend files
        server.createContext("/uploads/", this::handleUploadedImage);
        server.createContext("/", this::handleStatic);

        server.start();
        System.out.println("Campus Lost & Found Web App running at: http://localhost:" + port);
    }

    @FunctionalInterface
    private interface ApiHandler {
        void process(HttpExchange exchange) throws Exception;
    }

    private void handleApi(HttpExchange ex, ApiHandler handler) throws IOException {
        try {
            if ("OPTIONS".equalsIgnoreCase(ex.getRequestMethod())) {
                sendJson(ex, 200, "{\"ok\":true}");
                return;
            }
            handler.process(ex);
        } catch (IllegalArgumentException e) {
            sendJson(ex, 400, "{\"error\":\"" + esc(e.getMessage()) + "\"}");
        } catch (SecurityException e) {
            sendJson(ex, 401, "{\"error\":\"" + esc(e.getMessage()) + "\"}");
        } catch (Exception e) {
            sendJson(ex, 500, "{\"error\":\"Server error: " + esc(e.getMessage()) + "\"}");
        }
    }

    // -------------------------------------------------------------------------
    // API Endpoints
    // -------------------------------------------------------------------------

    private void handleRegister(HttpExchange ex) throws IOException {
        Map<String, String> body = parseFormBody(ex);
        User user = manager.register(
                body.get("name"), body.get("email"), body.get("password"),
                body.get("role"), body.get("usnOrEmpId"), body.get("phone")
        );
        sendJson(ex, 200, "{\"message\":\"Registration successful!\",\"user\":" + userToJson(user) + "}");
    }

    private void handleLogin(HttpExchange ex) throws IOException {
        Map<String, String> body = parseFormBody(ex);
        User user = manager.login(body.get("email"), body.get("password"));
        String token = UUID.randomUUID().toString();
        sessions.put(token, user);
        sendJson(ex, 200, "{\"token\":\"" + token + "\",\"user\":" + userToJson(user) + "}");
    }

    private void handleLogout(HttpExchange ex) throws IOException {
        String token = ex.getRequestHeaders().getFirst("X-Session-Token");
        if (token != null) sessions.remove(token);
        sendJson(ex, 200, "{\"ok\":true}");
    }

    private void handleMe(HttpExchange ex) throws IOException {
        User user = requireSession(ex);
        sendJson(ex, 200, userToJson(user));
    }

    private void handleStats(HttpExchange ex) throws IOException {
        User user = requireSession(ex);
        List<Item> all = manager.searchItems("", "All", "", "", "ALL", "ALL");
        long lost = all.stream().filter(i -> i.getType().equals("LOST") && i.getStatus().equals("LOST")).count();
        long found = all.stream().filter(i -> i.getType().equals("FOUND") && i.getStatus().equals("FOUND")).count();
        long claimed = all.stream().filter(i -> i.getStatus().equals("CLAIMED")).count();
        long returned = all.stream().filter(i -> i.getType().equals("FOUND") && i.getStatus().equals("RETURNED")).count();
        int myReports = manager.getItemsByUser(user.getId()).size();
        long pendingClaims = manager.getAllClaims().stream().filter(c -> c.getStatus().equals("PENDING")).count();

        String json = String.format(
                "{\"lost\":%d,\"found\":%d,\"claimed\":%d,\"returned\":%d,\"myReports\":%d,\"pendingClaims\":%d,\"users\":%d}",
                lost, found, claimed, returned, myReports, pendingClaims, manager.getUserCount()
        );
        sendJson(ex, 200, json);
    }

    private void handleItems(HttpExchange ex) throws IOException {
        User user = requireSession(ex);
        if ("GET".equalsIgnoreCase(ex.getRequestMethod())) {
            Map<String, String> q = parseQuery(ex.getRequestURI().getRawQuery());
            List<Item> list = manager.searchItems(
                    q.get("keyword"), q.get("category"), q.get("location"),
                    q.get("date"), q.get("type"), q.get("status")
            );
            sendJson(ex, 200, itemsToJson(list));
        } else if ("POST".equalsIgnoreCase(ex.getRequestMethod())) {
            Map<String, String> body = parseFormBody(ex);
            String imagePath = saveBase64Image(body.get("imageData"), body.get("imageName"));
            Item item = manager.addItem(
                    user, body.get("type"), body.get("name"), body.get("category"),
                    body.get("description"), body.get("location"), body.get("date"),
                    imagePath, body.get("question"), body.get("answer")
            );
            sendJson(ex, 200, itemToJson(item));
        }
    }

    private void handleUpdateItem(HttpExchange ex) throws IOException {
        User user = requireSession(ex);
        Map<String, String> body = parseFormBody(ex);
        int id = Integer.parseInt(body.get("id"));
        String imagePath = null;
        if (body.containsKey("imageData") && !body.get("imageData").isEmpty()) {
            imagePath = saveBase64Image(body.get("imageData"), body.get("imageName"));
        } else if ("true".equals(body.get("clearImage"))) {
            imagePath = "";
        }
        Item updated = manager.updateItem(
                id, user, body.get("name"), body.get("category"), body.get("description"),
                body.get("location"), body.get("date"), imagePath,
                body.get("question"), body.get("answer")
        );
        sendJson(ex, 200, itemToJson(updated));
    }

    private void handleMyItems(HttpExchange ex) throws IOException {
        User user = requireSession(ex);
        sendJson(ex, 200, itemsToJson(manager.getItemsByUser(user.getId())));
    }

    private void handleMatches(HttpExchange ex) throws IOException {
        requireSession(ex);
        Map<String, String> q = parseQuery(ex.getRequestURI().getRawQuery());
        int itemId = Integer.parseInt(q.get("itemId"));
        List<LostFoundManager.MatchEntry> matches = manager.findTopMatches(itemId);

        StringBuilder sb = new StringBuilder("[");
        for (int i = 0; i < matches.size(); i++) {
            LostFoundManager.MatchEntry m = matches.get(i);
            if (i > 0) sb.append(",");
            sb.append("{\"score\":").append(m.score)
              .append(",\"reasons\":\"").append(esc(m.reasons))
              .append("\",\"item\":").append(itemToJson(m.item)).append("}");
        }
        sb.append("]");
        sendJson(ex, 200, sb.toString());
    }

    private void handleClaims(HttpExchange ex) throws IOException {
        User user = requireSession(ex);
        Map<String, String> body = parseFormBody(ex);
        int itemId = Integer.parseInt(body.get("itemId"));
        Claim claim = manager.submitClaim(itemId, user, body.get("answer"));
        sendJson(ex, 200, claimToJson(claim));
    }

    private void handleMyClaims(HttpExchange ex) throws IOException {
        User user = requireSession(ex);
        sendJson(ex, 200, claimsToJson(manager.getClaimsByUser(user.getId())));
    }

    private void handleAdminClaims(HttpExchange ex) throws IOException {
        User user = requireSession(ex);
        if (!user.getRole().equals("ADMIN")) throw new SecurityException("Admin access only.");
        sendJson(ex, 200, claimsToJson(manager.getAllClaims()));
    }

    private void handleApproveClaim(HttpExchange ex) throws IOException {
        User user = requireSession(ex);
        Map<String, String> body = parseFormBody(ex);
        manager.approveClaim(Integer.parseInt(body.get("claimId")), user);
        sendJson(ex, 200, "{\"ok\":true}");
    }

    private void handleRejectClaim(HttpExchange ex) throws IOException {
        User user = requireSession(ex);
        Map<String, String> body = parseFormBody(ex);
        manager.rejectClaim(Integer.parseInt(body.get("claimId")), user);
        sendJson(ex, 200, "{\"ok\":true}");
    }

    private void handleMarkReturned(HttpExchange ex) throws IOException {
        User user = requireSession(ex);
        Map<String, String> body = parseFormBody(ex);
        manager.markAsReturned(Integer.parseInt(body.get("itemId")), user);
        sendJson(ex, 200, "{\"ok\":true}");
    }

    private void handleResolveItem(HttpExchange ex) throws IOException {
        User user = requireSession(ex);
        Map<String, String> body = parseFormBody(ex);
        manager.markAsResolved(Integer.parseInt(body.get("itemId")), user);
        sendJson(ex, 200, "{\"ok\":true}");
    }

    private void handleDeleteItem(HttpExchange ex) throws IOException {
        User user = requireSession(ex);
        Map<String, String> body = parseFormBody(ex);
        manager.deleteItem(Integer.parseInt(body.get("itemId")), user);
        sendJson(ex, 200, "{\"ok\":true}");
    }

    // -------------------------------------------------------------------------
    // Static Files & Image Serving
    // -------------------------------------------------------------------------

    private void handleUploadedImage(HttpExchange ex) throws IOException {
        String path = ex.getRequestURI().getPath();
        String fileName = new File(path).getName();
        Path file = Paths.get("uploads", fileName);
        if (!Files.exists(file)) {
            sendText(ex, 404, "text/plain", "Image not found");
            return;
        }
        String lower = fileName.toLowerCase();
        String mime = lower.endsWith(".png") ? "image/png"
                : lower.endsWith(".gif") ? "image/gif" : "image/jpeg";
        byte[] bytes = Files.readAllBytes(file);
        ex.getResponseHeaders().set("Content-Type", mime);
        ex.sendResponseHeaders(200, bytes.length);
        try (OutputStream os = ex.getResponseBody()) {
            os.write(bytes);
        }
    }

    private void handleStatic(HttpExchange ex) throws IOException {
        String reqPath = ex.getRequestURI().getPath();
        if (reqPath.equals("/") || reqPath.isEmpty()) reqPath = "/index.html";
        if (reqPath.contains("..")) {
            sendText(ex, 403, "text/plain", "Forbidden");
            return;
        }

        byte[] content = readStaticResource("web" + reqPath);
        if (content == null) {
            sendText(ex, 404, "text/plain", "Not Found");
            return;
        }

        String mime = "text/plain; charset=utf-8";
        if (reqPath.endsWith(".html")) mime = "text/html; charset=utf-8";
        else if (reqPath.endsWith(".css")) mime = "text/css; charset=utf-8";
        else if (reqPath.endsWith(".js")) mime = "application/javascript; charset=utf-8";

        ex.getResponseHeaders().set("Content-Type", mime);
        ex.sendResponseHeaders(200, content.length);
        try (OutputStream os = ex.getResponseBody()) {
            os.write(content);
        }
    }

    private byte[] readStaticResource(String relPath) throws IOException {
        // Try filesystem first (great during dev), then classpath (great in JAR/Docker)
        Path local = Paths.get("src", "main", "resources", relPath);
        if (Files.exists(local)) {
            return Files.readAllBytes(local);
        }
        try (InputStream in = getClass().getClassLoader().getResourceAsStream(relPath)) {
            if (in == null) return null;
            return in.readAllBytes();
        }
    }

    // -------------------------------------------------------------------------
    // Helpers (Auth, Form Parsing, JSON Formatting)
    // -------------------------------------------------------------------------

    private User requireSession(HttpExchange ex) {
        String token = ex.getRequestHeaders().getFirst("X-Session-Token");
        User user = (token != null) ? sessions.get(token) : null;
        if (user == null) {
            throw new SecurityException("Please sign in to continue.");
        }
        return user;
    }

    private String saveBase64Image(String dataUrl, String origName) throws IOException {
        if (dataUrl == null || dataUrl.isBlank()) return "";
        int comma = dataUrl.indexOf(',');
        String base64Part = comma >= 0 ? dataUrl.substring(comma + 1) : dataUrl;
        byte[] bytes = Base64.getDecoder().decode(base64Part);

        String ext = ".png";
        if (origName != null && origName.contains(".")) {
            ext = origName.substring(origName.lastIndexOf('.')).toLowerCase();
        }
        Path uploadDir = Paths.get("uploads");
        Files.createDirectories(uploadDir);
        String stored = "item_" + UUID.randomUUID().toString().substring(0, 8) + ext;
        Files.write(uploadDir.resolve(stored), bytes);
        return "/uploads/" + stored;
    }

    private Map<String, String> parseFormBody(HttpExchange ex) throws IOException {
        ByteArrayOutputStream bos = new ByteArrayOutputStream();
        try (InputStream is = ex.getRequestBody()) {
            byte[] buf = new byte[4096];
            int r;
            while ((r = is.read(buf)) != -1) bos.write(buf, 0, r);
        }
        return parseQuery(bos.toString(StandardCharsets.UTF_8));
    }

    private Map<String, String> parseQuery(String raw) {
        Map<String, String> map = new HashMap<>();
        if (raw == null || raw.isEmpty()) return map;
        for (String pair : raw.split("&")) {
            int eq = pair.indexOf('=');
            if (eq > 0) {
                String k = URLDecoder.decode(pair.substring(0, eq), StandardCharsets.UTF_8);
                String v = URLDecoder.decode(pair.substring(eq + 1), StandardCharsets.UTF_8);
                map.put(k, v);
            }
        }
        return map;
    }

    private void sendJson(HttpExchange ex, int status, String json) throws IOException {
        sendText(ex, status, "application/json; charset=utf-8", json);
    }

    private void sendText(HttpExchange ex, int status, String contentType, String text) throws IOException {
        byte[] bytes = text.getBytes(StandardCharsets.UTF_8);
        ex.getResponseHeaders().set("Content-Type", contentType);
        ex.sendResponseHeaders(status, bytes.length);
        try (OutputStream os = ex.getResponseBody()) {
            os.write(bytes);
        }
    }

    private String userToJson(User u) {
        return String.format(
                "{\"id\":%d,\"name\":\"%s\",\"email\":\"%s\",\"role\":\"%s\",\"usnOrEmpId\":\"%s\",\"phone\":\"%s\"}",
                u.getId(), esc(u.getName()), esc(u.getEmail()), esc(u.getRole()),
                esc(u.getUsnOrEmpId()), esc(u.getPhone())
        );
    }

    private String itemToJson(Item i) {
        return String.format(
                "{\"id\":%d,\"userId\":%d,\"reporterName\":\"%s\",\"type\":\"%s\",\"name\":\"%s\","
                        + "\"category\":\"%s\",\"description\":\"%s\",\"location\":\"%s\",\"date\":\"%s\","
                        + "\"imagePath\":\"%s\",\"status\":\"%s\",\"verificationQuestion\":\"%s\"}",
                i.getId(), i.getUserId(), esc(i.getReporterName()), esc(i.getType()), esc(i.getName()),
                esc(i.getCategory()), esc(i.getDescription()), esc(i.getLocation()), esc(i.getDate()),
                esc(i.getImagePath()), esc(i.getStatus()), esc(i.getVerificationQuestion())
        );
    }

    private String itemsToJson(List<Item> list) {
        StringBuilder sb = new StringBuilder("[");
        for (int i = 0; i < list.size(); i++) {
            if (i > 0) sb.append(",");
            sb.append(itemToJson(list.get(i)));
        }
        return sb.append("]").toString();
    }

    private String claimToJson(Claim c) {
        String finderName = "";
        String finderEmail = "";
        String finderPhone = "";
        String itemLocation = "";
        if ("APPROVED".equals(c.getStatus())) {
            Item item = manager.findItemById(c.getItemId());
            if (item != null) {
                itemLocation = item.getLocation();
                User finder = manager.findUserById(item.getUserId());
                if (finder != null) {
                    finderName = finder.getName();
                    finderEmail = finder.getEmail();
                    finderPhone = finder.getPhone();
                }
            }
        }
        return String.format(
                "{\"id\":%d,\"itemId\":%d,\"itemName\":\"%s\",\"claimantName\":\"%s\","
                        + "\"claimantEmail\":\"%s\",\"question\":\"%s\",\"expectedAnswer\":\"%s\","
                        + "\"answerGiven\":\"%s\",\"status\":\"%s\",\"createdAt\":\"%s\","
                        + "\"finderName\":\"%s\",\"finderEmail\":\"%s\",\"finderPhone\":\"%s\",\"itemLocation\":\"%s\"}",
                c.getId(), c.getItemId(), esc(c.getItemName()), esc(c.getClaimantName()),
                esc(c.getClaimantEmail()), esc(c.getQuestion()), esc(c.getExpectedAnswer()),
                esc(c.getAnswerGiven()), esc(c.getStatus()), esc(c.getCreatedAt()),
                esc(finderName), esc(finderEmail), esc(finderPhone), esc(itemLocation)
        );
    }

    private String claimsToJson(List<Claim> list) {
        StringBuilder sb = new StringBuilder("[");
        for (int i = 0; i < list.size(); i++) {
            if (i > 0) sb.append(",");
            sb.append(claimToJson(list.get(i)));
        }
        return sb.append("]").toString();
    }

    private String esc(String s) {
        if (s == null) return "";
        return s.replace("\\", "\\\\")
                .replace("\"", "\\\"")
                .replace("\n", "\\n")
                .replace("\r", "");
    }
}
