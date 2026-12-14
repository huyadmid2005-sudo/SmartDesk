package com.smartdesk.common.exception;
import com.smartdesk.common.response.ApiResponse;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.http.converter.HttpMessageNotReadableException;
@RestControllerAdvice public class Errors {
 @ExceptionHandler(BusinessException.class) ResponseEntity<?> business(BusinessException e){return error(e.status,e.code,e.getMessage());}
 @ExceptionHandler(AccessDeniedException.class) ResponseEntity<?> denied(){return error(HttpStatus.FORBIDDEN,"ACCESS_DENIED","Không có quyền truy cập.");}
 @ExceptionHandler({MethodArgumentNotValidException.class,MethodArgumentTypeMismatchException.class,HttpMessageNotReadableException.class,IllegalArgumentException.class,org.springframework.web.bind.MissingRequestHeaderException.class,org.springframework.web.bind.MissingServletRequestParameterException.class}) ResponseEntity<?> invalid(){return error(HttpStatus.BAD_REQUEST,"INVALID_INPUT","Dữ liệu không hợp lệ.");}
 @ExceptionHandler(DataIntegrityViolationException.class) ResponseEntity<?> conflict(){return error(HttpStatus.CONFLICT,"CONFLICT","Dữ liệu trùng hoặc đang được sử dụng.");}
 @ExceptionHandler(org.springframework.dao.EmptyResultDataAccessException.class) ResponseEntity<?> missing(){return error(HttpStatus.NOT_FOUND,"NOT_FOUND","Không tìm thấy dữ liệu.");}
 @ExceptionHandler(Exception.class) ResponseEntity<?> other(Exception e){org.slf4j.LoggerFactory.getLogger(Errors.class).error("Request failed: {}",e.getClass().getSimpleName());return error(HttpStatus.INTERNAL_SERVER_ERROR,"INTERNAL_ERROR","Có lỗi hệ thống.");}
 static ResponseEntity<?> error(HttpStatus s,String c,String m){return ResponseEntity.status(s).body(new ApiResponse<>(false,c,m,null));}
}
