package com.kompass;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ApplicationContext;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.core.userdetails.UserDetailsService;

import com.kompass.support.IntegrationTest;

/** 서버가 PostgreSQL 18과 함께 뜨는지 시험한다. */
@IntegrationTest
class KompassApplicationTest {

	@Autowired
	private JdbcTemplate jdbcTemplate;

	@Autowired
	private ApplicationContext context;

	@Test
	void PostgreSQL_18로_뜬다() {
		assertThat(jdbcTemplate.queryForObject("SHOW server_version", String.class)).startsWith("18");
	}

	@Test
	void 기본_사용자를_만들지_않는다() {
		assertThat(context.getBeansOfType(UserDetailsService.class)).isEmpty();
	}

}
