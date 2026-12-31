package com.seckmet.legends.room.domain;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import org.junit.jupiter.api.Test;

class RoomTest {

    private static final RoundImage IMAGE = new RoundImage("https://exemple.fr/i.jpg", "Test", "https://exemple.fr");

    private static final List<Challenge> CHALLENGES = List.of(
            new Challenge(Challenge.Kind.GIVE, 2, "a"), new Challenge(Challenge.Kind.GIVE, 2, "b"),
            new Challenge(Challenge.Kind.GIVE, 2, "c"));

    private final Room room = new Room("ABCD", new Random(1), CHALLENGES, 0);
    private final String lea = room.join("Léa", 0).id();
    private final String tom = room.join("Tom", 0).id();
    private final String max = room.join("Max", 0).id();

    @Test
    void lesGorgeesAugmententAvecLesVictoiresJusquAuPlafond() {
        assertEquals(1, SipRule.sipsFor(Level.CHILL, 1, 1, 4));
        assertEquals(4, SipRule.sipsFor(Level.CHILL, 9, 1, 4));
        assertEquals(2, SipRule.sipsFor(Level.HARD, 1, 1, 4));
        assertEquals(6, SipRule.sipsFor(Level.HARD, 9, 1, 4));
    }

    @Test
    void lesGorgeesSuiventLeNombreDeJoueurs() {
        assertEquals(2, SipRule.sipsFor(Level.CHILL, 2, 1, 4));
        assertEquals(4, SipRule.sipsFor(Level.CHILL, 2, 1, 5));
        assertEquals(6, SipRule.sipsFor(Level.CHILL, 2, 1, 12));
    }

    @Test
    void uneEgaliteDiviseEtArronditAuSuperieur() {
        assertEquals(1, SipRule.sipsFor(Level.CHILL, 1, 2, 4));
        assertEquals(2, SipRule.sipsFor(Level.CHILL, 3, 2, 4));
        assertEquals(3, SipRule.sipsFor(Level.CHILL, 4, 3, 8));
    }

    @Test
    void onPeutToujoursToutDistribuerSousLePlafondParPersonne() {
        for (Level level : Level.values()) {
            for (int players = 2; players <= Room.MAX_PLAYERS; players++) {
                int sips = SipRule.sipsFor(level, 9, 1, players);
                assertTrue(SipRule.maxPerPlayer(level, sips, players - 1) * (players - 1) >= sips);
            }
        }
    }

    @Test
    void sansVoteOuSansReponseCEstUnBide() {
        writeAll();
        room.vote(lea, answerOf(tom), 0);
        room.vote(max, answerOf(tom), 0);
        room.vote(tom, answerOf(lea), 0);
        assertEquals(List.of(new Gift("Max", 1)), room.flops());

        room.openWheel(lea, 0);
        room.startRound(lea, IMAGE, 0);
        room.answer(tom, "b", 0);
        String zoe = room.join("Zoé", 0).id();
        room.skip(lea, 0);
        assertEquals(List.of("Léa", "Max"), room.flops().stream().map(Gift::playerName).toList());
        assertTrue(room.players().stream().anyMatch(p -> p.id().equals(zoe) && p.sipsTaken() == 0));
    }

    @Test
    void unDefiDureLeNombreDeManchesAnnonce() {
        winRound(tom);
        room.openWheel(lea, 0);
        String spinner = room.wheel().spinnerId();
        room.spin(spinner, 0);
        assertTrue(room.activeChallenges().isEmpty());
        room.giveChallenge(spinner, spinner.equals(tom) ? max : tom, 0);
        room.startRound(lea, IMAGE, 0);
        assertEquals(2, room.activeChallenges().getFirst().roundsLeft());
        for (int i = 0; i < 2; i++) {
            assertEquals(1, room.activeChallenges().size());
            room.skip(lea, 0);
            room.openWheel(lea, 0);
            room.startRound(lea, IMAGE, 0);
        }
        assertTrue(room.activeChallenges().isEmpty());
    }

    @Test
    void lesCartesSAdaptentAuNiveau() {
        Challenge card = new Challenge(Challenge.Kind.TAKE, 0, "Prends {2}.");
        assertEquals("Prends 2\u00a0gorgées.", card.at(Level.CHILL).text());
        assertEquals("Prends 4\u00a0gorgées.", card.at(Level.HARD).text());
        assertEquals("Prends 2\u00a0points de honte.", card.at(Level.SOBER).text());
    }

    @Test
    void ilFautTroisJoueurs() {
        room.leave(max, 0);
        assertThrows(GameException.class, () -> room.startRound(lea, IMAGE, 0));
    }

    @Test
    void seulLHoteLanceLaPartie() {
        assertThrows(GameException.class, () -> room.startRound(tom, IMAGE, 0));
    }

    @Test
    void unPseudoNePeutPasEtreEnDouble() {
        assertThrows(GameException.class, () -> room.join(" léa ", 0));
    }

