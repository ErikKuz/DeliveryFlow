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
@RequestMapping("/api/v1/staff/dialogs")
public class StaffDialogController {
    private final TicketService TS;

    @GetMapping
    public TicketPage dialogs(@AuthenticationPrincipal Jwt jwt,
                              @RequestParam(defaultValue = "0") int page,
                              @RequestParam(defaultValue = "20") int size) {
        return TS.dialogs(UUID.fromString(jwt.getSubject()), page, size);
    }

    @GetMapping("/{ticketId}")
    public StaffDialog dialog(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID ticketId) {
        return TS.dialog(ticketId, UUID.fromString(jwt.getSubject()));
    }

    @PostMapping("/{ticketId}/messages")
    public StaffDialog answer(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID ticketId,
                              @Valid @RequestBody SendMessage request) {
        return TS.answer(ticketId, UUID.fromString(jwt.getSubject()), request.text());
    }
}
