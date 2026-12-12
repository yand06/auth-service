package com.laawe.purchasing.auth.util;

import com.laawe.purchasing.common.dto.LogRequest;

import java.time.LocalDateTime;
import java.util.Map;
import java.util.UUID;

import static com.laawe.purchasing.auth.constant.AppConstant.SERVICE_NAME;

public class LogRequestBuilderHelper {

    public static LogRequest buildAuthActivityLog(
            String action,
            String username,
            String ipAddress,
            String userAgent,
            String description
    ) {
        return LogRequest.builder()
                .auditLogIdf(UUID.randomUUID())
                .auditLogServiceName(SERVICE_NAME)
                .auditLogAction(action)
                .auditLogUsername(username)
                .auditLogIpAddress(ipAddress)
                .auditLogUserAgent(userAgent)
                .auditLogDescription(description)
                .auditLogChangedAt(LocalDateTime.now())
                .build();
    }

    /**
     * Helper method for modify data (Example: User change password or update profile)
     */
    public static LogRequest buildDataChangeLog(
            String action,
            String tableName,
            UUID recordId,
            Map<String, Object> oldData,
            Map<String, Object> newData,
            String username
    ) {
        return LogRequest.builder()
                .auditLogIdf(UUID.randomUUID())
                .auditLogServiceName(SERVICE_NAME)
                .auditLogAction(action)
                .auditLogTableName(tableName)
                .auditLogRecordIdf(recordId)
                .auditLogOldData(oldData)
                .auditLogNewData(newData)
                .auditLogUsername(username)
                .auditLogChangedAt(LocalDateTime.now())
                .build();
    }
}
