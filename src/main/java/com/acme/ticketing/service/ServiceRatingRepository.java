package com.acme.ticketing.service;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface ServiceRatingRepository extends JpaRepository<ServiceRating, Long> {
    @Query("select coalesce(avg(r.attitude), 0) from ServiceRating r")
    Double averageAttitude();
    @Query("select coalesce(avg(r.speed), 0) from ServiceRating r")
    Double averageSpeed();
    @Query("select coalesce(avg(r.result), 0) from ServiceRating r")
    Double averageResult();
}
