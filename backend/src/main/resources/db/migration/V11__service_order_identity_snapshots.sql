ALTER TABLE service_order
    ADD COLUMN client_name_at_creation varchar(150),
    ADD COLUMN vehicle_plate_at_creation varchar(10),
    ADD COLUMN vehicle_model_at_creation varchar(100),
    ADD COLUMN proprietor_at_creation varchar(150),
    ADD COLUMN professional_name_at_creation varchar(150);

-- Historical orders cannot be reliably reconstructed from mutable current records.
-- Existing rows remain null and can be shown with a legacy-data indicator.
