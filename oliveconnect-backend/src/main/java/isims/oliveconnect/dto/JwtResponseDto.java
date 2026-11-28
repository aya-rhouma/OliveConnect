package isims.oliveconnect.dto;



public record JwtResponseDto(
        String token,
        String tokenType,
        long expiresInMs,
        UserDto user
) {
}
