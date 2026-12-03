package com.whatscooking.dto;

import java.util.Map;

/** Error messages keyed by the request field they belong to. */
public record ErrorResponse(Map<String, String> errors) {
}
