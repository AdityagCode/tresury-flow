-- Demo seed data. Every demo user's password is: Password@123 (BCrypt, strength 10)
-- For local development and demos only; see README for the login list.

SET @demo_password = '$2a$10$yw0LKhk7ArU0CX6oTIaOM.qt65LdVH9lGsm5.wqVYL.k0H0h7ktU2';

INSERT INTO users (full_name, email, password_hash, role, approval_limit) VALUES
    ('Asha Admin',      'admin@treasuryflow.test',     @demo_password, 'ADMIN',           NULL),
    ('Ravi Kumar',      'ravi@treasuryflow.test',      @demo_password, 'EMPLOYEE',        NULL),
    ('Neha Sharma',     'neha@treasuryflow.test',      @demo_password, 'EMPLOYEE',        NULL),
    ('Farah Khan',      'finance@treasuryflow.test',   @demo_password, 'FINANCE_MANAGER', NULL),
    ('Arjun Mehta',     'approver1@treasuryflow.test', @demo_password, 'APPROVER',        100000.00),
    ('Priya Iyer',      'approver2@treasuryflow.test', @demo_password, 'APPROVER',        500000.00);

INSERT INTO bank_accounts (account_name, bank_name, account_number, currency, balance, daily_limit) VALUES
    ('Operating Account', 'HDFC Bank',  '50100012345678', 'INR', 2500000.00, 1000000.00),
    ('Payroll Account',   'ICICI Bank', '000405012345',   'INR', 1200000.00,  500000.00),
    ('Reserve Account',   'SBI',        '30123456789',    'INR', 5000000.00, 2000000.00);

INSERT INTO vendors (name, account_number, ifsc_code, blocklisted) VALUES
    ('XYZ Software Pvt Ltd',     '912010012345678', 'UTIB0000123', FALSE),
    ('CloudNine Hosting',        '1234567890123',   'KKBK0000456', FALSE),
    ('OfficeMart Supplies',      '60234567891',     'SBIN0000789', FALSE),
    ('Swift Logistics',          '20345678912345',  'HDFC0000321', FALSE),
    ('Shady Traders (blocked)',  '99887766554433',  'ICIC0000999', TRUE);

INSERT INTO risk_rules (code, description, params, action, enabled) VALUES
    ('INSUFFICIENT_BALANCE', 'Source account must have enough available balance (balance minus reserved)', NULL, 'BLOCK', TRUE),
    ('DAILY_LIMIT',          'Today''s spend from the source account plus this amount must stay within its daily limit', NULL, 'BLOCK', TRUE),
    ('BLOCKLIST',            'Vendor must not be blocklisted', NULL, 'BLOCK', TRUE),
    ('DUPLICATE',            'Flags a payment with the same vendor and amount inside the time window', JSON_OBJECT('windowHours', 24), 'FLAG', TRUE);
