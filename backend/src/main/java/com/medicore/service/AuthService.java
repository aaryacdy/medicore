package com.medicore.service;

import com.medicore.dto.auth.CurrentUserResponse;
import com.medicore.dto.auth.LoginRequest;
import com.medicore.dto.auth.LoginResponse;
import com.medicore.dto.auth.RegisterRequest;
import com.medicore.entity.Doctor;
import com.medicore.entity.Patient;
import com.medicore.entity.Role;
import com.medicore.entity.RoleName;
import com.medicore.entity.UserAccount;
import com.medicore.exception.ConflictException;
import com.medicore.mapper.UserMapper;
import com.medicore.repository.DoctorRepository;
import com.medicore.repository.PatientRepository;
import com.medicore.repository.RoleRepository;
import com.medicore.repository.UserAccountRepository;
import com.medicore.security.CurrentUserService;
import com.medicore.security.JwtTokenService;
import java.time.Clock;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.DisabledException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Login, self-registration and "who am I".
 *
 * <p>Login is implemented explicitly (find user → check active → BCrypt compare → issue JWT)
 * so every step is visible and easy to unit test.</p>
 */
@Service
public class AuthService {

    /** Generic message: never reveal whether the email or the password was wrong. */
    static final String INVALID_CREDENTIALS = "Invalid email or password";

    /**
     * A real BCrypt hash used when the email does not exist, so a failed login takes the same
     * time whether or not the account exists (prevents "user enumeration" by timing).
     */
    private static final String DUMMY_HASH = "$2a$10$0mjXBXHiJnVr2.4t218Fw.9l0smrm4G0myg2DjkLRL4Yr6BJ5z6DW";

    private final UserAccountRepository userRepository;
    private final RoleRepository roleRepository;
    private final PatientRepository patientRepository;
    private final DoctorRepository doctorRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtTokenService jwtTokenService;
    private final CurrentUserService currentUserService;
    private final AuditService auditService;
    private final Clock clock;

    public AuthService(UserAccountRepository userRepository, RoleRepository roleRepository,
                       PatientRepository patientRepository, DoctorRepository doctorRepository,
                       PasswordEncoder passwordEncoder, JwtTokenService jwtTokenService,
                       CurrentUserService currentUserService, AuditService auditService, Clock clock) {
        this.userRepository = userRepository;
        this.roleRepository = roleRepository;
        this.patientRepository = patientRepository;
        this.doctorRepository = doctorRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtTokenService = jwtTokenService;
        this.currentUserService = currentUserService;
        this.auditService = auditService;
        this.clock = clock;
    }

    @Transactional
    public LoginResponse login(LoginRequest request) {
        UserAccount user = userRepository.findByEmailIgnoreCase(request.email().trim()).orElse(null);
        if (user == null) {
            passwordEncoder.matches(request.password(), DUMMY_HASH); // equalise timing
            throw new BadCredentialsException(INVALID_CREDENTIALS);
        }
        if (!passwordEncoder.matches(request.password(), user.getPasswordHash())) {
            throw new BadCredentialsException(INVALID_CREDENTIALS);
        }
        if (!user.isActive()) {
            throw new DisabledException("This account has been deactivated. Please contact an administrator.");
        }
        user.setLastLoginAt(clock.instant());
        return buildLoginResponse(user);
    }

    /** Public registration – always creates a PATIENT, never a staff account. */
    @Transactional
    public LoginResponse register(RegisterRequest request) {
        String email = request.email().trim().toLowerCase();
        if (userRepository.existsByEmailIgnoreCase(email)) {
            throw new ConflictException("An account with this email already exists");
        }
        if (patientRepository.existsByEmailIgnoreCaseAndDeletedAtIsNull(email)) {
            // Do NOT silently attach the new login to an existing record – that would let anyone
            // who knows a patient's email take over their record.
            throw new ConflictException(
                    "A patient record with this email already exists. Please ask reception to set up your access.");
        }

        Role patientRole = roleRepository.findByName(RoleName.PATIENT)
                .orElseThrow(() -> new IllegalStateException("PATIENT role missing – check Flyway migrations"));

        UserAccount user = new UserAccount(email, passwordEncoder.encode(request.password()),
                request.firstName().trim() + " " + request.lastName().trim());
        user.addRole(patientRole);
        user = userRepository.save(user);

        Patient patient = new Patient();
        patient.setUser(user);
        patient.setFirstName(request.firstName().trim());
        patient.setLastName(request.lastName().trim());
        patient.setDateOfBirth(request.dateOfBirth());
        patient.setGender(request.gender());
        patient.setEmail(email);
        patient.setPhone(request.phone().trim());
        patientRepository.save(patient);

        auditService.record("REGISTER", "USER", user.getId(), "Patient self-registration");
        return buildLoginResponse(user);
    }

    @Transactional(readOnly = true)
    public CurrentUserResponse currentUser() {
        Long userId = currentUserService.requireCurrentUser().id();
        UserAccount user = userRepository.findById(userId)
                .orElseThrow(() -> new BadCredentialsException("Account no longer exists"));
        return toCurrentUserResponse(user);
    }

    private LoginResponse buildLoginResponse(UserAccount user) {
        JwtTokenService.IssuedToken token = jwtTokenService.issueToken(user);
        return new LoginResponse(token.value(), "Bearer", token.expiresAt(), toCurrentUserResponse(user));
    }

    private CurrentUserResponse toCurrentUserResponse(UserAccount user) {
        Long patientId = patientRepository.findByUserIdAndDeletedAtIsNull(user.getId())
                .map(Patient::getId).orElse(null);
        Long doctorId = doctorRepository.findByUserIdAndDeletedAtIsNull(user.getId())
                .map(Doctor::getId).orElse(null);
        return new CurrentUserResponse(user.getId(), user.getEmail(), user.getFullName(),
                UserMapper.roleNames(user), patientId, doctorId);
    }
}
