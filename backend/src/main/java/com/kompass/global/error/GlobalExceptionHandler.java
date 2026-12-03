package com.kompass.global.error;

import java.util.Comparator;
import java.util.List;
import java.util.stream.Stream;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.MethodParameter;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.validation.Errors;
import org.springframework.validation.method.ParameterErrors;
import org.springframework.validation.method.ParameterValidationResult;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.method.annotation.HandlerMethodValidationException;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

/** 컨트롤러에서 난 예외를 정해진 에러 응답으로 바꾼다. */
@RestControllerAdvice
class GlobalExceptionHandler extends ResponseEntityExceptionHandler {

	private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

	@ExceptionHandler
	ResponseEntity<Object> handleBusiness(BusinessException exception) {
		return respond(exception.getErrorCode(), List.of());
	}

	/** 401과 403은 보안 필터가 정한다. 다시 던져서 넘긴다. */
	@ExceptionHandler({ AccessDeniedException.class, AuthenticationException.class })
	void passToSecurity(RuntimeException exception) {
		throw exception;
	}

	@ExceptionHandler
	ResponseEntity<Object> handleUnexpected(Exception exception) {
		log.error("예상하지 못한 오류", exception);
		return respond(ErrorCode.INTERNAL_ERROR, List.of());
	}

	@Override
	protected ResponseEntity<Object> handleMethodArgumentNotValid(MethodArgumentNotValidException exception,
			HttpHeaders headers, HttpStatusCode status, WebRequest request) {
		return respondInvalid(bodyErrors(exception.getBindingResult()));
	}

	/** 파라미터에 직접 붙인 검증이 있으면 본문 검증 실패도 이 예외로 온다. */
	@Override
	protected ResponseEntity<Object> handleHandlerMethodValidationException(
			HandlerMethodValidationException exception, HttpHeaders headers, HttpStatusCode status,
			WebRequest request) {
		// 반환값 검증 실패는 서버 잘못이다
		if (exception.isForReturnValue()) {
			return handleExceptionInternal(exception, null, headers, status, request);
		}
		return respondInvalid(exception.getParameterValidationResults().stream()
				.flatMap(result -> result instanceof ParameterErrors errors
						? bodyErrors(errors)
						: parameterErrors(result)));
	}

	/** 깨진 JSON, 405, 415, 없는 주소처럼 Spring MVC가 던지는 나머지 예외가 모두 여기로 온다. */
	@Override
	protected ResponseEntity<Object> handleExceptionInternal(Exception exception, Object body,
			HttpHeaders headers, HttpStatusCode status, WebRequest request) {
		ErrorCode code = ErrorCode.fromStatus(status.value());
		if (code == ErrorCode.INTERNAL_ERROR) {
			log.error("예상하지 못한 오류", exception);
		}
		return respond(code, List.of());
	}

	// 클래스 단위 오류는 칸 이름이 없어 담지 않는다
	private Stream<ErrorResponse.FieldError> bodyErrors(Errors errors) {
		return errors.getFieldErrors().stream()
				.map(error -> new ErrorResponse.FieldError(error.getField(), error.getDefaultMessage()));
	}

	private Stream<ErrorResponse.FieldError> parameterErrors(ParameterValidationResult result) {
		MethodParameter parameter = result.getMethodParameter();
		// 본문 전체에 붙인 검증도 칸 이름이 없다
		if (parameter.hasParameterAnnotation(RequestBody.class)) {
			return Stream.empty();
		}
		PathVariable pathVariable = parameter.getParameterAnnotation(PathVariable.class);
		String name = pathVariable != null && !pathVariable.name().isEmpty()
				? pathVariable.name()
				: parameter.getParameterName();
		return result.getResolvableErrors().stream()
				.map(error -> new ErrorResponse.FieldError(name, error.getDefaultMessage()));
	}

	private ResponseEntity<Object> respondInvalid(Stream<ErrorResponse.FieldError> fieldErrors) {
		return respond(ErrorCode.VALIDATION_ERROR, fieldErrors
				.sorted(Comparator.comparing(ErrorResponse.FieldError::field)
						.thenComparing(ErrorResponse.FieldError::reason))
				.toList());
	}

	// Content-Type을 정해 두면 요청의 Accept가 JSON이 아니어도 본문이 나간다
	private ResponseEntity<Object> respond(ErrorCode code, List<ErrorResponse.FieldError> fieldErrors) {
		return ResponseEntity.status(code.getStatus())
				.contentType(MediaType.APPLICATION_JSON)
				.body(ErrorResponse.of(code, fieldErrors));
	}

}
