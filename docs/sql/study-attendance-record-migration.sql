-- Apply only to databases that already have study_attendance_session.
-- The old table contains QR issuance metadata, not member attendance records.
CREATE TABLE study_attendance (
    id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
    study_week_id BIGINT NOT NULL,
    member_id BIGINT NOT NULL,
    created_at DATETIME(6),
    updated_at DATETIME(6),
    CONSTRAINT uk_study_attendance_week_member UNIQUE (study_week_id, member_id),
    CONSTRAINT fk_study_attendance_week FOREIGN KEY (study_week_id) REFERENCES study_week(id),
    CONSTRAINT fk_study_attendance_member FOREIGN KEY (member_id) REFERENCES member(member_id)
);

DROP TABLE study_attendance_session;
