# PLAN.md – Implementation & Verification Plan

## Phase 1: Repository & AI-Driven Documentation
1. Initialize Git repository in `pawcare-clinic/` (`main` branch), verify `.env` is ignored.
2. Author `AGENTS.md`, `docs/SPEC.md`, and `docs/PLAN.md`.
3. Commit documentation milestone.

## Phase 2: Database & Backend Implementation
1. Update `database/init.sql` to include `reschedule_count`, `total_fee`, `voucher_code`, `discount_amount`, `final_price` on `stays` and create `reschedule_logs` table.
2. Implement domain entities (`Stay`, `StayStatus`, `KennelType`, `RescheduleLog`), repositories (`StayRepository`, `RescheduleLogRepository`), DTOs, `ApiException` + `GlobalExceptionHandler`.
3. Implement `StayService` covering:
   - Problem 1: list/filter (`petName`, `status`), create stay, cancel stay.
   - Problem 2: reschedule stay (0%/15%/30% fee, max 2 times, capacity per kennel type, log persistence) + fetch history.
   - Problem 3: complete stay (optional `PAW10` voucher, `>= 2` nights) + daily capacity & revenue report.
4. Implement `StayController` and `ReportController`.
5. Add automated Spring Boot integration tests (`StayFlowIntegrationTest`) covering all happy paths and edge cases.
6. Commit backend milestone.

## Phase 3: Frontend Integration & Build
1. Connect `frontend/src/App.jsx` to all backend endpoints:
   - Load & filter stays (`petName`, `status`)
   - Create stay form
   - Per-row actions: Cancel, Reschedule (with inline date picker & history view), Complete (with optional voucher `PAW10` input)
   - Daily report section (`date` picker + capacity & revenue cards)
2. Enhance `frontend/src/styles.css` for clean layout of modals/panels/badges.
3. Run `npm install` (if needed) and `npm run build` in `frontend/`.
4. Commit frontend milestone.

## Phase 4: Live Verification, Review & Submission
1. Run backend & execute live verification requests for Problems 1, 2, and 3 (capturing exact inputs & JSON outputs).
2. Complete Problem 4 code review of `sample-agent.diff` in `../submission.md`.
3. Fill all sections of `../submission.md` including `git log`, `git diff --stat`, `git status`, and `npm run build` output.
