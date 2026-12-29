package com.seckmet.legends.room.exposition;

import com.seckmet.legends.room.application.PlayerSession;
import com.seckmet.legends.room.application.RoomService;
import com.seckmet.legends.room.application.RoomView;
import com.seckmet.legends.room.domain.GameException;
import com.seckmet.legends.room.domain.GameSettings;
import com.seckmet.legends.room.domain.Level;
import com.seckmet.legends.room.infrastructure.SseRoomNotifier;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

@RestController
@RequestMapping("/api/rooms")
public class RoomController {

    private static final String TOKEN = "X-Player-Token";
    private static final String STAGE = "X-Stage";

    private final RoomService service;
    private final SseRoomNotifier sse;

    public RoomController(RoomService service, SseRoomNotifier sse) {
        this.service = service;
        this.sse = sse;
    }

    public record NameRequest(@NotNull String name) {
    }

    public record SettingsRequest(@NotNull Level level, int rounds, int writingSeconds, int votingSeconds) {
    }

    public record AnswerRequest(@NotNull String text) {
    }

    public record VoteRequest(@NotNull String answerId) {
    }

    public record DistributionRequest(@NotNull Map<String, Integer> sips) {
    }

    public record TargetRequest(@NotNull String playerId) {
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    PlayerSession create(@Valid @RequestBody NameRequest request) {
        return service.create(request.name());
    }

    @PostMapping("/{code}/players")
    @ResponseStatus(HttpStatus.CREATED)
    PlayerSession join(@PathVariable String code, @Valid @RequestBody NameRequest request) {
        return service.join(code, request.name());
    }

    @GetMapping("/{code}")
    RoomView view(@PathVariable String code, @RequestHeader(TOKEN) String token) {
        return service.view(code, token);
    }

    /** Flux temps réel. EventSource n'accepte pas d'en-tête : le jeton passe donc dans l'URL. */
    @GetMapping(path = "/{code}/events", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    SseEmitter events(@PathVariable String code, @RequestParam String token, HttpServletResponse response) {
        service.view(code, token);
        response.setHeader("Cache-Control", "no-store");
        response.setHeader("X-Accel-Buffering", "no");
        SseEmitter emitter = sse.open(token, () -> service.disconnected(code, token));
        service.connected(code, token);
        return emitter;
    }

    @DeleteMapping("/{code}/me")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void leave(@PathVariable String code, @RequestHeader(TOKEN) String token) {
        service.leave(code, token);
    }

    @DeleteMapping("/{code}/players/{playerId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void kick(@PathVariable String code, @PathVariable String playerId, @RequestHeader(TOKEN) String token) {
        service.kick(code, token, playerId);
    }

    @PutMapping("/{code}/settings")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void settings(@PathVariable String code, @RequestHeader(TOKEN) String token, 
            @Valid @RequestBody SettingsRequest r) {
        service.changeSettings(code, token,
                new GameSettings(r.level(), r.rounds(), r.writingSeconds(), r.votingSeconds()));
    }

    @PostMapping("/{code}/next")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void next(@PathVariable String code, @RequestHeader(TOKEN) String token,
            @RequestHeader(name = STAGE, required = false) String stage) {
        service.next(code, token, known(stage));
    }

    @PostMapping("/{code}/skip")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void skip(@PathVariable String code, @RequestHeader(TOKEN) String token,
            @RequestHeader(name = STAGE, required = false) String stage) {
        service.skip(code, token, known(stage));
    }

    @PostMapping("/{code}/image")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void changeImage(@PathVariable String code, @RequestHeader(TOKEN) String token,
            @RequestHeader(name = STAGE, required = false) String stage) {
        service.changeImage(code, token, known(stage));
    }

    @PostMapping("/{code}/wheel")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void openWheel(@PathVariable String code, @RequestHeader(TOKEN) String token,
            @RequestHeader(name = STAGE, required = false) String stage) {
        service.openWheel(code, token, known(stage));
    }

    @PostMapping("/{code}/wheel/spin")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void spin(@PathVariable String code, @RequestHeader(TOKEN) String token) {
        service.spin(code, token);
    }

    @PostMapping("/{code}/wheel/target")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void giveChallenge(@PathVariable String code, @RequestHeader(TOKEN) String token,
            @Valid @RequestBody TargetRequest request) {
        service.giveChallenge(code, token, request.playerId());
    }

    @PostMapping("/{code}/finish")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void finish(@PathVariable String code, @RequestHeader(TOKEN) String token,
            @RequestHeader(name = STAGE, required = false) String stage) {
        service.finish(code, token, known(stage));
    }

    @PostMapping("/{code}/restart")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void restart(@PathVariable String code, @RequestHeader(TOKEN) String token,
            @RequestHeader(name = STAGE, required = false) String stage) {
        service.restart(code, token, known(stage));
    }

    @PostMapping("/{code}/answer")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void answer(@PathVariable String code, @RequestHeader(TOKEN) String token,
            @RequestHeader(name = STAGE, required = false) String stage, @Valid @RequestBody AnswerRequest request) {
        service.answer(code, token, known(stage), request.text());
    }

    @PostMapping("/{code}/vote")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void vote(@PathVariable String code, @RequestHeader(TOKEN) String token,
            @RequestHeader(name = STAGE, required = false) String stage, @Valid @RequestBody VoteRequest request) {
        service.vote(code, token, known(stage), request.answerId());
    }

    @PostMapping("/{code}/distribution")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void distribute(@PathVariable String code, @RequestHeader(TOKEN) String token,
            @Valid @RequestBody DistributionRequest request) {
        service.distribute(code, token, request.sips());
    }

    /** Une page qui n'envoie pas l'étape affichée date d'avant une mise à jour du jeu. */
    private static String known(String stage) {
        if (stage == null) {
            throw new GameException("Le jeu a été mis à jour : recharge la page.");
        }
        return stage;
    }
}
