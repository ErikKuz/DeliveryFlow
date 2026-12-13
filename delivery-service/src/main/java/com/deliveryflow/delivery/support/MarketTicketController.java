package com.deliveryflow.delivery.support;

import java.util.UUID;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import com.deliveryflow.delivery.support.TicketDtos.*;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/v1/market/tickets")
public class MarketTicketController {
    private final TicketService TS;

    @PostMapping
    public ResponseEntity<MarketTicket> create(@Valid @RequestBody CreateTicket request) {
        CreateResult result = TS.create(request);
        return ResponseEntity.status(result.created() ? HttpStatus.CREATED : HttpStatus.OK).body(result.ticket());
    }

    @GetMapping("/{externalId}")
    public MarketTicket details(@PathVariable UUID externalId) {
        return TS.marketTicket(externalId);
    }

    @PostMapping("/{externalId}/messages")
    public MarketTicket followUp(@PathVariable UUID externalId, @Valid @RequestBody SendMessage request) {
        return TS.followUp(externalId, request.text());
    }
}
