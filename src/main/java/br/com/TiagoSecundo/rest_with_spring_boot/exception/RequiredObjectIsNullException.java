package br.com.TiagoSecundo.rest_with_spring_boot.exception;


import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ResponseStatus;

@ResponseStatus(HttpStatus.NOT_FOUND)
public class RequiredObjectIsNullException extends RuntimeException {
    public RequiredObjectIsNullException() {
        super("It is not possible nullable values.");
    }
    public RequiredObjectIsNullException(String message) {
        super(message);
    }
}
