CREATE TABLE driver_deliveries (
    delivery_id UUID PRIMARY KEY REFERENCES deliveries(id),
    driver_id UUID NOT NULL REFERENCES staff_accounts(id),
    stage VARCHAR(32) NOT NULL CHECK (stage IN ('DRIVER_ASSIGNED', 'PICKUP_REPORTED', 'IN_TRANSIT', 'ARRIVAL_REPORTED', 'RECEIVED_AT_DESTINATION')),
    pickup_confirmed_by UUID REFERENCES staff_accounts(id),
    pickup_confirmed_at TIMESTAMPTZ,
    arrival_confirmed_by UUID REFERENCES staff_accounts(id),
    arrival_confirmed_at TIMESTAMPTZ,
    CONSTRAINT chk_driver_pickup_confirmation CHECK ((pickup_confirmed_by IS NULL) = (pickup_confirmed_at IS NULL)),
    CONSTRAINT chk_driver_arrival_confirmation CHECK ((arrival_confirmed_by IS NULL) = (arrival_confirmed_at IS NULL))
);
CREATE INDEX idx_driver_deliveries_driver_stage ON driver_deliveries (driver_id, stage);
