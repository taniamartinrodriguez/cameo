package com.cameo.common.dto;

import com.cameo.common.model.VoteType;

public record VoteRequest(String playerId, Long movieId, VoteType voteType) { }
