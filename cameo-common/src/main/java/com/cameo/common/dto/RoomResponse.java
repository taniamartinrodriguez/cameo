package com.cameo.common.dto;

import com.cameo.common.model.GameModeType;
import java.util.List;

/** Vista pública de una sala: solo nicknames. Los {@code playerId} son secretos de cada cliente. */
public record RoomResponse(String code, GameModeType mode, List<String> players) { }
