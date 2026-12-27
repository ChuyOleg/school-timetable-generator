# School Timetable Generator

## Web Application for School Schedule Generation Using Evolutionary Algorithm

This project is created to automate the process of creating a school timetable based on specified requirements.

## Used technologies
Backend:
* Java 17;
* Spring Boot 3.0.2 ;
* Spring MVC 6.0.4;
* Spring Data JPA 3.0.2;
* Spring Security 3.0.2 (authentication - JWT access token);
* Swagger v3;
* Flyway plugin 9.16.1;
* PostgreSQL 15 (`postgres:15-alpine` in Docker Compose).

Frontend:
* Angular 15.0.4;
* Tailwind CSS.

## Use Case diagram:
![](images/use_case_diagram_english.png)

## Algorithm class diagram:
![](images/algorithm_class_diagram.png)

## DB diagram:
![](images/db_physical_diagram.png)

## Screenshots:
![](images/login_default.png)
![](images/teachers_default_page.png)
![](images/evaluated_timetable_errors.png)

## Installation

### Running the Application

You have two options to run the application: manual setup or using `docker-compose`.

#### Manual Setup (Requirements: Java 17, Angular 15.0.4, Node 18.12.1, npm 8.19.2)

1. Create a PostgreSQL login and a database named `school_timetable` owned by that login.
2. Export `SCHOOL_TIMETABLE_DB_USERNAME`, `SCHOOL_TIMETABLE_DB_PASSWORD`, and `SCHOOL_TIMETABLE_GENERATOR_SIGNING_KEY` in the backend process environment. Use a private Base64 key with at least 32 random bytes for the signing key. For example, generate one locally with `openssl rand -base64 32`. Keep the same key across restarts or existing JWTs will stop working. Spring Boot defaults to `localhost:5432`. Override `SCHOOL_TIMETABLE_DB_HOST` and `SCHOOL_TIMETABLE_DB_PORT` if needed.
3. Open a terminal in the root of the project.
4. Navigate to the `backend` directory: ```cd backend```.
5. Run the following Maven commands in order:
    - ```mvn dependency:go-offline```
    - ```mvn clean install```
    - ```mvn spring-boot:run```
6. Open a new terminal in the root of the project.
7. Navigate to the `frontend` directory: ```cd frontend```.
8. Install the required dependencies: ```npm install```.
9. Start the application: ```npm start```.

#### Using Docker Compose

1. Copy the root `.env.example` to `.env` if you do not already have that file. Set the PostgreSQL username and password and provide a private Base64 signing key with at least 32 random bytes. Generate the key locally with `openssl rand -base64 32`. Set `API_BASE_URL` to an address the user's browser can reach, including protocol, domain, optional port, and `/school-timetable-generator-api/` path. Set `SCHOOL_TIMETABLE_FRONTEND_ORIGINS` to the frontend origin or comma-separated origins. An origin contains only scheme, host, and optional port, with no path: for local Compose it is `http://localhost:4200`; for a deployed frontend it may be `https://scheduler-dev.example.com`. This CORS setting is distinct from `API_BASE_URL`, which points to the API and includes its path. Keep local `.env` files out of source control and preserve the same signing key across restarts.
2. From the repository root, run `docker compose up -d`. Compose reads the root `.env` automatically. To use another file, pass it explicitly, for example `docker compose --env-file .env.dev up -d`.

The frontend image reads `API_BASE_URL` at container startup and serves it as runtime configuration. Changing the URL in `.env` and recreating the frontend container is enough; the Angular image does not need to be rebuilt. The API URL must be reachable from the browser. Do not use the Compose service name `backend` as the browser host. The backend uses `SCHOOL_TIMETABLE_FRONTEND_ORIGINS` for CORS and defaults to `http://localhost:4200` when unset.

For local Angular development with `npm start`, the frontend uses the same-origin `/school-timetable-generator-api/` path. The Angular development server proxies that path to the local backend using `frontend/src/proxy.conf.json`. The production container replaces the same-origin development setting with the absolute `API_BASE_URL` value from Compose.

Compose connects the backend to `db:5432`. Host-side clients use `localhost:8081` for that same database.

Compose uses `postgres:15-alpine` to stay on PostgreSQL major version 15. PostgreSQL stores its data in the new `postgres15_data` named volume mounted at `/var/lib/postgresql/data`.

The previous `postgre_spring_volume` remains declared and is no longer mounted by the database service. On first use of an empty `postgres15_data` volume, PostgreSQL initializes a fresh database. The app runs its usual migrations. Existing records stay in the old volume and do not appear in the new database automatically. Keep the old volume and avoid `docker compose down -v`. Restoring old records is a separate operation that requires confirming the old cluster?s PostgreSQL major version first.

After `postgres15_data` has been initialized, use the login that already works with that database. Changing the environment variables does not update roles or passwords in an initialized volume.

**Database privileges.** On a fresh Compose volume, the Postgres image creates the login specified by `POSTGRES_USER` as a PostgreSQL superuser. The backend uses the same login. A compromised backend or leaked credential can therefore affect the entire PostgreSQL instance. Existing volumes retain their current role privileges. Role separation and credential rotation require separate changes.

#### Explicit Flyway Maven commands

Spring Boot runs migrations at startup. To use the Maven Flyway plugin, export all four `SCHOOL_TIMETABLE_DB_*` variables in the Maven process environment. Use `localhost:5432` for native PostgreSQL or `localhost:8081` when Maven runs on the host against the Compose database. From `backend/`, `mvn flyway:info` can inspect migration status. Flyway schema cleanup is disabled in both configurations.

### Test User Credentials

Use the following credentials to log in as test users:

1) Email: user@gmail.com | Password: Pass1234 (account with filled school information).
2) Email: user_2@gmail.com | Password: Pass1234 (empty account).

Feel free to use these accounts to explore and test the application.

Note: Please ensure that you have the necessary software versions installed as mentioned in the requirements.

## Run tests

From the repository root, run `powershell -NoProfile -ExecutionPolicy Bypass -File .\scripts\run-unit-tests.ps1` for the backend and frontend unit suites. The script reports both exit codes.

For backend PostgreSQL integration tests, run `mvn verify -Pintegration` from `backend/`. Docker must be available so Testcontainers can start an isolated PostgreSQL container.

## License
MIT License

Permission is hereby granted, free of charge, to any person obtaining a copy
of this software and associated documentation files (the "Software"), to deal
in the Software without restriction, including without limitation the rights
to use, copy, modify, merge, publish, distribute, sublicense, and/or sell
copies of the Software, and to permit persons to whom the Software is
furnished to do so, subject to the following conditions:

The above copyright notice and this permission notice shall be included in all
copies or substantial portions of the Software.

THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR
IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY,
FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE
AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER
LIABILITY, WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM,
OUT OF OR IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN THE
SOFTWARE.

MIT © [Oleh_Chui]()
