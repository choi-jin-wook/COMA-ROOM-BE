package com.coma.comaroom.study.service;

import com.coma.comaroom.BusinessException;
import com.coma.comaroom.event.dto.CreateAttendanceCheckRequestDto;
import com.coma.comaroom.event.entity.Event;
import com.coma.comaroom.event.entity.EventCategory;
import com.coma.comaroom.event.repository.EventRepository;
import com.coma.comaroom.event.service.AdminEventService;
import com.coma.comaroom.member.entity.Member;
import com.coma.comaroom.study.StudyError;
import com.coma.comaroom.study.dto.request.CreateStudyAttendanceRequest;
import com.coma.comaroom.study.dto.response.StudyAttendanceResponse;
import com.coma.comaroom.study.entity.*;
import com.coma.comaroom.study.repository.*;
import com.coma.comaroom.utils.SecurityUtils;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.data.redis.core.StringRedisTemplate;
import java.time.Instant;
import java.time.Duration;

/** 스터디장이 주차별 QR 출석 세션을 생성한다. */
@Service
@Transactional
@RequiredArgsConstructor
public class StudyAttendanceService {
    private final StudyAccessService access;
    private final StudyWeekRepository weeks;
    private final StudyAttendanceRepository attendances;
    private final EventRepository events;
    private final AdminEventService eventAttendance;
    private final SecurityUtils security;
    private final StringRedisTemplate redisTemplate;

    private static final String QR_WEEK_PREFIX = "study:attendance:qr:";

    /** 기존 이벤트 출석의 Redis QR 발급 로직을 재사용한다. */
    public StudyAttendanceResponse create(Long studyId, int number, CreateStudyAttendanceRequest request) {
        StudyAccessService.validateWeek(number);
        Study study = access.lockStudy(studyId);
        access.requireLeader(study, security.getCurrentMember().getMemberId());
        StudyWeek plan = weeks.findByStudyIdAndWeekNumber(studyId, number)
                .orElseThrow(() -> new BusinessException(StudyError.WEEK_NOT_FOUND));
        Event event = events.findById(request.eventId())
                .orElseThrow(() -> new BusinessException(StudyError.INVALID_INPUT));
        if (event.getEventCategory() != EventCategory.STUDY || event.getHost() == null
                || !event.getHost().getMemberId().equals(study.getStudyManager().getMemberId())) {
            throw new BusinessException(StudyError.INVALID_INPUT);
        }
        CreateAttendanceCheckRequestDto attendanceRequest = new CreateAttendanceCheckRequestDto(
                event.getEventId(), request.expirationTime());
        Instant expiresAt = Instant.now().plusSeconds(request.expirationTime() * 60L);
        String qrCodeId = eventAttendance.createAttendanceCheck(attendanceRequest).getQrCodeId();
        redisTemplate.opsForValue().set(QR_WEEK_PREFIX + qrCodeId, plan.getId().toString(),
                Duration.ofMinutes(request.expirationTime()));
        return new StudyAttendanceResponse(qrCodeId, expiresAt);
    }

    public void recordIfStudyQr(String qrCodeId, Member member) {
        String weekId = redisTemplate.opsForValue().get(QR_WEEK_PREFIX + qrCodeId);
        if (weekId == null) return;
        StudyWeek week = weeks.findById(Long.valueOf(weekId))
                .orElseThrow(() -> new BusinessException(StudyError.WEEK_NOT_FOUND));
        access.requireMember(week.getStudy(), member.getMemberId());
        if (attendances.existsByStudyWeekIdAndMemberMemberId(week.getId(), member.getMemberId())) {
            throw new BusinessException(StudyError.ATTENDANCE_CONFLICT);
        }
        attendances.save(StudyAttendance.builder().studyWeek(week).member(member).build());
    }
}
