package com.kompass.global.config;

import java.time.OffsetDateTime;
import java.time.format.DateTimeFormatter;

import org.springframework.boot.jackson.autoconfigure.JsonMapperBuilderCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import tools.jackson.core.JsonGenerator;
import tools.jackson.databind.SerializationContext;
import tools.jackson.databind.ValueSerializer;
import tools.jackson.databind.module.SimpleModule;

/** 시각을 "2026-11-25T21:30:00+09:00" 형식의 한국 시간으로 내보내게 한다. */
// 날짜(LocalDate)는 Jackson 3의 기본값이 "2026-11-25"라 시각만 정한다
@Configuration(proxyBeanMethods = false)
public class JacksonConfig {

	private static final DateTimeFormatter DATE_TIME = DateTimeFormatter.ofPattern("uuuu-MM-dd'T'HH:mm:ssXXX");

	@Bean
	JsonMapperBuilderCustomizer koreanDateTimeCustomizer() {
		SimpleModule module = new SimpleModule("kompass-date-time");
		module.addSerializer(OffsetDateTime.class, new KoreanDateTimeSerializer());
		return builder -> builder.addModule(module);
	}

	/** DB에서 읽은 시각은 UTC일 수 있어 한국 시간으로 바꿔 내보낸다. 소수점 초는 버린다. */
	private static final class KoreanDateTimeSerializer extends ValueSerializer<OffsetDateTime> {

		@Override
		public void serialize(OffsetDateTime value, JsonGenerator generator, SerializationContext context) {
			generator.writeString(value.atZoneSameInstant(ClockConfig.ZONE).format(DATE_TIME));
		}

	}

}
