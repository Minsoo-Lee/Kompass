package com.kompass.global.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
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

/** local 프로필에서만 테스트 로그인이 열리는지 시험한다. */
// 없는 설정 이름을 주어 application-local.yaml이 실제 .env를 읽지 않게 한다
@SpringBootTest(properties = "spring.config.name=no-config-file")
@AutoConfigureMockMvc
@ActiveProfiles("local")
@Import(TestcontainersConfiguration.class)
@ContextConfiguration(initializers = RandomJwtSecret.class)
class LocalSecurityTest {

	@Autowired
	private MockMvc mockMvc;

	@Test
	void 테스트_로그인은_열려_있다() throws Exception {
		assertThat(mockMvc.perform(post("/api/dev/login")).andReturn().getResponse().getStatus())
				.isNotIn(401, 403);
	}

	@Test
	void POST가_아니거나_다른_dev_주소면_401이다() throws Exception {
		mockMvc.perform(get("/api/dev/login")).andExpect(status().isUnauthorized());
		mockMvc.perform(post("/api/dev/other")).andExpect(status().isUnauthorized());
	}

}
