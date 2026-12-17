package com.pawcare.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Entity
@Table(name = "reschedule_logs")
public class RescheduleLog {
  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  @Column(name = "stay_id", nullable = false)
  private Long stayId;

  @Column(name = "old_date", nullable = false)
  private LocalDate oldDate;

  @Column(name = "new_date", nullable = false)
  private LocalDate newDate;

  @Column(name = "days_before", nullable = false)
  private Integer daysBefore;

  @Column(name = "fee", nullable = false)
  private Integer fee;

  @Column(name = "created_at", nullable = false)
  private LocalDateTime createdAt;

  public RescheduleLog() {}

  public RescheduleLog(
      Long stayId,
      LocalDate oldDate,
      LocalDate newDate,
      int daysBefore,
      int fee,
      LocalDateTime createdAt) {
    this.stayId = stayId;
    this.oldDate = oldDate;
    this.newDate = newDate;
    this.daysBefore = daysBefore;
    this.fee = fee;
    this.createdAt = createdAt;
  }

  public Long getId() {
    return id;
  }

  public void setId(Long id) {
    this.id = id;
  }

  public Long getStayId() {
    return stayId;
  }

  public void setStayId(Long stayId) {
    this.stayId = stayId;
  }

  public LocalDate getOldDate() {
    return oldDate;
  }

  public void setOldDate(LocalDate oldDate) {
    this.oldDate = oldDate;
  }

  public LocalDate getNewDate() {
    return newDate;
  }

  public void setNewDate(LocalDate newDate) {
    this.newDate = newDate;
  }

  public Integer getDaysBefore() {
    return daysBefore;
  }

  public void setDaysBefore(Integer daysBefore) {
    this.daysBefore = daysBefore;
  }

  public Integer getFee() {
    return fee;
  }

  public void setFee(Integer fee) {
    this.fee = fee;
  }

  public LocalDateTime getCreatedAt() {
    return createdAt;
  }

  public void setCreatedAt(LocalDateTime createdAt) {
    this.createdAt = createdAt;
  }
}
