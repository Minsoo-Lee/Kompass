package com.kompass.global.security;

import static com.kompass.support.TestUsers.activeCoachee;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.core.env.Environment;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.test.web.servlet.MockMvc;

import com.kompass.support.RandomJwtSecret;
import com.kompass.support.TestcontainersConfiguration;

/** 운영 설정에서 열린 주소와 막힌 주소를 시험한다. */
// 값은 시작 확인을 통과하려는 임시 값이다. 실제 접속은 Testcontainers로 한다
@SpringBootTest(properties = {
		"POSTGRES_HOST=unused", "POSTGRES_PORT=1", "POSTGRES_DB=unused",
		"POSTGRES_USER=unused", "POSTGRES_PASSWORD=unused"
})
@AutoConfigureMockMvc
@ActiveProfiles("prod")
@Import(TestcontainersConfiguration.class)
@ContextConfiguration(initializers = RandomJwtSecret.class)
class ProdSecurityTest {

	@Autowired
	private MockMvc mockMvc;

	@Autowired
	private Environment environment;

	@Test
	void health는_열려_있다() throws Exception {
		mockMvc.perform(get("/actuator/health"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.status").value("UP"));
	}

	// api-docs만 꺼도 화면까지 꺼지므로, 두 설정을 각각 확인한다
	@ParameterizedTest
	@ValueSource(strings = { "springdoc.api-docs.enabled", "springdoc.swagger-ui.enabled" })
	void springdoc_설정이_꺼져_있다(String property) {
		assertThat(environment.getProperty(property)).isEqualTo("false");
	}

	@ParameterizedTest
	@ValueSource(strings = { "/swagger-ui.html", "/swagger-ui/index.html", "/v3/api-docs", "/v3/api-docs.yaml", "/v3/api-docs/swagger-config" })
	void Swagger_주소는_401이다(String path) throws Exception {
		mockMvc.perform(get(path))
				.andExpect(status().isUnauthorized())
				.andExpect(content().contentType(MediaType.APPLICATION_JSON))
				.andExpect(jsonPath("$.length()").value(3))
				.andExpect(jsonPath("$.code").value("UNAUTHORIZED"))
				.andExpect(jsonPath("$.message").value("로그인이 필요해요"))
				.andExpect(jsonPath("$.fieldErrors").isArray())
				.andExpect(jsonPath("$.fieldErrors").isEmpty());
	}

	@Test
	void 테스트_로그인은_401이다() throws Exception {
		mockMvc.perform(post("/api/dev/login")).andExpect(status().isUnauthorized());
	}

	@ParameterizedTest
	@ValueSource(strings = { "/swagger-ui.html", "/swagger-ui/index.html" })
	void Swagger_화면은_로그인해도_없다(String path) throws Exception {
		mockMvc.perform(get(path).with(activeCoachee())).andExpect(status().isNotFound());
	}

	@ParameterizedTest
	@ValueSource(strings = { "/v3/api-docs", "/v3/api-docs.yaml" })
	void API_문서는_로그인해도_없다(String path) throws Exception {
		mockMvc.perform(get(path).with(activeCoachee())).andExpect(status().isNotFound());
	}

}
