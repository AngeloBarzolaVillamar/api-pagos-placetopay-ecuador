-- Add recurring and dispersion data columns to payment_session table
ALTER TABLE payment_session
    ADD COLUMN recurring_data JSONB,
    ADD COLUMN dispersion_data JSONB;
