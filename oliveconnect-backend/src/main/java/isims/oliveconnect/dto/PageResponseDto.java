package isims.oliveconnect.dto;

import java.util.List;

/** Page de résultats renvoyée par l'API (évite de sérialiser directement un Page de Spring Data). */
public record PageResponseDto<T>(
        List<T> content,
        int page,
        int size,
        long totalElements,
        int totalPages
) {}
