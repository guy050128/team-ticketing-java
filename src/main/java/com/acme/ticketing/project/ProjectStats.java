package com.acme.ticketing.project;

import com.acme.ticketing.ticket.Priority;
import com.acme.ticketing.ticket.Status;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

public record ProjectStats(long total, Map<Status, Long> byStatus,
                           Map<Priority, Long> byPriority, long overdue) {
    public static ProjectStats fromCounts(List<Object[]> statusCounts,
                                          List<Object[]> priorityCounts, long overdue) {
        Map<Status, Long> statuses = new EnumMap<>(Status.class);
        Map<Priority, Long> priorities = new EnumMap<>(Priority.class);
        for (Status status : Status.values()) statuses.put(status, 0L);
        for (Priority priority : Priority.values()) priorities.put(priority, 0L);
        for (Object[] row : statusCounts) statuses.put((Status) row[0], ((Number) row[1]).longValue());
        for (Object[] row : priorityCounts) priorities.put((Priority) row[0], ((Number) row[1]).longValue());
        long total = statuses.values().stream().mapToLong(Long::longValue).sum();
        return new ProjectStats(total, statuses, priorities, overdue);
    }
}
