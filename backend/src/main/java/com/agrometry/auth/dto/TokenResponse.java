package com.agrometry.auth.dto;

public record TokenResponse(String accessToken, String tokenType, long expiresInSeconds) {
}
