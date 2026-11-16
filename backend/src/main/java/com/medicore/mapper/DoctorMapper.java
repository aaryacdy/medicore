package com.medicore.mapper;

import com.medicore.dto.doctor.DoctorRequest;
import com.medicore.dto.doctor.DoctorResponse;
import com.medicore.entity.Doctor;
import java.util.Comparator;

public final class DoctorMapper {

    private DoctorMapper() {
    }

    public static Doctor toNewEntity(DoctorRequest request) {
        Doctor doctor = new Doctor();
        applyRequest(doctor, request);
        return doctor;
    }

    public static void applyRequest(Doctor doctor, DoctorRequest request) {
        doctor.setFirstName(request.firstName().trim());
        doctor.setLastName(request.lastName().trim());
        doctor.setEmail(request.email().trim().toLowerCase());
        doctor.setPhone(PatientMapper.blankToNull(request.phone()));
        doctor.setSpecialisation(request.specialisation().trim());
        doctor.setGmcNumber(request.gmcNumber());
        doctor.setWorkingDays(request.workingDays());
        doctor.setAvailableFrom(request.availableFrom());
        doctor.setAvailableTo(request.availableTo());
        doctor.setConsultationMinutes(request.consultationMinutes());
    }

    public static DoctorResponse toResponse(Doctor doctor) {
        return new DoctorResponse(
                doctor.getId(),
                doctor.getFirstName(),
                doctor.getLastName(),
                doctor.getFullName(),
                doctor.getEmail(),
                doctor.getPhone(),
                doctor.getSpecialisation(),
                doctor.getGmcNumber(),
                // Sorted Monday → Sunday so the UI always shows days in order
                doctor.getWorkingDays().stream().sorted(Comparator.naturalOrder()).toList(),
                doctor.getAvailableFrom(),
                doctor.getAvailableTo(),
                doctor.getConsultationMinutes(),
                doctor.getUser() != null,
                doctor.getCreatedAt(),
                doctor.getUpdatedAt());
    }
}
