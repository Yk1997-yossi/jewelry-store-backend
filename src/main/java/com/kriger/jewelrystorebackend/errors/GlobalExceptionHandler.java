package com.kriger.jewelrystorebackend.errors;

import com.kriger.jewelrystorebackend.responses.BasicResponse;
import org.springframework.http.HttpStatus;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestControllerAdvice;

@RestControllerAdvice
public class GlobalExceptionHandler {

    @ExceptionHandler(HttpMessageNotReadableException.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public BasicResponse handleInvalidRequest(){

        return new BasicResponse(false,"נתוני הבקשה אינם תקינים.");
    }
}