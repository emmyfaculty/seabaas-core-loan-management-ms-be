-- Create ShedLock table for distributed lock management
-- This table is used by ShedLock to ensure only one instance of a scheduled job runs at a time
-- in a multi-instance environment

CREATE TABLE IF NOT EXISTS shedlock (
    name VARCHAR(64) NOT NULL,
    lock_until TIMESTAMP NOT NULL,
    locked_at TIMESTAMP NOT NULL,
    locked_by VARCHAR(255) NOT NULL,
    PRIMARY KEY (name)
);

-- Create index for better query performance
CREATE INDEX IF NOT EXISTS idx_shedlock_lock_until ON shedlock (lock_until);

-- Add comment to the table
COMMENT ON TABLE shedlock IS 'ShedLock table for distributed scheduled job locking';
COMMENT ON COLUMN shedlock.name IS 'Unique name of the scheduled job/lock';
COMMENT ON COLUMN shedlock.lock_until IS 'Timestamp until which the lock is held';
COMMENT ON COLUMN shedlock.locked_at IS 'Timestamp when the lock was acquired';
COMMENT ON COLUMN shedlock.locked_by IS 'Identifier of the instance that acquired the lock';
