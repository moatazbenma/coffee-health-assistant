package com.coffee.auth;

import com.coffee.auth.AuthDtos.LoginRequest;
import com.coffee.auth.AuthDtos.RegisterRequest;
import com.coffee.auth.AuthDtos.UserDto;
import com.coffee.common.ApiException;
import com.coffee.profile.ProfileService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.authentication.logout.SecurityContextLogoutHandler;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.security.web.csrf.CsrfTokenRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.util.Locale;

@Service
public class AuthService {

    private final UserRepository users;
    private final ProfileService profiles;
    private final PasswordEncoder passwordEncoder;
    private final AuthenticationManager authenticationManager;
    private final SecurityContextRepository securityContextRepository;
    private final CsrfTokenRepository csrfTokenRepository;
    private final Clock clock;

    public AuthService(UserRepository users, ProfileService profiles, PasswordEncoder passwordEncoder,
                       AuthenticationManager authenticationManager,
                       SecurityContextRepository securityContextRepository,
                       CsrfTokenRepository csrfTokenRepository, Clock clock) {
        this.users = users;
        this.profiles = profiles;
        this.passwordEncoder = passwordEncoder;
        this.authenticationManager = authenticationManager;
        this.securityContextRepository = securityContextRepository;
        this.csrfTokenRepository = csrfTokenRepository;
        this.clock = clock;
    }

    /** Creates a CUSTOMER (never another role) with a default profile. */
    @Transactional
    public User register(RegisterRequest request) {
        String email = normalize(request.email());
        if (users.existsByEmail(email)) {
            throw new ApiException(HttpStatus.CONFLICT, "EMAIL_TAKEN", "This email is already registered");
        }
        User user;
        try {
            user = users.saveAndFlush(new User(email, passwordEncoder.encode(request.password()),
                    request.name().trim(), Role.CUSTOMER, Instant.now(clock)));
        } catch (DataIntegrityViolationException e) {
            // Two registrations with the same email at the same moment: the unique index stops the second one.
            throw new ApiException(HttpStatus.CONFLICT, "EMAIL_TAKEN", "This email is already registered");
        }
        profiles.createDefault(user.getId());
        return user;
    }

    /** Checks the password with Spring Security and starts a new session. */
    public UserDto login(LoginRequest request, HttpServletRequest httpRequest, HttpServletResponse httpResponse) {
        Authentication auth;
        try {
            auth = authenticationManager.authenticate(
                    UsernamePasswordAuthenticationToken.unauthenticated(normalize(request.email()), request.password()));
        } catch (AuthenticationException e) {
            throw new ApiException(HttpStatus.UNAUTHORIZED, "BAD_CREDENTIALS", "Wrong email or password");
        }
        startSession(auth, httpRequest, httpResponse);
        AppUserDetails details = (AppUserDetails) auth.getPrincipal();
        return UserDto.from(users.findById(details.getId()).orElseThrow());
    }

    /** Logs in a user that was just registered (the password was checked by registration itself). */
    public void loginAfterRegister(User user, HttpServletRequest httpRequest, HttpServletResponse httpResponse) {
        AppUserDetails details = new AppUserDetails(user);
        Authentication auth = UsernamePasswordAuthenticationToken.authenticated(details, null, details.getAuthorities());
        startSession(auth, httpRequest, httpResponse);
    }

    public void logout(HttpServletRequest httpRequest, HttpServletResponse httpResponse) {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        new SecurityContextLogoutHandler().logout(httpRequest, httpResponse, auth);
        csrfTokenRepository.saveToken(null, httpRequest, httpResponse);
    }

    public UserDto me(long userId) {
        return users.findById(userId)
                .map(UserDto::from)
                .orElseThrow(() -> new ApiException(HttpStatus.UNAUTHORIZED, "UNAUTHORIZED", "Please log in first"));
    }

    private void startSession(Authentication auth, HttpServletRequest httpRequest, HttpServletResponse httpResponse) {
        // Session fixation protection: make sure a session exists, then give it a new id.
        httpRequest.getSession(true);
        httpRequest.changeSessionId();

        SecurityContext context = SecurityContextHolder.createEmptyContext();
        context.setAuthentication(auth);
        SecurityContextHolder.setContext(context);
        securityContextRepository.saveContext(context, httpRequest, httpResponse);

        // A new CSRF token is issued after login; the browser calls GET /api/auth/csrf again.
        csrfTokenRepository.saveToken(null, httpRequest, httpResponse);
    }

    private static String normalize(String email) {
        return email == null ? "" : email.trim().toLowerCase(Locale.ROOT);
    }
}
