package com.kompass.global.config;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDate;
import java.time.OffsetDateTime;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;

import tools.jackson.databind.json.JsonMapper;

import com.kompass.support.IntegrationTest;

/** 날짜와 시각을 정해진 형식으로 쓰고 읽는지 시험한다. */
@IntegrationTest
class JacksonConfigTest {

	record Times(LocalDate date, OffsetDateTime at) {
	}

	@Autowired
	private JsonMapper jsonMapper;

	@ParameterizedTest
	@ValueSource(strings = {
			"2026-11-25T21:30:00+09:00", "2026-11-25T12:30:00Z",
			"2026-11-25T21:30:00.999999999+09:00", "2026-11-25T07:30:00-05:00"
	})
	void 시각은_한국_시간이고_소수점_초가_없다(String input) {
		assertThat(jsonMapper.writeValueAsString(OffsetDateTime.parse(input)))
				.isEqualTo("\"2026-11-25T21:30:00+09:00\"");
	}

	@Test
	void 한국_날짜가_바뀌는_시각도_맞다() {
		assertThat(jsonMapper.writeValueAsString(OffsetDateTime.parse("2026-11-25T15:00:00Z")))
				.isEqualTo("\"2026-11-26T00:00:00+09:00\"");
	}

	@Test
	void 날짜와_null() {
		assertThat(jsonMapper.writeValueAsString(new Times(LocalDate.of(2026, 11, 25), null)))
				.isEqualTo("{\"date\":\"2026-11-25\",\"at\":null}");
	}

	@Test
	void 같은_형식을_읽는다() {
		Times times = jsonMapper.readValue(
				"{\"date\":\"2026-11-25\",\"at\":\"2026-11-25T21:30:00+09:00\"}", Times.class);
		assertThat(times.date()).isEqualTo("2026-11-25");
		assertThat(times.at()).isEqualTo("2026-11-25T21:30:00+09:00");
	}

}
