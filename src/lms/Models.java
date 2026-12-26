package lms;

import java.io.Serializable;
import java.time.LocalDate;
import java.util.*;

/** Domain classes. All are Serializable so the store can save them to disk. */
public final class Models {
    private Models() {}

    public enum Role { STUDENT, INSTRUCTOR, ADMIN }

    public static class User implements Serializable {
        public int id;
        public String name, email, passwordHash;
        public Role role;
        public int xp;
        public boolean active = true;
    }

    public static class Lesson implements Serializable {
        public int id;
        public String title, content;
        public int minutes;
    }

    public static class Question implements Serializable {
        public String text;
        public List<String> options = new ArrayList<>();
        public int answer;
    }

    public static class Course implements Serializable {
        public int id, instructorId;
        public String title, category, level, description, icon;
        public List<Lesson> lessons = new ArrayList<>();
        public List<Question> quiz = new ArrayList<>();
        public List<Post> posts = new ArrayList<>();
        /** userId -> star rating (1 to 5) */
        public Map<Integer, Integer> ratings = new HashMap<>();
    }

    public static class Post implements Serializable {
        public int userId;
        public String text;
        public LocalDate date;
    }

    public static class Enrollment implements Serializable {
        public int userId, courseId;
        public Set<Integer> completed = new HashSet<>();
        public int bestScore = -1;
        public int attempts;
        public String certificateCode;
        public LocalDate certificateDate;
    }
}
