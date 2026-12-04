package com.kompass.global.security;

import java.io.IOException;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import org.springframework.http.MediaType;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.security.web.access.AccessDeniedHandler;

import tools.jackson.databind.json.JsonMapper;

import com.kompass.global.error.ErrorCode;
import com.kompass.global.error.ErrorResponse;

/** 보안 필터에서 난 401과 403을 다른 에러와 같은 형식으로 답한다. */
class SecurityErrorResponder implements AuthenticationEntryPoint, AccessDeniedHandler {

	private final JsonMapper jsonMapper;

	SecurityErrorResponder(JsonMapper jsonMapper) {
		this.jsonMapper = jsonMapper;
	}

	@Override
	public void commence(HttpServletRequest request, HttpServletResponse response,
			AuthenticationException exception) throws IOException {
		boolean expired = request.getAttribute(JwtAuthenticationFilter.ERROR_CODE) == ErrorCode.TOKEN_EXPIRED;
		write(response, expired ? ErrorCode.TOKEN_EXPIRED : ErrorCode.UNAUTHORIZED);
	}

	@Override
	public void handle(HttpServletRequest request, HttpServletResponse response,
			AccessDeniedException exception) throws IOException {
		write(response, isUnapproved() ? ErrorCode.SIGNUP_NOT_APPROVED : ErrorCode.FORBIDDEN);
	}

	private boolean isUnapproved() {
		Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
		return authentication != null && authentication.getPrincipal() instanceof LoginUser user
				&& user.isUnapproved();
	}

	private void write(HttpServletResponse response, ErrorCode code) throws IOException {
		if (response.isCommitted()) {
			return;
		}
		byte[] body = jsonMapper.writeValueAsBytes(ErrorResponse.of(code));
		response.setStatus(code.getStatus().value());
		response.setContentType(MediaType.APPLICATION_JSON_VALUE);
		response.getOutputStream().write(body);
	}

}
