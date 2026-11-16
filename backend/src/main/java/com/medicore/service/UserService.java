package com.medicore.service;

import com.medicore.dto.common.PageResponse;
import com.medicore.dto.user.CreateUserRequest;
import com.medicore.dto.user.UserResponse;
import com.medicore.entity.Doctor;
import com.medicore.entity.Role;
import com.medicore.entity.RoleName;
import com.medicore.entity.UserAccount;
import com.medicore.exception.BusinessRuleException;
import com.medicore.exception.ConflictException;
import com.medicore.exception.ResourceNotFoundException;
import com.medicore.mapper.UserMapper;
import com.medicore.repository.DoctorRepository;
import com.medicore.repository.RoleRepository;
import com.medicore.repository.UserAccountRepository;
import com.medicore.security.CurrentUserService;
import com.medicore.util.PaginationUtils;
import java.util.Set;
import org.springframework.data.domain.Sort;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Staff account management (ADMIN only – enforced in the controller). */
@Service
public class UserService {

    private static final Set<String> SORT_FIELDS = Set.of("fullName", "email", "createdAt", "lastLoginAt");

    private final UserAccountRepository userRepository;
    private final RoleRepository roleRepository;
    private final DoctorRepository doctorRepository;
    private final PasswordEncoder passwordEncoder;
    private final CurrentUserService currentUserService;
    private final AuditService auditService;

    public UserService(UserAccountRepository userRepository, RoleRepository roleRepository,
                       DoctorRepository doctorRepository, PasswordEncoder passwordEncoder,
                       CurrentUserService currentUserService, AuditService auditService) {
        this.userRepository = userRepository;
        this.roleRepository = roleRepository;
        this.doctorRepository = doctorRepository;
        this.passwordEncoder = passwordEncoder;
        this.currentUserService = currentUserService;
        this.auditService = auditService;
    }

    @Transactional(readOnly = true)
    public PageResponse<UserResponse> findAll(int page, int size, String sort) {
        var pageable = PaginationUtils.toPageable(page, size, sort, SORT_FIELDS, Sort.by("fullName"));
        return PageResponse.from(userRepository.findAll(pageable), UserMapper::toResponse);
    }

    @Transactional
    public UserResponse create(CreateUserRequest request) {
        String email = request.email().trim().toLowerCase();
        if (request.role() == RoleName.PATIENT) {
            throw new BusinessRuleException("Patient accounts are created through registration, not user management");
        }
        if (userRepository.existsByEmailIgnoreCase(email)) {
            throw new ConflictException("An account with this email already exists");
        }

        Doctor doctorToLink = null;
        if (request.role() == RoleName.DOCTOR) {
            if (request.doctorId() == null) {
                throw new BusinessRuleException("doctorId is required when creating a DOCTOR account");
            }
            doctorToLink = doctorRepository.findByIdAndDeletedAtIsNull(request.doctorId())
                    .orElseThrow(() -> new ResourceNotFoundException("Doctor", request.doctorId()));
            if (doctorToLink.getUser() != null) {
                throw new ConflictException("This doctor already has a login account");
            }
        }

        Role role = roleRepository.findByName(request.role())
                .orElseThrow(() -> new IllegalStateException("Role missing: " + request.role()));
        UserAccount user = new UserAccount(email, passwordEncoder.encode(request.password()),
                request.fullName().trim());
        user.addRole(role);
        user = userRepository.save(user);

        if (doctorToLink != null) {
            doctorToLink.setUser(user);
        }
        auditService.record("CREATE", "USER", user.getId(), "Created " + request.role() + " account");
        return UserMapper.toResponse(user);
    }

    @Transactional
    public UserResponse updateStatus(Long id, boolean active) {
        UserAccount user = userRepository.findById(id).orElseThrow(() -> new ResourceNotFoundException("User", id));
        Long currentUserId = currentUserService.requireCurrentUser().id();
        if (!active && id.equals(currentUserId)) {
            throw new BusinessRuleException("You cannot deactivate your own account");
        }
        user.setActive(active);
        auditService.record(active ? "ACTIVATE" : "DEACTIVATE", "USER", id, null);
        return UserMapper.toResponse(user);
    }
}
