-- Учебное предложение для регистрации аналитика через существующую анкету.
INSERT INTO employment_conditions
    (id, role, hub_id, monthly_salary_rub, workwithgraphics, workday_starts_at,
     workday_ends_at, work_mode, conditions_version, active)
SELECT gen_random_uuid(), 'ANALYST', h.id, 70000, '5/2', '09:00', '18:00', 'ON_SITE', 1, TRUE
FROM hubs h
WHERE NOT EXISTS (
    SELECT 1 FROM employment_conditions c WHERE c.hub_id = h.id AND c.role = 'ANALYST'
);
