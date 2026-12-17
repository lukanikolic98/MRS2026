# MRS2026
A full stack web app for recipe management and cooking

## What's Cooking (whatscooking)

- `backend/`: Spring Boot (Java 17), Spring Data JPA, Lombok, H2
- `frontend/`: Angular with Angular Material 3

## Run locally

Backend, on http://localhost:8080:

```sh
cd backend
./mvnw spring-boot:run     # Windows: .\mvnw.cmd spring-boot:run
```

Email: activation links are sent to [Mailpit](https://mailpit.axllent.org/), a local test inbox.
Start `mailpit` before registering and read the emails at http://localhost:8025.
Without it, registration fails.

Login uses a short-lived signed access token and a refresh token, both in HTTP-only cookies. Set `JWT_SECRET` (at least 32 characters)
anywhere other than your own machine.

On first start the backend creates an administrator: log in as `admin` with password `Admin12345`.
Set `ADMIN_PASSWORD` anywhere other than your own machine.

Frontend, on http://localhost:4200 (requests to `/api` are proxied to the backend):

```sh
cd frontend
npm install
npm start
```

## Test
From the repository root (in a POSIX shell such as Git Bash):

```sh
(cd backend && ./mvnw test)
(cd frontend && npm test -- --watch=false)
```
