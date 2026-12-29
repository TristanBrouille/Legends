package com.seckmet.legends.room.domain;

/**
 * @param challenge null tant que la roue n'a pas été lancée
 * @param targetName null tant qu'un défi à donner n'a pas trouvé sa cible
 */
public record WheelTurn(String spinnerId, String spinnerName, Challenge challenge, String targetName) {
}
