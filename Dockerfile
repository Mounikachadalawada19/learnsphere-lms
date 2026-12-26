FROM eclipse-temurin:21-jdk
WORKDIR /app
COPY src src
COPY web web
RUN javac -encoding UTF-8 -d out src/lms/*.java
ENV HOST=0.0.0.0
# Refuse to start with the default staff passwords
CMD ["sh", "-c", "test -n \"$ADMIN_PASSWORD\" && test -n \"$TEACHER_PASSWORD\" || { echo 'Set ADMIN_PASSWORD and TEACHER_PASSWORD'; exit 1; }; exec java -cp out lms.Main"]
