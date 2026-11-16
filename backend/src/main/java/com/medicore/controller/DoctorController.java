package com.medicore.controller;

import com.medicore.dto.common.PageResponse;
import com.medicore.dto.doctor.AvailabilityRequest;
import com.medicore.dto.doctor.DoctorRequest;
import com.medicore.dto.doctor.DoctorResponse;
import com.medicore.dto.doctor.TimeSlotResponse;
import com.medicore.service.DoctorService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.util.List;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

/**
 * Doctor directory. Every logged-in user may read it (patients need to see doctors);
 * only ADMIN may create, edit or delete. Availability: ADMIN or the doctor themself.
 */
@RestController
@RequestMapping("/api/doctors")
@Tag(name = "Doctors")
public class DoctorController {

    private final DoctorService doctorService;

    public DoctorController(DoctorService doctorService) {
        this.doctorService = doctorService;
    }

    @GetMapping
    @Operation(summary = "Search the doctor directory (paginated)")
    public PageResponse<DoctorResponse> search(
            @RequestParam(required = false) String q,
            @RequestParam(required = false) String specialisation,
            @RequestParam(required = false) DayOfWeek availableOn,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size,
            @RequestParam(required = false) String sort) {
        return doctorService.search(q, specialisation, availableOn, page, size, sort);
    }

    @GetMapping("/specialisations")
    @Operation(summary = "Distinct specialisations, for filter drop-downs")
    public List<String> specialisations() {
        return doctorService.specialisations();
    }

    @GetMapping("/{id}")
    public DoctorResponse findById(@PathVariable Long id) {
        return doctorService.findById(id);
    }

    @GetMapping("/{id}/available-slots")
    @Operation(summary = "Free appointment slots for a doctor on a date")
    public List<TimeSlotResponse> availableSlots(
            @PathVariable Long id,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date) {
        return doctorService.availableSlots(id, date);
    }

    @PostMapping
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<DoctorResponse> create(@Valid @RequestBody DoctorRequest request) {
        DoctorResponse created = doctorService.create(request);
        var location = ServletUriComponentsBuilder.fromCurrentRequest().path("/{id}")
                .buildAndExpand(created.id()).toUri();
        return ResponseEntity.created(location).body(created);
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public DoctorResponse update(@PathVariable Long id, @Valid @RequestBody DoctorRequest request) {
        return doctorService.update(id, request);
    }

    @PatchMapping("/{id}/availability")
    @PreAuthorize("hasAnyRole('ADMIN', 'DOCTOR')")
    @Operation(summary = "Change working days/hours (ADMIN, or the doctor for their own profile)")
    public DoctorResponse updateAvailability(@PathVariable Long id, @Valid @RequestBody AvailabilityRequest request) {
        return doctorService.updateAvailability(id, request);
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<Void> delete(@PathVariable Long id) {
        doctorService.delete(id);
        return ResponseEntity.noContent().build();
    }
}
