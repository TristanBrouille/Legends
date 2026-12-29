package com.seckmet.legends.room.exposition;

import com.seckmet.legends.room.application.NotInRoomException;
import com.seckmet.legends.room.application.RoomNotFoundException;
import com.seckmet.legends.room.domain.GameException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

@RestControllerAdvice
class RoomExceptionHandler {

    @ExceptionHandler
    ResponseEntity<ProblemDetail> handle(GameException e) {
        return problem(HttpStatus.CONFLICT, e);
    }

    @ExceptionHandler
    ResponseEntity<ProblemDetail> handle(RoomNotFoundException e) {
        return problem(HttpStatus.NOT_FOUND, e);
    }

    @ExceptionHandler
    ResponseEntity<ProblemDetail> handle(NotInRoomException e) {
        return problem(HttpStatus.FORBIDDEN, e);
    }

    private static ResponseEntity<ProblemDetail> problem(HttpStatus status, RuntimeException e) {
        return ResponseEntity.status(status).body(ProblemDetail.forStatusAndDetail(status, e.getMessage()));
    }
}
