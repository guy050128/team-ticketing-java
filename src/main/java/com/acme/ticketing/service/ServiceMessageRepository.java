package com.acme.ticketing.service;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ServiceMessageRepository extends JpaRepository<ServiceMessage, Long> {
    List<ServiceMessage> findTop200ByTicket_IdOrderByIdAsc(Long ticketId);
}
