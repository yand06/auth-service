package com.laawe.purchasing.auth.dto.response;

public record RegisterUserResponse(String username, String employeeId, String tempPassword) {

    @Override
    public String toString() {
        return "RegisterUserResponse[username=" + username + ", employeeId=" + employeeId + ", tempPassword=***]";
    }
}
