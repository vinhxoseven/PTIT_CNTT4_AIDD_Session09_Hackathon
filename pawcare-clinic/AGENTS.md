# AGENTS.md – PawCare Clinic Conventions & Guardrails

## 1. Security & Secrets
- **NEVER** commit `.env`, database passwords, or `PAWCARE_SECRET_TOKEN`.
- Always use `.env.example` as a template and keep `.env` in `.gitignore`.
- Never log secrets or credentials in application logs or API error responses.

## 2. Tech Stack & Architecture
- **Backend**: Java 17, Spring Boot 3.3.5, Spring Web, Spring Data JPA, MySQL (`pawcare_db`), Gradle.
  - Package structure: `com.pawcare.{config,controller,dto,entity,exception,repository,service}`.
  - Business logic belongs exclusively in `@Service` classes; controllers only bind/delegate.
  - Use a centralized `@RestControllerAdvice` (`GlobalExceptionHandler`) with `ApiException(HttpStatus, String)` returning JSON `{ "error": "...", "status": 400|404|409 }`.
- **Frontend**: React 18 + Vite (`frontend/`), proxying `/api` to `http://localhost:8080`.
- **System Date (`TODAY`)**: Always inject `@Value("${pawcare.today:2026-12-20}")` (parsed via `LocalDate`) instead of calling `LocalDate.now()` directly so all date-dependent business rules are deterministic and testable.

## 3. Domain Rules Guardrails
- **Strict Date Parsing**: Parse `YYYY-MM-DD` strictly (`DateTimeFormatter.ISO_LOCAL_DATE` / `ResolverStyle.STRICT`), rejecting invalid calendar dates such as `2026-02-30` with `400 Bad Request`.
- **Kennel Pricing**: `SMALL` = `200000` VND/night, `LARGE` = `250000` VND/night.
- **Capacity**: Maximum `4` `BOOKED` stays per `(checkInDate, kennelType)`. Never count across different kennel types or include `CANCELLED`/`COMPLETED` stays.
- **Status Transitions**:
  - `BOOKED -> CANCELLED` (only `BOOKED` may be cancelled).
  - `BOOKED -> COMPLETED` (only `BOOKED` may be completed).
  - Reschedule only allowed for `BOOKED` stays, at most `2` times.
- **Reschedule Fee**: Computed from `ChronoUnit.DAYS.between(today, stay.getCheckInDate())`:
  - `>= 3` days: `0%`
  - `1..2` days: `15%` of `totalPrice`
  - `0` days: `30%` of `totalPrice`
- **Voucher (`PAW10`)**: Valid only on completion, requires `nights >= 2`, applies `10%` discount on `totalPrice`.

## 4. Verification & Git Hygiene
- Run backend tests and `npm run build` in `frontend/` before committing.
- Use clear, atomic commits per feature/milestone (`docs:`, `feat:`, `test:`).
