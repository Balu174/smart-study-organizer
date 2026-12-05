package com.smartstudy.auth.dto;

/** The CSRF header name and token; the token is also set in the XSRF-TOKEN cookie. */
public record CsrfResponse(String headerName, String token) {}
