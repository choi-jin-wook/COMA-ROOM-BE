package com.coma.comaroom.study.entity;

import com.coma.comaroom.member.entity.Member;
import com.coma.comaroom.utils.BaseEntity;
import jakarta.persistence.*;
import lombok.*;

@Entity
@Table(name = "study_attendance", uniqueConstraints = @UniqueConstraint(
        name = "uk_study_attendance_week_member", columnNames = {"study_week_id", "member_id"}))
@Getter @Builder @NoArgsConstructor @AllArgsConstructor
public class StudyAttendance extends BaseEntity {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "study_week_id", nullable = false)
    private StudyWeek studyWeek;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "member_id", nullable = false)
    private Member member;
}
