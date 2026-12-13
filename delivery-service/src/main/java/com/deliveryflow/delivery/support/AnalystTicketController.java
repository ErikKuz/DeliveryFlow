package com.deliveryflow.delivery.support;

import java.util.UUID;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

import com.deliveryflow.delivery.support.TicketDtos.*;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/v1/analytics/tickets")
public class AnalystTicketController {
    private final TicketService TS;

    @GetMapping
    public TicketPage queue(@AuthenticationPrincipal Jwt jwt,
                            @RequestParam(defaultValue = "FREE") Queue queue,
                            @RequestParam(defaultValue = "0") int page,
                            @RequestParam(defaultValue = "20") int size) {
        return TS.queue(UUID.fromString(jwt.getSubject()), queue, page, size);
    }

    @GetMapping("/{ticketId}")
    public TicketDetails details(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID ticketId) {
        return TS.details(ticketId, UUID.fromString(jwt.getSubject()));
    }

    @PostMapping("/{ticketId}/claim")
    public TicketDetails claim(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID ticketId) {
        return TS.claim(ticketId, UUID.fromString(jwt.getSubject()));
    }

    @PostMapping("/{ticketId}/messages")
    public TicketDetails reply(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID ticketId,
                               @Valid @RequestBody SendMessage request) {
        return TS.reply(ticketId, UUID.fromString(jwt.getSubject()), request.text());
    }

    @PostMapping("/{ticketId}/dialogs/{employeeId}/messages")
    public TicketDetails askEmployee(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID ticketId,
                                     @PathVariable UUID employeeId, @Valid @RequestBody SendMessage request) {
        return TS.askEmployee(ticketId, UUID.fromString(jwt.getSubject()), employeeId, request.text());
    }

    @PostMapping("/{ticketId}/close")
    public TicketDetails close(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID ticketId) {
        return TS.close(ticketId, UUID.fromString(jwt.getSubject()));
    }
}
