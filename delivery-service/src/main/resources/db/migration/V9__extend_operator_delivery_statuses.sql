-- Allow the operator's currently implemented post-acceptance statuses.
ALTER TABLE deliveries
    DROP CONSTRAINT chk_deliveries_status,
    DROP CONSTRAINT chk_deliveries_acceptance;

ALTER TABLE deliveries
    ADD CONSTRAINT chk_deliveries_status
        CHECK (status IN (
            'WAITING_FOR_ACCEPTANCE',
            'ACCEPTED_AT_ORIGIN_HUB',
            'SORTING_AT_ORIGIN_HUB',
            'WAITING_FOR_TRANSPORT',
            'WAITING_FOR_COURIER'
        )),
    ADD CONSTRAINT chk_deliveries_acceptance
        CHECK (
            (status = 'WAITING_FOR_ACCEPTANCE'
                AND accepted_at IS NULL AND accepted_by IS NULL)
            OR
            (status IN (
                'ACCEPTED_AT_ORIGIN_HUB',
                'SORTING_AT_ORIGIN_HUB',
                'WAITING_FOR_TRANSPORT',
                'WAITING_FOR_COURIER'
            ) AND accepted_at IS NOT NULL
              AND accepted_by IS NOT NULL
              AND accepted_by ~ '[^[:space:]]')
        );
