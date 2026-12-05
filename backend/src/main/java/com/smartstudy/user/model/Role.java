package com.smartstudy.user.model;

/** What a signed-in person may do. ADMIN can verify shared data; it can never browse student content. */
public enum Role {
    STUDENT,
    ADMIN
}
