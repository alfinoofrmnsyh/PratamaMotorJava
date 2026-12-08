package com.pratamamotor.desktop.config;

import com.pratamamotor.desktop.model.ApiModels.UserInfo;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Arrays;

public final class SessionState {

    private static String jwtToken;
    private static UserInfo currentUser;
    private static LocalDateTime shiftStart = LocalDateTime.now();
    private static BigDecimal openingCash = BigDecimal.ZERO;

    private SessionState() {
    }

    public static void startSession(String token, UserInfo user) {
        jwtToken = token;
        currentUser = user;
        shiftStart = LocalDateTime.now();
        openingCash = BigDecimal.ZERO;
    }

    public static void clear() {
        jwtToken = null;
        currentUser = null;
    }

    public static String getJwtToken() {
        return jwtToken;
    }

    public static UserInfo getCurrentUser() {
        return currentUser;
    }

    public static boolean isAuthenticated() {
        return jwtToken != null && !jwtToken.isBlank() && currentUser != null;
    }

    public static String getRole() {
        return currentUser != null ? currentUser.role() : "";
    }

    public static boolean hasRole(String... roles) {
        if (!isAuthenticated()) return false;
        return Arrays.stream(roles).anyMatch(r -> r.equalsIgnoreCase(currentUser.role()));
    }

    public static boolean isAdmin() {
        return hasRole("ADMIN");
    }

    public static boolean canAccessWorkshop() {
        return hasRole("ADMIN", "SERVICE_ADVISOR");
    }

    public static boolean canAccessPos() {
        return hasRole("ADMIN", "CASHIER");
    }

    public static LocalDateTime getShiftStart() {
        return shiftStart;
    }

    public static void setShiftStart(LocalDateTime shiftStart) {
        SessionState.shiftStart = shiftStart;
    }

    public static BigDecimal getOpeningCash() {
        return openingCash;
    }

    public static void setOpeningCash(BigDecimal openingCash) {
        SessionState.openingCash = openingCash;
    }
}
