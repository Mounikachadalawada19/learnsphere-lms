# LearnSphere - Online Learning Management System

## How to run
1. Install JDK 17 or newer (check with `javac -version`).
2. Windows: double-click `run.bat`. Mac/Linux: `./run.sh`
3. Open http://localhost:8080 (refresh after a few seconds if it does not load at once).

No Maven, database server or internet connection is needed.

## Demo accounts
| Role | Email | Password |
|---|---|---|
| Student | student@lms.com | student123 |
| Instructor | teacher@lms.com | teach123 |
| Admin | admin@lms.com | admin123 |

The other names on the leaderboard are sample data.

## Run the tests
Start the application, then in a second terminal: `java test/SmokeTest.java 8080`
(The test adds one test student, so reset the data before a demonstration.)

## Reset data
Stop the server and delete the `data` folder.

## Folders
- `src/lms` - Java back end
- `web` - HTML, CSS, JavaScript front end
- `test` - end-to-end API test

## Deploy online (Render, Docker)
1. Put the contents of this folder in a GitHub repository (`Dockerfile` at the top level).
2. On render.com: New > Web Service > choose the repository > Language: Docker > Instance type: Free.
3. Add environment variables `ADMIN_PASSWORD` and `TEACHER_PASSWORD` with your own strong passwords.
4. Deploy, then open the `onrender.com` address.

The public site shows only the Student demo button. Data on the free plan resets when the service restarts.
