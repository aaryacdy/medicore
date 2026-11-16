package com.medicore.security;

import com.medicore.entity.RoleName;
import java.util.EnumSet;
import java.util.Optional;
import java.util.Set;
import org.springframework.security.authentication.AuthenticationCredentialsNotFoundException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.stereotype.Service;

/**
 * Reads the current caller from Spring Security's {@code SecurityContext}.
 * The context is filled by the bearer-token filter after the JWT signature is verified.
 */
@Service
public class CurrentUserService {

    public CurrentUser requireCurrentUser() {
        return findCurrentUser()
                .orElseThrow(() -> new AuthenticationCredentialsNotFoundException("Authentication required"));
    }

    public Optional<CurrentUser> findCurrentUser() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (!(authentication instanceof JwtAuthenticationToken jwtAuthentication)) {
            return Optional.empty();
        }
        Jwt jwt = jwtAuthentication.getToken();
        Object userIdClaim = jwt.getClaim(JwtTokenService.CLAIM_USER_ID);
        Long userId = userIdClaim instanceof Number number ? number.longValue() : null;

        Set<RoleName> roles = EnumSet.noneOf(RoleName.class);
        for (GrantedAuthority authority : jwtAuthentication.getAuthorities()) {
            String name = authority.getAuthority();
            if (name != null && name.startsWith("ROLE_")) {
                try {
                    roles.add(RoleName.valueOf(name.substring("ROLE_".length())));
                } catch (IllegalArgumentException ignored) {
                    // unknown role in token – ignore it rather than fail the request
                }
            }
        }
        return Optional.of(new CurrentUser(userId, jwt.getSubject(), Set.copyOf(roles)));
    }

    /** Email for audit logs; "anonymous" for public endpoints such as registration. */
    public String currentEmailOrAnonymous() {
        return findCurrentUser().map(CurrentUser::email).orElse("anonymous");
    }
}
