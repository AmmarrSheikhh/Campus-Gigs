-- Disposable browse-performance data only. Do not use these gigs for escrow workflows.
SET NOCOUNT ON;

DECLARE @client_id INT;
SELECT TOP (1) @client_id = user_id
FROM USERS
WHERE role = 'CLIENT' AND account_status = 'ACTIVE'
ORDER BY user_id;

IF @client_id IS NULL
BEGIN
    THROW 50001, 'Create an active client before loading performance data.', 1;
END;

;WITH numbers AS (
    SELECT TOP (5000)
        ROW_NUMBER() OVER (ORDER BY (SELECT NULL)) AS n
    FROM sys.all_objects AS first_source
    CROSS JOIN sys.all_objects AS second_source
)
INSERT INTO GIGS (
    client_id, title, description, budget_tokens, deadline, status, created_at
)
SELECT
    @client_id,
    CONCAT(N'Performance fixture ', n),
    N'Disposable data for testing paginated open-gig browsing.',
    CAST(25 + (n % 975) AS DECIMAL(12,2)),
    DATEADD(day, 1 + (n % 365), SYSUTCDATETIME()),
    'OPEN',
    SYSUTCDATETIME()
FROM numbers;
GO
