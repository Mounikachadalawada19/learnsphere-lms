package lms;

import java.io.*;
import java.nio.file.*;
import java.util.*;
import lms.Models.*;

/** Repository layer: keeps data in memory and saves it to a file after each change. */
public class Store {
    public static class Data implements Serializable {
        public Map<Integer, User> users = new LinkedHashMap<>();
        public Map<Integer, Course> courses = new LinkedHashMap<>();
        public List<Enrollment> enrollments = new ArrayList<>();
        public int nextId = 1;
    }

    private final Path file;
    public Data data;

    public Store(Path file) throws IOException, ClassNotFoundException {
        this.file = file;
        if (Files.exists(file)) {
            try (var in = new ObjectInputStream(Files.newInputStream(file))) {
                data = (Data) in.readObject();
            }
        } else {
            data = new Data();
            SeedData.load(this);
            save();
        }
    }

    public int newId() { return data.nextId++; }

    public void save() {
        try {
            Files.createDirectories(file.toAbsolutePath().getParent());
            Path tmp = file.resolveSibling(file.getFileName() + ".tmp");
            try (var out = new ObjectOutputStream(Files.newOutputStream(tmp))) {
                out.writeObject(data);
            }
            Files.move(tmp, file, StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    public User userByEmail(String email) {
        return data.users.values().stream()
                .filter(u -> u.email.equalsIgnoreCase(email)).findFirst().orElse(null);
    }

    public Enrollment enrollment(int userId, int courseId) {
        return data.enrollments.stream()
                .filter(e -> e.userId == userId && e.courseId == courseId).findFirst().orElse(null);
    }
}
