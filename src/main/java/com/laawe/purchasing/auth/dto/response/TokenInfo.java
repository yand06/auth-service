package com.laawe.purchasing.auth.dto.response;

public record TokenInfo(String token, Long expiresTime) {
}
