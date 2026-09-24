package com.acme.ticketing.service;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ServiceNotificationRepository extends JpaRepository<ServiceNotification, Long> {
    List<ServiceNotification> findTop100ByUser_IdOrderByIdDesc(Long userId);
    Optional<ServiceNotification> findByIdAndUser_Id(Long id, Long userId);
    long countByUser_IdAndReadAtIsNull(Long userId);
}
