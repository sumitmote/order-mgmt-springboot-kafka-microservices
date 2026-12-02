package dev.sumitmote.notification.dto;

public record UserProfileDto(
        String customerName,
        String email,
        String mobile,
        String address,
        String profilePicture) {
}
