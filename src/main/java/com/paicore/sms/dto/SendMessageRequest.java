package com.paicore.sms.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

public record SendMessageRequest(
        @NotBlank(message = "sourceAddress is required")
        @Pattern(
                regexp = "^(?:[A-Za-z0-9]{1,11}|[0-9]{1,15})$",
                message = "sourceAddress must be 1-11 alphanumeric characters or up to 15 digits"
        )
        String sourceAddress,

        @NotBlank(message = "destinationAddress is required")
        @Pattern(
                regexp = "^[0-9]{8,15}$",
                message = "destinationAddress must be 8-15 digits, no '+' sign"
        )
        String destinationAddress,

        @NotBlank(message = "message is required")
        @Pattern(
                regexp = "^[\\x20-\\x7E]{1,160}$",
                message = "message must be 1-160 printable ASCII characters"
        )
        String message
) {
}
