CREATE TABLE delivery_history (
    id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    delivery_id UUID NOT NULL REFERENCES deliveries(id),
    action VARCHAR(32) NOT NULL,
    employee_id UUID,
    new_status VARCHAR(32),
    occurred_at TIMESTAMPTZ NOT NULL
);

CREATE INDEX idx_delivery_history_timeline ON delivery_history (delivery_id, occurred_at, id);

-- Only timestamps recorded by the old workflow are known for existing deliveries.
INSERT INTO delivery_history (delivery_id, action, occurred_at, new_status)
SELECT id, 'CREATED', created_at, 'WAITING_FOR_ACCEPTANCE'
FROM deliveries;

-- Before JWT, accepted_by could be an arbitrary operator name.
INSERT INTO delivery_history (delivery_id, action, occurred_at, new_status, employee_id)
SELECT id, 'ACCEPTED', accepted_at, 'ACCEPTED_AT_ORIGIN_HUB',
       CASE WHEN accepted_by ~* '^[a-f0-9]{8}-[a-f0-9]{4}-[a-f0-9]{4}-[a-f0-9]{4}-[a-f0-9]{12}$'
            THEN accepted_by::uuid END
FROM deliveries WHERE accepted_at IS NOT NULL;

INSERT INTO delivery_history (delivery_id, action, occurred_at, new_status, employee_id)
SELECT delivery_id, 'PICKUP_CONFIRMED', pickup_confirmed_at, 'IN_TRANSIT_TO_DESTINATION_HUB', pickup_confirmed_by
FROM driver_deliveries WHERE pickup_confirmed_at IS NOT NULL;

INSERT INTO delivery_history (delivery_id, action, occurred_at, new_status, employee_id)
SELECT delivery_id, 'ARRIVAL_CONFIRMED', arrival_confirmed_at, 'WAITING_FOR_COURIER', arrival_confirmed_by
FROM driver_deliveries WHERE arrival_confirmed_at IS NOT NULL;

INSERT INTO delivery_history (delivery_id, action, occurred_at, new_status, employee_id)
SELECT id, 'DELIVERED', delivered_at, 'DELIVERED', courier_id
FROM deliveries WHERE delivered_at IS NOT NULL;

-- Only the winning INSERT creates an event if creation is retried concurrently.
CREATE FUNCTION record_delivery_creation() RETURNS trigger LANGUAGE plpgsql AS $$
BEGIN
    INSERT INTO delivery_history (delivery_id, action, occurred_at, new_status)
    VALUES (NEW.id, 'CREATED', NEW.created_at, 'WAITING_FOR_ACCEPTANCE');
    RETURN NEW;
END $$;

CREATE TRIGGER delivery_created AFTER INSERT ON deliveries
FOR EACH ROW EXECUTE FUNCTION record_delivery_creation();
