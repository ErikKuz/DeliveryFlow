package com.deliveryflow.delivery.support;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import org.springframework.data.domain.Page;

import com.deliveryflow.delivery.dbForEnter.StaffRole;
import com.deliveryflow.delivery.deliveries.DeliveryStatus;
import com.deliveryflow.delivery.support.TicketEntity.Status;
import com.deliveryflow.delivery.support.TicketMessageEntity.Author;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public class TicketDtos {
    public enum Queue { FREE, MINE, CLOSED }

    public record CreateTicket(@NotNull UUID externalId, @NotNull UUID deliveryId,
                               @NotBlank @Size(max = 2000) String text) {}

    public record SendMessage(@NotBlank @Size(max = 2000) String text) {}

    public record Ticket(UUID ticketId, UUID deliveryId, Status status, UUID analystId,
                         Instant createdAt, String question) {
        static Ticket from(TicketEntity ticket, String question) {
            return new Ticket(ticket.getId(), ticket.getDeliveryId(), ticket.getStatus(),
                ticket.getAnalystId(), ticket.getCreatedAt(), question);
        }
    }

    public record TicketPage(int page, int size, long totalItems, int totalPages, List<Ticket> items) {
        static TicketPage from(Page<TicketRepository.Preview> result) {
            return new TicketPage(result.getNumber(), result.getSize(), result.getTotalElements(),
                result.getTotalPages(), result.map(row -> Ticket.from(row.getTicket(), row.getQuestion())).getContent());
        }
    }

    public record Message(long id, Author author, String text, Instant createdAt) {
        static Message from(TicketMessageEntity message) {
            return new Message(message.getId(), message.getAuthor(), message.getText(), message.getCreatedAt());
        }
    }

    public record MarketTicket(UUID externalId, UUID deliveryId, Status status, List<Message> messages) {}

    public record CreateResult(boolean created, MarketTicket ticket) {}

    public record Dialog(UUID employeeId, StaffRole role, String login, List<Message> messages) {}

    public record TicketDetails(Ticket ticket, List<Message> messages, List<Dialog> dialogs) {}

    public record StaffDialog(Ticket ticket, Long orderId, DeliveryStatus deliveryStatus, List<Message> messages) {}
}
