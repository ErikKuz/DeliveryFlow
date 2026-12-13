CREATE TABLE delivery_tickets (
    id UUID PRIMARY KEY,
    external_id UUID NOT NULL UNIQUE,
    delivery_id UUID NOT NULL REFERENCES deliveries (id),
    analyst_id UUID REFERENCES staff_accounts (id),
    status VARCHAR(6) NOT NULL DEFAULT 'OPEN' CHECK (status IN ('OPEN', 'CLOSED')),
    created_at TIMESTAMPTZ NOT NULL DEFAULT clock_timestamp(),
    CHECK (status = 'OPEN' OR analyst_id IS NOT NULL)
);

CREATE INDEX idx_ticket_queue ON delivery_tickets (analyst_id, status, created_at, id);

-- NULL employee_id обозначает переписку с покупателем.
-- В остальных случаях это отдельный диалог аналитика с указанным сотрудником.
CREATE TABLE ticket_messages (
    id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    ticket_id UUID NOT NULL REFERENCES delivery_tickets (id),
    employee_id UUID REFERENCES staff_accounts (id),
    author VARCHAR(8) NOT NULL CHECK (author IN ('BUYER', 'ANALYST', 'EMPLOYEE')),
    text VARCHAR(2000) NOT NULL CHECK (length(trim(text)) > 0),
    created_at TIMESTAMPTZ NOT NULL DEFAULT clock_timestamp(),
    CHECK (author <> 'BUYER' OR employee_id IS NULL),
    CHECK (author <> 'EMPLOYEE' OR employee_id IS NOT NULL)
);

CREATE INDEX idx_ticket_thread ON ticket_messages (ticket_id, employee_id, id);
CREATE INDEX idx_employee_dialogs ON ticket_messages (employee_id, ticket_id) WHERE employee_id IS NOT NULL;
