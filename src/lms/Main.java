package lms;

import com.sun.net.httpserver.*;
import java.io.*;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executors;
import lms.Models.User;
import static lms.Json.obj;

/** Web server and REST controller. Start this class to run the application. */
public class Main {
    private static final Map<String, Integer> SESSIONS = new ConcurrentHashMap<>();
    private static Store store;
    private static Service service;
    private static final Path WEB = Path.of("web").toAbsolutePath().normalize();

    public static void main(String[] args) throws Exception {
        int port = args.length > 0 ? Integer.parseInt(args[0])
                : Integer.parseInt(System.getenv().getOrDefault("PORT", "8080"));
        Path dataFile = Path.of(args.length > 1 ? args[1] : "data/lms.db");
        store = new Store(dataFile);
        service = new Service(store);
        // Only this computer by default; a hosting service sets HOST=0.0.0.0
        String host = System.getenv().getOrDefault("HOST", "127.0.0.1");
        HttpServer server = HttpServer.create(new InetSocketAddress(host, port), 0);
        server.createContext("/api/", Main::api);
        server.createContext("/", Main::files);
        server.setExecutor(Executors.newFixedThreadPool(8));
        server.start();
        System.out.println("LearnSphere LMS is running at http://localhost:" + port);
        System.out.println("Press Ctrl+C to stop.");
    }

    private static void files(HttpExchange x) throws IOException {
        String p = x.getRequestURI().getPath();
        Path f = WEB.resolve(p.equals("/") ? "index.html" : p.substring(1)).normalize();
        if (!f.startsWith(WEB) || !Files.isRegularFile(f)) {
            send(x, 404, "text/plain", "Not found".getBytes());
            return;
        }
        String n = f.getFileName().toString();
        String type = n.endsWith(".css") ? "text/css" : n.endsWith(".js") ? "text/javascript" : "text/html";
        send(x, 200, type + "; charset=utf-8", Files.readAllBytes(f));
    }

    private static void api(HttpExchange x) throws IOException {
        int status = 200;
        Object result;
        try {
            String method = x.getRequestMethod();
            Map<?, ?> body = Map.of();
            if (method.equals("POST")) {
                // Requiring JSON stops other websites from posting forms to us
                String ct = x.getRequestHeaders().getFirst("Content-Type");
                if (ct == null || !ct.startsWith("application/json")) throw new ApiException(415, "Send JSON");
                byte[] raw = x.getRequestBody().readNBytes(100_001);
                if (raw.length > 100_000) throw new ApiException(413, "Request too large");
                if (raw.length > 0) {
                    if (!(Json.parse(new String(raw, StandardCharsets.UTF_8)) instanceof Map<?, ?> m))
                        throw new ApiException(400, "Expected a JSON object");
                    body = m;
                }
            }
            synchronized (Main.class) {
                result = route(x, method, x.getRequestURI().getPath().substring(5).split("/"), body);
            }
        } catch (ApiException e) {
            status = e.status;
            result = obj("error", e.getMessage());
        } catch (IllegalArgumentException e) {
            status = 400;
            result = obj("error", "Invalid request");
        } catch (Exception e) {
            e.printStackTrace();
            status = 500;
            result = obj("error", "Something went wrong on the server");
        }
        send(x, status, "application/json; charset=utf-8", Json.write(result).getBytes(StandardCharsets.UTF_8));
    }

