package com.kompass.global.security;

import java.io.IOException;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import org.springframework.http.HttpHeaders;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;

import com.kompass.global.error.ErrorCode;
import com.kompass.user.repository.UserRepository;

/** 요청의 액세스 토큰을 확인하고 누가 보낸 요청인지 정한다. */
// 토큰이 잘못돼도 여기서 막지 않는다. 공개 주소는 그대로 열려 있어야 하기 때문이다.
// 막힌 주소라면 SecurityErrorResponder가 여기서 남긴 에러 코드로 답한다.
// 빈으로 만들면 보안 필터 밖에서도 한 번 더 등록되므로 SecurityConfig에서 직접 만든다
class JwtAuthenticationFilter extends OncePerRequestFilter {

	static final String ERROR_CODE = JwtAuthenticationFilter.class.getName() + ".errorCode";

	private static final String BEARER = "Bearer ";

	private final AccessTokenProvider accessTokenProvider;

	private final UserRepository userRepository;

	JwtAuthenticationFilter(AccessTokenProvider accessTokenProvider, UserRepository userRepository) {
		this.accessTokenProvider = accessTokenProvider;
		this.userRepository = userRepository;
	}

	@Override
	protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
			throws ServletException, IOException {
		String header = request.getHeader(HttpHeaders.AUTHORIZATION);
		// Bearer는 대소문자를 구분하지 않는다
		if (header != null && header.regionMatches(true, 0, BEARER, 0, BEARER.length())) {
			try {
				login(findUser(header.substring(BEARER.length())));
			}
			catch (AccessTokenException exception) {
				request.setAttribute(ERROR_CODE, exception.getErrorCode());
			}
		}
		chain.doFilter(request, response);
	}

	private LoginUser findUser(String token) throws AccessTokenException {
		return userRepository.findByIdAndDeletedAtIsNull(accessTokenProvider.verify(token))
				.map(LoginUser::from)
				.orElseThrow(() -> new AccessTokenException(ErrorCode.UNAUTHORIZED));
	}

	private void login(LoginUser user) {
		SecurityContext context = SecurityContextHolder.createEmptyContext();
		context.setAuthentication(UsernamePasswordAuthenticationToken.authenticated(user, null, user.authorities()));
		SecurityContextHolder.setContext(context);
	}

}
