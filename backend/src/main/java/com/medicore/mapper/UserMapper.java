package com.medicore.mapper;

import com.medicore.dto.user.UserResponse;
import com.medicore.entity.Role;
import com.medicore.entity.RoleName;
import com.medicore.entity.UserAccount;
import java.util.EnumSet;
import java.util.Set;
import java.util.stream.Collectors;

public final class UserMapper {

    private UserMapper() {
    }

    public static UserResponse toResponse(UserAccount user) {
        return new UserResponse(
                user.getId(),
                user.getEmail(),
                user.getFullName(),
                roleNames(user),
                user.isActive(),
                user.getLastLoginAt(),
                user.getCreatedAt());
    }

    public static Set<RoleName> roleNames(UserAccount user) {
        Set<RoleName> names = user.getRoles().stream().map(Role::getName)
                .collect(Collectors.toCollection(() -> EnumSet.noneOf(RoleName.class)));
        return Set.copyOf(names);
    }
}
