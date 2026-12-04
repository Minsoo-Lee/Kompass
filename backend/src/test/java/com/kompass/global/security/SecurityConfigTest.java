package com.kompass.global.security;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.cookie;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.request;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.web.servlet.MockMvc;

import com.kompass.support.IntegrationTest;

/** 로그인 없이 열린 주소와 막힌 주소를 시험한다. */
@IntegrationTest
class SecurityConfigTest {

	@Autowired
	private MockMvc mockMvc;

	@Test
	void health는_열려_있고_자세한_내용은_보이지_않는다() throws Exception {
		mockMvc.perform(get("/actuator/health"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.status").value("UP"))
				.andExpect(jsonPath("$.components").doesNotExist());
	}

	@ParameterizedTest
	@ValueSource(strings = { "/swagger-ui/index.html", "/v3/api-docs", "/v3/api-docs.yaml", "/v3/api-docs/swagger-config" })
	void Swagger는_열려_있다(String path) throws Exception {
		mockMvc.perform(get(path)).andExpect(status().isOk());
	}

	@Test
	void Swagger_짧은_주소는_화면으로_이동한다() throws Exception {
		mockMvc.perform(get("/swagger-ui.html")).andExpect(status().is3xxRedirection());
	}

	@ParameterizedTest
	@ValueSource(strings = { "/", "/api/me", "/nothing", "/error", "/login", "/actuator", "/actuator/env", "/actuator/health/db" })
	void 다른_주소는_401이고_세션을_만들지_않는다(String path) throws Exception {
		mockMvc.perform(get(path))
				.andExpect(status().isUnauthorized())
				.andExpect(cookie().doesNotExist("JSESSIONID"))
				.andExpect(request().sessionAttributeDoesNotExist("SPRING_SECURITY_SAVED_REQUEST"));
	}

	@ParameterizedTest
	@ValueSource(strings = { "/api/auth/logout", "/api/dev/login", "/login", "/logout" })
	void POST도_401이다(String path) throws Exception {
		mockMvc.perform(post(path)).andExpect(status().isUnauthorized());
	}

}
