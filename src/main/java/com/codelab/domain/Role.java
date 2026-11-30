package com.codelab.domain;

/** What a person is allowed to do in CodeLab. */
public enum Role {
    /** Joins courses with a code and submits assignments. */
    STUDENT,
    /** Creates courses and assignments, sees grades and similarity reports for their own courses. */
    LECTURER,
    /** Creates lecturer accounts, resets passwords, and can see every course. */
    ADMIN
}
