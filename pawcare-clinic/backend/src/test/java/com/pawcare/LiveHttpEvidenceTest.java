package com.pawcare;

import static org.assertj.core.api.Assertions.assertThat;

import com.pawcare.entity.KennelType;
import com.pawcare.entity.Stay;
import com.pawcare.entity.StayStatus;
import com.pawcare.repository.RescheduleLogRepository;
import com.pawcare.repository.StayRepository;
import java.time.LocalDate;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.test.context.ActiveProfiles;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("test")
class LiveHttpEvidenceTest {
  @Autowired private TestRestTemplate rest;
  @Autowired private StayRepository stayRepository;
  @Autowired private RescheduleLogRepository rescheduleLogRepository;

  private Long miloId, bongId, luckyId, kikiId, suId;

  @BeforeEach
  void resetSeed() {
    rescheduleLogRepository.deleteAll();
    stayRepository.deleteAll();
    miloId = seed("Milo", "Nguyen Minh Anh", KennelType.SMALL, "2026-12-25", 2, 400_000, StayStatus.BOOKED);
    bongId = seed("Bong", "Tran Quoc Bao", KennelType.SMALL, "2026-12-22", 3, 600_000, StayStatus.BOOKED);
    luckyId = seed("Lucky", "Le Thu Ha", KennelType.LARGE, "2026-12-20", 2, 500_000, StayStatus.BOOKED);
    kikiId = seed("Kiki", "Pham Gia Huy", KennelType.SMALL, "2026-12-28", 1, 200_000, StayStatus.CANCELLED);
    seed("Max", "Do Hai Nam", KennelType.LARGE, "2026-12-15", 2, 500_000, StayStatus.COMPLETED);
    suId = seed("Su", "Vo Lan Chi", KennelType.SMALL, "2026-12-26", 1, 200_000, StayStatus.BOOKED);
    seed("Bi", "Hoang Duc Anh", KennelType.SMALL, "2026-12-26", 1, 200_000, StayStatus.BOOKED);
    seed("Na", "Bui Thanh Mai", KennelType.SMALL, "2026-12-26", 1, 200_000, StayStatus.BOOKED);
    seed("Xoai", "Dang Quang Vinh", KennelType.SMALL, "2026-12-26", 1, 200_000, StayStatus.BOOKED);
  }

  private Long seed(
      String pet, String owner, KennelType type, String date, int nights, int price, StayStatus st) {
    Stay s = new Stay();
    s.setPetName(pet);
    s.setOwnerName(owner);
    s.setKennelType(type);
    s.setCheckInDate(LocalDate.parse(date));
    s.setNights(nights);
    s.setTotalPrice(price);
    s.setStatus(st);
    s.setFinalPrice(st == StayStatus.CANCELLED ? 0 : price);
    return stayRepository.save(s).getId();
  }

  private ResponseEntity<String> postJson(String url, String json) {
    HttpHeaders h = new HttpHeaders();
    h.setContentType(MediaType.APPLICATION_JSON);
    return rest.postForEntity(url, new HttpEntity<>(json, h), String.class);
  }

  private void log(String label, ResponseEntity<String> res) {
    System.out.println("EVIDENCE | " + label + " => HTTP " + res.getStatusCode().value() + " | " + res.getBody());
  }

