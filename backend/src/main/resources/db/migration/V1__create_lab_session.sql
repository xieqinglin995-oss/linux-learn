CREATE TABLE lab_session (
    id UUID PRIMARY KEY,
    lab_id VARCHAR(100) NOT NULL,
    container_id VARCHAR(100),
    status VARCHAR(32) NOT NULL,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL,
    expires_at TIMESTAMP WITH TIME ZONE NOT NULL,
    completed_at TIMESTAMP WITH TIME ZONE
);

CREATE INDEX idx_lab_session_status ON lab_session(status);

