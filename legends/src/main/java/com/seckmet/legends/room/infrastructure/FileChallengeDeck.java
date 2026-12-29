package com.seckmet.legends.room.infrastructure;

import com.seckmet.legends.room.domain.Challenge;
import com.seckmet.legends.room.domain.ChallengeDeck;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.List;
import org.springframework.stereotype.Component;

/** Lit les cartes de {@code defis.txt}. Une ligne mal écrite empêche le démarrage, avec un message clair. */
@Component
class FileChallengeDeck implements ChallengeDeck {

    private final List<Challenge> challenges;

    FileChallengeDeck() {
        try (InputStream file = FileChallengeDeck.class.getResourceAsStream("/defis.txt")) {
            if (file == null) {
                throw new IllegalStateException("defis.txt est introuvable");
            }
            challenges = new String(file.readAllBytes(), StandardCharsets.UTF_8).lines()
                    .map(String::strip)
                    .filter(line -> !line.isEmpty() && !line.startsWith("#"))
                    .map(FileChallengeDeck::parse)
                    .toList();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        if (challenges.isEmpty()) {
            throw new IllegalStateException("defis.txt ne contient aucune carte");
        }
    }

    @Override
    public List<Challenge> all() {
        return challenges;
    }

    private static Challenge parse(String line) {
        String[] parts = line.split("\\|", 3);
        if (parts.length < 3 || parts[2].isBlank()) {
            throw new IllegalStateException("Ligne invalide dans defis.txt : " + line);
        }
        Challenge.Kind kind = switch (parts[0].strip()) {
            case "PRENDRE" -> Challenge.Kind.TAKE;
            case "DONNER" -> Challenge.Kind.GIVE;
            case "CHANCE" -> Challenge.Kind.LUCK;
            case "MALCHANCE" -> Challenge.Kind.BAD_LUCK;
            default -> throw new IllegalStateException("Type inconnu dans defis.txt : " + line);
        };
        // Espaces insécables : « : », « ? » et « ! » ne se retrouvent jamais seuls en début de ligne.
        String text = parts[2].strip().replaceAll(" ([:;?!»])", "\u00a0$1").replace("« ", "«\u00a0");
        return new Challenge(kind, parseRounds(parts[1].strip(), line), text);
    }

    private static int parseRounds(String value, String line) {
        if (value.equals("fin")) {
            return Challenge.WHOLE_GAME;
        }
        if (!value.matches("\\d{1,2}")) {
            throw new IllegalStateException("Durée invalide dans defis.txt : " + line);
        }
        return Integer.parseInt(value);
    }
}
