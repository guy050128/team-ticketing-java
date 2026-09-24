package com.acme.ticketing.service;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ServiceTicketEventRepository extends JpaRepository<ServiceTicketEvent, Long> {
    List<ServiceTicketEvent> findByTicket_IdOrderByIdAsc(Long ticketId);
}
