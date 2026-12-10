ALTER TABLE deliveries
    ADD COLUMN delivered_at TIMESTAMPTZ,
    DROP CONSTRAINT chk_deliveries_status,
    DROP CONSTRAINT chk_deliveries_acceptance;

ALTER TABLE deliveries
    ADD CONSTRAINT chk_deliveries_status CHECK (status IN (
        'WAITING_FOR_ACCEPTANCE', 'ACCEPTED_AT_ORIGIN_HUB', 'SORTING_AT_ORIGIN_HUB',
        'WAITING_FOR_TRANSPORT', 'IN_TRANSIT_TO_DESTINATION_HUB', 'ACCEPTED_AT_DESTINATION_HUB',
        'WAITING_FOR_COURIER', 'COURIER_ASSIGNED', 'OUT_FOR_DELIVERY', 'DELIVERED'
    )),
    ADD CONSTRAINT chk_deliveries_acceptance CHECK (
        (status = 'WAITING_FOR_ACCEPTANCE' AND accepted_at IS NULL AND accepted_by IS NULL)
        OR (status <> 'WAITING_FOR_ACCEPTANCE' AND accepted_at IS NOT NULL
            AND accepted_by IS NOT NULL AND accepted_by ~ '[^[:space:]]')
    ),
    ADD CONSTRAINT chk_courier_assignment CHECK (
        (status IN ('COURIER_ASSIGNED', 'OUT_FOR_DELIVERY', 'DELIVERED') AND courier_id IS NOT NULL)
        OR (status NOT IN ('COURIER_ASSIGNED', 'OUT_FOR_DELIVERY', 'DELIVERED') AND courier_id IS NULL)
    ),
    ADD CONSTRAINT chk_delivered_at CHECK (
        (status = 'DELIVERED' AND delivered_at IS NOT NULL)
        OR (status <> 'DELIVERED' AND delivered_at IS NULL)
    );
