package com.smartdesk.common.exception;
import org.springframework.http.HttpStatus;
public class BusinessException extends RuntimeException {public final String code;public final HttpStatus status;public BusinessException(String code,String message,HttpStatus status){super(message);this.code=code;this.status=status;}}
