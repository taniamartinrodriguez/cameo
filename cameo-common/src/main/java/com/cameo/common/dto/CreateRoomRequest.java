package com.cameo.common.dto;

import com.cameo.common.model.GameModeType;

public record CreateRoomRequest(GameModeType mode) { }
