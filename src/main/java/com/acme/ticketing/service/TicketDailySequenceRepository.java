package com.acme.ticketing.service;

import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.http.HttpStatus;

@Repository
public class TicketDailySequenceRepository {
    @PersistenceContext private EntityManager entityManager;

    @Transactional
    public String nextNumber(LocalDate date) {
        entityManager.createNativeQuery("""
                INSERT INTO ticket_daily_sequences (sequence_date, current_value) VALUES (:date, 1)
                ON DUPLICATE KEY UPDATE current_value = current_value + 1
                """).setParameter("date", date).executeUpdate();
        Number current = (Number) entityManager.createNativeQuery(
                "SELECT current_value FROM ticket_daily_sequences WHERE sequence_date = :date FOR UPDATE")
                .setParameter("date", date).getSingleResult();
        if (current.longValue() > 999999) throw new ResponseStatusException(HttpStatus.CONFLICT, "daily_ticket_number_capacity_reached");
        return "GD" + date.format(DateTimeFormatter.BASIC_ISO_DATE)
                + String.format(Locale.ROOT, "%06d", current.longValue());
    }
}
