-- Approved applications retain the submitted profile and accepted conditions.
-- Accounts keep only credentials, assignments and activation state.
-- A bootstrap account without an application must be reviewed before its sole
-- copy of the profile can be removed.
DO $$
BEGIN
    IF EXISTS (
        SELECT 1 FROM staff_accounts WHERE source_application_id IS NULL
    ) THEN
        RAISE EXCEPTION 'Cannot remove account profile: an account without a source application exists';
    END IF;
END;
$$;

ALTER TABLE staff_accounts
    DROP CONSTRAINT chk_staff_accounts_driver_license,
    DROP COLUMN full_name,
    DROP COLUMN phone,
    DROP COLUMN email,
    DROP COLUMN residence_country_code,
    DROP COLUMN residence_city,
    DROP COLUMN residence_street,
    DROP COLUMN residence_building,
    DROP COLUMN residence_apartment,
    DROP COLUMN passport_series,
    DROP COLUMN passport_number,
    DROP COLUMN passport_issued_by,
    DROP COLUMN passport_issued_on,
    DROP COLUMN birth_date,
    DROP COLUMN has_no_criminal_record_certificate,
    DROP COLUMN requested_role,
    DROP COLUMN preferred_hub_id,
    DROP COLUMN has_driver_license,
    DROP COLUMN has_higher_education,
    DROP COLUMN condition_id,
    DROP COLUMN conditions_version,
    DROP COLUMN snapshot_salary_rub,
    DROP COLUMN snapshot_schedule_pattern,
    DROP COLUMN snapshot_workday_starts_at,
    DROP COLUMN snapshot_workday_ends_at,
    DROP COLUMN snapshot_work_mode,
    DROP COLUMN conditions_accepted_at,
    DROP COLUMN approved_at,
    DROP COLUMN created_at,
    DROP COLUMN updated_at;
