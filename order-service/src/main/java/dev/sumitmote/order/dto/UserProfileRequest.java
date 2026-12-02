package dev.sumitmote.order.dto;

import jakarta.validation.constraints.Email;

public record UserProfileRequest(
        @Email(message = "Invalid email format")
        String email,
        String mobile,
        String address,
        String profilePicture) {
}
