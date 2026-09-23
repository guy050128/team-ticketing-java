package com.acme.ticketing.notification;

import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface NotificationRepository extends JpaRepository<Notification, Long> {
    Page<Notification> findByRecipient_Id(Long recipientId, Pageable pageable);
    long countByRecipient_IdAndReadAtIsNull(Long recipientId);
    Optional<Notification> findByIdAndRecipient_Id(Long id, Long recipientId);
    @Modifying @Query("delete from Notification n where n.ticket.id = :ticketId") void deleteForTicket(@Param("ticketId") Long ticketId);
    @Modifying @Query("delete from Notification n where n.ticket.id in (select t.id from Ticket t where t.project.id = :projectId)") void deleteForProject(@Param("projectId") Long projectId);
}
