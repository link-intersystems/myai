package com.linkintersystems.myai.adapter.web;

import com.linkintersystems.myai.port.in.profile.SwitchInProgressException;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ExceptionHandler;

@ControllerAdvice
public final class SwitchInProgressResponse {

    @ExceptionHandler(SwitchInProgressException.class)
    public ResponseEntity<String> rejected(SwitchInProgressException e) {
        return ResponseEntity.status(HttpStatus.CONFLICT).contentType(MediaType.TEXT_PLAIN).body(e.getMessage());
    }
}
