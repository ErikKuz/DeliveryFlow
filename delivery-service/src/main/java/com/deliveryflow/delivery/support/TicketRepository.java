package com.deliveryflow.delivery.support;

import java.util.Optional;
import java.util.UUID;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

import jakarta.persistence.LockModeType;

public interface TicketRepository extends JpaRepository<TicketEntity, UUID> {
    Optional<TicketEntity> findByExternalId(UUID externalId);

    @Modifying
    @Query(value = """
        INSERT INTO delivery_tickets (id, external_id, delivery_id)
        SELECT :id, :externalId, id FROM deliveries WHERE id = :deliveryId
        ON CONFLICT (external_id) DO NOTHING
        """, nativeQuery = true)
    int create(UUID id, UUID externalId, UUID deliveryId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select t from TicketEntity t where t.id = :id")
    Optional<TicketEntity> findForUpdate(UUID id);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select t from TicketEntity t where t.externalId = :externalId")
    Optional<TicketEntity> findForUpdateByExternalId(UUID externalId);

    interface Preview {
        TicketEntity getTicket();
        String getQuestion();
    }

    @Query("""
        select t as ticket, m.text as question
        from TicketEntity t join TicketMessageEntity m on m.ticketId = t.id
        where t.status = :status
          and t.analystId is not distinct from :analystId
          and m.id = (select min(firstMessage.id) from TicketMessageEntity firstMessage
                      where firstMessage.ticketId = t.id and firstMessage.employeeId is null)
        order by t.createdAt desc, t.id
        """)
    Page<Preview> queue(UUID analystId, TicketEntity.Status status, Pageable page);

    @Query("""
        select t as ticket, m.text as question
        from TicketEntity t join TicketMessageEntity m on m.ticketId = t.id
        where m.employeeId = :employeeId
          and m.id = (select min(firstMessage.id) from TicketMessageEntity firstMessage
                      where firstMessage.ticketId = t.id and firstMessage.employeeId = :employeeId)
        order by m.id desc
        """)
    Page<Preview> dialogs(UUID employeeId, Pageable page);
}
