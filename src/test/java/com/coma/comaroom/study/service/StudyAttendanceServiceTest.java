package com.coma.comaroom.study.service;

import com.coma.comaroom.event.dto.CreateAttendanceCheckResponseDto;
import com.coma.comaroom.event.entity.Event;
import com.coma.comaroom.event.entity.EventCategory;
import com.coma.comaroom.event.repository.EventRepository;
import com.coma.comaroom.event.service.AdminEventService;
import com.coma.comaroom.member.entity.Member;
import com.coma.comaroom.study.StudyError;
import com.coma.comaroom.study.dto.request.CreateStudyAttendanceRequest;
import com.coma.comaroom.study.entity.*;
import com.coma.comaroom.study.repository.*;
import com.coma.comaroom.utils.SecurityUtils;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;
import java.time.Duration;
import java.util.Optional;
import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

class StudyAttendanceServiceTest {
    private final StudyRepository studies = mock(StudyRepository.class);
    private final StudyMemberRepository members = mock(StudyMemberRepository.class);
    private final StudyWeekRepository weeks = mock(StudyWeekRepository.class);
    private final StudyAttendanceRepository attendances = mock(StudyAttendanceRepository.class);
    private final EventRepository events = mock(EventRepository.class);
    private final AdminEventService eventAttendance = mock(AdminEventService.class);
    private final SecurityUtils security = mock(SecurityUtils.class);
    private final StringRedisTemplate redis = mock(StringRedisTemplate.class);
    @SuppressWarnings("unchecked")
    private final ValueOperations<String, String> values = mock(ValueOperations.class);
    private final StudyAttendanceService service = new StudyAttendanceService(
            new StudyAccessService(studies, members), weeks, attendances, events, eventAttendance, security, redis);
    private final Member leader = Member.builder().memberId(1L).build();
    private final Study study = Study.builder().id(10L).studyManager(leader).build();
    private final StudyWeek week = StudyWeek.builder().id(20L).study(study).build();

    @BeforeEach
    void setup() {
        when(redis.opsForValue()).thenReturn(values);
    }

    @Test
    void issuesQrWithoutPersistingSession() {
        when(security.getCurrentMember()).thenReturn(leader);
        when(studies.findForUpdate(10L)).thenReturn(Optional.of(study));
        when(weeks.findByStudyIdAndWeekNumber(10L, 1)).thenReturn(Optional.of(week));
        when(events.findById(30L)).thenReturn(Optional.of(Event.builder().eventId(30L)
                .eventCategory(EventCategory.STUDY).host(leader).build()));
        when(eventAttendance.createAttendanceCheck(any())).thenReturn(new CreateAttendanceCheckResponseDto("qr-token"));

        var result = service.create(10L, 1, new CreateStudyAttendanceRequest(30L, 5));

        assertThat(result.qrCodeId()).isEqualTo("qr-token");
        assertThat(result.expiresAt()).isNotNull();
        verify(values).set("study:attendance:qr:qr-token", "20", Duration.ofMinutes(5));
        verifyNoInteractions(attendances);
    }

    @Test
    void recordsMemberOnceForStudyWeek() {
        Member member = Member.builder().memberId(2L).build();
        when(values.get("study:attendance:qr:qr-token")).thenReturn("20");
        when(weeks.findById(20L)).thenReturn(Optional.of(week));
        when(members.existsByStudyIdAndMemberMemberId(10L, 2L)).thenReturn(true);

        service.recordIfStudyQr("qr-token", member);

        verify(attendances).save(argThat(a -> a.getStudyWeek() == week && a.getMember() == member));
        when(attendances.existsByStudyWeekIdAndMemberMemberId(20L, 2L)).thenReturn(true);
        assertThatThrownBy(() -> service.recordIfStudyQr("qr-token", member))
                .hasMessage(StudyError.ATTENDANCE_CONFLICT.getMessage());
    }

    @Test
    void rejectsNonMember() {
        Member outsider = Member.builder().memberId(3L).build();
        when(values.get("study:attendance:qr:qr-token")).thenReturn("20");
        when(weeks.findById(20L)).thenReturn(Optional.of(week));

        assertThatThrownBy(() -> service.recordIfStudyQr("qr-token", outsider))
                .hasMessage(StudyError.ACCESS_DENIED.getMessage());
        verifyNoInteractions(attendances);
    }

    @Test
    void ignoresRegularEventQr() {
        service.recordIfStudyQr("event-qr", leader);
        verifyNoInteractions(weeks, attendances);
    }
}
