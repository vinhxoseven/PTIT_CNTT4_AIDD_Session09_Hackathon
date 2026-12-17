package com.pawcare.service;

import com.pawcare.dto.CreateStayRequest;
import com.pawcare.dto.DailyReportResponse;
import com.pawcare.dto.RescheduleResponse;
import com.pawcare.entity.KennelType;
import com.pawcare.entity.RescheduleLog;
import com.pawcare.entity.Stay;
import com.pawcare.entity.StayStatus;
import com.pawcare.exception.ApiException;
import com.pawcare.repository.RescheduleLogRepository;
import com.pawcare.repository.StayRepository;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.format.ResolverStyle;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Locale;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class StayService {
  public static final int MAX_CAPACITY_PER_TYPE = 4;
  public static final int MAX_RESCHEDULE_COUNT = 2;
  public static final String VOUCHER_PAW10 = "PAW10";

  private static final DateTimeFormatter STRICT_DATE =
      DateTimeFormatter.ofPattern("uuuu-MM-dd").withResolverStyle(ResolverStyle.STRICT);

  private final StayRepository stayRepository;
  private final RescheduleLogRepository rescheduleLogRepository;
  private final LocalDate today;

  public StayService(
      StayRepository stayRepository,
      RescheduleLogRepository rescheduleLogRepository,
      @Value("${pawcare.today:2026-12-20}") String configuredToday) {
    this.stayRepository = stayRepository;
    this.rescheduleLogRepository = rescheduleLogRepository;
    this.today = parseStrictDate(configuredToday, "pawcare.today");
  }

  public LocalDate getToday() {
    return today;
  }

  public List<Stay> listStays(String rawPetName, String rawStatus) {
    String petName = normalizeOptional(rawPetName);
    StayStatus status = null;
    String normalizedStatus = normalizeOptional(rawStatus);
    if (normalizedStatus != null) {
      try {
        status = StayStatus.valueOf(normalizedStatus.toUpperCase(Locale.ROOT));
      } catch (IllegalArgumentException ex) {
        throw new ApiException(
            HttpStatus.BAD_REQUEST,
            "Invalid status '" + normalizedStatus + "'. Allowed: BOOKED, CANCELLED, COMPLETED");
      }
    }
    return stayRepository.searchStays(petName, status);
  }

  @Transactional
  public Stay createStay(CreateStayRequest request) {
    if (request == null) {
      throw new ApiException(HttpStatus.BAD_REQUEST, "Request body is required");
    }
    String petName = requireNonBlank(request.petName(), "petName");
    String ownerName = requireNonBlank(request.ownerName(), "ownerName");
    KennelType kennelType = parseKennelType(request.kennelType());
    LocalDate checkInDate = parseStrictDate(request.checkInDate(), "checkInDate");

    if (checkInDate.isBefore(today)) {
      throw new ApiException(
          HttpStatus.BAD_REQUEST, "checkInDate cannot be before today (" + today + ")");
    }
    if (request.nights() == null || request.nights() < 1 || request.nights() > 30) {
      throw new ApiException(HttpStatus.BAD_REQUEST, "nights must be between 1 and 30");
    }

    long usedCapacity =
        stayRepository.countByCheckInDateAndKennelTypeAndStatus(
            checkInDate, kennelType, StayStatus.BOOKED);
    if (usedCapacity >= MAX_CAPACITY_PER_TYPE) {
      throw new ApiException(
          HttpStatus.CONFLICT,
          "Date " + checkInDate + " is at full capacity (4/4) for kennel type " + kennelType);
    }

    int totalPrice = request.nights() * kennelType.getPricePerNight();
    Stay stay = new Stay();
    stay.setPetName(petName);
    stay.setOwnerName(ownerName);
    stay.setKennelType(kennelType);
    stay.setCheckInDate(checkInDate);
    stay.setNights(request.nights());
    stay.setTotalPrice(totalPrice);
    stay.setStatus(StayStatus.BOOKED);
    stay.setRescheduleCount(0);
    stay.setTotalFee(0);
    stay.setDiscountAmount(0);
    stay.setFinalPrice(totalPrice);
    return stayRepository.save(stay);
  }

  @Transactional
  public Stay cancelStay(Long stayId) {
    Stay stay =
        stayRepository
            .findById(stayId)
            .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Stay not found"));
    if (stay.getStatus() != StayStatus.BOOKED) {
      throw new ApiException(HttpStatus.CONFLICT, "Only BOOKED stays can be cancelled");
    }
    stay.setStatus(StayStatus.CANCELLED);
    stay.setFinalPrice(0);
    return stayRepository.save(stay);
  }

  @Transactional
  public RescheduleResponse rescheduleStay(Long stayId, String rawNewDate) {
    LocalDate newDate = parseStrictDate(rawNewDate, "newDate");
    if (newDate.isBefore(today)) {
      throw new ApiException(
          HttpStatus.BAD_REQUEST, "newDate cannot be before today (" + today + ")");
    }

    Stay stay =
        stayRepository
            .findById(stayId)
            .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Stay not found"));
    if (stay.getStatus() != StayStatus.BOOKED) {
      throw new ApiException(HttpStatus.CONFLICT, "Only BOOKED stays can be rescheduled");
    }
    if (stay.getRescheduleCount() >= MAX_RESCHEDULE_COUNT) {
      throw new ApiException(HttpStatus.CONFLICT, "Maximum reschedule limit (2) reached");
    }
    if (newDate.equals(stay.getCheckInDate())) {
      throw new ApiException(
          HttpStatus.BAD_REQUEST, "newDate must be different from current checkInDate");
    }

    long usedCapacity =
        stayRepository.countByCheckInDateAndKennelTypeAndStatus(
            newDate, stay.getKennelType(), StayStatus.BOOKED);
    if (usedCapacity >= MAX_CAPACITY_PER_TYPE) {
      throw new ApiException(
          HttpStatus.CONFLICT,
          "New date "
              + newDate
              + " is at full capacity (4/4) for kennel type "
              + stay.getKennelType());
    }

    long daysBefore = ChronoUnit.DAYS.between(today, stay.getCheckInDate());
    int fee = 0;
    if (daysBefore <= 0) {
      fee = (int) Math.round(stay.getTotalPrice() * 0.30);
    } else if (daysBefore <= 2) {
      fee = (int) Math.round(stay.getTotalPrice() * 0.15);
    }

    LocalDate oldDate = stay.getCheckInDate();
    stay.setCheckInDate(newDate);
    stay.setRescheduleCount(stay.getRescheduleCount() + 1);
    stay.setTotalFee(stay.getTotalFee() + fee);
    stay.setFinalPrice(stay.getTotalPrice() - stay.getDiscountAmount() + stay.getTotalFee());
    stayRepository.save(stay);

    RescheduleLog log =
        new RescheduleLog(
            stay.getId(), oldDate, newDate, (int) daysBefore, fee, LocalDateTime.now());
    rescheduleLogRepository.save(log);

    List<RescheduleLog> history = rescheduleLogRepository.findByStayIdOrderByIdAsc(stay.getId());
    return new RescheduleResponse(stay, fee, (int) daysBefore, history);
  }

  public List<RescheduleLog> getRescheduleLogs(Long stayId) {
    if (!stayRepository.existsById(stayId)) {
      throw new ApiException(HttpStatus.NOT_FOUND, "Stay not found");
    }
    return rescheduleLogRepository.findByStayIdOrderByIdAsc(stayId);
  }

  @Transactional
  public Stay completeStay(Long stayId, String rawVoucherCode) {
    Stay stay =
        stayRepository
            .findById(stayId)
            .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Stay not found"));
    if (stay.getStatus() != StayStatus.BOOKED) {
      throw new ApiException(HttpStatus.CONFLICT, "Only BOOKED stays can be completed");
    }

    String normalizedVoucher = normalizeOptional(rawVoucherCode);
    int discount = 0;
    String appliedVoucher = null;
    if (normalizedVoucher != null) {
      String upper = normalizedVoucher.toUpperCase(Locale.ROOT);
      if (!VOUCHER_PAW10.equals(upper)) {
        throw new ApiException(
            HttpStatus.BAD_REQUEST, "Invalid voucher code '" + normalizedVoucher + "'");
      }
      if (stay.getNights() < 2) {
        throw new ApiException(
            HttpStatus.BAD_REQUEST, "Voucher PAW10 requires at least 2 nights");
      }
      discount = (int) Math.round(stay.getTotalPrice() * 0.10);
      appliedVoucher = VOUCHER_PAW10;
    }

    stay.setVoucherCode(appliedVoucher);
    stay.setDiscountAmount(discount);
    stay.setFinalPrice(stay.getTotalPrice() - discount + stay.getTotalFee());
    stay.setStatus(StayStatus.COMPLETED);
    return stayRepository.save(stay);
  }

  public DailyReportResponse getDailyReport(String rawDate) {
    LocalDate date = parseStrictDate(rawDate, "date");
    List<Stay> stays = stayRepository.findByCheckInDateOrderByIdAsc(date);

    int smallBooked = 0;
    int largeBooked = 0;
    int totalBooked = 0;
    int totalCompleted = 0;
    int totalCancelled = 0;
    int projectedRevenue = 0;
    int completedRevenue = 0;
    int totalRescheduleFees = 0;
    int totalDiscounts = 0;

    for (Stay s : stays) {
      if (s.getStatus() == StayStatus.BOOKED) {
        totalBooked++;
        if (s.getKennelType() == KennelType.SMALL) smallBooked++;
        else if (s.getKennelType() == KennelType.LARGE) largeBooked++;
        projectedRevenue += s.getTotalPrice() + s.getTotalFee();
        totalRescheduleFees += s.getTotalFee();
      } else if (s.getStatus() == StayStatus.COMPLETED) {
        totalCompleted++;
        int effectiveFinal =
            s.getFinalPrice() > 0
                ? s.getFinalPrice()
                : (s.getTotalPrice() - s.getDiscountAmount() + s.getTotalFee());
        completedRevenue += effectiveFinal;
        totalRescheduleFees += s.getTotalFee();
        totalDiscounts += s.getDiscountAmount();
      } else if (s.getStatus() == StayStatus.CANCELLED) {
        totalCancelled++;
      }
    }

    DailyReportResponse.KennelCapacity smallCap =
        new DailyReportResponse.KennelCapacity(
            smallBooked, MAX_CAPACITY_PER_TYPE, Math.max(0, MAX_CAPACITY_PER_TYPE - smallBooked));
    DailyReportResponse.KennelCapacity largeCap =
        new DailyReportResponse.KennelCapacity(
            largeBooked, MAX_CAPACITY_PER_TYPE, Math.max(0, MAX_CAPACITY_PER_TYPE - largeBooked));

    return new DailyReportResponse(
        date.toString(),
        smallCap,
        largeCap,
        totalBooked,
        totalCompleted,
        totalCancelled,
        projectedRevenue,
        completedRevenue,
        projectedRevenue + completedRevenue,
        totalRescheduleFees,
        totalDiscounts);
  }

  private String normalizeOptional(String raw) {
    if (raw == null) return null;
    String trimmed = raw.trim();
    return trimmed.isEmpty() ? null : trimmed;
  }

  private String requireNonBlank(String raw, String fieldName) {
    String val = normalizeOptional(raw);
    if (val == null) {
      throw new ApiException(HttpStatus.BAD_REQUEST, fieldName + " is required");
    }
    return val;
  }

  private KennelType parseKennelType(String raw) {
    String val = requireNonBlank(raw, "kennelType");
    try {
      return KennelType.valueOf(val.toUpperCase(Locale.ROOT));
    } catch (IllegalArgumentException ex) {
      throw new ApiException(
          HttpStatus.BAD_REQUEST, "Invalid kennelType '" + val + "'. Allowed: SMALL, LARGE");
    }
  }

  private LocalDate parseStrictDate(String raw, String fieldName) {
    String val = requireNonBlank(raw, fieldName);
    try {
      return LocalDate.parse(val, STRICT_DATE);
    } catch (DateTimeParseException ex) {
      throw new ApiException(
          HttpStatus.BAD_REQUEST,
          "Invalid " + fieldName + " '" + val + "'. Expected valid YYYY-MM-DD date");
    }
  }
}
