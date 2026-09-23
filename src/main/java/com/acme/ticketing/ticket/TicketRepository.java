package com.acme.ticketing.ticket;

import java.time.Instant;
import java.util.List;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface TicketRepository extends JpaRepository<Ticket, Long> {
    Page<Ticket> findByProject_Id(Long projectId, Pageable pageable);
    Page<Ticket> findByProject_IdAndStatus(Long projectId, Status status, Pageable pageable);

    @Modifying
    @Query("delete from Ticket t where t.project.id = :projectId")
    void deleteForProject(@Param("projectId") Long projectId);

    @Query("select t.status, count(t) from Ticket t where t.project.id = :projectId group by t.status")
    List<Object[]> countByStatus(@Param("projectId") Long projectId);

    @Query("select t.priority, count(t) from Ticket t where t.project.id = :projectId group by t.priority")
    List<Object[]> countByPriority(@Param("projectId") Long projectId);

    @Query("select count(t) from Ticket t where t.project.id = :projectId and t.dueAt < :now "
            + "and t.status not in :terminalStatuses")
    long countOverdue(@Param("projectId") Long projectId, @Param("now") Instant now,
                      @Param("terminalStatuses") List<Status> terminalStatuses);
}
