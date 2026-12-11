package com.coma.comaroom.study.repository;

import com.coma.comaroom.study.entity.StudyAttendance;
import org.springframework.data.jpa.repository.JpaRepository;

public interface StudyAttendanceRepository extends JpaRepository<StudyAttendance, Long> {
    boolean existsByStudyWeekIdAndMemberMemberId(Long studyWeekId, Long memberId);
}
