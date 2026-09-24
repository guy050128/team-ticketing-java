package com.acme.ticketing.service;

import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ServiceTicketRepository extends JpaRepository<ServiceTicket, Long> {
    Optional<ServiceTicket> findByTicketNumber(String ticketNumber);
    Page<ServiceTicket> findByCustomer_Id(Long customerId, Pageable pageable);
    Page<ServiceTicket> findByWorker_Id(Long workerId, Pageable pageable);
    Page<ServiceTicket> findAllByOrderByCreatedAtDesc(Pageable pageable);
    Optional<ServiceTicket> findByIdAndCustomer_Id(Long id, Long customerId);
    List<ServiceTicket> findTop20ByCustomer_IdOrderByCreatedAtDesc(Long customerId);
    long countByWorker_IdAndStatusIn(Long workerId, List<ServiceTicketStatus> statuses);
    long countByStatus(ServiceTicketStatus status);
    List<ServiceTicket> findTop50ByWorker_IdAndCategory_IdAndStatusInOrderByResolutionSubmittedAtDesc(
            Long workerId, Long categoryId, List<ServiceTicketStatus> statuses);
    List<ServiceTicket> findByWorker_IdAndStatusIn(Long workerId, List<ServiceTicketStatus> statuses);

    @Query(value = "select coalesce(avg(timestampdiff(minute, work_started_at, resolution_submitted_at)), 0) "
            + "from service_tickets where work_started_at is not null and resolution_submitted_at is not null",
            nativeQuery = true)
    Double averageWorkMinutes();

    @Query("select t from ServiceTicket t where (:customerId is null or t.customer.id = :customerId) "
            + "and (:workerId is null or t.worker.id = :workerId) "
            + "and (:status is null or t.status = :status) "
            + "and (:query is null or lower(t.ticketNumber) like lower(concat('%', :query, '%')) "
            + "or lower(t.title) like lower(concat('%', :query, '%'))) order by t.createdAt desc")
    Page<ServiceTicket> searchVisible(@Param("customerId") Long customerId, @Param("workerId") Long workerId,
                                      @Param("status") ServiceTicketStatus status, @Param("query") String query,
                                      Pageable pageable);
}
