# PHIẾU NỘP BÀI – HACKATHON 01 (150 PHÚT)

- **Mã đề:** 01
- **Họ và tên:** (Điền họ và tên sinh viên)
- **Lớp:** (Điền lớp)
- **Link repository GitHub:** https://github.com/vinhxoseven/PTIT_CNTT4_AIDD_Session09_Hackathon
- **Hệ điều hành:** Windows
- **Phiên bản Java, Gradle, Node:** Java OpenJDK 17.0.18 (Temurin), Gradle 8.10.2, Node v22.18.0 (npm 10.9.3)

---

## 1. Tóm tắt quy trình AI-Driven & Tài liệu trong repository
Liệt kê đường dẫn các tệp quy ước, phân tích/đặc tả và kế hoạch bạn đã tạo trong repository:

```text
Quy trình AI-Driven thực hiện theo 4 bước: (1) Thiết lập quy ước & đặc tả trước khi viết mã -> (2) Triển khai Backend Spring Boot & cập nhật schema DB -> (3) Ghép nối Frontend React & build -> (4) Kiểm thử tích hợp HTTP thực tế, rà soát diff & commit từng mốc (không commit .env).

Các tệp tài liệu trong repository (pawcare-clinic/):
- AGENTS.md          : Quy ước kiến trúc, bảo mật (.env), xử lý ngày TODAY, validate ngày nghiêm ngặt và ràng buộc nghiệp vụ.
- docs/SPEC.md       : Đặc tả chi tiết schema (stays, reschedule_logs), API Vấn đề 1-3, mã HTTP & quy tắc tính phí/PAW10/báo cáo ngày.
- docs/PLAN.md       : Kế hoạch triển khai 4 pha kèm tiêu chí kiểm chứng.
```

---

## 2. Bằng chứng chạy thật – Vấn đề 1 (Quản lý đơn cốt lõi: Danh sách, Lọc, Tạo đơn, Huỷ đơn)
Dán đầu vào và kết quả chạy thực tế (cả ca thành công lẫn ca lỗi biên như tìm `" milo "`, trạng thái sai, đầy 4 chuồng, huỷ đơn đã huỷ):

```text
1) Lọc theo tên có khoảng trắng và chữ thường: GET /api/stays?petName=" milo "
=> HTTP 200
[{"id":1,"petName":"Milo","ownerName":"Nguyen Minh Anh","kennelType":"SMALL","checkInDate":"2026-12-25","nights":2,"totalPrice":400000,"status":"BOOKED","rescheduleCount":0,"totalFee":0,"voucherCode":null,"discountAmount":0,"finalPrice":400000}]

2) Lọc với trạng thái không hợp lệ: GET /api/stays?status=INVALID
=> HTTP 400
{"status":400,"error":"Invalid status 'INVALID'. Allowed: BOOKED, CANCELLED, COMPLETED"}

3) Tạo đơn hợp lệ: POST /api/stays
Body: {"petName":"Corgi","ownerName":"Le Minh","kennelType":"LARGE","checkInDate":"2026-12-29","nights":2}
=> HTTP 201
{"id":10,"petName":"Corgi","ownerName":"Le Minh","kennelType":"LARGE","checkInDate":"2026-12-29","nights":2,"totalPrice":500000,"status":"BOOKED","rescheduleCount":0,"totalFee":0,"voucherCode":null,"discountAmount":0,"finalPrice":500000}

4) Chặn tạo đơn khi đầy 4 chuồng SMALL ngày 2026-12-26: POST /api/stays
Body: {"petName":"Tom","ownerName":"Pham An","kennelType":"SMALL","checkInDate":"2026-12-26","nights":1}
=> HTTP 409
{"status":409,"error":"Date 2026-12-26 is at full capacity (4/4) for kennel type SMALL"}

5) Huỷ đơn đang BOOKED (Milo): POST /api/stays/1/cancel
=> HTTP 200
{"id":1,"petName":"Milo","ownerName":"Nguyen Minh Anh","kennelType":"SMALL","checkInDate":"2026-12-25","nights":2,"totalPrice":400000,"status":"CANCELLED","rescheduleCount":0,"totalFee":0,"voucherCode":null,"discountAmount":0,"finalPrice":0}

6) Chặn huỷ đơn đã CANCELLED (Kiki): POST /api/stays/4/cancel
=> HTTP 409
{"status":409,"error":"Only BOOKED stays can be cancelled"}
```

---

