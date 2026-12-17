package com.pawcare.dto;

public record DailyReportResponse(
    String date,
    KennelCapacity small,
    KennelCapacity large,
    int totalBookedStays,
    int totalCompletedStays,
    int totalCancelledStays,
    int projectedRevenue,
    int completedRevenue,
    int totalRevenue,
    int totalRescheduleFees,
    int totalDiscounts) {
  public record KennelCapacity(int bookedCount, int maxCapacity, int availableSlots) {}
}
