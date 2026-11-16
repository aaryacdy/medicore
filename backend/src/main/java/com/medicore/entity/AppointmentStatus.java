package com.medicore.entity;

/**
 * Appointment lifecycle. SCHEDULED is the only non-terminal status:
 * SCHEDULED → COMPLETED or SCHEDULED → CANCELLED.
 */
public enum AppointmentStatus {
    SCHEDULED,
    COMPLETED,
    CANCELLED
}
