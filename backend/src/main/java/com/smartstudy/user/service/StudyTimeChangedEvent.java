package com.smartstudy.user.service;

import java.util.UUID;

/** Published when a student changes their study minutes or rest days (exam plans are then re-fitted). */
public record StudyTimeChangedEvent(UUID userId) {}
