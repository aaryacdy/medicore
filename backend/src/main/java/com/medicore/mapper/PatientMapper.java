package com.medicore.mapper;

import com.medicore.dto.patient.PatientRequest;
import com.medicore.dto.patient.PatientResponse;
import com.medicore.entity.Patient;
import java.time.LocalDate;
import java.time.Period;

/**
 * Converts between the Patient entity and its DTOs.
 * Hand-written on purpose: easy to read, debug and explain (no code generation).
 */
public final class PatientMapper {

    private PatientMapper() {
    }

    public static Patient toNewEntity(PatientRequest request) {
        Patient patient = new Patient();
        applyRequest(patient, request);
        return patient;
    }

    /** Copies every editable field from the request onto an existing entity. */
    public static void applyRequest(Patient patient, PatientRequest request) {
        patient.setFirstName(request.firstName().trim());
        patient.setLastName(request.lastName().trim());
        patient.setDateOfBirth(request.dateOfBirth());
        patient.setGender(request.gender());
        patient.setEmail(blankToNull(request.email()));
        patient.setPhone(request.phone().trim());
        patient.setAddressLine(blankToNull(request.addressLine()));
        patient.setCity(blankToNull(request.city()));
        patient.setPostcode(blankToNull(request.postcode()) == null ? null : request.postcode().trim().toUpperCase());
        patient.setEmergencyContactName(blankToNull(request.emergencyContactName()));
        patient.setEmergencyContactPhone(blankToNull(request.emergencyContactPhone()));
    }

    public static PatientResponse toResponse(Patient patient, LocalDate today) {
        return new PatientResponse(
                patient.getId(),
                patientNumber(patient.getId()),
                patient.getFirstName(),
                patient.getLastName(),
                patient.getFullName(),
                patient.getDateOfBirth(),
                Period.between(patient.getDateOfBirth(), today).getYears(),
                patient.getGender(),
                patient.getEmail(),
                patient.getPhone(),
                patient.getAddressLine(),
                patient.getCity(),
                patient.getPostcode(),
                patient.getEmergencyContactName(),
                patient.getEmergencyContactPhone(),
                patient.getUser() != null,
                patient.getCreatedAt(),
                patient.getUpdatedAt());
    }

    /** Human-friendly reference shown in the UI, e.g. id 42 → "MCP-000042". */
    public static String patientNumber(Long id) {
        return id == null ? null : String.format("MCP-%06d", id);
    }

    static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }
}
