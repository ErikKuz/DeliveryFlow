ALTER TABLE employment_conditions
    DROP CONSTRAINT employment_conditions_role_check,
    ADD CONSTRAINT employment_conditions_role_check
        CHECK (role IN ('OPERATOR', 'COURIER', 'DRIVER', 'ADMIN', 'ANALYST'));

ALTER TABLE staff_applications
    DROP CONSTRAINT staff_applications_requested_role_check,
    ADD CONSTRAINT staff_applications_requested_role_check
        CHECK (requested_role IN ('OPERATOR', 'COURIER', 'DRIVER', 'ADMIN', 'ANALYST'));

ALTER TABLE staff_accounts
    DROP CONSTRAINT staff_accounts_assigned_role_check,
    ADD CONSTRAINT staff_accounts_assigned_role_check
        CHECK (assigned_role IN ('OPERATOR', 'COURIER', 'DRIVER', 'ADMIN', 'ANALYST'));
