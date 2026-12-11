package com.coma.comaroom.study.dto.response;

import java.time.Instant;

/** 발급된 QR 식별자와 만료 시각을 반환한다. */
public record StudyAttendanceResponse(String qrCodeId, Instant expiresAt) {}
