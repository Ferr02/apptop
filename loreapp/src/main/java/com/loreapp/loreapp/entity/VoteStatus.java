package com.loreapp.loreapp.entity;

/** State of a group vote (a nickname or an adoption). Stored as text in the database. */
public enum VoteStatus {
    OPEN,       // still collecting votes
    APPROVED,   // it went through
    REJECTED    // not enough votes in favour
}
