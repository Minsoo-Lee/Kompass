package com.kompass.global.error;

import jakarta.servlet.RequestDispatcher;
import jakarta.servlet.http.HttpServletRequest;

import org.springframework.boot.webmvc.error.ErrorController;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.RequestMapping;

/** 필터처럼 컨트롤러 밖에서 난 오류도 같은 형식으로 답한다. */
// Spring Boot의 기본 오류 응답을 대신한다
@Controller
class FallbackErrorController implements ErrorController {

	@RequestMapping("/error")
	ResponseEntity<ErrorResponse> error(HttpServletRequest request) {
		// 값이 없으면 오류로 온 것이 아니라 누가 /error를 직접 부른 것이다
		Object status = request.getAttribute(RequestDispatcher.ERROR_STATUS_CODE);
		ErrorCode code = status instanceof Integer value ? ErrorCode.fromStatus(value) : ErrorCode.NOT_FOUND;
		return ResponseEntity.status(code.getStatus())
				.contentType(MediaType.APPLICATION_JSON)
				.body(ErrorResponse.of(code));
	}

}
