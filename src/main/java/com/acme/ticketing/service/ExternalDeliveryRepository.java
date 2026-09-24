package com.acme.ticketing.service;

import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface ExternalDeliveryRepository extends JpaRepository<ExternalDelivery, Long> {
    List<ExternalDelivery> findTop100ByOrderByIdDesc();
}
