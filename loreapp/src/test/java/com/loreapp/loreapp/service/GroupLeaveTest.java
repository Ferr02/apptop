package com.loreapp.loreapp.service;

import com.loreapp.loreapp.entity.GroupMember;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Who becomes the administrator when the last one leaves: plain logic, no database. */
class GroupLeaveTest {

    private static GroupMember member(long id, String role, int dayOfJoining) {
        GroupMember m = new GroupMember();
        m.setId(id);
        m.setRole(role);
        m.setJoinedAt(LocalDateTime.of(2026, 1, dayOfJoining, 12, 0));
        return m;
    }

    @Test
    void aMemberLeavingChangesNothing() {
        GroupMember admin = member(1, "ADMIN", 1);
        GroupMember me = member(2, "MEMBER", 2);
        assertTrue(GroupService.successor(List.of(admin, me), me).isEmpty());
    }

    @Test
    void anAdministratorLeavingWithAnotherOneChangesNothing() {
        GroupMember a = member(1, "ADMIN", 1);
        GroupMember b = member(2, "ADMIN", 2);
        GroupMember c = member(3, "MEMBER", 3);
        assertTrue(GroupService.successor(List.of(a, b, c), a).isEmpty());
    }

    @Test
    void theOnlyAdministratorLeavingHandsItToWhoJoinedFirst() {
        GroupMember admin = member(1, "ADMIN", 1);
        GroupMember late = member(2, "MEMBER", 20);
        GroupMember early = member(3, "MEMBER", 5);
        assertEquals(3L, GroupService.successor(List.of(admin, late, early), admin).orElseThrow().getId());
    }

    @Test
    void whoIsAloneLeavesWithoutSuccessor() {
        GroupMember admin = member(1, "ADMIN", 1);
        assertTrue(GroupService.successor(List.of(admin), admin).isEmpty());
    }

    @Test
    void ifNoDateOfJoiningIsKnownTheLowestIdWins() {
        GroupMember admin = member(1, "ADMIN", 1);
        GroupMember a = member(5, "MEMBER", 1);
        GroupMember b = member(4, "MEMBER", 1);
        a.setJoinedAt(null);
        b.setJoinedAt(null);
        assertEquals(4L, GroupService.successor(List.of(admin, a, b), admin).orElseThrow().getId());
    }
}
