package br.com.TiagoSecundo.rest_with_spring_boot.exception;

import java.util.Date;

public record ExceptionResponse(Date timestemp, String message, String details) {

}
