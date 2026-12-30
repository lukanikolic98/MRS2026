package com.whatscooking.dto;

import java.util.List;

import org.springframework.data.domain.Page;

/** One page of a list. The first page is 1. */
public record PageResponse<T>(List<T> items, int page, int totalPages, long totalItems) {

	public static <T> PageResponse<T> of(Page<T> page) {
		return new PageResponse<>(page.getContent(), page.getNumber() + 1, page.getTotalPages(),
				page.getTotalElements());
	}
}
