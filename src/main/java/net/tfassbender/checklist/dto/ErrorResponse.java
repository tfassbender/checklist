package net.tfassbender.checklist.dto;

import net.tfassbender.checklist.error.ErrorCode;

public record ErrorResponse(String message, int status, ErrorCode code) {
}
