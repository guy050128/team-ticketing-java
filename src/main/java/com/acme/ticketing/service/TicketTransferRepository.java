package com.acme.ticketing.service;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface TicketTransferRepository extends JpaRepository<TicketTransferRequest, Long> {
    List<TicketTransferRequest> findByStatusOrderByCreatedAtAsc(TransferStatus status);
    Optional<TicketTransferRequest> findByIdAndStatus(Long id, TransferStatus status);
    boolean existsByTicket_IdAndStatus(Long ticketId, TransferStatus status);
}
