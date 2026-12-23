package net.tfassbender.checklist.dto;

/** @param longLived asks for a long-lived token (used by the Android app), optional */
public record RegisterRequest(String username, String password, boolean longLived) {
}
