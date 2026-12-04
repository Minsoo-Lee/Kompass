package com.kompass.global.security;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.test.web.servlet.MockMvc;

import com.kompass.support.RandomJwtSecret;
import com.kompass.support.TestcontainersConfiguration;

/** local과 prod를 실수로 함께 켜도 테스트 로그인이 열리지 않는지 시험한다. */
// 없는 설정 이름을 주어 실제 .env를 읽지 않게 한다. POSTGRES 값은 시작 확인을 통과하려는 임시 값이다
@SpringBootTest(properties = {
		"spring.config.name=no-config-file",
		"POSTGRES_HOST=unused", "POSTGRES_PORT=1", "POSTGRES_DB=unused",
		"POSTGRES_USER=unused", "POSTGRES_PASSWORD=unused"
})
@AutoConfigureMockMvc
@ActiveProfiles({ "local", "prod" })
@Import(TestcontainersConfiguration.class)
@ContextConfiguration(initializers = RandomJwtSecret.class)
class LocalAndProdSecurityTest {

	@Autowired
	private MockMvc mockMvc;

	@Test
	void 테스트_로그인은_401이다() throws Exception {
		mockMvc.perform(post("/api/dev/login"))
				.andExpect(status().isUnauthorized())
				.andExpect(jsonPath("$.code").value("UNAUTHORIZED"));
	}

}
