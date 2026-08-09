package com.jalkrantikus.api.exception;

import java.util.LinkedHashMap;
import java.util.Map;
import org.springframework.dao.DataAccessException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

@RestControllerAdvice
public class GlobalExceptionHandler {
 record ErrorResponse(boolean success,String message,Map<String,String> errors){}
 @ExceptionHandler(ApiException.class) ResponseEntity<ErrorResponse> api(ApiException e){return ResponseEntity.status(e.getStatus()).body(new ErrorResponse(false,e.getMessage(),null));}
 @ExceptionHandler(MethodArgumentNotValidException.class) ResponseEntity<ErrorResponse> validation(MethodArgumentNotValidException e){
   Map<String,String> errors=new LinkedHashMap<>(); e.getBindingResult().getFieldErrors().forEach(x->errors.putIfAbsent(x.getField(),x.getDefaultMessage()));
   return ResponseEntity.badRequest().body(new ErrorResponse(false,"Validation failed",errors));
 }
 @ExceptionHandler(DataAccessException.class) ResponseEntity<ErrorResponse> database(DataAccessException e){return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE).body(new ErrorResponse(false,"Database service unavailable",null));}
}
