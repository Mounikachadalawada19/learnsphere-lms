package lms;

import java.time.LocalDate;
import java.util.*;
import java.util.stream.Collectors;
import lms.Models.*;
import static lms.Json.obj;

/** Business logic: enrolment, progress, quizzes, certificates, badges and reports. */
public class Service {
    public static final int PASS_MARK = 60;
    private final Store store;

    public Service(Store store) { this.store = store; }

    // ---------- accounts ----------
    public User register(String name, String email, String password, String role) {
        if (!email.matches("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$")) throw new ApiException(400, "Enter a valid email address");
        if (password.length() < 6) throw new ApiException(400, "Password needs at least 6 characters");
        if (store.userByEmail(email) != null) throw new ApiException(409, "That email is already registered");
        User u = new User();
        u.id = store.newId();
        u.name = name;
        u.email = email.toLowerCase();
        u.passwordHash = Security.hash(password);
        // Nobody can sign themselves up as an administrator
        u.role = "INSTRUCTOR".equals(role) ? Role.INSTRUCTOR : Role.STUDENT;
        store.data.users.put(u.id, u);
        store.save();
        return u;
    }

    public User login(String email, String password) {
        User u = store.userByEmail(email);
        if (u == null || !Security.verify(password, u.passwordHash)) throw new ApiException(401, "Wrong email or password");
        if (!u.active) throw new ApiException(403, "This account has been disabled");
        return u;
    }

    public Map<String, Object> profile(User u) {
        List<Enrollment> mine = store.data.enrollments.stream().filter(e -> e.userId == u.id).toList();
        long lessons = mine.stream().mapToLong(e -> e.completed.size()).sum();
        long certs = mine.stream().filter(e -> e.certificateCode != null).count();
        boolean perfect = mine.stream().anyMatch(e -> e.bestScore == 100);
        List<Object> badges = List.of(
                badge("\uD83D\uDC63", "First Step", "Complete a lesson", lessons >= 1),
                badge("\uD83D\uDCDA", "Explorer", "Join 3 courses", mine.size() >= 3),
                badge("\uD83C\uDFAF", "Sharp Shooter", "Score 100% on a quiz", perfect),
                badge("\uD83C\uDF93", "Graduate", "Earn a certificate", certs >= 1),
                badge("\u2B50", "Rising Star", "Reach 300 XP", u.xp >= 300));
        return obj("id", u.id, "name", u.name, "email", u.email, "role", u.role, "xp", u.xp,
                "level", u.xp / 200 + 1, "levelProgress", (u.xp % 200) / 2,
                "lessonsDone", lessons, "certificates", certs, "badges", badges);
    }

    private Object badge(String icon, String name, String how, boolean earned) {
        return obj("icon", icon, "name", name, "how", how, "earned", earned);
    }

    // ---------- courses ----------
    public Course course(int id) {
        Course c = store.data.courses.get(id);
        if (c == null) throw new ApiException(404, "Course not found");
        return c;
    }

    public boolean canManage(User u, Course c) {
        return u.role == Role.ADMIN || (u.role == Role.INSTRUCTOR && c.instructorId == u.id);
    }

    private int percent(Course c, Enrollment e) {
        if (c.lessons.isEmpty()) return 0;
        long done = c.lessons.stream().filter(l -> e.completed.contains(l.id)).count();
        return (int) (done * 100 / c.lessons.size());
    }

    public Map<String, Object> summary(User u, Course c) {
        Enrollment e = store.enrollment(u.id, c.id);
        User teacher = store.data.users.get(c.instructorId);
        double rating = c.ratings.values().stream().mapToInt(Integer::intValue).average().orElse(0);
        return obj("id", c.id, "title", c.title, "category", c.category, "level", c.level,
                "description", c.description, "icon", c.icon,
                "instructor", teacher == null ? "Unknown" : teacher.name,
                "lessonCount", c.lessons.size(), "minutes", c.lessons.stream().mapToInt(l -> l.minutes).sum(),
                "students", store.data.enrollments.stream().filter(x -> x.courseId == c.id).count(),
                "rating", Math.round(rating * 10) / 10.0, "ratingCount", c.ratings.size(),
                "enrolled", e != null, "progress", e == null ? 0 : percent(c, e),
                "certificate", e == null ? null : e.certificateCode,
                "canManage", canManage(u, c));
    }

