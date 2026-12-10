-- Учебные примеры, не являются реальными предложениями о работе.
-- Действующие условия существующего хаба и роли не перезаписываются.
INSERT INTO employment_conditions
    (id, role, hub_id, monthly_salary_rub, workwithgraphics, workday_starts_at,
     workday_ends_at, work_mode, conditions_version, active)
SELECT gen_random_uuid(), offer.role, h.id, offer.salary, offer.schedule,
       offer.starts_at::time, offer.ends_at::time, offer.mode, 1, TRUE
FROM hubs h
CROSS JOIN (VALUES
    ('OPERATOR', 60000, '2/2', '08:00', '20:00', 'ON_SITE'),
    ('OPERATOR', 55000, '5/2', '09:00', '18:00', 'ON_SITE'),
    ('COURIER', 65000, '2/2', '08:00', '20:00', 'ON_SITE'),
    ('COURIER', 60000, '5/2', '09:00', '18:00', 'ON_SITE'),
    ('DRIVER', 80000, '2/2', '08:00', '20:00', 'ON_SITE'),
    ('DRIVER', 75000, '5/2', '09:00', '18:00', 'ON_SITE'),
    ('ADMIN', 70000, '5/2', '09:00', '18:00', 'REMOTE'),
    ('ADMIN', 70000, '5/2', '09:00', '18:00', 'HYBRID')
) AS offer(role, salary, schedule, starts_at, ends_at, mode)
WHERE NOT EXISTS (
    SELECT 1 FROM employment_conditions existing
    WHERE existing.role = offer.role AND existing.hub_id = h.id
);
