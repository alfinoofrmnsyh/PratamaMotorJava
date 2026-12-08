package com.pratamamotor.api.controller;

import com.pratamamotor.api.config.SecurityUtils;
import com.pratamamotor.api.model.ApiResponse;
import com.pratamamotor.api.model.AuthModels.LoginRequest;
import com.pratamamotor.api.model.AuthModels.LoginResponse;
import com.pratamamotor.api.model.AuthModels.UserInfo;
import com.pratamamotor.api.service.AuthService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/auth")
@Tag(name = "Autentikasi", description = "Login JWT dan profil pengguna aktif")
public class AuthController {

    private final AuthService authService;

    public AuthController(AuthService authService) {
        this.authService = authService;
    }

    @PostMapping("/login")
    @Operation(summary = "Login pengguna bengkel dan terbitkan token JWT")
    public ApiResponse<LoginResponse> login(@Valid @RequestBody LoginRequest request, HttpServletRequest httpReq) {
        LoginResponse res = authService.login(request, httpReq.getRemoteAddr());
        return ApiResponse.ok("Selamat datang, " + res.user().fullName() + ".", res);
    }

    @GetMapping("/me")
    @Operation(summary = "Informasi pengguna yang sedang login dari JWT")
    public ApiResponse<UserInfo> me() {
        var p = SecurityUtils.currentPrincipal();
        return ApiResponse.ok("Profil sesi aktif.",
                new UserInfo(p.userId(), p.username(), p.fullName(), p.role(), true));
    }
}
