ALTER TABLE service_order_service_item
    ADD COLUMN authorization_status varchar(12) NOT NULL DEFAULT 'PROPOSED',
    ADD COLUMN decided_at timestamptz,
    ADD COLUMN decision_recorded_by bigint REFERENCES professional(id) ON DELETE RESTRICT,
    ADD COLUMN client_decision_reference varchar(255),
    ADD COLUMN executed_at timestamptz,
    ADD CONSTRAINT chk_service_item_authorization_status
        CHECK (authorization_status IN ('PROPOSED', 'AUTHORIZED', 'REJECTED'));

CREATE TABLE privacy_request (
    id bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    subject_type varchar(20) NOT NULL CHECK (subject_type IN ('CLIENT', 'VEHICLE', 'PROFESSIONAL')),
    subject_id bigint NOT NULL,
    request_type varchar(20) NOT NULL CHECK (request_type IN ('ACCESS', 'CORRECTION', 'ERASURE')),
    status varchar(20) NOT NULL DEFAULT 'PENDING' CHECK (status IN ('PENDING', 'APPROVED', 'DENIED', 'COMPLETED')),
    details varchar(1000) NOT NULL CHECK (btrim(details) <> ''),
    decision_reason varchar(1000),
    requested_at timestamptz NOT NULL DEFAULT now(),
    decided_at timestamptz,
    decided_by bigint REFERENCES professional(id) ON DELETE RESTRICT,
    CONSTRAINT chk_privacy_request_decision CHECK
        ((status = 'PENDING' AND decided_at IS NULL AND decided_by IS NULL AND decision_reason IS NULL)
        OR (status <> 'PENDING' AND decided_at IS NOT NULL AND decided_by IS NOT NULL AND decision_reason IS NOT NULL))
);
CREATE INDEX idx_privacy_request_subject ON privacy_request(subject_type, subject_id);
