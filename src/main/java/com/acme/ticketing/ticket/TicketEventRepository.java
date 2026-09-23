package com.acme.ticketing.ticket;
import java.util.List; import org.springframework.data.jpa.repository.JpaRepository; import org.springframework.data.jpa.repository.Modifying; import org.springframework.data.jpa.repository.Query; import org.springframework.data.repository.query.Param;
public interface TicketEventRepository extends JpaRepository<TicketEvent,Long> {
 List<TicketEvent> findByTicket_IdOrderByIdAsc(Long ticketId);
 @Modifying @Query("delete from TicketEvent e where e.ticket.id = :ticketId") void deleteForTicket(@Param("ticketId") Long ticketId);
 @Modifying @Query("delete from TicketEvent e where e.ticket.id in (select t.id from Ticket t where t.project.id = :projectId)") void deleteForProject(@Param("projectId") Long projectId);
}
