package com.kompass.global.error;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

import jakarta.validation.Constraint;
import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;
import jakarta.validation.Payload;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.AbstractMockHttpServletRequestBuilder;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import com.kompass.support.IntegrationTest;

/** 오류마다 정해진 상태와 본문으로 답하는지 시험한다. */
@IntegrationTest
@Import(ErrorHandlingTest.SampleController.class)
@ExtendWith(OutputCaptureExtension.class)
class ErrorHandlingTest {

	private static final String SECRET = "secret-internal-detail";

	@Autowired
	private MockMvc mockMvc;

	@Test
	void 검증에_실패하면_어느_칸인지_알려_준다() throws Exception {
		mockMvc.perform(loggedIn(post("/sample")).contentType(MediaType.APPLICATION_JSON)
						.content("{\"goal\":\"" + "가".repeat(101) + "\"}"))
				.andExpect(status().isBadRequest())
				.andExpect(content().contentType(MediaType.APPLICATION_JSON))
				.andExpect(jsonPath("$.length()").value(3))
				.andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
				.andExpect(jsonPath("$.message").value("입력한 내용을 확인해 주세요"))
				.andExpect(jsonPath("$.fieldErrors", hasSize(2)))
				.andExpect(jsonPath("$.fieldErrors[0].length()").value(2))
				.andExpect(jsonPath("$.fieldErrors[0].field").value("durationWeeks"))
				.andExpect(jsonPath("$.fieldErrors[0].reason").value("기간을 골라 주세요"))
				.andExpect(jsonPath("$.fieldErrors[1].field").value("goal"))
				.andExpect(jsonPath("$.fieldErrors[1].reason").value("1~100자로 적어 주세요"));
	}

	@Test
	void 경로_변수에_붙인_검증도_어느_값인지_알려_준다() throws Exception {
		expectFieldErrors(mockMvc.perform(loggedIn(get("/sample/params/0"))), "planId", "1 이상이어야 해요");
	}

	@Test
	void 경로_변수의_이름을_따로_적으면_요청의_이름으로_알려_준다() throws Exception {
		expectFieldErrors(mockMvc.perform(loggedIn(get("/sample/named-params/0"))), "planId", "1 이상이어야 해요");
	}

	@Test
	void 경로_변수와_본문을_함께_검증하면_모두_알려_준다() throws Exception {
		expectFieldErrors(mockMvc.perform(loggedIn(put("/sample/params/0")).contentType(MediaType.APPLICATION_JSON)
						.content("{\"goal\":\"\"}")),
				"durationWeeks", "기간을 골라 주세요", "goal", "1~100자로 적어 주세요", "planId", "1 이상이어야 해요");
	}

	@Test
	void 경로_변수는_맞고_본문만_틀려도_본문_필드를_알려_준다() throws Exception {
		expectFieldErrors(mockMvc.perform(loggedIn(put("/sample/params/1")).contentType(MediaType.APPLICATION_JSON)
						.content("{\"goal\":\"\"}")),
				"durationWeeks", "기간을 골라 주세요", "goal", "1~100자로 적어 주세요");
	}

	// 칸 이름이 없는 오류를 fieldErrors에 어떻게 넣을지는 정해지지 않았다
	@ParameterizedTest
	@ValueSource(strings = { "/sample/class-level", "/sample/class-level/1" })
	void 클래스_단위_검증도_400이다(String path) throws Exception {
		expectError(mockMvc.perform(loggedIn(post(path)).contentType(MediaType.APPLICATION_JSON)
				.content("{\"start\":2,\"end\":1}")), ErrorCode.VALIDATION_ERROR);
	}

	@Test
	void 반환값_검증_실패는_서버_오류이고_로그에_남는다(CapturedOutput output) throws Exception {
		expectError(mockMvc.perform(loggedIn(get("/sample/bad-return"))), ErrorCode.INTERNAL_ERROR);

		assertThat(output).contains("예상하지 못한 오류", "HandlerMethodValidationException");
	}

	@ParameterizedTest
	@EnumSource
	void 비즈니스_예외는_그_코드로_답한다(ErrorCode code) throws Exception {
		expectError(mockMvc.perform(loggedIn(get("/sample/business/" + code))), code);
	}

	@ParameterizedTest
	@ValueSource(strings = { "{\"goal\":", "", "{\"goal\":\"a\",\"durationWeeks\":\"abc\"}" })
	void 읽을_수_없는_본문은_400이다(String body) throws Exception {
		expectError(mockMvc.perform(loggedIn(post("/sample")).contentType(MediaType.APPLICATION_JSON).content(body)),
				ErrorCode.VALIDATION_ERROR);
	}

	@Test
	void 주소의_값이_형식에_맞지_않으면_400이다() throws Exception {
		expectError(mockMvc.perform(loggedIn(get("/sample/business/abc"))), ErrorCode.VALIDATION_ERROR);
	}

	@Test
	void 허용하지_않는_메서드는_400이다() throws Exception {
		expectError(mockMvc.perform(loggedIn(put("/sample"))), ErrorCode.VALIDATION_ERROR);
	}

	@Test
	void JSON이_아닌_본문은_400이다() throws Exception {
		expectError(mockMvc.perform(loggedIn(post("/sample")).contentType(MediaType.TEXT_PLAIN).content("goal")),
				ErrorCode.VALIDATION_ERROR);
	}

	@Test
	void 로그인한_사용자에게_없는_주소는_404이다() throws Exception {
		expectError(mockMvc.perform(loggedIn(get("/nothing"))), ErrorCode.NOT_FOUND);
	}

