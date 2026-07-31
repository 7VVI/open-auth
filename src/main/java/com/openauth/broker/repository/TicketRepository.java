package com.openauth.broker.repository;

import com.openauth.broker.entity.Ticket;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.Optional;

@Repository
public interface TicketRepository extends JpaRepository<Ticket, Long> {

    Optional<Ticket> findByTicket(String ticket);

    @Modifying
    @Transactional
    @Query("UPDATE Ticket t SET t.status = 'EXPIRED' WHERE t.status = 'ACTIVE' AND t.expireAt < :now")
    int expireOldTickets(LocalDateTime now);
}
