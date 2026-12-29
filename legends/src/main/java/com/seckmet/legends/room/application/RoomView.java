package com.seckmet.legends.room.application;

import com.seckmet.legends.room.domain.ActiveChallenge;
import com.seckmet.legends.room.domain.Award;
import com.seckmet.legends.room.domain.GameSettings;
import com.seckmet.legends.room.domain.Gift;
import com.seckmet.legends.room.domain.Phase;
import com.seckmet.legends.room.domain.Player;
import com.seckmet.legends.room.domain.Room;
import com.seckmet.legends.room.domain.RoundImage;
import com.seckmet.legends.room.domain.WheelTurn;
import java.util.List;

/** Le salon vu par un joueur : les auteurs et les votes restent cachés jusqu'aux résultats. */
public record RoomView(
        long version,
        String code,
        Phase phase,
        int round,
        Long remainingMs,
        GameSettings settings,
        String myId,
        String hostId,
        List<PlayerView> players,
        RoundImage image,
        String myAnswer,
        String myVote,
        List<AnswerView> answers,
        List<Award> awards,
        List<Gift> flops,
        WheelTurn wheel,
        List<ActiveChallenge> activeChallenges) {

    public record PlayerView(String id, String name, boolean connected, boolean done, int wins, int sipsGiven,
            int sipsTaken) {
    }

    /** {@code authorName} et {@code votes} valent null pendant le vote. */
    public record AnswerView(String id, String text, boolean mine, String authorName, Integer votes, boolean winner) {
    }

    static RoomView of(Room room, Player viewer, long now) {
        boolean revealed = room.phase() == Phase.RESULTS || room.phase() == Phase.WHEEL
                || room.phase() == Phase.FINISHED;
        List<Award> awards = room.awards();
        return new RoomView(
                room.version(),
                room.code(),
                room.phase(),
                room.round(),
                room.remainingMs(now).orElse(null),
                room.settings(),
                viewer.id(),
                room.hostId(),
                room.players().stream()
                        .map(p -> new PlayerView(p.id(), p.name(), p.connected(), room.isDone(p.id()), p.wins(),
                                p.sipsGiven(), p.sipsTaken()))
                        .toList(),
                room.image(),
                room.answerOf(viewer.id()).map(a -> a.text()).orElse(null),
                room.voteOf(viewer.id()).orElse(null),
                room.ballot().stream()
                        .map(a -> new AnswerView(a.id(), a.text(), a.authorId().equals(viewer.id()),
                                revealed ? a.authorName() : null,
                                revealed ? room.votesFor(a.id()) : null,
                                revealed && awards.stream().anyMatch(w -> w.winnerId().equals(a.authorId()))))
                        .toList(),
                awards,
                room.flops(),
                room.wheel(),
                room.activeChallenges());
    }
}
