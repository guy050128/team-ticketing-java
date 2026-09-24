package com.acme.ticketing.service;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ServiceReplyTemplateRepository extends JpaRepository<ServiceReplyTemplate, Long> {
    List<ServiceReplyTemplate> findByActiveTrueOrderByNameAsc();
    @Query("select t from ServiceReplyTemplate t where t.active = true and (t.category is null or t.category.id = :categoryId or :categoryId is null) order by t.name")
    List<ServiceReplyTemplate> findAvailable(@Param("categoryId") Long categoryId);
    Optional<ServiceReplyTemplate> findByIdAndActiveTrue(Long id);
}
