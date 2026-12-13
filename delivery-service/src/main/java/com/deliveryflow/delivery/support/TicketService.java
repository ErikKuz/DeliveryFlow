package com.deliveryflow.delivery.support;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import com.deliveryflow.delivery.analytics.DeliveryHistoryService;
import com.deliveryflow.delivery.dbForEnter.StaffAccountRepository;
import com.deliveryflow.delivery.deliveries.DeliveriesRepository;
import com.deliveryflow.delivery.pagination.Pagination;
import com.deliveryflow.delivery.support.TicketDtos.*;
import com.deliveryflow.delivery.support.TicketEntity.Status;
import com.deliveryflow.delivery.support.TicketMessageEntity.Author;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class TicketService {
    private final TicketRepository TR;
    private final TicketMessageRepository TMR;
    private final DeliveriesRepository DR;
    private final DeliveryHistoryService DHS;
    private final StaffAccountRepository SACR;

    @Transactional
    public CreateResult create(CreateTicket request) {
        UUID id = UUID.randomUUID();
        // При одновременных запросах первое сообщение добавляет только создатель обращения.
        boolean created = TR.create(id, request.externalId(), request.deliveryId()) == 1;
        if (created) {
            TMR.save(new TicketMessageEntity(id, null, Author.BUYER, request.text()));
        }
        TicketEntity ticket = TR.findByExternalId(request.externalId())
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Доставка не найдена"));
        MarketTicket result = marketView(ticket);
        if (!result.deliveryId().equals(request.deliveryId()) || !result.messages().getFirst().text().equals(request.text())) {
            throw conflict("С этим идентификатором уже создано другое обращение");
        }
        return new CreateResult(created, result);
    }

    public MarketTicket marketTicket(UUID externalId) {
        return marketView(TR.findByExternalId(externalId).orElseThrow(this::notFound));
    }

    @Transactional
    public MarketTicket followUp(UUID externalId, String text) {
        TicketEntity ticket = TR.findForUpdateByExternalId(externalId).orElseThrow(this::notFound);
        requireOpen(ticket);
        TMR.save(new TicketMessageEntity(ticket.getId(), null, Author.BUYER, text));
        return marketView(ticket);
    }

    private MarketTicket marketView(TicketEntity ticket) {
        List<Message> messages = TMR.findByTicketIdAndEmployeeIdIsNullOrderById(ticket.getId())
            .stream().map(Message::from).toList();
        return new MarketTicket(ticket.getExternalId(), ticket.getDeliveryId(), ticket.getStatus(), messages);
    }

    public TicketPage queue(UUID analystId, Queue queue, int page, int size) {
        UUID owner = queue == Queue.FREE ? null : analystId;
        Status status = queue == Queue.CLOSED ? Status.CLOSED : Status.OPEN;
        return TicketPage.from(TR.queue(owner, status, Pagination.of(page, size)));
    }

    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public TicketDetails details(UUID id, UUID analystId) {
        TicketEntity ticket = TR.findById(id).orElseThrow(this::notFound);
        if (ticket.getAnalystId() != null && !analystId.equals(ticket.getAnalystId())) {
            throw notFound();
        }
        return analystView(ticket);
    }

    @Transactional
    public TicketDetails claim(UUID id, UUID analystId) {
        TicketEntity ticket = TR.findForUpdate(id).orElseThrow(this::notFound);
        requireOpen(ticket);
        if (ticket.getAnalystId() != null && !analystId.equals(ticket.getAnalystId())) {
            throw conflict("Обращение уже взял другой аналитик");
        }
        ticket.assign(analystId);
        return analystView(ticket);
    }

    @Transactional
    public TicketDetails reply(UUID id, UUID analystId, String text) {
        TicketEntity ticket = assignedTicket(id, analystId);
        TMR.save(new TicketMessageEntity(id, null, Author.ANALYST, text));
        return analystView(ticket);
    }

    @Transactional
    public TicketDetails askEmployee(UUID id, UUID analystId, UUID employeeId, String text) {
        TicketEntity ticket = assignedTicket(id, analystId);
        if (DHS.participants(ticket.getDeliveryId()).stream().noneMatch(p -> p.employeeId().equals(employeeId))) {
            throw conflict("Сотрудник недоступен или не участвовал в доставке");
        }
        TMR.save(new TicketMessageEntity(id, employeeId, Author.ANALYST, text));
        return analystView(ticket);
    }

    @Transactional
    public TicketDetails close(UUID id, UUID analystId) {
        TicketEntity ticket = assignedTicket(id, analystId);
        ticket.close();
        return analystView(ticket);
    }

    private TicketEntity assignedTicket(UUID id, UUID analystId) {
        TicketEntity ticket = TR.findForUpdate(id).orElseThrow(this::notFound);
        if (ticket.getAnalystId() == null) {
            throw conflict("Сначала возьмите обращение в работу");
        }
        if (!analystId.equals(ticket.getAnalystId())) throw notFound();
        requireOpen(ticket);
        return ticket;
    }

    private TicketDetails analystView(TicketEntity ticket) {
        List<Message> publicMessages = new ArrayList<>();
        Map<UUID, List<Message>> threads = new LinkedHashMap<>();
        for (TicketMessageEntity message : TMR.findByTicketIdOrderById(ticket.getId())) {
            if (message.getEmployeeId() == null) {
                publicMessages.add(Message.from(message));
            } else {
                threads.computeIfAbsent(message.getEmployeeId(), key -> new ArrayList<>()).add(Message.from(message));
            }
        }
        List<Dialog> dialogs = SACR.findAllById(threads.keySet()).stream()
            .map(account -> new Dialog(account.getId(), account.getAssignedRole(), account.getLogin(),
                threads.get(account.getId())))
            .sorted(Comparator.comparingLong(dialog -> dialog.messages().getFirst().id()))
            .toList();
        return new TicketDetails(Ticket.from(ticket, publicMessages.getFirst().text()), publicMessages, dialogs);
    }

    public TicketPage dialogs(UUID employeeId, int page, int size) {
        return TicketPage.from(TR.dialogs(employeeId, Pagination.of(page, size)));
    }

    public StaffDialog dialog(UUID id, UUID employeeId) {
        TicketEntity ticket = TR.findById(id).orElseThrow(this::notFound);
        return staffView(ticket, employeeId);
    }

    @Transactional
    public StaffDialog answer(UUID id, UUID employeeId, String text) {
        TicketEntity ticket = TR.findForUpdate(id).orElseThrow(this::notFound);
        if (!TMR.existsByTicketIdAndEmployeeId(id, employeeId)) throw notFound();
        requireOpen(ticket);
        TMR.save(new TicketMessageEntity(id, employeeId, Author.EMPLOYEE, text));
        return staffView(ticket, employeeId);
    }

    private StaffDialog staffView(TicketEntity ticket, UUID employeeId) {
        List<Message> messages = TMR.findByTicketIdAndEmployeeIdOrderById(ticket.getId(), employeeId)
            .stream().map(Message::from).toList();
        if (messages.isEmpty()) throw notFound();
        var delivery = DR.findById(ticket.getDeliveryId()).orElseThrow(this::notFound);
        return new StaffDialog(Ticket.from(ticket, messages.getFirst().text()), delivery.getOrderId(),
            delivery.getStatus(), messages);
    }

    private void requireOpen(TicketEntity ticket) {
        if (ticket.getStatus() == Status.CLOSED) throw conflict("Обращение уже закрыто");
    }

    private ResponseStatusException notFound() {
        return new ResponseStatusException(HttpStatus.NOT_FOUND, "Обращение не найдено");
    }

    private ResponseStatusException conflict(String message) {
        return new ResponseStatusException(HttpStatus.CONFLICT, message);
    }
}
