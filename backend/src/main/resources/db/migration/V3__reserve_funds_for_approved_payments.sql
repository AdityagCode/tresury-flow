-- From this version, approving a payment reserves its amount on the source account until the
-- bank settles it. Payments approved before this version hold no reservation, so add one for
-- every payment still waiting for the bank. On a fresh database this changes nothing.
UPDATE bank_accounts a
SET a.reserved_amount = a.reserved_amount + (
        SELECT COALESCE(SUM(p.amount), 0)
        FROM payment_requests p
        WHERE p.source_account_id = a.id
          AND p.status IN ('APPROVED', 'PROCESSING'));
