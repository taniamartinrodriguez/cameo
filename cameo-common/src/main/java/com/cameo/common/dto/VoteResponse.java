package com.cameo.common.dto;

import com.fasterxml.jackson.annotation.JsonInclude;

/** {@code movieId} solo se informa cuando {@code matchFound} es true. */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record VoteResponse(boolean matchFound, Long movieId) { }
