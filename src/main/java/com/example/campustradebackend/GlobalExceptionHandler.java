package com.example.campustradebackend;

import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.util.HashMap;
import java.util.Map;

@RestControllerAdvice
public class GlobalExceptionHandler {

    @ExceptionHandler(AuthException.class)
    public Map<String, Object> handleAuth(AuthException e) {
        Map<String, Object> res = new HashMap<>();
        res.put("code", e.getCode());
        res.put("message", e.getMessage());
        return res;
    }
}
