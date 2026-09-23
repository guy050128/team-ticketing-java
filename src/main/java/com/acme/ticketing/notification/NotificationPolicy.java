package com.acme.ticketing.notification;

import java.util.Objects;

public final class NotificationPolicy {
    private NotificationPolicy() {}

    public static Long recipientId(Long actorId, Long candidateId) {
        return candidateId == null || Objects.equals(actorId, candidateId) ? null : candidateId;
    }
}