    public Map<String, Object> detail(User u, Course c) {
        Map<String, Object> m = summary(u, c);
        Enrollment e = store.enrollment(u.id, c.id);
        boolean open = e != null || canManage(u, c);
        m.put("lessons", c.lessons.stream().map(l -> obj("id", l.id, "title", l.title, "minutes", l.minutes,
                "content", open ? l.content : null,
                "done", e != null && e.completed.contains(l.id))).toList());
        // The correct answers are never sent to the browser
        m.put("quiz", open ? c.quiz.stream().map(q -> obj("text", q.text, "options", q.options)).toList() : List.of());
        m.put("bestScore", e == null ? -1 : e.bestScore);
        m.put("attempts", e == null ? 0 : e.attempts);
        m.put("myRating", c.ratings.getOrDefault(u.id, 0));
        m.put("posts", c.posts.stream().map(p -> {
            User author = store.data.users.get(p.userId);
            return obj("name", author.name, "role", author.role, "text", p.text, "date", p.date);
        }).toList());
        if (canManage(u, c)) {
            m.put("roster", store.data.enrollments.stream().filter(x -> x.courseId == c.id).map(x -> {
                User s = store.data.users.get(x.userId);
                return obj("name", s.name, "email", s.email, "progress", percent(c, x),
                        "score", x.bestScore, "certified", x.certificateCode != null);
            }).toList());
        }
        return m;
    }

    public void enroll(User u, Course c) {
        if (u.role != Role.STUDENT) throw new ApiException(403, "Only students can enrol");
        if (store.enrollment(u.id, c.id) != null) return;
        Enrollment e = new Enrollment();
        e.userId = u.id;
        e.courseId = c.id;
        store.data.enrollments.add(e);
        u.xp += 10;
        store.save();
    }

    private Enrollment requireEnrolled(User u, Course c) {
        Enrollment e = store.enrollment(u.id, c.id);
        if (e == null) throw new ApiException(403, "Enrol in this course first");
        return e;
    }

    public Map<String, Object> completeLesson(User u, Course c, int lessonId) {
        Enrollment e = requireEnrolled(u, c);
        if (c.lessons.stream().noneMatch(l -> l.id == lessonId)) throw new ApiException(404, "Lesson not found");
        if (e.completed.add(lessonId)) u.xp += 20;
        boolean newCert = issueCertificate(c, e);
        store.save();
        return obj("progress", percent(c, e), "certificate", newCert);
    }

    public Map<String, Object> submitQuiz(User u, Course c, List<?> answers) {
        Enrollment e = requireEnrolled(u, c);
        if (c.quiz.isEmpty()) throw new ApiException(400, "This course has no quiz");
        if (answers.size() != c.quiz.size()) throw new ApiException(400, "Answer every question");
        List<Object> review = new ArrayList<>();
        int correct = 0;
        for (int i = 0; i < c.quiz.size(); i++) {
            Question q = c.quiz.get(i);
            boolean ok = answers.get(i) instanceof Number n && n.intValue() == q.answer;
            if (ok) correct++;
            review.add(obj("correct", ok));
        }
        int score = correct * 100 / c.quiz.size();
        if (score >= PASS_MARK && e.bestScore < PASS_MARK) u.xp += 100;
        e.bestScore = Math.max(e.bestScore, score);
        e.attempts++;
        boolean newCert = issueCertificate(c, e);
        store.save();
        return obj("score", score, "passed", score >= PASS_MARK, "review", review, "certificate", newCert);
    }

    /** A certificate needs every lesson completed and, if there is a quiz, a pass. */
    private boolean issueCertificate(Course c, Enrollment e) {
        if (e.certificateCode != null || percent(c, e) < 100) return false;
        if (!c.quiz.isEmpty() && e.bestScore < PASS_MARK) return false;
        e.certificateCode = "LS-" + Security.token(6).toUpperCase();
        e.certificateDate = LocalDate.now();
        return true;
    }

