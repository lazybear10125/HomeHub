package com.buildingcare.event;

/**
 * Published when user roles or apartment residencies/ownerships change so chat room memberships can sync.
 */
public record ChatMembershipSyncEvent(Long userId) {
}
