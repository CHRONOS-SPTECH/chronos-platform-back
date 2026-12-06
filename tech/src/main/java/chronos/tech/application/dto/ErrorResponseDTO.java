package chronos.tech.application.dto;

import java.time.Instant;

public record ErrorResponseDTO(int status, String message, String path, Instant timestamp) {}
