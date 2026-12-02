package com.applyproof.unit.authService;

import com.applyproof.authservice.dto.request.EmailRequest;
import com.applyproof.authservice.dto.request.VerifyOtpRequest;
import com.applyproof.authservice.dto.response.AuthResult;
import com.applyproof.authservice.dto.response.TokenPair;
import com.applyproof.authservice.exception.EmailNotVerifiedException;
import com.applyproof.authservice.exception.InvalidTokenException;
import com.applyproof.authservice.exception.UserAlreadyExistsException;
import com.applyproof.authservice.exception.UserNotFoundException;
import com.applyproof.authservice.kafka.KafkaMailEventProducer;
import com.applyproof.authservice.modal.User;
import com.applyproof.authservice.repository.UserRepository;
import com.applyproof.authservice.service.UserServiceImpl;
import com.applyproof.authservice.service.redisService.RedisService;
import com.applyproof.authservice.service.tokenService.AuthTokenService;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.Duration;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class UserServiceImplTest {

    @Mock
    private UserRepository repository;

    @Mock
    private RedisService redisService;

    @Mock
    private KafkaMailEventProducer kafkaProducer;

    @Mock
    private AuthTokenService authTokenService;

    @InjectMocks
    private UserServiceImpl service;

    private final String email = "test@example.com";
    private final String normalizedEmail = "test@example.com";

    private final int otpLength = 6;
    private final int otpExpiration = 300;

    private final String emailSubject = "ApplyProof OTP";
    private final String emailBody = "Your verification code";

    private final UUID userId = UUID.randomUUID();

    @BeforeEach
    void setUp() {
        ReflectionTestUtils.setField(service, "otpLength", otpLength);
        ReflectionTestUtils.setField(service, "otpExpiration", otpExpiration);
        ReflectionTestUtils.setField(service, "emailSubject", emailSubject);
        ReflectionTestUtils.setField(service, "emailBody", emailBody);
    }

    private User createUser(boolean verified) {
        return User.builder()
                .id(userId)
                .email(normalizedEmail)
                .emailVerified(verified)
                .isLoggedIn(false)
                .build();
    }

    // ==================================================
    // 1. sendOtp() TESTS
    // ==================================================

    @Test
    void sendOtp_shouldGenerateAndPublishOtp() {

        EmailRequest request = new EmailRequest(email);

        ArgumentCaptor<String> otpCaptor =
                ArgumentCaptor.forClass(String.class);

        service.sendOtp(request);

        verify(redisService).set(
                eq("otp:" + normalizedEmail),
                otpCaptor.capture(),
                eq(Duration.ofSeconds(otpExpiration))
        );

        String generatedOtp = otpCaptor.getValue();

        assertNotNull(generatedOtp);
        assertEquals(otpLength, generatedOtp.length());
        assertTrue(generatedOtp.matches("\\d{6}"));

        verify(redisService).delete("otp:attempts:" + normalizedEmail);

        verify(kafkaProducer).publishMailEvent(any());
    }

    @Test
    void sendOtp_shouldNormalizeEmail() {

        EmailRequest request = new EmailRequest("  TEST@Example.COM  ");

        service.sendOtp(request);

        verify(redisService).set(
                eq("otp:test@example.com"),
                anyString(),
                eq(Duration.ofSeconds(otpExpiration))
        );

        verify(redisService).delete("otp:attempts:test@example.com");

        verify(kafkaProducer).publishMailEvent(any());
    }

    @Test
    void sendOtp_shouldThrowExceptionWhenOtpLengthIsInvalid() {

        ReflectionTestUtils.setField(service, "otpLength", 0);

        EmailRequest request = new EmailRequest(email);

        assertThrows(
                IllegalArgumentException.class,
                () -> service.sendOtp(request)
        );

        verifyNoInteractions(redisService);
        verifyNoInteractions(kafkaProducer);
    }

    // ==================================================
    // 2. verifyOtp() TESTS
    // ==================================================

    @Test
    void verifyOtp_shouldVerifyExistingUser() {

        User user = createUser(false);

        when(redisService.get("otp:attempts:" + normalizedEmail))
                .thenReturn(null);

        when(redisService.get("otp:" + normalizedEmail))
                .thenReturn("123456");

        when(repository.findByEmail(normalizedEmail))
                .thenReturn(Optional.of(user));

        when(repository.save(any(User.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        VerifyOtpRequest request =
                new VerifyOtpRequest(email, "123456");

        boolean result = service.verifyOtp(request);

        assertTrue(result);
        assertTrue(user.isEmailVerified());

        verify(redisService).delete("otp:" + normalizedEmail);
        verify(redisService).delete("otp:attempts:" + normalizedEmail);

        verify(repository).save(user);
    }

    @Test
    void verifyOtp_shouldCreateNewUserWhenAccountDoesNotExist() {

        when(redisService.get("otp:attempts:" + normalizedEmail))
                .thenReturn(null);

        when(redisService.get("otp:" + normalizedEmail))
                .thenReturn("123456");

        when(repository.findByEmail(normalizedEmail))
                .thenReturn(Optional.empty());

        when(repository.save(any(User.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        VerifyOtpRequest request =
                new VerifyOtpRequest(email, "123456");

        boolean result = service.verifyOtp(request);

        assertTrue(result);

        ArgumentCaptor<User> userCaptor =
                ArgumentCaptor.forClass(User.class);

        verify(repository).save(userCaptor.capture());

        User savedUser = userCaptor.getValue();

        assertEquals(normalizedEmail, savedUser.getEmail());
        assertTrue(savedUser.isEmailVerified());
        assertFalse(savedUser.isLoggedIn());
        assertNotNull(savedUser.getCreatedAt());
        assertNotNull(savedUser.getUpdatedAt());
    }

    @Test
    void verifyOtp_shouldReturnFalseForIncorrectOtp() {

        when(redisService.get("otp:attempts:" + normalizedEmail))
                .thenReturn(null);

        when(redisService.get("otp:" + normalizedEmail))
                .thenReturn("123456");

        VerifyOtpRequest request =
                new VerifyOtpRequest(email, "654321");

        boolean result = service.verifyOtp(request);

        assertFalse(result);

        verify(redisService).set(
                eq("otp:attempts:" + normalizedEmail),
                eq("1"),
                eq(Duration.ofSeconds(otpExpiration))
        );

        verify(repository, never()).save(any(User.class));

        verify(redisService, never()).delete("otp:" + normalizedEmail);
    }

    @Test
    void verifyOtp_shouldReturnFalseWhenOtpDoesNotExist() {

        when(redisService.get("otp:attempts:" + normalizedEmail))
                .thenReturn(null);

        when(redisService.get("otp:" + normalizedEmail))
                .thenReturn(null);

        VerifyOtpRequest request =
                new VerifyOtpRequest(email, "123456");

        boolean result = service.verifyOtp(request);

        assertFalse(result);

        verify(redisService).set(
                eq("otp:attempts:" + normalizedEmail),
                eq("1"),
                eq(Duration.ofSeconds(otpExpiration))
        );

        verify(repository, never()).save(any(User.class));
    }

    @Test
    void verifyOtp_shouldThrowExceptionAfterMaximumAttempts() {

        when(redisService.get("otp:attempts:" + normalizedEmail))
                .thenReturn("5");

        VerifyOtpRequest request =
                new VerifyOtpRequest(email, "123456");

        assertThrows(
                InvalidTokenException.class,
                () -> service.verifyOtp(request)
        );

        verify(redisService).delete("otp:" + normalizedEmail);

        verify(redisService, never()).get("otp:" + normalizedEmail);

        verify(repository, never()).save(any(User.class));
    }

    @Test
    void verifyOtp_shouldReturnFalseWhenSubmittedOtpIsNull() {

        when(redisService.get("otp:attempts:" + normalizedEmail))
                .thenReturn(null);

        when(redisService.get("otp:" + normalizedEmail))
                .thenReturn("123456");

        VerifyOtpRequest request =
                new VerifyOtpRequest(email, null);

        boolean result = service.verifyOtp(request);

        assertFalse(result);

        verify(redisService).set(
                eq("otp:attempts:" + normalizedEmail),
                eq("1"),
                eq(Duration.ofSeconds(otpExpiration))
        );

        verify(repository, never()).save(any(User.class));
    }

    // ==================================================
    // 3. login() TESTS
    // ==================================================

    @Test
    void login_shouldAuthenticateVerifiedUser() {

        User user = createUser(true);

        TokenPair tokens = mock(TokenPair.class);

        when(repository.findByEmail(normalizedEmail))
                .thenReturn(Optional.of(user));

        when(repository.save(any(User.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        when(authTokenService.issue(normalizedEmail, userId.toString()))
                .thenReturn(tokens);

        EmailRequest request = new EmailRequest(email);

        AuthResult result = service.login(request);

        assertNotNull(result);
        assertNotNull(result.user());
        assertNotNull(result.tokens());

        assertTrue(user.isLoggedIn());
        assertNotNull(user.getUpdatedAt());

        verify(repository).save(user);

        verify(authTokenService).issue(
                normalizedEmail,
                userId.toString()
        );
    }

    @Test
    void login_shouldThrowExceptionWhenUserDoesNotExist() {

        when(repository.findByEmail(normalizedEmail))
                .thenReturn(Optional.empty());

        EmailRequest request = new EmailRequest(email);

        assertThrows(
                UserNotFoundException.class,
                () -> service.login(request)
        );

        verify(repository, never()).save(any(User.class));
        verifyNoInteractions(authTokenService);
    }

    @Test
    void login_shouldThrowExceptionWhenEmailIsNotVerified() {

        User user = createUser(false);

        when(repository.findByEmail(normalizedEmail))
                .thenReturn(Optional.of(user));

        EmailRequest request = new EmailRequest(email);

        assertThrows(
                EmailNotVerifiedException.class,
                () -> service.login(request)
        );

        assertFalse(user.isLoggedIn());

        verify(repository, never()).save(any(User.class));
        verifyNoInteractions(authTokenService);
    }

    // ==================================================
    // 4. signup() TESTS
    // ==================================================

    @Test
    void signup_shouldCreateNewUser() {

        when(repository.existsByEmail(normalizedEmail))
                .thenReturn(false);

        User savedUser = createUser(false);

        when(repository.save(any(User.class)))
                .thenReturn(savedUser);

        EmailRequest request = new EmailRequest(email);

        var result = service.signup(request);

        assertNotNull(result);

        ArgumentCaptor<User> userCaptor =
                ArgumentCaptor.forClass(User.class);

        verify(repository).save(userCaptor.capture());

        User newUser = userCaptor.getValue();

        assertEquals(normalizedEmail, newUser.getEmail());
        assertFalse(newUser.isEmailVerified());
        assertFalse(newUser.isLoggedIn());
        assertNotNull(newUser.getCreatedAt());
        assertNotNull(newUser.getUpdatedAt());
    }

    @Test
    void signup_shouldThrowExceptionWhenUserAlreadyExists() {

        when(repository.existsByEmail(normalizedEmail))
                .thenReturn(true);

        EmailRequest request = new EmailRequest(email);

        assertThrows(
                UserAlreadyExistsException.class,
                () -> service.signup(request)
        );

        verify(repository, never()).save(any(User.class));
    }

    @Test
    void signup_shouldNormalizeEmailBeforeSaving() {

        when(repository.existsByEmail("test@example.com"))
                .thenReturn(false);

        User savedUser = createUser(false);

        when(repository.save(any(User.class)))
                .thenReturn(savedUser);

        EmailRequest request =
                new EmailRequest("  TEST@Example.COM  ");

        service.signup(request);

        verify(repository).existsByEmail("test@example.com");

        ArgumentCaptor<User> userCaptor =
                ArgumentCaptor.forClass(User.class);

        verify(repository).save(userCaptor.capture());

        assertEquals(
                "test@example.com",
                userCaptor.getValue().getEmail()
        );
    }

    // ==================================================
    // 5. isUserExists() TESTS
    // ==================================================

    @Test
    void isUserExists_shouldReturnTrueWhenUserExists() {

        when(repository.existsByEmail(normalizedEmail))
                .thenReturn(true);

        boolean result = service.isUserExists(email);

        assertTrue(result);

        verify(repository).existsByEmail(normalizedEmail);
    }

    @Test
    void isUserExists_shouldReturnFalseWhenUserDoesNotExist() {

        when(repository.existsByEmail(normalizedEmail))
                .thenReturn(false);

        boolean result = service.isUserExists(email);

        assertFalse(result);

        verify(repository).existsByEmail(normalizedEmail);
    }
}