## 3. Bằng chứng chạy thật – Vấn đề 2 (Đổi ngày nhận chuồng & Lịch sử đổi lịch)
Dán đầu vào và kết quả chạy thực tế (phí 0%, phí 15%, phí 30%, chặn lần 3, chặn đầy 4 chỗ cùng loại, lịch sử đổi):

```text
(Ngày hệ thống PAWCARE_TODAY = 2026-12-20)

1) Đổi lịch phí 0% (Milo: 2026-12-25, cách TODAY 5 ngày): POST /api/stays/{milo}/reschedule
Body: {"newDate":"2026-12-27"}
=> HTTP 200
{"stay":{"id":11,"petName":"Milo","kennelType":"SMALL","checkInDate":"2026-12-27","nights":2,"totalPrice":400000,"status":"BOOKED","rescheduleCount":1,"totalFee":0,"finalPrice":400000},"fee":0,"daysBefore":5,"history":[{"id":1,"stayId":11,"oldDate":"2026-12-25","newDate":"2026-12-27","daysBefore":5,"fee":0,"createdAt":"2026-12-17T14:11:12.8637087"}]}

2) Đổi lịch phí 15% (Bong: 2026-12-22, cách TODAY 2 ngày -> 15% * 600,000 = 90,000): POST /api/stays/{bong}/reschedule
Body: {"newDate":"2026-12-29"}
=> HTTP 200
{"stay":{"id":12,"petName":"Bong","kennelType":"SMALL","checkInDate":"2026-12-29","nights":3,"totalPrice":600000,"status":"BOOKED","rescheduleCount":1,"totalFee":90000,"finalPrice":690000},"fee":90000,"daysBefore":2,"history":[{"id":2,"stayId":12,"oldDate":"2026-12-22","newDate":"2026-12-29","daysBefore":2,"fee":90000,"createdAt":"2026-12-17T14:11:12.9068038"}]}

3) Đổi lịch phí 30% (Lucky: 2026-12-20, cách TODAY 0 ngày -> 30% * 500,000 = 150,000; đồng thời kiểm chứng LARGE vẫn đổi sang 2026-12-26 được dù SMALL đã đầy 4/4): POST /api/stays/{lucky}/reschedule
Body: {"newDate":"2026-12-26"}
=> HTTP 200
{"stay":{"id":13,"petName":"Lucky","kennelType":"LARGE","checkInDate":"2026-12-26","nights":2,"totalPrice":500000,"status":"BOOKED","rescheduleCount":1,"totalFee":150000,"finalPrice":650000},"fee":150000,"daysBefore":0,"history":[{"id":3,"stayId":13,"oldDate":"2026-12-20","newDate":"2026-12-26","daysBefore":0,"fee":150000,"createdAt":"2026-12-17T14:11:12.9370456"}]}

4) Chặn đổi đơn SMALL sang ngày 2026-12-26 đã đầy 4/4 SMALL: POST /api/stays/{milo}/reschedule
Body: {"newDate":"2026-12-26"}
=> HTTP 409
{"status":409,"error":"New date 2026-12-26 is at full capacity (4/4) for kennel type SMALL"}

5) Đổi lần 2 thành công & chặn lần 3 (Milo):
- Lần 2: POST /api/stays/{milo}/reschedule Body: {"newDate":"2026-12-29"} => HTTP 200 (rescheduleCount=2, history.length=2)
- Lần 3: POST /api/stays/{milo}/reschedule Body: {"newDate":"2026-12-30"} => HTTP 409
{"status":409,"error":"Maximum reschedule limit (2) reached"}

6) Xem lịch sử đổi lịch: GET /api/stays/{milo}/reschedule-logs
=> HTTP 200
[{"id":1,"stayId":11,"oldDate":"2026-12-25","newDate":"2026-12-27","daysBefore":5,"fee":0,"createdAt":"2026-12-17T14:11:12.863709"},{"id":4,"stayId":11,"oldDate":"2026-12-27","newDate":"2026-12-29","daysBefore":7,"fee":0,"createdAt":"2026-12-17T14:11:12.987296"}]
```

---

