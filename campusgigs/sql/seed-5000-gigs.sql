-- Disposable browse-performance data only. Do not use these gigs for escrow workflows.
-- PostgreSQL: psql -d campusgigs -f sql/seed-5000-gigs.sql
DO $$
DECLARE
    v_client_id INT;
BEGIN
    SELECT user_id INTO v_client_id
    FROM USERS
    WHERE role = 'CLIENT' AND account_status = 'ACTIVE'
    ORDER BY user_id
    LIMIT 1;

    IF v_client_id IS NULL THEN
        RAISE EXCEPTION 'Create an active client before loading performance data.';
    END IF;

    INSERT INTO GIGS (client_id, title, description, budget_tokens, deadline, status, created_at)
    SELECT
        v_client_id,
        'Performance fixture ' || n,
        'Disposable data for testing paginated open-gig browsing.',
        CAST(25 + (n % 975) AS DECIMAL(12,2)),
        (NOW() AT TIME ZONE 'UTC') + make_interval(days => 1 + (n % 365)),
        'OPEN',
        NOW() AT TIME ZONE 'UTC'
    FROM generate_series(1, 5000) AS n;
END $$;
