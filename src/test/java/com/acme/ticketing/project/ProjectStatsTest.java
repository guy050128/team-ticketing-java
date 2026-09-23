package com.acme.ticketing.project;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.acme.ticketing.ticket.Priority;
import com.acme.ticketing.ticket.Status;
import java.util.List;
import org.junit.jupiter.api.Test;

class ProjectStatsTest {
    @Test
    void includesZeroBucketsAndTotalCount() {
        ProjectStats stats = ProjectStats.fromCounts(
                List.<Object[]>of(new Object[]{Status.OPEN, 2L}, new Object[]{Status.DONE, 1L}),
                List.<Object[]>of(new Object[]{Priority.HIGH, 3L}), 1L);

        assertEquals(3L, stats.total());
        assertEquals(2L, stats.byStatus().get(Status.OPEN));
        assertEquals(0L, stats.byStatus().get(Status.BLOCKED));
        assertEquals(0L, stats.byPriority().get(Priority.LOW));
        assertEquals(1L, stats.overdue());
    }
}
