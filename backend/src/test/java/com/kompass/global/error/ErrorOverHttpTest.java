package com.kompass.global.error;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.ContextConfiguration;

import tools.jackson.databind.json.JsonMapper;

import com.kompass.support.RandomJwtSecret;
import com.kompass.support.TestcontainersConfiguration;

/** 실제 서버를 띄워 에러 응답을 시험한다. */
// MockMvc는 /error로 다시 보내는 과정을 흉내 내지 않으므로 실제 서버로 확인한다
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("test")
@Import(TestcontainersConfiguration.class)
@ContextConfiguration(initializers = RandomJwtSecret.class)
class ErrorOverHttpTest {

	@LocalServerPort
	private int port;

	@Autowired
	private JsonMapper jsonMapper;

	// 세미콜론이 든 주소는 컨트롤러에 닿기 전에 보안 필터가 막고 /error로 보낸다
	@ParameterizedTest
	@CsvSource({
			"GET,/nothing,UNAUTHORIZED",
			"GET,/error,UNAUTHORIZED",
			"GET,/swagger-ui/nothing,NOT_FOUND",
			"POST,/actuator/health,VALIDATION_ERROR",
			"GET,/swagger-ui/a;b,VALIDATION_ERROR"
	})
	void 실제_서버도_같은_형식으로_답한다(String method, String path, ErrorCode code) throws Exception {
		HttpRequest request = HttpRequest.newBuilder(URI.create("http://localhost:" + port + path))
				.method(method, HttpRequest.BodyPublishers.noBody())
				.build();

		HttpResponse<String> response;
		try (HttpClient client = HttpClient.newHttpClient()) {
			response = client.send(request, HttpResponse.BodyHandlers.ofString());
		}

		assertThat(response.statusCode()).isEqualTo(code.getStatus().value());
		assertThat(response.headers().firstValue("Content-Type").orElseThrow()).startsWith("application/json");
		assertThat(jsonMapper.readValue(response.body(), ErrorResponse.class)).isEqualTo(ErrorResponse.of(code));
	}

}
