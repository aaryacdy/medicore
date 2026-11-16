package com.medicore.service;

import com.medicore.dto.dashboard.DashboardStatisticsResponse;
import com.medicore.dto.dashboard.DashboardStatisticsResponse.DailyCount;
import com.medicore.entity.AppointmentStatus;
import com.medicore.mapper.AppointmentMapper;
import com.medicore.repository.AppointmentRepository;
import com.medicore.repository.DoctorRepository;
import com.medicore.repository.PatientRepository;
import java.time.Clock;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** All dashboard numbers come from the database – nothing is hard-coded in the frontend. */
@Service
public class DashboardService {

    private final PatientRepository patientRepository;
    private final DoctorRepository doctorRepository;
    private final AppointmentRepository appointmentRepository;
    private final Clock clock;

    public DashboardService(PatientRepository patientRepository, DoctorRepository doctorRepository,
                            AppointmentRepository appointmentRepository, Clock clock) {
        this.patientRepository = patientRepository;
        this.doctorRepository = doctorRepository;
        this.appointmentRepository = appointmentRepository;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public DashboardStatisticsResponse statistics() {
        LocalDate today = LocalDate.now(clock);
        return new DashboardStatisticsResponse(
                patientRepository.countByDeletedAtIsNull(),
                doctorRepository.countByDeletedAtIsNull(),
                appointmentRepository.count(),
                appointmentRepository.countByAppointmentDate(today),
                appointmentRepository.countByStatus(AppointmentStatus.SCHEDULED),
                appointmentRepository.countByStatus(AppointmentStatus.COMPLETED),
                appointmentRepository.countByStatus(AppointmentStatus.CANCELLED),
                lastSevenDays(today),
                appointmentRepository.findTop5ByOrderByCreatedAtDesc().stream()
                        .map(AppointmentMapper::toResponse).toList());
    }

    /** Fills in days with zero appointments so the chart always shows 7 bars. */
    private List<DailyCount> lastSevenDays(LocalDate today) {
        LocalDate from = today.minusDays(6);
        Map<LocalDate, Long> counts = new HashMap<>();
        for (Object[] row : appointmentRepository.countPerDay(from, today)) {
            counts.put((LocalDate) row[0], ((Number) row[1]).longValue());
        }
        List<DailyCount> result = new ArrayList<>();
        for (LocalDate day = from; !day.isAfter(today); day = day.plusDays(1)) {
            result.add(new DailyCount(day, counts.getOrDefault(day, 0L)));
        }
        return result;
    }
}