    public Map<String, Object> certificate(String code) {
        Enrollment e = store.data.enrollments.stream()
                .filter(x -> code.equals(x.certificateCode)).findFirst()
                .orElseThrow(() -> new ApiException(404, "No certificate with that code"));
        Course c = course(e.courseId);
        return obj("code", code, "student", store.data.users.get(e.userId).name, "course", c.title,
                "instructor", store.data.users.get(c.instructorId).name,
                "date", e.certificateDate, "score", e.bestScore);
    }

    // ---------- community ----------
    public void post(User u, Course c, String text) {
        if (!canManage(u, c)) requireEnrolled(u, c);
        Post p = new Post();
        p.userId = u.id;
        p.text = text;
        p.date = LocalDate.now();
        c.posts.add(p);
        store.save();
    }

    public void rate(User u, Course c, int stars) {
        requireEnrolled(u, c);
        if (stars < 1 || stars > 5) throw new ApiException(400, "Rating must be 1 to 5");
        c.ratings.put(u.id, stars);
        store.save();
    }

    public List<Object> leaderboard() {
        return store.data.users.values().stream()
                .filter(u -> u.role == Role.STUDENT && u.active)
                .sorted(Comparator.comparingInt((User u) -> u.xp).reversed())
                .limit(10)
                .map(u -> (Object) obj("id", u.id, "name", u.name, "xp", u.xp, "level", u.xp / 200 + 1))
                .toList();
    }

    // ---------- instructor ----------
    private void requireManage(User u, Course c) {
        if (!canManage(u, c)) throw new ApiException(403, "You cannot change this course");
    }

    public Course createCourse(User u, String title, String category, String level, String description, String icon) {
        if (u.role == Role.STUDENT) throw new ApiException(403, "Only instructors can create courses");
        Course c = new Course();
        c.id = store.newId();
        c.instructorId = u.id;
        c.title = title;
        c.category = category;
        c.level = level;
        c.description = description;
        c.icon = icon;
        store.data.courses.put(c.id, c);
        store.save();
        return c;
    }

    public void addLesson(User u, Course c, String title, String content, int minutes) {
        requireManage(u, c);
        Lesson l = new Lesson();
        l.id = store.newId();
        l.title = title;
        l.content = content;
        l.minutes = Math.max(1, Math.min(minutes, 600));
        c.lessons.add(l);
        store.save();
    }

    public void addQuestion(User u, Course c, String text, List<String> options, int answer) {
        requireManage(u, c);
        if (options.size() < 2 || answer < 0 || answer >= options.size())
            throw new ApiException(400, "Give at least 2 options and pick the correct one");
        Question q = new Question();
        q.text = text;
        q.options = new ArrayList<>(options);
        q.answer = answer;
        c.quiz.add(q);
        store.save();
    }

    public void deleteCourse(User u, Course c) {
        requireManage(u, c);
        store.data.courses.remove(c.id);
        store.data.enrollments.removeIf(e -> e.courseId == c.id);
        store.save();
    }

    // ---------- admin ----------
    private void requireAdmin(User u) {
        if (u.role != Role.ADMIN) throw new ApiException(403, "Administrators only");
    }

    public Map<String, Object> adminReport(User admin) {
        requireAdmin(admin);
        var d = store.data;
        Map<String, Long> byCategory = d.enrollments.stream().collect(Collectors.groupingBy(
                e -> d.courses.get(e.courseId).category, TreeMap::new, Collectors.counting()));
        return obj("users", d.users.size(), "courses", d.courses.size(), "enrollments", d.enrollments.size(),
                "certificates", d.enrollments.stream().filter(e -> e.certificateCode != null).count(),
                "byCategory", byCategory,
                "people", d.users.values().stream().map(u -> obj("id", u.id, "name", u.name, "email", u.email,
                        "role", u.role, "active", u.active)).toList());
    }

    public void toggleUser(User admin, int userId) {
        requireAdmin(admin);
        User u = store.data.users.get(userId);
        if (u == null) throw new ApiException(404, "User not found");
        if (u.id == admin.id) throw new ApiException(400, "You cannot disable your own account");
        u.active = !u.active;
        store.save();
    }
}
