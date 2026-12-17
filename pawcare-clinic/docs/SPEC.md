# SPEC.md – PawCare Clinic Functional Specification

## 1. Data Model

### Table `stays`
| Column | Type | Notes |
|---|---|---|
| `id` | `BIGINT PK AI` | Stay identifier |
| `pet_name` | `VARCHAR(100) NOT NULL` | Trimmed non-blank |
| `owner_name` | `VARCHAR(100) NOT NULL` | Trimmed non-blank |
| `kennel_type` | `VARCHAR(10) NOT NULL` | `SMALL` (200,000/night) or `LARGE` (250,000/night) |
| `check_in_date` | `DATE NOT NULL` | `YYYY-MM-DD`, `>= TODAY` when creating/rescheduling |
| `nights` | `INT NOT NULL` | Integer in `[1, 30]` |
| `total_price` | `INT NOT NULL` | Base price `nights * unitPrice` |
| `status` | `VARCHAR(20) NOT NULL` | `BOOKED`, `CANCELLED`, `COMPLETED` |
| `reschedule_count` | `INT NOT NULL DEFAULT 0` | Max `2` |
| `total_fee` | `INT NOT NULL DEFAULT 0` | Accumulated reschedule fees |
| `voucher_code` | `VARCHAR(50) NULL` | Applied voucher on completion (e.g. `PAW10`) |
| `discount_amount` | `INT NOT NULL DEFAULT 0` | Discount amount on completion |
| `final_price` | `INT NOT NULL DEFAULT 0` | `totalPrice - discountAmount + totalFee` once completed (or payable total) |

### Table `reschedule_logs`
| Column | Type | Notes |
|---|---|---|
| `id` | `BIGINT PK AI` | Log identifier |
| `stay_id` | `BIGINT NOT NULL FK -> stays(id)` | Associated stay |
| `old_date` | `DATE NOT NULL` | Previous `check_in_date` |
| `new_date` | `DATE NOT NULL` | New `check_in_date` |
| `days_before` | `INT NOT NULL` | `ChronoUnit.DAYS.between(today, oldDate)` |
| `fee` | `INT NOT NULL` | Fee charged for this reschedule |
| `created_at` | `DATETIME NOT NULL` | Timestamp of reschedule |

## 2. API Specification

### Problem 1 – Core Stay Management
1. **`GET /api/stays`**
   - Optional query params:
     - `petName`: trimmed, case-insensitive substring search (e.g. `" milo "` matches `"Milo"`).
     - `status`: trimmed, case-insensitive enum (`BOOKED`, `CANCELLED`, `COMPLETED`). Invalid value returns `400 Bad Request`.
   - Returns list of stays ordered by `id ASC`.
2. **`POST /api/stays`**
   - Body: `{ petName, ownerName, kennelType, checkInDate, nights }`.
   - Validation (`400 Bad Request`): non-blank `petName`/`ownerName`, valid `kennelType` (`SMALL`/`LARGE`), strict `YYYY-MM-DD` `checkInDate` not before `TODAY`, `nights` between `1` and `30`.
   - Capacity check (`409 Conflict`): count of `BOOKED` stays with same `(checkInDate, kennelType)` must be `< 4`.
   - Returns `201 Created` with created stay.
3. **`POST /api/stays/{id}/cancel`**
   - `404 Not Found` if stay does not exist.
   - `409 Conflict` if `status != BOOKED`.
   - Sets `status = CANCELLED`, returns `200 OK` with updated stay.

### Problem 2 – Reschedule & History
4. **`POST /api/stays/{id}/reschedule`**
   - Body: `{ newDate }`.
   - Validation (`400 Bad Request`): strict `YYYY-MM-DD`, `newDate >= TODAY`, `newDate != stay.checkInDate`.
   - Rules (`409 Conflict`):
     - `stay.status == BOOKED`
     - `stay.rescheduleCount < 2`
     - `count(BOOKED stays at newDate with same stay.kennelType) < 4`
   - Fee calculation (`daysBefore = DAYS.between(TODAY, stay.checkInDate)`):
     - `daysBefore >= 3` -> `0%`
     - `1 <= daysBefore <= 2` -> `15%` of `totalPrice`
     - `daysBefore <= 0` -> `30%` of `totalPrice`
   - Updates `checkInDate`, increments `rescheduleCount`, adds `fee` to `totalFee`, inserts `RescheduleLog`.
   - Returns `200 OK`: `{ stay, fee, daysBefore, history: [...] }`.
5. **`GET /api/stays/{id}/reschedule-logs`**
   - Returns `404` if stay not found; otherwise list of `RescheduleLog` ordered by `id ASC`.

### Problem 3 – Complete with Voucher `PAW10` & Daily Report
6. **`POST /api/stays/{id}/complete`**
   - Body (optional): `{ voucherCode }`.
   - `404` if stay not found; `409` if `status != BOOKED`.
   - Voucher validation (when `voucherCode` is non-blank):
     - Trim & uppercase. Must equal `PAW10`; otherwise `400 Bad Request`.
     - Requires `stay.nights >= 2`; if `nights < 2`, return `400 Bad Request` (e.g. `"Voucher PAW10 requires at least 2 nights"`).
     - `discountAmount = (int) Math.round(stay.totalPrice * 0.10)`.
   - Sets `status = COMPLETED`, `voucherCode`, `discountAmount`, `finalPrice = totalPrice - discountAmount + totalFee`.
   - Returns `200 OK` with updated stay.
7. **`GET /api/reports/daily?date=YYYY-MM-DD`**
   - Strict date validation (`400 Bad Request` if missing/invalid).
   - Computes for `checkInDate == date`:
     - `small`: `{ bookedCount, maxCapacity: 4, availableSlots: max(0, 4 - bookedCount) }`
     - `large`: `{ bookedCount, maxCapacity: 4, availableSlots: max(0, 4 - bookedCount) }`
     - `totalBookedStays`, `totalCompletedStays`, `totalCancelledStays`
     - `projectedRevenue`: sum of `(totalPrice + totalFee)` for `BOOKED` stays on `date`
     - `completedRevenue`: sum of `finalPrice` for `COMPLETED` stays on `date`
     - `totalRevenue`: `projectedRevenue + completedRevenue`
     - `totalRescheduleFees`: sum of `totalFee` for non-cancelled stays on `date`
     - `totalDiscounts`: sum of `discountAmount` for `COMPLETED` stays on `date`