  @Test
  void captureAllEvidence() {
    // Problem 1
    var p1Filter = rest.getForEntity("/api/stays?petName= milo ", String.class);
    log("P1 GET /api/stays?petName=\" milo \"", p1Filter);
    assertThat(p1Filter.getStatusCode().value()).isEqualTo(200);

    var p1BadStatus = rest.getForEntity("/api/stays?status=INVALID", String.class);
    log("P1 GET /api/stays?status=INVALID", p1BadStatus);
    assertThat(p1BadStatus.getStatusCode().value()).isEqualTo(400);

    var p1CreateOk = postJson("/api/stays", "{\"petName\":\"Corgi\",\"ownerName\":\"Le Minh\",\"kennelType\":\"LARGE\",\"checkInDate\":\"2026-12-29\",\"nights\":2}");
    log("P1 POST /api/stays (valid)", p1CreateOk);
    assertThat(p1CreateOk.getStatusCode().value()).isEqualTo(201);

    var p1CreateFull = postJson("/api/stays", "{\"petName\":\"Tom\",\"ownerName\":\"Pham An\",\"kennelType\":\"SMALL\",\"checkInDate\":\"2026-12-26\",\"nights\":1}");
    log("P1 POST /api/stays (full 4 SMALL on 2026-12-26)", p1CreateFull);
    assertThat(p1CreateFull.getStatusCode().value()).isEqualTo(409);

    var p1CancelOk = rest.postForEntity("/api/stays/" + miloId + "/cancel", null, String.class);
    log("P1 POST /api/stays/{milo}/cancel", p1CancelOk);
    assertThat(p1CancelOk.getStatusCode().value()).isEqualTo(200);

    var p1CancelDup = rest.postForEntity("/api/stays/" + kikiId + "/cancel", null, String.class);
    log("P1 POST /api/stays/{kiki-cancelled}/cancel", p1CancelDup);
    assertThat(p1CancelDup.getStatusCode().value()).isEqualTo(409);

    // Reset for Problem 2
    resetSeed();

    var p2Fee0 = postJson("/api/stays/" + miloId + "/reschedule", "{\"newDate\":\"2026-12-27\"}");
    log("P2 POST /api/stays/{milo}/reschedule (0% fee, 5d before)", p2Fee0);
    assertThat(p2Fee0.getStatusCode().value()).isEqualTo(200);

    var p2Fee15 = postJson("/api/stays/" + bongId + "/reschedule", "{\"newDate\":\"2026-12-29\"}");
    log("P2 POST /api/stays/{bong}/reschedule (15% fee, 2d before)", p2Fee15);
    assertThat(p2Fee15.getStatusCode().value()).isEqualTo(200);

    var p2Fee30 = postJson("/api/stays/" + luckyId + "/reschedule", "{\"newDate\":\"2026-12-26\"}");
    log("P2 POST /api/stays/{lucky}/reschedule (30% fee, 0d before, LARGE->2026-12-26 ok)", p2Fee30);
    assertThat(p2Fee30.getStatusCode().value()).isEqualTo(200);

    var p2FullSmall = postJson("/api/stays/" + miloId + "/reschedule", "{\"newDate\":\"2026-12-26\"}");
    log("P2 POST /api/stays/{milo}/reschedule (blocked full 4 SMALL on 2026-12-26)", p2FullSmall);
    assertThat(p2FullSmall.getStatusCode().value()).isEqualTo(409);

    var p2Second = postJson("/api/stays/" + miloId + "/reschedule", "{\"newDate\":\"2026-12-29\"}");
    log("P2 POST /api/stays/{milo}/reschedule (2nd reschedule)", p2Second);
    assertThat(p2Second.getStatusCode().value()).isEqualTo(200);

    var p2Third = postJson("/api/stays/" + miloId + "/reschedule", "{\"newDate\":\"2026-12-30\"}");
    log("P2 POST /api/stays/{milo}/reschedule (3rd reschedule blocked)", p2Third);
    assertThat(p2Third.getStatusCode().value()).isEqualTo(409);

    var p2History = rest.getForEntity("/api/stays/" + miloId + "/reschedule-logs", String.class);
    log("P2 GET /api/stays/{milo}/reschedule-logs", p2History);
    assertThat(p2History.getStatusCode().value()).isEqualTo(200);

    // Reset for Problem 3
    resetSeed();

    var p3BadVoucher = postJson("/api/stays/" + bongId + "/complete", "{\"voucherCode\":\"SALE50\"}");
    log("P3 POST /api/stays/{bong}/complete (invalid voucher SALE50)", p3BadVoucher);
    assertThat(p3BadVoucher.getStatusCode().value()).isEqualTo(400);

    var p3OneNight = postJson("/api/stays/" + suId + "/complete", "{\"voucherCode\":\"PAW10\"}");
    log("P3 POST /api/stays/{su-1night}/complete (PAW10 rejected for 1 night)", p3OneNight);
    assertThat(p3OneNight.getStatusCode().value()).isEqualTo(400);

    var p3Ok = postJson("/api/stays/" + bongId + "/complete", "{\"voucherCode\":\"PAW10\"}");
    log("P3 POST /api/stays/{bong}/complete (PAW10 applied)", p3Ok);
    assertThat(p3Ok.getStatusCode().value()).isEqualTo(200);

    var p3Report26 = rest.getForEntity("/api/reports/daily?date=2026-12-26", String.class);
    log("P3 GET /api/reports/daily?date=2026-12-26", p3Report26);
    assertThat(p3Report26.getStatusCode().value()).isEqualTo(200);

    var p3Report29 = rest.getForEntity("/api/reports/daily?date=2026-12-29", String.class);
    log("P3 GET /api/reports/daily?date=2026-12-29", p3Report29);
    assertThat(p3Report29.getStatusCode().value()).isEqualTo(200);
  }
}
