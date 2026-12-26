package lms;

import java.time.LocalDate;
import lms.Models.*;

/** Demo accounts and courses, loaded only when no data file exists. */
final class SeedData {
    private SeedData() {}

    static void load(Store s) {
        Service svc = new Service(s);
        User admin = svc.register("Admin", "admin@lms.com", System.getenv().getOrDefault("ADMIN_PASSWORD", "admin123"), "STUDENT");
        admin.role = Role.ADMIN;
        User t = svc.register("Prof. Ananya Rao", "teacher@lms.com", System.getenv().getOrDefault("TEACHER_PASSWORD", "teach123"), "INSTRUCTOR");
        User me = svc.register("Demo Student", "student@lms.com", "student123", "STUDENT");

        Course java = svc.createCourse(t, "Java Programming Essentials", "Programming", "Beginner",
                "Variables, classes and collections: the foundation of every Java developer.", "\u2615");
        lesson(svc, t, java, "How Java runs", "Java source files (.java) are compiled by javac into bytecode (.class). The Java Virtual Machine (JVM) runs that bytecode, so the same program works on Windows, Linux and macOS.\n\npublic class Hello {\n    public static void main(String[] args) {\n        System.out.println(\"Hello, World!\");\n    }\n}\n\nJDK = tools to develop. JRE = environment to run. JVM = the engine that executes bytecode.");
        lesson(svc, t, java, "Object-oriented programming", "OOP rests on four ideas:\n\n1. Encapsulation: keep data private and expose methods.\n2. Inheritance: a class can reuse another class with 'extends'.\n3. Polymorphism: one method call, different behaviour depending on the object.\n4. Abstraction: show what an object does and hide how.\n\nclass Animal { String sound() { return \"...\"; } }\nclass Dog extends Animal { @Override String sound() { return \"Woof\"; } }");
        lesson(svc, t, java, "Collections framework", "List keeps order and allows duplicates (ArrayList).\nSet stores unique elements (HashSet).\nMap stores key-value pairs (HashMap).\n\nList<String> names = new ArrayList<>();\nnames.add(\"Asha\");\nMap<String, Integer> marks = new HashMap<>();\nmarks.put(\"Asha\", 92);");
        q(svc, t, java, "Which component executes Java bytecode?", 1, "JDK", "JVM", "javac", "JAR");
        q(svc, t, java, "Which keyword is used for inheritance between classes?", 0, "extends", "inherits", "using", "super");
        q(svc, t, java, "Which collection does not allow duplicate elements?", 2, "ArrayList", "LinkedList", "HashSet", "Array");

        Course web = svc.createCourse(t, "Full Stack Web Development", "Web", "Intermediate",
                "Connect HTML, CSS and JavaScript to a Java REST API.", "\uD83C\uDF10");
        lesson(svc, t, web, "Client and server", "The browser (client) sends an HTTP request and the server returns a response.\n\nFront end: HTML (structure), CSS (style), JavaScript (behaviour).\nBack end: Java code that applies rules and stores data.");
        lesson(svc, t, web, "REST APIs", "REST exposes resources as URLs.\n\nGET /api/courses reads courses.\nPOST /api/courses creates one.\n\nCommon status codes: 200 OK, 400 bad request, 401 not signed in, 403 forbidden, 404 not found.");
        lesson(svc, t, web, "Calling the API from JavaScript", "const res = await fetch('/api/courses');\nconst courses = await res.json();\n\nfetch returns a Promise, and async/await makes the code read top to bottom.");
        q(svc, t, web, "Which HTTP method is normally used to create a resource?", 1, "GET", "POST", "HEAD", "OPTIONS");
        q(svc, t, web, "What does status code 404 mean?", 2, "Success", "Server crashed", "Not found", "Unauthorised");
        q(svc, t, web, "Which language styles a web page?", 0, "CSS", "HTML", "SQL", "Java");

        Course db = svc.createCourse(t, "Database Management with SQL", "Database", "Beginner",
                "Tables, keys, joins and normalisation explained simply.", "\uD83D\uDDC4\uFE0F");
        lesson(svc, t, db, "Tables and keys", "A table holds rows and columns. A primary key uniquely identifies a row. A foreign key refers to the primary key of another table.\n\nCREATE TABLE student (\n    id INT PRIMARY KEY,\n    name VARCHAR(60)\n);");
        lesson(svc, t, db, "Queries and joins", "SELECT s.name, c.title\nFROM student s\nJOIN enrollment e ON e.student_id = s.id\nJOIN course c ON c.id = e.course_id;\n\nAn inner join returns only the matching rows.");
        q(svc, t, db, "What uniquely identifies a row?", 0, "Primary key", "Foreign key", "Index name", "Column type");
        q(svc, t, db, "Which clause filters rows?", 1, "ORDER BY", "WHERE", "FROM", "SELECT");

        Course dsa = svc.createCourse(t, "Data Structures and Algorithms", "Programming", "Advanced",
                "Stacks, queues, searching and Big-O for interviews.", "\uD83E\uDDE9");
        lesson(svc, t, dsa, "Stacks and queues", "Stack: last in, first out (undo button).\nQueue: first in, first out (printer jobs).\n\nIn Java, ArrayDeque can be used for both.");
        lesson(svc, t, dsa, "Binary search", "Binary search works on sorted data and halves the range each step, so it takes O(log n) time. Linear search takes O(n).");
        q(svc, t, dsa, "A stack follows which order?", 1, "FIFO", "LIFO", "Random", "Sorted");
        q(svc, t, dsa, "Time complexity of binary search?", 2, "O(n)", "O(n^2)", "O(log n)", "O(1)");

        Course ui = svc.createCourse(t, "UI and UX Design Basics", "Design", "Beginner",
                "Colour, spacing and usability for screens people enjoy.", "\uD83C\uDFA8");
        lesson(svc, t, ui, "Visual hierarchy", "Size, contrast and spacing tell the eye what to read first. Keep one primary action on each screen.");
        lesson(svc, t, ui, "Accessibility", "Use readable contrast, label every input, and never rely on colour alone to carry meaning.");
        q(svc, t, ui, "Which improves accessibility?", 1, "Tiny grey text", "Labelled inputs", "Colour-only errors", "Auto-playing audio");

        Course ai = svc.createCourse(t, "Introduction to Artificial Intelligence", "AI", "Intermediate",
                "What machine learning is and where it is used.", "\uD83E\uDD16");
        lesson(svc, t, ai, "What is machine learning?", "Machine learning finds patterns in data instead of following hand-written rules. Supervised learning uses labelled examples; unsupervised learning finds groups on its own.");
        lesson(svc, t, ai, "Training and testing", "Data is split so a model is judged on examples it has not seen. A model that memorises training data but fails on new data is overfitting.");
        q(svc, t, ai, "Learning from labelled examples is called?", 0, "Supervised", "Unsupervised", "Random", "Manual");
        q(svc, t, ai, "Memorising training data is called?", 2, "Testing", "Clustering", "Overfitting", "Labelling");

        // Sample classmates so the leaderboard and reports have something to show
        String[] names = {"Priya Sharma", "Rahul Verma", "Sneha Iyer", "Arjun Nair"};
        Course[] all = {java, web, db, dsa};
        for (int i = 0; i < names.length; i++) {
            User u = svc.register(names[i], "sample" + (i + 1) + "@lms.com", Security.token(12), "STUDENT");
            for (int k = 0; k <= i; k++) {
                svc.enroll(u, all[k]);
                for (Lesson l : all[k].lessons) svc.completeLesson(u, all[k], l.id);
                if (k < i) svc.submitQuiz(u, all[k], all[k].quiz.stream().map(x -> (Object) x.answer).toList());
                svc.rate(u, all[k], 4 + (i + k) % 2);
            }
        }
        svc.enroll(me, java);
        svc.completeLesson(me, java, java.lessons.get(0).id);
        Post p = new Post();
        p.userId = t.id;
        p.text = "Welcome! Ask your doubts here.";
        p.date = LocalDate.now();
        java.posts.add(p);
    }

    private static void lesson(Service s, User t, Course c, String title, String content) {
        s.addLesson(t, c, title, content, 8 + c.lessons.size() * 4);
    }

    private static void q(Service s, User t, Course c, String text, int answer, String... options) {
        s.addQuestion(t, c, text, java.util.List.of(options), answer);
    }
}
