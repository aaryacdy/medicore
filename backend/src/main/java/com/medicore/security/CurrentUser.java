package com.medicore.security;

import com.medicore.entity.RoleName;
import java.util.Set;

/** The authenticated caller, read from the verified JWT. */
public record CurrentUser(Long id, String email, Set<RoleName> roles) {

    public boolean hasRole(RoleName role) {
        return roles.contains(role);
    }

    /** ADMIN and RECEPTIONIST can see every patient and appointment. */
    public boolean isStaffWithFullAccess() {
        return hasRole(RoleName.ADMIN) || hasRole(RoleName.RECEPTIONIST);
    }
}
