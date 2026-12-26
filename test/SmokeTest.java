import java.net.URI;
import java.net.http.*;
import java.util.regex.*;

/** End-to-end API test. Start the server first, then: java test/SmokeTest.java 8080 */
public class SmokeTest {
    static String base;
    static int passed, failed;

    record Res(int status, String body, String cookie) {}

    static Res call(String path, String json, String cookie) throws Exception {
        var b = HttpRequest.newBuilder(URI.create(base + path));
        if (cookie != null) b.header("Cookie", cookie);
        if (json != null) b.header("Content-Type", "application/json").POST(HttpRequest.BodyPublishers.ofString(json));
        var r = HttpClient.newHttpClient().send(b.build(), HttpResponse.BodyHandlers.ofString());
        return new Res(r.statusCode(), r.body(), r.headers().firstValue("set-cookie").map(c -> c.split(";")[0]).orElse(null));
    }

    static void check(String name, boolean ok) {
        System.out.println((ok ? "PASS  " : "FAIL  ") + name);
        if (ok) passed++; else failed++;
    }

    static String find(String text, String regex) {
        Matcher m = Pattern.compile(regex).matcher(text);
        return m.find() ? m.group(1) : null;
    }

    public static void main(String[] args) throws Exception {
        base = "http://localhost:" + (args.length > 0 ? args[0] : "8080");
        String mail = "test" + System.currentTimeMillis() + "@lms.com";

        check("Home page loads", call("/", null, null).status() == 200);
        check("Protected API needs sign in", call("/api/courses", null, null).status() == 401);
        check("Wrong password rejected", call("/api/login", "{\"email\":\"student@lms.com\",\"password\":\"nope123\"}", null).status() == 401);
        check("Short password rejected", call("/api/register", "{\"name\":\"T\",\"email\":\"" + mail + "\",\"password\":\"1\"}", null).status() == 400);

        Res reg = call("/api/register", "{\"name\":\"Tester\",\"email\":\"" + mail + "\",\"password\":\"secret1\",\"role\":\"ADMIN\"}", null);
        String s = reg.cookie();
        check("Registration works", reg.status() == 200 && s != null);
        check("Cannot self-register as admin", reg.body().contains("\"role\":\"STUDENT\""));
        check("Duplicate email rejected", call("/api/register", "{\"name\":\"T\",\"email\":\"" + mail + "\",\"password\":\"secret1\"}", null).status() == 409);

        String list = call("/api/courses", null, s).body();
        String id = find(list, "\"id\":(\\d+),\"title\":\"Java Programming");
        check("Course catalog loads", id != null);
        String detail = call("/api/courses/" + id, null, s).body();
        check("Lessons locked before enrolling", detail.contains("\"content\":null"));
        check("Quiz blocked before enrolling", call("/api/courses/" + id + "/quiz", "{\"answers\":[1,0,2]}", s).status() == 403);

        check("Enrolment works", call("/api/courses/" + id + "/enroll", "{}", s).status() == 200);
        detail = call("/api/courses/" + id, null, s).body();
        check("Correct answers not sent to browser", !detail.contains("\"answer\""));

        String early = call("/api/courses/" + id + "/quiz", "{\"answers\":[1,0,2]}", s).body();
        check("Quiz graded on server", early.contains("\"score\":100"));
        check("No certificate before lessons are done", early.contains("\"certificate\":false"));
        Matcher m = Pattern.compile("\\{\"id\":(\\d+),\"title\":\"[^\"]*\",\"minutes\"").matcher(detail);
        String last = "";
        while (m.find()) last = call("/api/courses/" + id + "/complete", "{\"lessonId\":" + m.group(1) + "}", s).body();
        check("Certificate issued after lessons and quiz", last.contains("\"certificate\":true"));

        String code = find(call("/api/courses/" + id, null, s).body(), "\"certificate\":\"(LS-[^\"]+)\"");
        check("Certificate can be verified publicly", code != null && call("/api/verify/" + code, null, null).body().contains("Tester"));
        check("Fake certificate rejected", call("/api/verify/LS-FAKE", null, null).status() == 404);
        check("Student cannot open admin panel", call("/api/admin", null, s).status() == 403);
        check("Student cannot create a course", call("/api/courses", "{\"title\":\"x\",\"category\":\"x\",\"level\":\"x\",\"description\":\"x\",\"icon\":\"x\"}", s).status() == 403);
        check("Student cannot delete a course", call("/api/courses/" + id + "/delete", "{}", s).status() == 403);
        check("Source files are not downloadable", call("/..%2fsrc/lms/Main.java", null, null).status() == 404);

        String t = call("/api/login", "{\"email\":\"teacher@lms.com\",\"password\":\"teach123\"}", null).cookie();
        String made = call("/api/courses", "{\"title\":\"Temp\",\"category\":\"Test\",\"level\":\"Beginner\",\"description\":\"d\",\"icon\":\"x\"}", t).body();
        String cid = find(made, "\"id\":(\\d+)");
        check("Instructor creates a course", cid != null);
        check("Instructor adds a lesson", call("/api/courses/" + cid + "/lesson", "{\"title\":\"L\",\"content\":\"C\",\"minutes\":5}", t).status() == 200);
        check("Instructor adds a question", call("/api/courses/" + cid + "/question", "{\"text\":\"Q\",\"options\":[\"a\",\"b\"],\"answer\":0}", t).status() == 200);
        check("Instructor deletes own course", call("/api/courses/" + cid + "/delete", "{}", t).status() == 200);

        String a = call("/api/login", "{\"email\":\"admin@lms.com\",\"password\":\"admin123\"}", null).cookie();
        check("Admin report loads", call("/api/admin", null, a).body().contains("byCategory"));
        check("Sign out ends session", call("/api/logout", "{}", s).status() == 200 && call("/api/me", null, s).status() == 401);

        System.out.println("\n" + passed + " passed, " + failed + " failed");
        System.exit(failed == 0 ? 0 : 1);
    }
}