    @Test
    void uneMancheCompleteDesigneLeGagnantQuiDistribue() {
        writeAll();
        assertEquals(Phase.VOTING, room.phase());
        room.vote(lea, answerOf(tom), 0);
        room.vote(max, answerOf(tom), 0);
        room.vote(tom, answerOf(lea), 0);

        assertEquals(Phase.RESULTS, room.phase());
        assertEquals(1, room.awards().size());
        assertEquals(tom, room.awards().getFirst().winnerId());
        assertThrows(GameException.class, () -> room.distribute(lea, Map.of(tom, 1), 0));
        assertThrows(GameException.class, () -> room.distribute(tom, Map.of(tom, 1), 0));
        assertThrows(GameException.class, () -> room.distribute(tom, Map.of(lea, 2), 0));
        room.distribute(tom, Map.of(lea, 1), 0);
        assertTrue(room.awards().getFirst().distributed());
        assertThrows(GameException.class, () -> room.distribute(tom, Map.of(lea, 1), 0));
    }

    @Test
    void laDeuxiemeVictoireRapporteDeuxGorgees() {
        winRound(tom);
        winRound(tom);
        assertEquals(2, room.awards().getFirst().sips());
    }

    @Test
    void troisGagnantsEnCasDEgaliteParfaite() {
        writeAll();
        room.vote(lea, answerOf(tom), 0);
        room.vote(tom, answerOf(max), 0);
        room.vote(max, answerOf(lea), 0);
        assertEquals(3, room.awards().size());
        assertTrue(room.awards().stream().allMatch(a -> a.sips() == 1));
    }

    @Test
    void onNeVotePasPourSoi() {
        writeAll();
        assertThrows(GameException.class, () -> room.vote(lea, answerOf(lea), 0));
    }

    @Test
    void sansChronoLaPartieAttendToutLeMondeOuLHote() {
        room.connect(lea, 0);
        room.startRound(lea, IMAGE, 0);
        room.answer(lea, "a", 0);
        room.answer(tom, "b", 0);
        assertFalse(room.tick(3_600_000));
        assertEquals(Phase.WRITING, room.phase());
        assertThrows(GameException.class, () -> room.skip(tom, 0));
        room.skip(lea, 0);
        assertEquals(Phase.VOTING, room.phase());
        assertFalse(room.tick(7_200_000));
        room.skip(lea, 0);
        assertEquals(Phase.RESULTS, room.phase());
        assertTrue(room.awards().isEmpty());
    }

    @Test
    void uneSeuleReponseGagneDOffice() {
        room.startRound(lea, IMAGE, 0);
        room.answer(tom, "b", 0);
        room.skip(lea, 0);
        assertEquals(Phase.RESULTS, room.phase());
        assertEquals(tom, room.awards().getFirst().winnerId());
    }

    @Test
    void unDepartNeBloquePasLaManche() {
        room.startRound(lea, IMAGE, 0);
        room.answer(tom, "b", 0);
        room.answer(max, "c", 0);
        room.leave(lea, 0);
        assertEquals(Phase.VOTING, room.phase());
        assertEquals(tom, room.hostId());
    }

    @Test
    void lHoteAbsentEstRemplace() {
        room.connect(tom, 0);
        assertTrue(room.tick(31_000));
        assertEquals(tom, room.hostId());
    }

    @Test
    void lImageNeChangePlusApresUneReponse() {
        room.startRound(lea, IMAGE, 0);
        room.changeImage(lea, IMAGE, 0);
        room.answer(tom, "b", 0);
        assertThrows(GameException.class, () -> room.changeImage(lea, IMAGE, 0));
    }

    @Test
    void laRouePasseParToutLeMondeSansRepeterDeCarte() {
        Set<String> spinners = new HashSet<>();
        Set<String> cards = new HashSet<>();
        for (int i = 0; i < 3; i++) {
            winRound(tom);
            room.openWheel(lea, 0);
            String spinner = room.wheel().spinnerId();
            room.spin(spinner, 0);
            spinners.add(spinner);
            cards.add(room.wheel().challenge().text());
        }
        assertEquals(3, spinners.size());
        assertEquals(3, cards.size());
    }

    @Test
    void seuleLaPersonneTireeLanceLaRoueEtDonneLeDefi() {
        winRound(tom);
        room.openWheel(lea, 0);
        String spinner = room.wheel().spinnerId();
        String other = spinner.equals(tom) ? max : tom;
        assertThrows(GameException.class, () -> room.spin(other, 0));
        assertThrows(GameException.class, () -> room.giveChallenge(spinner, other, 0));
        room.spin(spinner, 0);
        assertThrows(GameException.class, () -> room.spin(spinner, 0));
        assertThrows(GameException.class, () -> room.giveChallenge(spinner, spinner, 0));
        room.giveChallenge(spinner, other, 0);
        assertEquals(other.equals(tom) ? "Tom" : "Max", room.wheel().targetName());
    }

    @Test
    void siLaPersonneTireePartLaRoueChangeDeMains() {
        winRound(tom);
        room.openWheel(lea, 0);
        String spinner = room.wheel().spinnerId();
        room.leave(spinner, 0);
        assertFalse(room.wheel().spinnerId().equals(spinner));
    }

    private void writeAll() {
        if (room.phase() == Phase.RESULTS) {
            room.openWheel(lea, 0);
        }
        room.startRound(lea, IMAGE, 0);
        room.answer(lea, "a", 0);
        room.answer(tom, "b", 0);
        room.answer(max, "c", 0);
    }

    private void winRound(String winner) {
        writeAll();
        for (Player player : room.players()) {
            room.vote(player.id(), answerOf(player.id().equals(winner) ? lea : winner), 0);
        }
    }

    private String answerOf(String playerId) {
        return room.answerOf(playerId).orElseThrow().id();
    }
}