## 4. Bằng chứng chạy thật – Vấn đề 3 (Hoàn tất đơn với PAW10 & Báo cáo theo ngày)
Dán đầu vào và kết quả chạy thực tế (hoàn tất đơn #2 có PAW10, từ chối mã sai/đơn 1 đêm, báo cáo ngày 2026-12-29 & 2026-12-26):

```text
1) Từ chối mã giảm giá sai (SALE50): POST /api/stays/{bong}/complete
Body: {"voucherCode":"SALE50"}
=> HTTP 400
{"status":400,"error":"Invalid voucher code 'SALE50'"}

2) Từ chối PAW10 cho đơn 1 đêm (Su - 1 đêm): POST /api/stays/{su}/complete
Body: {"voucherCode":"PAW10"}
=> HTTP 400
{"status":400,"error":"Voucher PAW10 requires at least 2 nights"}

3) Hoàn tất đơn #2 (Bong - 3 đêm, 600,000đ) có mã PAW10 (giảm 10% = 60,000đ -> finalPrice = 540,000đ): POST /api/stays/{bong}/complete
Body: {"voucherCode":"PAW10"}
=> HTTP 200
{"id":21,"petName":"Bong","ownerName":"Tran Quoc Bao","kennelType":"SMALL","checkInDate":"2026-12-22","nights":3,"totalPrice":600000,"status":"COMPLETED","rescheduleCount":0,"totalFee":0,"voucherCode":"PAW10","discountAmount":60000,"finalPrice":540000}

4) Báo cáo công suất & doanh thu ngày 2026-12-26: GET /api/reports/daily?date=2026-12-26
=> HTTP 200
{"date":"2026-12-26","small":{"bookedCount":4,"maxCapacity":4,"availableSlots":0},"large":{"bookedCount":0,"maxCapacity":4,"availableSlots":4},"totalBookedStays":4,"totalCompletedStays":0,"totalCancelledStays":0,"projectedRevenue":800000,"completedRevenue":0,"totalRevenue":800000,"totalRescheduleFees":0,"totalDiscounts":0}

5) Báo cáo công suất & doanh thu ngày 2026-12-29: GET /api/reports/daily?date=2026-12-29
=> HTTP 200
{"date":"2026-12-29","small":{"bookedCount":0,"maxCapacity":4,"availableSlots":4},"large":{"bookedCount":0,"maxCapacity":4,"availableSlots":4},"totalBookedStays":0,"totalCompletedStays":0,"totalCancelledStays":0,"projectedRevenue":0,"completedRevenue":0,"totalRevenue":0,"totalRescheduleFees":0,"totalDiscounts":0}
```

---

## 5. Phản biện mã agent – Vấn đề 4 (`sample-agent.diff`)

| STT | Vị trí / Đoạn mã lỗi | Hậu quả khi chạy thực tế | Cách sửa đúng |
|---|---|---|---|
| 1 | `StayService.cancelStay` (dòng 9–11): agent xoá đoạn `if (stay.getStatus() != StayStatus.BOOKED) throw ...` | Cho phép huỷ lại đơn đã `CANCELLED` hoặc đơn đã `COMPLETED`, phá vỡ toàn vẹn trạng thái và doanh thu đã chốt. | Giữ nguyên kiểm tra `if (stay.getStatus() != StayStatus.BOOKED)` và ném `ApiException(HttpStatus.CONFLICT, "Only BOOKED stays can be cancelled")`. |
| 2 | `StayService.rescheduleStay` (dòng 27): `stayRepository.countByCheckInDateAndStatus(newDate, StayStatus.BOOKED)` | Đếm gộp sức chứa cả chuồng `SMALL` lẫn `LARGE` cùng ngày; khi 4 chuồng `SMALL` đầy sẽ chặn nhầm cả đơn `LARGE` (dù `LARGE` vẫn còn 4/4 chỗ trống). | Dùng `stayRepository.countByCheckInDateAndKennelTypeAndStatus(newDate, stay.getKennelType(), StayStatus.BOOKED)` để kiểm tra sức chứa theo đúng loại chuồng. |
| 3 | `StayService.rescheduleStay` (dòng 32–35): `ChronoUnit.DAYS.between(stay.getCheckInDate(), newDate)` (và thiếu kiểm tra `newDate < today` / `newDate == checkInDate`) | Tính phí sai hoàn toàn vì lấy khoảng cách giữa ngày cũ và ngày mới thay vì từ `TODAY` đến ngày nhận hiện tại (ví dụ đổi sát ngày `TODAY` sang 5 ngày sau lại bị tính phí 0%, hoặc đổi trùng ngày bị tính 30%). | Tính `ChronoUnit.DAYS.between(today, stay.getCheckInDate())` với `today` đọc từ `PAWCARE_TODAY`; đồng thời chặn `newDate.isBefore(today)` và `newDate.equals(stay.getCheckInDate())` bằng `400 Bad Request`. |
| 4 | `StayService.rescheduleStay` (dòng 40–41): không lưu `RescheduleLog` và trả về `new RescheduleResponse(stay, fee, List.of())` | Mất hoàn toàn lịch sử đổi lịch trong bảng `reschedule_logs`, người dùng/API luôn nhận danh sách lịch sử rỗng. | Lưu bản ghi `RescheduleLog(stayId, oldDate, newDate, daysBefore, fee, now)` qua `rescheduleLogRepository.save(...)` trong cùng `@Transactional`, sau đó truy vấn `findByStayIdOrderByIdAsc(stayId)` để trả về trong `RescheduleResponse`. |

---

## 6. Rà soát thay đổi, Build React & Lịch sử Git
Dán kết quả `git log --oneline`, `git diff --stat` (hoặc `git log --stat -n 3`), `git status` và kết quả `npm run build` ở `frontend/`:

```text
=== git log --oneline ===
af20478 test(backend): add live HTTP evidence integration test suite
745f7b5 feat(frontend): connect stays CRUD, reschedule history, PAW10 complete, and daily report UI
f90fe09 feat(backend): implement stays CRUD, reschedule fees/logs, PAW10 completion, and daily reports
68743cb docs: add AGENTS.md, SPEC.md, and PLAN.md
fa3f726 chore: initial starter kit for pawcare-clinic

=== git log --stat -n 3 ===
commit af204780e8320bb7a255fb1054aa897a8fccc94a
Author: vinhquang <vinhquang123@gmail.com>
Date:   Thu Dec 17 14:11:26 2026 +0700

    test(backend): add live HTTP evidence integration test suite

 .../java/com/pawcare/LiveHttpEvidenceTest.java     | 151 +++++++++++++++++++++
 1 file changed, 151 insertions(+)

commit 745f7b56652683489bac0b6d808a86c4f49692fc
Author: vinhquang <vinhquang123@gmail.com>
Date:   Thu Dec 17 14:09:49 2026 +0700

    feat(frontend): connect stays CRUD, reschedule history, PAW10 complete, and daily report UI

 frontend/src/App.jsx    | 378 ++++++++++++++++++++++++++++++++++++++++++++----
 frontend/src/styles.css |  48 +++++-
 2 files changed, 399 insertions(+), 27 deletions(-)

commit f90fe09e6970ce98ea792a41b9bb88ae419fe41f
Author: vinhquang <vinhquang123@gmail.com>
Date:   Thu Dec 17 14:09:28 2026 +0700

    feat(backend): implement stays CRUD, reschedule fees/logs, PAW10 completion, and daily reports

 backend/build.gradle                               |   1 +
 .../main/java/com/pawcare/config/CorsConfig.java   |   2 +-
 .../com/pawcare/controller/ReportController.java   |  23 ++
 .../com/pawcare/controller/StayController.java     |  64 +++++
 .../java/com/pawcare/dto/CompleteStayRequest.java  |   3 +
 .../java/com/pawcare/dto/CreateStayRequest.java    |   8 +
 .../java/com/pawcare/dto/DailyReportResponse.java  |  16 ++
 .../java/com/pawcare/dto/RescheduleRequest.java    |   3 +
 .../java/com/pawcare/dto/RescheduleResponse.java   |  11 +
 .../main/java/com/pawcare/entity/KennelType.java   |  16 ++
 .../java/com/pawcare/entity/RescheduleLog.java     | 109 +++++++
 backend/src/main/java/com/pawcare/entity/Stay.java | 161 +++++++++++
 .../java/com/pawcare/entity/StayStatus.java        |   7 +
 .../java/com/pawcare/exception/ApiException.java   |  16 ++
 .../pawcare/exception/GlobalExceptionHandler.java  |  23 ++
 .../repository/RescheduleLogRepository.java        |   9 +
 .../com/pawcare/repository/StayRepository.java     |  25 ++
 .../main/java/com/pawcare/service/StayService.java | 315 +++++++++++++++++++++
 .../java/com/pawcare/StayFlowIntegrationTest.java  | 235 +++++++++++++++
 .../src/test/resources/application-test.properties |   7 +
 database/init.sql                                  |  38 ++-
 21 files changed, 1080 insertions(+), 12 deletions(-)

=== git status ===
On branch main
nothing to commit, working tree clean

=== npm run build (frontend/) ===
> pawcare-frontend@1.0.0 build
> vite build

vite v5.4.21 building for production...
transforming...
✓ 31 modules transformed.
rendering chunks...
computing gzip size...
dist/index.html                   0.42 kB │ gzip:  0.28 kB
dist/assets/index-BRqlPDLh.css    1.99 kB │ gzip:  0.75 kB
dist/assets/index-Bl7YsO9w.js   152.80 kB │ gzip: 48.71 kB
✓ built in 1.51s
```
