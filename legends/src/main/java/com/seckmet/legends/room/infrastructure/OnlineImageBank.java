package com.seckmet.legends.room.infrastructure;

import com.seckmet.legends.room.domain.ImageBank;
import com.seckmet.legends.room.domain.RoundImage;
import java.net.http.HttpClient;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Queue;
import java.util.Set;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.ThreadLocalRandom;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import tools.jackson.databind.json.JsonMapper;

/**
 * Modèles de mèmes vierges : les plus populaires d'Imgflip, sans clé.
 * Tous passent une fois avant de revenir. Si Imgflip ne répond pas : photos au hasard de Lorem Picsum.
 */
@Component
class OnlineImageBank implements ImageBank {

    private static final Logger log = LoggerFactory.getLogger(OnlineImageBank.class);

    /** Au-delà, le modèle attend trop de textes différents pour une seule légende. */
    private static final int MAX_BOXES = 3;

    /** Modèles à ne jamais proposer. À compléter avec le nom affiché sous l'image. */
    private static final Set<String> EXCLUDED = Set.of("George Bush 9/11");

    private final JsonMapper json;
    private final RestClient imgflip;
    private final Queue<RoundImage> pool = new ConcurrentLinkedQueue<>();
    private volatile List<RoundImage> templates = List.of();

    OnlineImageBank(JsonMapper json, @Value("${legends.imgflip.url:https://api.imgflip.com}") String baseUrl) {
        this.json = json;
        var requestFactory = new JdkClientHttpRequestFactory(
                HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(3)).build());
        requestFactory.setReadTimeout(Duration.ofSeconds(4));
        this.imgflip = RestClient.builder()
                .baseUrl(baseUrl)
                .defaultHeader("User-Agent", "Legends/1.0")
                .requestFactory(requestFactory)
                .build();
    }

    @Override
    public RoundImage next() {
        RoundImage image = pool.poll();
        if (image == null) {
            refill();
            image = pool.poll();
        }
        return image != null ? image : picsum();
    }

    private synchronized void refill() {
        if (!pool.isEmpty()) {
            return;
        }
        if (templates.isEmpty()) {
            templates = load();
        }
        List<RoundImage> shuffled = new ArrayList<>(templates);
        Collections.shuffle(shuffled);
        pool.addAll(shuffled);
    }

    private List<RoundImage> load() {
        try {
            // Lu en texte : on ne dépend pas du type de contenu annoncé par Imgflip.
            String body = imgflip.get().uri("/get_memes").retrieve().body(String.class);
            MemeResponse response = json.readValue(body, MemeResponse.class);
            if (!response.success() || response.data() == null) {
                log.warn("Réponse inattendue d'Imgflip");
                return List.of();
            }
            List<RoundImage> found = response.data().memes().stream()
                    .filter(m -> m.box_count() <= MAX_BOXES && !EXCLUDED.contains(m.name()))
                    .map(m -> new RoundImage(m.url(), m.name() + " / Imgflip", "https://imgflip.com/memetemplates"))
                    .toList();
            log.info("{} modèles de mèmes chargés", found.size());
            return found;
        } catch (RuntimeException e) {
            log.warn("Imgflip indisponible : {}", e.getMessage());
            return List.of();
        }
    }

    private static RoundImage picsum() {
        String seed = Long.toString(ThreadLocalRandom.current().nextLong(Long.MAX_VALUE), 36);
        return new RoundImage("https://picsum.photos/seed/" + seed + "/900/700", "Lorem Picsum", "https://picsum.photos");
    }

    private record MemeResponse(boolean success, MemeList data) {
    }

    private record MemeList(List<Meme> memes) {
    }

    /** Noms de champs identiques au JSON d'Imgflip. */
    private record Meme(String name, String url, int box_count) {
    }
}
