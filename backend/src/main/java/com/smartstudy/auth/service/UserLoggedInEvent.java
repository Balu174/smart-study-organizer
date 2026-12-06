package com.smartstudy.auth.service;

import java.util.UUID;

/** Published after a successful sign-in. {@code firstLogin} is true the very first time the account signs in. */
public record UserLoggedInEvent(UUID userId, boolean firstLogin) {}
