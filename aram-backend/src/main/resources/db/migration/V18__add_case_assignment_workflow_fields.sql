-- Swiggy/Rapido-style case dispatch workflow fields
ALTER TABLE complaints ADD COLUMN assignment_status VARCHAR(30) DEFAULT 'UNASSIGNED';
ALTER TABLE complaints ADD COLUMN assignment_expires_at TIMESTAMP NULL;
ALTER TABLE complaints ADD COLUMN accepted_at TIMESTAMP NULL;
ALTER TABLE complaints ADD COLUMN declined_at TIMESTAMP NULL;
ALTER TABLE complaints ADD COLUMN decline_reason TEXT NULL;
ALTER TABLE complaints ADD COLUMN last_declined_helper_id BIGINT NULL;

CREATE INDEX idx_complaints_assignment_status ON complaints(assignment_status);
CREATE INDEX idx_complaints_assignment_expires ON complaints(assignment_expires_at);
