CREATE TABLE staff_payout_methods (
    employee_id UUID PRIMARY KEY REFERENCES staff_accounts(id),
    provider VARCHAR(50) NOT NULL CHECK (btrim(provider) <> ''),
    provider_destination_id VARCHAR(255) NOT NULL CHECK (btrim(provider_destination_id) <> ''),
    card_last4 VARCHAR(4) NOT NULL CHECK (card_last4 ~ '^[0-9]{4}$'),
    CONSTRAINT uq_staff_payout_provider_destination UNIQUE (provider, provider_destination_id)
);

COMMENT ON COLUMN staff_payout_methods.provider_destination_id
    IS 'Opaque payout destination identifier returned by the payment provider';
