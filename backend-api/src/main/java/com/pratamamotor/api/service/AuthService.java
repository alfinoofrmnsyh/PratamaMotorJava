package com.pratamamotor.api.service;

import com.pratamamotor.api.config.BusinessException;
import com.pratamamotor.api.config.JwtTokenProvider;
import com.pratamamotor.api.model.AuthModels.*;
import com.pratamamotor.api.repository.UserRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;

@Service
public class AuthService {

    private final UserRepository userRepository;
    private final JwtTokenProvider jwtTokenProvider;

    public AuthService(UserRepository userRepository, JwtTokenProvider jwtTokenProvider) {
        this.userRepository = userRepository;
        this.jwtTokenProvider = jwtTokenProvider;
    }

    @Transactional
    public LoginResponse login(LoginRequest request, String clientHost) {
        String cleanUsername = request.username().trim();
        UserRecord user = userRepository.findByUsername(cleanUsername)
                .orElseThrow(() -> new BusinessException(HttpStatus.UNAUTHORIZED, "Username atau password salah."));

        if (!user.active()) {
            throw new BusinessException(HttpStatus.FORBIDDEN, "Akun pengguna tidak aktif. Hubungi Administrator.");
        }

        String computedHash = sha256Hex(request.password());
        if (!computedHash.equalsIgnoreCase(user.passwordHash())) {
            throw new BusinessException(HttpStatus.UNAUTHORIZED, "Username atau password salah.");
        }

        String token = jwtTokenProvider.generateToken(user.userId(), user.username(), user.fullName(), user.role());
        userRepository.insertAuditTrail(
                "ms_users",
                String.valueOf(user.userId()),
                "USER_LOGIN",
                "",
                "Login pengguna '" + user.username() + "' (" + user.role() + ")",
                user.userId(),
                clientHost != null ? clientHost : "API-CLIENT"
        );

        return new LoginResponse(
                token,
                "Bearer",
                jwtTokenProvider.getExpirationMs(),
                new UserInfo(user.userId(), user.username(), user.fullName(), user.role(), user.active())
        );
    }

    public static String sha256Hex(String rawPassword) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] digest = md.digest(rawPassword.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException("SHA-256 tidak tersedia", ex);
        }
    }
}
