package com.whatscooking.dto;

import jakarta.validation.constraints.NotBlank;

public record ActivationRequest(@NotBlank(message = "The activation token is missing") String token) {
}
