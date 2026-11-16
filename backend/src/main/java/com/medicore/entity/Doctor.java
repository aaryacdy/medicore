package com.medicore.entity;

import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;
import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalTime;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.Set;
import org.hibernate.annotations.BatchSize;

/**
 * A doctor profile with weekly availability.
 *
 * <p>Availability = the days in {@code workingDays} between {@code availableFrom} and
 * {@code availableTo}, split into slots of {@code consultationMinutes}.</p>
 */
@Entity
@Table(name = "doctors")
public class Doctor extends BaseEntity {

    /** Optional one-to-one link to a DOCTOR login account. */
    @OneToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", unique = true)
    private UserAccount user;

    @Column(name = "first_name", nullable = false, length = 100)
    private String firstName;

    @Column(name = "last_name", nullable = false, length = 100)
    private String lastName;

    @Column(nullable = false, length = 255)
    private String email;

    @Column(length = 30)
    private String phone;

    @Column(nullable = false, length = 100)
    private String specialisation;

    /** UK General Medical Council reference number (7 digits). Synthetic values only. */
    @Column(name = "gmc_number", nullable = false, unique = true, length = 7)
    private String gmcNumber;

    /** Stored in its own table (doctor_working_days) – one row per day. */
    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "doctor_working_days", joinColumns = @JoinColumn(name = "doctor_id"))
    @Column(name = "day_of_week", nullable = false, length = 10)
    @Enumerated(EnumType.STRING)
    @BatchSize(size = 50) // avoids one extra query per doctor when listing
    private Set<DayOfWeek> workingDays = new HashSet<>();

    @Column(name = "available_from", nullable = false)
    private LocalTime availableFrom;

    @Column(name = "available_to", nullable = false)
    private LocalTime availableTo;

    @Column(name = "consultation_minutes", nullable = false)
    private Integer consultationMinutes = 30;

    @Column(name = "deleted_at")
    private Instant deletedAt;

    public Doctor() {
        // required by JPA and used by the mapper
    }

    public String getFullName() {
        return "Dr " + firstName + " " + lastName;
    }

    public boolean isDeleted() {
        return deletedAt != null;
    }

    public boolean worksOn(DayOfWeek day) {
        return workingDays.contains(day);
    }

    public UserAccount getUser() {
        return user;
    }

    public void setUser(UserAccount user) {
        this.user = user;
    }

    public String getFirstName() {
        return firstName;
    }

    public void setFirstName(String firstName) {
        this.firstName = firstName;
    }

    public String getLastName() {
        return lastName;
    }

    public void setLastName(String lastName) {
        this.lastName = lastName;
    }

    public String getEmail() {
        return email;
    }

    public void setEmail(String email) {
        this.email = email;
    }

    public String getPhone() {
        return phone;
    }

    public void setPhone(String phone) {
        this.phone = phone;
    }

    public String getSpecialisation() {
        return specialisation;
    }

    public void setSpecialisation(String specialisation) {
        this.specialisation = specialisation;
    }

    public String getGmcNumber() {
        return gmcNumber;
    }

    public void setGmcNumber(String gmcNumber) {
        this.gmcNumber = gmcNumber;
    }

    public Set<DayOfWeek> getWorkingDays() {
        return workingDays;
    }

    public void setWorkingDays(Set<DayOfWeek> workingDays) {
        // Replace contents rather than the collection instance (Hibernate tracks the instance)
        this.workingDays.clear();
        if (workingDays != null && !workingDays.isEmpty()) {
            this.workingDays.addAll(EnumSet.copyOf(workingDays));
        }
    }

    public LocalTime getAvailableFrom() {
        return availableFrom;
    }

    public void setAvailableFrom(LocalTime availableFrom) {
        this.availableFrom = availableFrom;
    }

    public LocalTime getAvailableTo() {
        return availableTo;
    }

    public void setAvailableTo(LocalTime availableTo) {
        this.availableTo = availableTo;
    }

    public Integer getConsultationMinutes() {
        return consultationMinutes;
    }

    public void setConsultationMinutes(Integer consultationMinutes) {
        this.consultationMinutes = consultationMinutes;
    }

    public Instant getDeletedAt() {
        return deletedAt;
    }

    public void setDeletedAt(Instant deletedAt) {
        this.deletedAt = deletedAt;
    }
}
