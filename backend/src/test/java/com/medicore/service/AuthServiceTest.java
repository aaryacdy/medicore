package com.medicore.service;

import static com.medicore.support.TestData.FIXED_CLOCK;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.medicore.dto.auth.LoginRequest;
import com.medicore.dto.auth.LoginResponse;
import com.medicore.dto.auth.RegisterRequest;
import com.medicore.entity.Gender;
import com.medicore.entity.Patient;
import com.medicore.entity.Role;
import com.medicore.entity.RoleName;
import com.medicore.entity.UserAccount;
import com.medicore.exception.ConflictException;
import com.medicore.repository.DoctorRepository;
import com.medicore.repository.PatientRepository;
import com.medicore.repository.RoleRepository;
import com.medicore.repository.UserAccountRepository;
import com.medicore.security.CurrentUserService;
import com.medicore.security.JwtTokenService;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.DisabledException;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

/** Uses a REAL BCrypt encoder (low strength for speed) so password checks are genuine. */
@ExtendWith(MockitoExtension.class)
class AuthServiceTest {

    @Mock private UserAccountRepository userRepository;
    @Mock private RoleRepository roleRepository;
    @Mock private PatientRepository patientRepository;
    @Mock private DoctorRepository doctorRepository;
    @Mock private JwtTokenService jwtTokenService;
    @Mock private CurrentUserService currentUserService;
    @Mock private AuditService auditService;

    private final PasswordEncoder passwordEncoder = new BCryptPasswordEncoder(4);
    private AuthService service;
    private UserAccount admin;

    @BeforeEach
    void setUp() {
        service = new AuthService(userRepository, roleRepository, patientRepository, doctorRepository,
                passwordEncoder, jwtTokenService, currentUserService, auditService, FIXED_CLOCK);
        admin = new UserAccount("admin@medicore.example", passwordEncoder.encode("MediCore@2026"), "Alex Morgan");
        admin.setId(1L);
        admin.addRole(new Role(RoleName.ADMIN));
    }

    @Test
    @DisplayName("login with correct credentials returns a bearer token and the user's roles")
    void loginSuccess() {
        when(userRepository.findByEmailIgnoreCase("admin@medicore.example")).thenReturn(Optional.of(admin));
        when(jwtTokenService.issueToken(admin))
                .thenReturn(new JwtTokenService.IssuedToken("signed.jwt.token", Instant.parse("2026-11-12T11:00:00Z")));
        when(patientRepository.findByUserIdAndDeletedAtIsNull(1L)).thenReturn(Optional.empty());
        when(doctorRepository.findByUserIdAndDeletedAtIsNull(1L)).thenReturn(Optional.empty());

        LoginResponse response = service.login(new LoginRequest("admin@medicore.example", "MediCore@2026"));

        assertThat(response.accessToken()).isEqualTo("signed.jwt.token");
        assertThat(response.tokenType()).isEqualTo("Bearer");
        assertThat(response.user().roles()).containsExactly(RoleName.ADMIN);
        assertThat(admin.getLastLoginAt()).isEqualTo(FIXED_CLOCK.instant());
    }

    @Test
    @DisplayName("wrong password → BadCredentialsException with a generic message")
    void loginWrongPassword() {
        when(userRepository.findByEmailIgnoreCase("admin@medicore.example")).thenReturn(Optional.of(admin));

        assertThatThrownBy(() -> service.login(new LoginRequest("admin@medicore.example", "wrong-password1")))
                .isInstanceOf(BadCredentialsException.class)
                .hasMessage(AuthService.INVALID_CREDENTIALS);
        verify(jwtTokenService, never()).issueToken(any());
    }

    @Test
    @DisplayName("unknown email → same generic message (no user enumeration)")
    void loginUnknownEmail() {
        when(userRepository.findByEmailIgnoreCase("nobody@example.com")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.login(new LoginRequest("nobody@example.com", "whatever123")))
                .isInstanceOf(BadCredentialsException.class)
                .hasMessage(AuthService.INVALID_CREDENTIALS);
    }

    @Test
    @DisplayName("deactivated account → DisabledException even with the right password")
    void loginDeactivatedAccount() {
        admin.setActive(false);
        when(userRepository.findByEmailIgnoreCase("admin@medicore.example")).thenReturn(Optional.of(admin));

        assertThatThrownBy(() -> service.login(new LoginRequest("admin@medicore.example", "MediCore@2026")))
                .isInstanceOf(DisabledException.class);
    }

    @Test
    @DisplayName("register creates a PATIENT account with a BCrypt hash and a linked patient record")
    void registerCreatesPatientAccount() {
        RegisterRequest request = new RegisterRequest("Hannah", "Wright", "Hannah.Wright@Example.com",
                "Secure123", LocalDate.of(2001, 5, 2), Gender.FEMALE, "07700 900009");
        when(userRepository.existsByEmailIgnoreCase("hannah.wright@example.com")).thenReturn(false);
        when(patientRepository.existsByEmailIgnoreCaseAndDeletedAtIsNull("hannah.wright@example.com"))
                .thenReturn(false);
        when(roleRepository.findByName(RoleName.PATIENT)).thenReturn(Optional.of(new Role(RoleName.PATIENT)));
        when(userRepository.save(any(UserAccount.class))).thenAnswer(invocation -> {
            UserAccount saved = invocation.getArgument(0);
            saved.setId(77L);
            return saved;
        });
        when(jwtTokenService.issueToken(any()))
                .thenReturn(new JwtTokenService.IssuedToken("token", Instant.parse("2026-11-12T11:00:00Z")));
        when(patientRepository.findByUserIdAndDeletedAtIsNull(anyLong())).thenReturn(Optional.empty());
        when(doctorRepository.findByUserIdAndDeletedAtIsNull(anyLong())).thenReturn(Optional.empty());

        service.register(request);

        ArgumentCaptor<UserAccount> userCaptor = ArgumentCaptor.forClass(UserAccount.class);
        verify(userRepository).save(userCaptor.capture());
        UserAccount savedUser = userCaptor.getValue();
        assertThat(savedUser.getEmail()).isEqualTo("hannah.wright@example.com");
        assertThat(savedUser.hasRole(RoleName.PATIENT)).isTrue();
        assertThat(savedUser.getPasswordHash()).isNotEqualTo("Secure123").startsWith("$2a$");
        assertThat(passwordEncoder.matches("Secure123", savedUser.getPasswordHash())).isTrue();

        ArgumentCaptor<Patient> patientCaptor = ArgumentCaptor.forClass(Patient.class);
        verify(patientRepository).save(patientCaptor.capture());
        assertThat(patientCaptor.getValue().getUser()).isSameAs(savedUser);
    }

    @Test
    @DisplayName("register with an email that already has a patient record → Conflict (no account takeover)")
    void registerRefusesExistingPatientEmail() {
        RegisterRequest request = new RegisterRequest("Olivia", "Bennett", "olivia.bennett@example.com",
                "Secure123", LocalDate.of(1990, 4, 12), Gender.FEMALE, "07700 900001");
        when(userRepository.existsByEmailIgnoreCase("olivia.bennett@example.com")).thenReturn(false);
        when(patientRepository.existsByEmailIgnoreCaseAndDeletedAtIsNull("olivia.bennett@example.com"))
                .thenReturn(true);

        assertThatThrownBy(() -> service.register(request))
                .isInstanceOf(ConflictException.class)
                .hasMessageContaining("reception");
        verify(userRepository, never()).save(any());
    }
}
