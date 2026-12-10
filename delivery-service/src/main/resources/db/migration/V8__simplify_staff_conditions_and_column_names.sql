-- A selected offer is now referenced directly. Existing snapshots must agree
-- with the offer before they can be removed; otherwise the migration stops.
-- Hold both tables until the check and column changes are committed.
LOCK TABLE employment_conditions, staff_applications IN ACCESS EXCLUSIVE MODE;

DO $$
DECLARE
    inconsistent_application_id UUID;
BEGIN
    SELECT a.id INTO inconsistent_application_id
    FROM staff_applications a
    JOIN employment_conditions c ON c.id = a.condition_id
    WHERE a.conditions_version IS DISTINCT FROM c.conditions_version
       OR a.snapshot_salary_rub IS DISTINCT FROM c.monthly_salary_rub
       OR a.snapshot_schedule_pattern IS DISTINCT FROM c.schedule_pattern
       OR a.snapshot_workday_starts_at IS DISTINCT FROM c.workday_starts_at
       OR a.snapshot_workday_ends_at IS DISTINCT FROM c.workday_ends_at
       OR a.snapshot_work_mode IS DISTINCT FROM c.work_mode
       OR a.requested_role IS DISTINCT FROM c.role
       OR a.preferred_hub_id IS DISTINCT FROM c.hub_id
    LIMIT 1;

    IF inconsistent_application_id IS NOT NULL THEN
        RAISE EXCEPTION 'Cannot remove accepted condition snapshot: application % differs from its employment condition', inconsistent_application_id
            USING ERRCODE = '23514';
    END IF;
END;
$$;

ALTER TABLE employment_conditions
    RENAME COLUMN schedule_pattern TO workwithgraphics;

ALTER TABLE employment_conditions
    DROP COLUMN created_at;

ALTER TABLE staff_applications
    RENAME COLUMN condition_id TO employmentconditions_id;

ALTER TABLE staff_applications
    RENAME CONSTRAINT staff_applications_condition_id_fkey
    TO staff_applications_employmentconditions_id_fkey;

ALTER TABLE staff_applications
    DROP COLUMN conditions_version,
    DROP COLUMN snapshot_salary_rub,
    DROP COLUMN snapshot_schedule_pattern,
    DROP COLUMN snapshot_workday_starts_at,
    DROP COLUMN snapshot_workday_ends_at,
    DROP COLUMN snapshot_work_mode,
    DROP COLUMN conditions_accepted_at;

ALTER TABLE staff_accounts
    RENAME COLUMN source_application_id TO staffapplications_id;

ALTER TABLE staff_accounts
    RENAME CONSTRAINT staff_accounts_source_application_id_fkey
    TO staff_accounts_staffapplications_id_fkey;

ALTER TABLE staff_accounts
    RENAME CONSTRAINT staff_accounts_source_application_id_key
    TO staff_accounts_staffapplications_id_key;

ALTER TABLE notification_outbox
    RENAME COLUMN application_id TO staffapplications_id;

ALTER TABLE notification_outbox
    RENAME COLUMN recipient_email TO email;

-- V6's trigger function refers to the old column name in PL/pgSQL. PostgreSQL
-- does not rewrite a function body when a referenced column is renamed.
CREATE OR REPLACE FUNCTION check_new_staff_account_login() RETURNS trigger AS $$
BEGIN
    PERFORM pg_advisory_xact_lock(hashtextextended(NEW.login, 0));

    IF EXISTS (SELECT 1 FROM rejected_logins WHERE login = NEW.login)
       OR EXISTS (
           SELECT 1 FROM staff_applications
           WHERE login = NEW.login AND id IS DISTINCT FROM NEW.staffapplications_id
       ) THEN
        RAISE EXCEPTION 'Staff login already used: %', NEW.login
            USING ERRCODE = '23505', CONSTRAINT = 'uq_staff_login_across_tables';
    END IF;

    IF NEW.staffapplications_id IS NOT NULL
       AND NOT EXISTS (
           SELECT 1 FROM staff_applications
           WHERE id = NEW.staffapplications_id
             AND login = NEW.login
             AND status = 'APPROVED'
       ) THEN
        RAISE EXCEPTION 'Account source application is not approved for login: %', NEW.login
            USING ERRCODE = '23514', CONSTRAINT = 'chk_staff_account_approved_source';
    END IF;

    RETURN NEW;
END;
$$ LANGUAGE plpgsql;

-- A changed salary or schedule must be a new offer row. Only the active flag
-- may be updated, so applications keep the exact terms they accepted.
CREATE FUNCTION prevent_employment_condition_terms_update() RETURNS trigger AS $$
BEGIN
    IF (OLD.id, OLD.role, OLD.hub_id, OLD.monthly_salary_rub,
        OLD.workwithgraphics, OLD.workday_starts_at, OLD.workday_ends_at,
        OLD.work_mode, OLD.conditions_version)
       IS DISTINCT FROM
       (NEW.id, NEW.role, NEW.hub_id, NEW.monthly_salary_rub,
        NEW.workwithgraphics, NEW.workday_starts_at, NEW.workday_ends_at,
        NEW.work_mode, NEW.conditions_version) THEN
        RAISE EXCEPTION 'Employment condition terms cannot be changed; create a new offer instead'
            USING ERRCODE = '23514';
    END IF;

    RETURN NEW;
END;
$$ LANGUAGE plpgsql;

CREATE TRIGGER trg_employment_conditions_immutable_terms
    BEFORE UPDATE ON employment_conditions
    FOR EACH ROW EXECUTE FUNCTION prevent_employment_condition_terms_update();
