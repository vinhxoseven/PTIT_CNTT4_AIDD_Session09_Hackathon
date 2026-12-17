package com.pawcare.dto;

import com.pawcare.entity.RescheduleLog;
import com.pawcare.entity.Stay;
import java.util.List;

public record RescheduleResponse(
    Stay stay,
    int fee,
    int daysBefore,
    List<RescheduleLog> history) {}