    private static Object route(HttpExchange x, String method, String[] p, Map<?, ?> body) {
        boolean post = method.equals("POST");
        String head = p[0];

        if (post && head.equals("register")) {
            User u = service.register(text(body, "name", 60), text(body, "email", 100),
                    text(body, "password", 100), String.valueOf(body.get("role")));
            return startSession(x, u);
        }
        if (post && head.equals("login"))
            return startSession(x, service.login(text(body, "email", 100), text(body, "password", 100)));
        if (!post && head.equals("verify") && p.length == 2) return service.certificate(p[1]);
        if (post && head.equals("logout")) {
            SESSIONS.remove(sessionId(x));
            x.getResponseHeaders().add("Set-Cookie", "sid=; Path=/; Max-Age=0; HttpOnly; SameSite=Strict");
            return obj("ok", true);
        }

        // Everything below needs a signed-in user
        Integer uid = SESSIONS.get(sessionId(x));
        User me = uid == null ? null : store.data.users.get(uid);
        if (me == null || !me.active) throw new ApiException(401, "Please sign in");

        if (!post && head.equals("me")) return service.profile(me);
        if (!post && head.equals("leaderboard")) return service.leaderboard();
        if (!post && head.equals("admin")) return service.adminReport(me);
        if (post && head.equals("admin") && p.length == 3) {
            service.toggleUser(me, number(p[2]));
            return obj("ok", true);
        }
        if (head.equals("courses") && p.length == 1) {
            if (!post) return store.data.courses.values().stream().map(c -> service.summary(me, c)).toList();
            var c = service.createCourse(me, text(body, "title", 80), text(body, "category", 40),
                    text(body, "level", 20), text(body, "description", 500), text(body, "icon", 8));
            return obj("id", c.id);
        }
        if (head.equals("courses")) {
            var c = service.course(number(p[1]));
            if (!post && p.length == 2) return service.detail(me, c);
            if (post && p.length == 3) {
                switch (p[2]) {
                    case "enroll" -> service.enroll(me, c);
                    case "complete" -> { return service.completeLesson(me, c, integer(body, "lessonId")); }
                    case "quiz" -> { return service.submitQuiz(me, c, list(body, "answers")); }
                    case "post" -> service.post(me, c, text(body, "text", 1000));
                    case "rate" -> service.rate(me, c, integer(body, "stars"));
                    case "lesson" -> service.addLesson(me, c, text(body, "title", 100),
                            text(body, "content", 20_000), integer(body, "minutes"));
                    case "question" -> service.addQuestion(me, c, text(body, "text", 300),
                            list(body, "options").stream().map(String::valueOf).map(String::trim)
                                    .filter(s -> !s.isEmpty()).toList(), integer(body, "answer"));
                    case "delete" -> service.deleteCourse(me, c);
                    default -> throw new ApiException(404, "Unknown action");
                }
                return obj("ok", true);
            }
        }
        throw new ApiException(404, "Not found");
    }

    // ---------- helpers ----------
    private static Object startSession(HttpExchange x, User u) {
        String sid = Security.token(24);
        SESSIONS.put(sid, u.id);
        x.getResponseHeaders().add("Set-Cookie", "sid=" + sid + "; Path=/; HttpOnly; SameSite=Strict"
                + ("0.0.0.0".equals(System.getenv("HOST")) ? "; Secure" : ""));
        return service.profile(u);
    }

    private static String sessionId(HttpExchange x) {
        String cookie = x.getRequestHeaders().getFirst("Cookie");
        if (cookie != null)
            for (String part : cookie.split(";"))
                if (part.trim().startsWith("sid=")) return part.trim().substring(4);
        return "";
    }

    private static String text(Map<?, ?> body, String key, int max) {
        if (!(body.get(key) instanceof String s) || s.isBlank()) throw new ApiException(400, "Please fill in: " + key);
        if (s.length() > max) throw new ApiException(400, key + " is too long");
        return s.trim();
    }

    private static int integer(Map<?, ?> body, String key) {
        if (!(body.get(key) instanceof Number n)) throw new ApiException(400, "Please fill in: " + key);
        return n.intValue();
    }

    private static List<?> list(Map<?, ?> body, String key) {
        if (!(body.get(key) instanceof List<?> l)) throw new ApiException(400, "Please fill in: " + key);
        return l;
    }

    private static int number(String s) {
        try { return Integer.parseInt(s); }
        catch (NumberFormatException e) { throw new ApiException(404, "Not found"); }
    }

    private static void send(HttpExchange x, int status, String type, byte[] bytes) throws IOException {
        var h = x.getResponseHeaders();
        h.set("Content-Type", type);
        h.set("Cache-Control", "no-store");
        h.set("X-Content-Type-Options", "nosniff");
        x.sendResponseHeaders(status, bytes.length);
        try (OutputStream out = x.getResponseBody()) { out.write(bytes); }
    }
}
