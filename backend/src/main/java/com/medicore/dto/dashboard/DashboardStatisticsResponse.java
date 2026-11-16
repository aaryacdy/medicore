package com.medicore.dto.dashboard;

import com.medicore.dto.appointment.AppointmentResponse;
import java.time.LocalDate;
import java.util.List;

public record DashboardStatisticsResponse(
        long totalPatients,
        long totalDoctors,
        long totalAppointments,
        long todaysAppointments,
        long scheduledAppointments,
        long completedAppointments,
        long cancelledAppointments,
        List<DailyCount> appointmentsLast7Days,
        List<AppointmentResponse> recentAppointments) {

    /** One bar of the "appointments per day" chart. */
    public record DailyCount(LocalDate date, long count) {
    }
}
