package com.acme.ticketing.service;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface TicketAssignmentRepository extends JpaRepository<TicketAssignment, Long> {
    List<TicketAssignment> findByTicket_IdOrderByIdAsc(Long ticketId);
}
