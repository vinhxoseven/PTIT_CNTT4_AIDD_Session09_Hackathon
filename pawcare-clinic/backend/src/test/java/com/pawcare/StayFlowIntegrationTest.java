package com.pawcare;

import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.is;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.pawcare.entity.KennelType;
import com.pawcare.entity.Stay;
import com.pawcare.entity.StayStatus;
import com.pawcare.repository.RescheduleLogRepository;
import com.pawcare.repository.StayRepository;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class StayFlowIntegrationTest {
  @Autowired private MockMvc mockMvc;
  @Autowired private StayRepository stayRepository;
  @Autowired private RescheduleLogRepository rescheduleLogRepository;

  private Stay milo;
  private Stay bong;
  private Stay lucky;
  private Stay kiki;
  private Stay su;

  @BeforeEach
  void seedData() {
    rescheduleLogRepository.deleteAll();
    stayRepository.deleteAll();

    milo = saveStay("Milo", "Nguyen Minh Anh", KennelType.SMALL, "2026-12-25", 2, 400_000, StayStatus.BOOKED);
    bong = saveStay("Bong", "Tran Quoc Bao", KennelType.SMALL, "2026-12-22", 3, 600_000, StayStatus.BOOKED);
    lucky = saveStay("Lucky", "Le Thu Ha", KennelType.LARGE, "2026-12-20", 2, 500_000, StayStatus.BOOKED);
    kiki = saveStay("Kiki", "Pham Gia Huy", KennelType.SMALL, "2026-12-28", 1, 200_000, StayStatus.CANCELLED);
    saveStay("Max", "Do Hai Nam", KennelType.LARGE, "2026-12-15", 2, 500_000, StayStatus.COMPLETED);
    su = saveStay("Su", "Vo Lan Chi", KennelType.SMALL, "2026-12-26", 1, 200_000, StayStatus.BOOKED);
    saveStay("Bi", "Hoang Duc Anh", KennelType.SMALL, "2026-12-26", 1, 200_000, StayStatus.BOOKED);
    saveStay("Na", "Bui Thanh Mai", KennelType.SMALL, "2026-12-26", 1, 200_000, StayStatus.BOOKED);
    saveStay("Xoai", "Dang Quang Vinh", KennelType.SMALL, "2026-12-26", 1, 200_000, StayStatus.BOOKED);
  }

  private Stay saveStay(
      String pet,
      String owner,
      KennelType type,
      String date,
      int nights,
      int totalPrice,
      StayStatus status) {
    Stay s = new Stay();
    s.setPetName(pet);
    s.setOwnerName(owner);
    s.setKennelType(type);
    s.setCheckInDate(LocalDate.parse(date));
    s.setNights(nights);
    s.setTotalPrice(totalPrice);
    s.setStatus(status);
    s.setFinalPrice(status == StayStatus.CANCELLED ? 0 : totalPrice);
    return stayRepository.save(s);
  }

  @Test
  void problem1_listFilterCreateAndCancelStays() throws Exception {
    // Filter with spaces and lowercase: " milo "
    mockMvc
        .perform(get("/api/stays").param("petName", " milo "))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$", hasSize(1)))
        .andExpect(jsonPath("$[0].petName", is("Milo")));

    // Invalid status -> 400
    mockMvc
        .perform(get("/api/stays").param("status", "INVALID_STATUS"))
        .andExpect(status().isBadRequest());

    // Create valid stay -> 201
    String validBody =
        "{\"petName\":\"Corgi\",\"ownerName\":\"Le Minh\",\"kennelType\":\"LARGE\",\"checkInDate\":\"2026-12-29\",\"nights\":2}";
    MvcResult created =
        mockMvc
            .perform(post("/api/stays").contentType(MediaType.APPLICATION_JSON).content(validBody))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.totalPrice", is(500000)))
            .andExpect(jsonPath("$.status", is("BOOKED")))
            .andReturn();

    // Full capacity (4 SMALL on 2026-12-26) -> 409
    String fullBody =
        "{\"petName\":\"Tom\",\"ownerName\":\"Pham An\",\"kennelType\":\"SMALL\",\"checkInDate\":\"2026-12-26\",\"nights\":1}";
    mockMvc
        .perform(post("/api/stays").contentType(MediaType.APPLICATION_JSON).content(fullBody))
        .andExpect(status().isConflict());

    // Cancel BOOKED stay -> 200
    mockMvc
        .perform(post("/api/stays/" + milo.getId() + "/cancel"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.status", is("CANCELLED")));

    // Cancel already CANCELLED stay -> 409
    mockMvc
        .perform(post("/api/stays/" + kiki.getId() + "/cancel"))
        .andExpect(status().isConflict());
  }

  @Test
  void problem2_rescheduleFeesCapacityLimitAndHistory() throws Exception {
    // 0% fee (Milo: 2026-12-25, 5 days before)
    mockMvc
        .perform(
            post("/api/stays/" + milo.getId() + "/reschedule")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"newDate\":\"2026-12-27\"}"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.fee", is(0)))
        .andExpect(jsonPath("$.daysBefore", is(5)))
        .andExpect(jsonPath("$.stay.rescheduleCount", is(1)))
        .andExpect(jsonPath("$.history", hasSize(1)));

    // 15% fee (Bong: 2026-12-22, 2 days before -> 15% of 600000 = 90000)
    mockMvc
        .perform(
            post("/api/stays/" + bong.getId() + "/reschedule")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"newDate\":\"2026-12-29\"}"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.fee", is(90000)))
        .andExpect(jsonPath("$.daysBefore", is(2)))
        .andExpect(jsonPath("$.stay.totalFee", is(90000)));

    // 30% fee (Lucky: 2026-12-20, 0 days before -> 30% of 500000 = 150000)
    // Also verifies LARGE can move to 2026-12-26 even though SMALL is full!
    mockMvc
        .perform(
            post("/api/stays/" + lucky.getId() + "/reschedule")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"newDate\":\"2026-12-26\"}"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.fee", is(150000)))
        .andExpect(jsonPath("$.daysBefore", is(0)));

    // Block SMALL moving to 2026-12-26 (full 4/4 SMALL) -> 409
    mockMvc
        .perform(
            post("/api/stays/" + milo.getId() + "/reschedule")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"newDate\":\"2026-12-26\"}"))
        .andExpect(status().isConflict());

    // 2nd reschedule for Milo succeeds, 3rd is blocked -> 409
    mockMvc
        .perform(
            post("/api/stays/" + milo.getId() + "/reschedule")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"newDate\":\"2026-12-29\"}"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.stay.rescheduleCount", is(2)))
        .andExpect(jsonPath("$.history", hasSize(2)));

    mockMvc
        .perform(
            post("/api/stays/" + milo.getId() + "/reschedule")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"newDate\":\"2026-12-30\"}"))
        .andExpect(status().isConflict());

    // History endpoint returns 2 records
    mockMvc
        .perform(get("/api/stays/" + milo.getId() + "/reschedule-logs"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$", hasSize(2)));
  }

  @Test
  void problem3_completeWithPaw10AndDailyReport() throws Exception {
    // Reject wrong voucher -> 400
    mockMvc
        .perform(
            post("/api/stays/" + bong.getId() + "/complete")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"voucherCode\":\"SALE50\"}"))
        .andExpect(status().isBadRequest());

    // Reject PAW10 on 1-night stay (Su) -> 400
    mockMvc
        .perform(
            post("/api/stays/" + su.getId() + "/complete")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"voucherCode\":\"PAW10\"}"))
        .andExpect(status().isBadRequest());

    // Complete Bong (#2, 3 nights, 600000) with PAW10 -> 10% discount = 60000, finalPrice = 540000
    mockMvc
        .perform(
            post("/api/stays/" + bong.getId() + "/complete")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"voucherCode\":\"PAW10\"}"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.status", is("COMPLETED")))
        .andExpect(jsonPath("$.voucherCode", is("PAW10")))
        .andExpect(jsonPath("$.discountAmount", is(60000)))
        .andExpect(jsonPath("$.finalPrice", is(540000)));

    // Daily report for 2026-12-26 (4 SMALL booked, 0 LARGE booked, projectedRevenue = 800000)
    mockMvc
        .perform(get("/api/reports/daily").param("date", "2026-12-26"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.small.bookedCount", is(4)))
        .andExpect(jsonPath("$.small.availableSlots", is(0)))
        .andExpect(jsonPath("$.large.bookedCount", is(0)))
        .andExpect(jsonPath("$.projectedRevenue", is(800000)));

    // Daily report for 2026-12-29 (empty initially)
    mockMvc
        .perform(get("/api/reports/daily").param("date", "2026-12-29"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.small.bookedCount", is(0)))
        .andExpect(jsonPath("$.totalRevenue", is(0)));
  }
}