	@Test
	void 로그인한_사용자가_error를_직접_부르면_404이다() throws Exception {
		expectError(mockMvc.perform(loggedIn(get("/error"))), ErrorCode.NOT_FOUND);
	}

	@Test
	void 예상하지_못한_오류는_내용을_로그에만_남긴다(CapturedOutput output) throws Exception {
		ResultActions result = mockMvc.perform(loggedIn(get("/sample/unexpected")));

		expectError(result, ErrorCode.INTERNAL_ERROR);
		assertThat(result.andReturn().getResponse().getContentAsString()).doesNotContain(SECRET);
		assertThat(output).contains(SECRET);
	}

	@Test
	void Accept가_JSON이_아니어도_같은_형식이다() throws Exception {
		expectError(mockMvc.perform(loggedIn(get("/nothing")).accept(MediaType.TEXT_HTML)), ErrorCode.NOT_FOUND);
	}

	@ParameterizedTest
	@ValueSource(strings = { "/sample/unexpected", "/nothing", "/error" })
	void 로그인하지_않으면_주소가_있든_없든_401이다(String path) throws Exception {
		expectError(mockMvc.perform(get(path)), ErrorCode.UNAUTHORIZED);
	}

	@Test
	void 컨트롤러에서_난_인증_예외도_401이다() throws Exception {
		expectError(mockMvc.perform(loggedIn(get("/sample/unauthenticated"))), ErrorCode.UNAUTHORIZED);
	}

	@Test
	void 권한이_없으면_403이다() throws Exception {
		expectError(mockMvc.perform(loggedIn(get("/sample/denied"))), ErrorCode.FORBIDDEN);
	}

	private <B extends AbstractMockHttpServletRequestBuilder<B>> B loggedIn(B request) {
		return request.with(user("test"));
	}

	private void expectFieldErrors(ResultActions result, String... fieldsAndReasons) throws Exception {
		result.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.length()").value(3))
				.andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
				.andExpect(jsonPath("$.message").value("입력한 내용을 확인해 주세요"))
				.andExpect(jsonPath("$.fieldErrors", hasSize(fieldsAndReasons.length / 2)));
		for (int i = 0; i < fieldsAndReasons.length / 2; i++) {
			result.andExpect(jsonPath("$.fieldErrors[" + i + "].field").value(fieldsAndReasons[i * 2]))
					.andExpect(jsonPath("$.fieldErrors[" + i + "].reason").value(fieldsAndReasons[i * 2 + 1]));
		}
	}

	/** 검증 오류가 아닌 경우의 본문 전체를 확인한다. */
	private void expectError(ResultActions result, ErrorCode code) throws Exception {
		result.andExpect(status().is(code.getStatus().value()))
				.andExpect(content().contentType(MediaType.APPLICATION_JSON))
				.andExpect(jsonPath("$.length()").value(3))
				.andExpect(jsonPath("$.code").value(code.name()))
				.andExpect(jsonPath("$.message").value(code.getMessage()))
				.andExpect(jsonPath("$.fieldErrors").isArray())
				.andExpect(jsonPath("$.fieldErrors").isEmpty());
	}

	record SampleRequest(
			@NotNull(message = "목표를 적어 주세요") @Size(min = 1, max = 100, message = "1~100자로 적어 주세요") String goal,
			@NotNull(message = "기간을 골라 주세요") Integer durationWeeks) {
	}

	/** 클래스 단위 검증을 시험하려고 만든 검증 표시. */
	@Retention(RetentionPolicy.RUNTIME)
	@Target(ElementType.TYPE)
	@Constraint(validatedBy = OrderedValidator.class)
	@interface Ordered {

		String message() default "순서를 확인해 주세요";

		Class<?>[] groups() default {};

		Class<? extends Payload>[] payload() default {};

	}

	static class OrderedValidator implements ConstraintValidator<Ordered, RangeRequest> {

		@Override
		public boolean isValid(RangeRequest value, ConstraintValidatorContext context) {
			return value.start() <= value.end();
		}

	}

	@Ordered
	record RangeRequest(int start, int end) {
	}

	@RestController
	static class SampleController {

		@PostMapping("/sample")
		void create(@Valid @RequestBody SampleRequest request) {
		}

		@GetMapping("/sample/params/{planId}")
		void params(@PathVariable @Min(value = 1, message = "1 이상이어야 해요") long planId) {
		}

		@GetMapping("/sample/named-params/{planId}")
		void namedParams(@PathVariable("planId") @Min(value = 1, message = "1 이상이어야 해요") long id) {
		}

		@PutMapping("/sample/params/{planId}")
		void paramsAndBody(@PathVariable @Min(value = 1, message = "1 이상이어야 해요") long planId,
				@Valid @RequestBody SampleRequest request) {
		}

		@PostMapping("/sample/class-level")
		void classLevel(@Valid @RequestBody RangeRequest request) {
		}

		@PostMapping("/sample/class-level/{planId}")
		void classLevelWithParam(@PathVariable @Min(1) long planId, @Valid @RequestBody RangeRequest request) {
		}

		@GetMapping("/sample/bad-return")
		@NotNull
		String badReturn() {
			return null;
		}

		@GetMapping("/sample/business/{code}")
		void business(@PathVariable ErrorCode code) {
			throw new BusinessException(code);
		}

		@GetMapping("/sample/unexpected")
		void unexpected() {
			throw new IllegalStateException(SECRET);
		}

		@GetMapping("/sample/denied")
		void denied() {
			throw new AccessDeniedException(SECRET);
		}

		@GetMapping("/sample/unauthenticated")
		void unauthenticated() {
			throw new BadCredentialsException(SECRET);
		}

	}

}
