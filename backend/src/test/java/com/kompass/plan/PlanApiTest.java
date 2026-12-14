package com.kompass.plan;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneId;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.Mockito;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import com.kompass.global.error.ErrorCode;
import com.kompass.global.security.AccessTokenProvider;
import com.kompass.support.IntegrationTest;

/** 계획 작성, 조회, 승인 API를 실제 토큰으로 시험한다. */
@IntegrationTest
class PlanApiTest {

	private static final String VALID = """
			{"goal":"매일 30분 걸어서 체력을 기른다","durationWeeks":4,"tasks":["30분 걷기","물 2L 마시기"]}""";

	private static final String GOAL_31 = "가".repeat(31);

	@MockitoBean
	private Clock clock;

	@Autowired
	private MockMvc mockMvc;

	@Autowired
	private JdbcTemplate jdbc;

	@Autowired
	private AccessTokenProvider accessTokenProvider;

	@BeforeEach
	void 시계를_고정한다() {
		Mockito.when(clock.getZone()).thenReturn(ZoneId.of("Asia/Seoul"));
		Mockito.when(clock.instant()).thenReturn(Instant.parse("2026-11-24T00:30:00Z"));
	}

	@AfterEach
	void 사용자를_지운다() {
		jdbc.update("DELETE FROM users");
	}

	@Test
	void 피코칭자가_내면_201과_승인_대기_계획을_준다() throws Exception {
		create(user("COACHEE", "ACTIVE"), VALID)
				.andExpect(status().isCreated())
				.andExpect(jsonPath("$.id").isNumber())
				.andExpect(jsonPath("$.goal").value("매일 30분 걸어서 체력을 기른다"))
				.andExpect(jsonPath("$.durationWeeks").value(4))
				.andExpect(jsonPath("$.totalDays").value(28))
				.andExpect(jsonPath("$.phase").value("PENDING"))
				.andExpect(jsonPath("$.startDate").isEmpty())
				.andExpect(jsonPath("$.endDate").isEmpty())
				.andExpect(jsonPath("$.dayNumber").isEmpty())
				.andExpect(jsonPath("$.recordedDays").value(0))
				.andExpect(jsonPath("$.tasks", hasSize(2)))
				.andExpect(jsonPath("$.tasks[0].id").isNumber())
				.andExpect(jsonPath("$.tasks[0].position").value(1))
				.andExpect(jsonPath("$.tasks[0].title").value("30분 걷기"))
				.andExpect(jsonPath("$.tasks[1].position").value(2))
				.andExpect(jsonPath("$.tasks[1].title").value("물 2L 마시기"))
				.andExpect(jsonPath("$.rejections", hasSize(0)))
				.andExpect(jsonPath("$.review").isEmpty())
				.andExpect(jsonPath("$.cheer").isEmpty())
				.andExpect(jsonPath("$.approvedAt").isEmpty())
				.andExpect(jsonPath("$.stoppedAt").isEmpty())
				.andExpect(jsonPath("$.createdAt").value("2026-11-24T09:30:00+09:00"));
	}

	@Test
	void 응답의_빈_값도_칸은_있다() throws Exception {
		String body = create(user("COACHEE", "ACTIVE"), VALID).andReturn().getResponse().getContentAsString();

		assertThat(body).contains("\"startDate\":null", "\"endDate\":null", "\"dayNumber\":null",
				"\"review\":null", "\"cheer\":null", "\"approvedAt\":null", "\"stoppedAt\":null");
	}

	@Test
	void 끝나지_않은_계획이_있으면_409_PLAN_ALREADY_EXISTS다() throws Exception {
		long id = user("COACHEE", "ACTIVE");
		create(id, VALID).andExpect(status().isCreated());

		expectError(create(id, VALID), ErrorCode.PLAN_ALREADY_EXISTS);
	}

	@ParameterizedTest(name = "{0}")
	@CsvSource(delimiter = '|', value = {
			"목표 없음|{\"durationWeeks\":4,\"tasks\":[\"걷기\"]}|goal|1~100자로 적어 주세요",
			"목표 공백뿐|{\"goal\":\"  \\u3000 \",\"durationWeeks\":4,\"tasks\":[\"걷기\"]}|goal|1~100자로 적어 주세요",
			"기간 없음|{\"goal\":\"목표\",\"tasks\":[\"걷기\"]}|durationWeeks|4주, 12주, 20주 중에서 골라 주세요",
			"기간 8주|{\"goal\":\"목표\",\"durationWeeks\":8,\"tasks\":[\"걷기\"]}|durationWeeks|4주, 12주, 20주 중에서 골라 주세요",
			"할 일 없음|{\"goal\":\"목표\",\"durationWeeks\":4}|tasks|할 일을 1~3개 적어 주세요",
			"할 일 0개|{\"goal\":\"목표\",\"durationWeeks\":4,\"tasks\":[]}|tasks|할 일을 1~3개 적어 주세요",
			"할 일 4개|{\"goal\":\"목표\",\"durationWeeks\":4,\"tasks\":[\"a\",\"b\",\"c\",\"d\"]}|tasks|할 일을 1~3개 적어 주세요",
			"둘째 할 일 31자|{\"goal\":\"목표\",\"durationWeeks\":4,\"tasks\":[\"걷기\",\"" + "가가가가가가가가가가가가가가가가가가가가가가가가가가가가가가가" + "\"]}|tasks[1]|1~30자로 적어 주세요",
			"첫 할 일 공백뿐|{\"goal\":\"목표\",\"durationWeeks\":4,\"tasks\":[\" \",\"걷기\"]}|tasks[0]|1~30자로 적어 주세요",
			"셋째 할 일 null|{\"goal\":\"목표\",\"durationWeeks\":4,\"tasks\":[\"a\",\"b\",null]}|tasks[2]|1~30자로 적어 주세요" })
	void 잘못된_칸은_400_VALIDATION_ERROR와_칸_이름을_준다(String name, String json, String field, String reason)
			throws Exception {
		create(user("COACHEE", "ACTIVE"), json)
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
				.andExpect(jsonPath("$.fieldErrors", hasSize(1)))
				.andExpect(jsonPath("$.fieldErrors[0].field").value(field))
				.andExpect(jsonPath("$.fieldErrors[0].reason").value(reason));
		expectNoPlan();
	}

	// JSON 안의 \\u 표기로 보내 실제 보이지 않는 글자가 서버에 닿게 한다
	@ParameterizedTest(name = "{0}")
	@CsvSource(delimiter = '|', value = {
			"목표가 폭 없는 공백뿐|{\"goal\":\"\\u200B\",\"durationWeeks\":4,\"tasks\":[\"걷기\"]}|goal",
			"목표에 한글 채움 글자만|{\"goal\":\"\\u3164\\u3164\",\"durationWeeks\":4,\"tasks\":[\"걷기\"]}|goal",
			"목표 가운데 제어 글자|{\"goal\":\"매일\\u0007걷기\",\"durationWeeks\":4,\"tasks\":[\"걷기\"]}|goal",
			"목표 가운데 줄바꿈|{\"goal\":\"매일\\n걷기\",\"durationWeeks\":4,\"tasks\":[\"걷기\"]}|goal",
			"둘째 할 일이 폭 없는 공백뿐|{\"goal\":\"목표\",\"durationWeeks\":4,\"tasks\":[\"걷기\",\"\\u200B\"]}|tasks[1]",
			"첫 할 일에 섞인 방향 표시|{\"goal\":\"목표\",\"durationWeeks\":4,\"tasks\":[\"걷\\u202E기\"]}|tasks[0]",
			"목표가 ZWJ뿐|{\"goal\":\"\\u200D\",\"durationWeeks\":4,\"tasks\":[\"걷기\"]}|goal",
			"둘째 할 일이 ZWJ뿐|{\"goal\":\"목표\",\"durationWeeks\":4,\"tasks\":[\"걷기\",\"\\u200D\"]}|tasks[1]",
			"첫 할 일이 태그 글자로 시작|{\"goal\":\"목표\",\"durationWeeks\":4,\"tasks\":[\"\\uDB40\\uDC67걷기\"]}|tasks[0]",
			"이모지 옆 폭 없는 공백|{\"goal\":\"목표\",\"durationWeeks\":4,\"tasks\":[\"\\uD83C\\uDFC3\\u200B달리기\"]}|tasks[0]",
			"셋째 할 일에 섞인 한글 채움|{\"goal\":\"목표\",\"durationWeeks\":4,\"tasks\":[\"a\",\"b\",\"물\\uFFA0마시기\"]}|tasks[2]" })
	void 보이지_않는_글자가_있으면_400_VALIDATION_ERROR다(String name, String json, String field) throws Exception {
		create(user("COACHEE", "ACTIVE"), json)
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
				.andExpect(jsonPath("$.fieldErrors", hasSize(1)))
				.andExpect(jsonPath("$.fieldErrors[0].field").value(field))
				.andExpect(jsonPath("$.fieldErrors[0].reason").value("보이지 않는 글자는 쓸 수 없어요"));
		expectNoPlan();
	}

	@Test
	void 목표와_할_일에는_ZWJ_이모지와_깃발_이모지를_쓸_수_있다() throws Exception {
		String runner = "\uD83C\uDFC3\u200D\u2642\uFE0F 달리기";
		String family = "\uD83D\uDC68\u200D\uD83D\uDC69\u200D\uD83D\uDC67 저녁";
		String england = "\uD83C\uDFF4\uDB40\uDC67\uDB40\uDC62\uDB40\uDC65\uDB40\uDC6E\uDB40\uDC67\uDB40\uDC7F 축구";

		create(user("COACHEE", "ACTIVE"), "{\"goal\":\"" + runner + "\",\"durationWeeks\":4,\"tasks\":[\"걷기\",\""
				+ runner + "\",\"" + family + "\"]}")
				.andExpect(status().isCreated())
				.andExpect(jsonPath("$.goal").value(runner))
				.andExpect(jsonPath("$.tasks[1].title").value(runner))
				.andExpect(jsonPath("$.tasks[2].title").value(family));
		create(user("COACHEE", "ACTIVE"), "{\"goal\":\"목표\",\"durationWeeks\":4,\"tasks\":[\"" + england + "\"]}")
				.andExpect(status().isCreated())
				.andExpect(jsonPath("$.tasks[0].title").value(england));
	}

	@Test
	void 목표가_101자이고_보이지_않는_글자도_있으면_같은_칸에_오류_두_개를_준다() throws Exception {
		create(user("COACHEE", "ACTIVE"), "{\"goal\":\"" + "가".repeat(100) + "\\u200B\",\"durationWeeks\":4,"
				+ "\"tasks\":[\"걷기\"]}")
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
				.andExpect(jsonPath("$.fieldErrors", hasSize(2)))
				.andExpect(jsonPath("$.fieldErrors[0].field").value("goal"))
				.andExpect(jsonPath("$.fieldErrors[0].reason").value("1~100자로 적어 주세요"))
				.andExpect(jsonPath("$.fieldErrors[1].field").value("goal"))
				.andExpect(jsonPath("$.fieldErrors[1].reason").value("보이지 않는 글자는 쓸 수 없어요"));
		expectNoPlan();
	}

	@Test
	void 목표_101자는_400이고_앞뒤_공백을_지워_100자면_통과한다() throws Exception {
		long id = user("COACHEE", "ACTIVE");
		create(id, "{\"goal\":\"" + "가".repeat(101) + "\",\"durationWeeks\":4,\"tasks\":[\"걷기\"]}")
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.fieldErrors[0].field").value("goal"))
				.andExpect(jsonPath("$.fieldErrors[0].reason").value("1~100자로 적어 주세요"));

		create(id, "{\"goal\":\"  " + "가".repeat(100) + "  \",\"durationWeeks\":20,\"tasks\":[\" " + "나".repeat(30)
				+ " \"]}")
				.andExpect(status().isCreated())
				.andExpect(jsonPath("$.goal").value("가".repeat(100)))
				.andExpect(jsonPath("$.totalDays").value(140))
				.andExpect(jsonPath("$.tasks[0].title").value("나".repeat(30)));
	}

	@Test
	void 여러_칸이_틀리면_모두_알려_준다() throws Exception {
		create(user("COACHEE", "ACTIVE"), "{\"goal\":\"\",\"durationWeeks\":5,\"tasks\":[\"" + GOAL_31 + "\"]}")
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.fieldErrors[*].field")
						.value(contains("durationWeeks", "goal", "tasks[0]")));
	}

	@Test
	void 깨진_JSON은_400이고_칸_오류는_비어_있다() throws Exception {
		create(user("COACHEE", "ACTIVE"), "{\"goal\":")
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
				.andExpect(jsonPath("$.fieldErrors", hasSize(0)));
	}

	@Test
	void 코치가_내면_403_FORBIDDEN이다() throws Exception {
		expectError(create(user("COACH", "ACTIVE"), VALID), ErrorCode.FORBIDDEN);
		expectNoPlan();
	}

	@ParameterizedTest
	@CsvSource({ "NAME_REQUIRED", "PENDING" })
	void 승인_전_사용자가_내면_403_SIGNUP_NOT_APPROVED다(String status) throws Exception {
		expectError(create(user("COACHEE", status), VALID), ErrorCode.SIGNUP_NOT_APPROVED);
		expectNoPlan();
	}

	@Test
	void 토큰_없이_내면_401이다() throws Exception {
		expectError(mockMvc.perform(post("/api/plans").contentType(MediaType.APPLICATION_JSON).content(VALID)),
				ErrorCode.UNAUTHORIZED);
	}

	@Test
	void 계획이_없으면_current는_null과_false다() throws Exception {
		read(user("COACHEE", "ACTIVE"), "/api/plans/current")
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.plan").isEmpty())
				.andExpect(jsonPath("$.todayRecorded").value(false));
	}

	@Test
	void current는_지우지_않은_내_계획_중_가장_최근_것을_준다() throws Exception {
		long me = user("COACHEE", "ACTIVE");
		long other = user("COACHEE", "ACTIVE");
		plan(me, "STOPPED", "2026-10-01", "2026-09-29T10:00:00+09:00");
		long latest = plan(me, "APPROVED", "2026-11-20", "2026-11-18T10:00:00+09:00");
		jdbc.update("UPDATE plans SET deleted_at = now() WHERE id = ?",
				plan(me, "PENDING", null, "2026-11-23T10:00:00+09:00"));
		plan(other, "PENDING", null, "2026-11-24T09:00:00+09:00");
		jdbc.update("INSERT INTO plan_tasks (plan_id, position, title, created_at, updated_at) "
				+ "VALUES (?, 1, '30분 걷기', now(), now())", latest);

		read(me, "/api/plans/current")
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.plan.id").value(latest))
				.andExpect(jsonPath("$.plan.phase").value("IN_PROGRESS"))
				.andExpect(jsonPath("$.plan.dayNumber").value(5))
				.andExpect(jsonPath("$.plan.tasks[0].title").value("30분 걷기"))
				.andExpect(jsonPath("$.todayRecorded").value(false));
	}

	@Test
	void 다른_사람의_계획만_있으면_current는_null이다() throws Exception {
		plan(user("COACHEE", "ACTIVE"), "PENDING", null, "2026-11-24T09:00:00+09:00");

		read(user("COACHEE", "ACTIVE"), "/api/plans/current")
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.plan").isEmpty());
	}

	@Test
	void 목록은_지우지_않은_내_완료와_중단_계획을_최근_순으로_준다() throws Exception {
		long me = user("COACHEE", "ACTIVE");
		long completed = plan(me, "COMPLETED", "2026-06-01", "2026-05-29T10:00:00+09:00");
		long stopped = plan(me, "STOPPED", "2026-08-01", "2026-07-30T10:00:00+09:00");
		jdbc.update("UPDATE plans SET deleted_at = now() WHERE id = ?",
				plan(me, "COMPLETED", "2026-09-01", "2026-08-30T10:00:00+09:00"));
		plan(me, "REVIEWED", "2026-10-01", "2026-09-29T10:00:00+09:00");
		plan(me, "PENDING", null, "2026-11-23T10:00:00+09:00");
		plan(user("COACHEE", "ACTIVE"), "COMPLETED", "2026-07-01", "2026-06-29T10:00:00+09:00");

		read(me, "/api/plans")
				.andExpect(status().isOk())
				.andExpect(jsonPath("$[*].id").value(contains((int) stopped, (int) completed)))
				.andExpect(jsonPath("$[0].goal").value("목표"))
				.andExpect(jsonPath("$[0].durationWeeks").value(4))
				.andExpect(jsonPath("$[0].phase").value("STOPPED"))
				.andExpect(jsonPath("$[0].startDate").value("2026-08-01"))
				.andExpect(jsonPath("$[0].endDate").value("2026-08-28"))
				.andExpect(jsonPath("$[0].recordedDays").value(0))
				.andExpect(jsonPath("$[1].phase").value("COMPLETED"));
	}

	@Test
	void 지난_계획이_없으면_빈_목록이다() throws Exception {
		read(user("COACHEE", "ACTIVE"), "/api/plans")
				.andExpect(status().isOk())
				.andExpect(jsonPath("$", hasSize(0)));
	}

	@Test
	void 내_계획은_하나를_볼_수_있다() throws Exception {
		long me = user("COACHEE", "ACTIVE");
		long planId = plan(me, "COMPLETED", "2026-06-01", "2026-05-29T10:00:00+09:00");

		read(me, "/api/plans/" + planId)
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.id").value(planId))
				.andExpect(jsonPath("$.phase").value("COMPLETED"))
				.andExpect(jsonPath("$.createdAt").value("2026-05-29T10:00:00+09:00"));
	}

	@Test
	void 코치는_피코칭자의_계획을_볼_수_있다() throws Exception {
		long planId = plan(user("COACHEE", "ACTIVE"), "PENDING", null, "2026-11-24T09:00:00+09:00");

		read(user("COACH", "ACTIVE"), "/api/plans/" + planId)
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.id").value(planId))
				.andExpect(jsonPath("$.phase").value("PENDING"));
	}

	@Test
	void 다른_피코칭자의_계획은_404_NOT_FOUND다() throws Exception {
		long planId = plan(user("COACHEE", "ACTIVE"), "PENDING", null, "2026-11-24T09:00:00+09:00");

		expectError(read(user("COACHEE", "ACTIVE"), "/api/plans/" + planId), ErrorCode.NOT_FOUND);
	}

	@ParameterizedTest
	@CsvSource({ "COACHEE", "COACH" })
	void 없거나_지운_계획은_404_NOT_FOUND다(String role) throws Exception {
		long owner = user("COACHEE", "ACTIVE");
		long planId = plan(owner, "PENDING", null, "2026-11-24T09:00:00+09:00");
		jdbc.update("UPDATE plans SET deleted_at = now() WHERE id = ?", planId);
		long reader = role.equals("COACH") ? user("COACH", "ACTIVE") : owner;

		expectError(read(reader, "/api/plans/" + planId), ErrorCode.NOT_FOUND);
		expectError(read(reader, "/api/plans/" + (planId + 1000)), ErrorCode.NOT_FOUND);
	}

	@ParameterizedTest
	@CsvSource({ "/api/plans/current", "/api/plans" })
	void 코치가_피코칭자_조회를_부르면_403_FORBIDDEN이다(String path) throws Exception {
		expectError(read(user("COACH", "ACTIVE"), path), ErrorCode.FORBIDDEN);
	}

	@ParameterizedTest
	@CsvSource({ "NAME_REQUIRED", "PENDING" })
	void 승인_전_사용자가_조회하면_403_SIGNUP_NOT_APPROVED다(String status) throws Exception {
		long id = user("COACHEE", status);
		long planId = plan(id, "PENDING", null, "2026-11-24T09:00:00+09:00");

		expectError(read(id, "/api/plans/current"), ErrorCode.SIGNUP_NOT_APPROVED);
		expectError(read(id, "/api/plans"), ErrorCode.SIGNUP_NOT_APPROVED);
		expectError(read(id, "/api/plans/" + planId), ErrorCode.SIGNUP_NOT_APPROVED);
	}

	@ParameterizedTest
	@CsvSource({ "/api/plans/current", "/api/plans", "/api/plans/1" })
	void 토큰_없이_조회하면_401이다(String path) throws Exception {
		expectError(mockMvc.perform(get(path)), ErrorCode.UNAUTHORIZED);
	}

	@Test
	void 코치는_승인_대기_목록을_오래_기다린_순으로_본다() throws Exception {
		long owner = user("COACHEE", "ACTIVE");
		long late = plan(owner, "PENDING", null, "2026-11-24T09:00:00+09:00");
		long early = plan(user("COACHEE", "ACTIVE"), "PENDING", null, "2026-11-23T09:00:00+09:00");
		plan(user("COACHEE", "ACTIVE"), "APPROVED", "2026-11-25", "2026-11-20T09:00:00+09:00");
		jdbc.update("INSERT INTO plan_tasks (plan_id, position, title, created_at, updated_at) "
				+ "VALUES (?, 1, '30분 걷기', now(), now())", late);
		jdbc.update("INSERT INTO plan_rejections (plan_id, reason, created_at, updated_at) "
				+ "VALUES (?, '다시', now(), now())", late);

		read(user("COACH", "ACTIVE"), "/api/coach/plans/pending")
				.andExpect(status().isOk())
				.andExpect(jsonPath("$[*].planId", contains((int) early, (int) late)))
				.andExpect(jsonPath("$[0].resubmitted").value(false))
				.andExpect(jsonPath("$[0].tasks", hasSize(0)))
				.andExpect(jsonPath("$[1].planId").value(late))
				.andExpect(jsonPath("$[1].userId").value(owner))
				.andExpect(jsonPath("$[1].realName").value("김민지"))
				.andExpect(jsonPath("$[1].goal").value("목표"))
				.andExpect(jsonPath("$[1].durationWeeks").value(4))
				.andExpect(jsonPath("$[1].tasks[0].id").isNumber())
				.andExpect(jsonPath("$[1].tasks[0].position").value(1))
				.andExpect(jsonPath("$[1].tasks[0].title").value("30분 걷기"))
				.andExpect(jsonPath("$[1].submittedAt").value("2026-11-24T09:00:00+09:00"))
				.andExpect(jsonPath("$[1].resubmitted").value(true));
	}

	@Test
	void 승인_대기가_없으면_빈_목록이다() throws Exception {
		read(user("COACH", "ACTIVE"), "/api/coach/plans/pending")
				.andExpect(status().isOk())
				.andExpect(jsonPath("$", hasSize(0)));
	}

	@Test
	void 피코칭자가_승인_대기_목록을_부르면_403_FORBIDDEN이다() throws Exception {
		expectError(read(user("COACHEE", "ACTIVE"), "/api/coach/plans/pending"), ErrorCode.FORBIDDEN);
	}

	@Test
	void 코치가_승인하면_다음_날_시작하는_계획을_준다() throws Exception {
		Mockito.when(clock.instant()).thenReturn(Instant.parse("2026-11-25T12:00:00Z"));
		long planId = plan(user("COACHEE", "ACTIVE"), "PENDING", null, "2026-11-24T09:00:00+09:00");

		approve(user("COACH", "ACTIVE"), planId)
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.id").value(planId))
				.andExpect(jsonPath("$.phase").value("APPROVED"))
				.andExpect(jsonPath("$.startDate").value("2026-11-26"))
				.andExpect(jsonPath("$.endDate").value("2026-12-23"))
				.andExpect(jsonPath("$.dayNumber").doesNotExist());
		assertThat(jdbc.queryForObject("SELECT approved_at FROM plans WHERE id = ?", OffsetDateTime.class, planId))
				.isEqualTo(OffsetDateTime.parse("2026-11-25T21:00:00+09:00"));
	}

	@Test
	void 승인_대기가_아닌_계획을_승인하면_409_PLAN_NOT_PENDING이다() throws Exception {
		long planId = plan(user("COACHEE", "ACTIVE"), "APPROVED", "2026-11-25", "2026-11-20T09:00:00+09:00");

		expectError(approve(user("COACH", "ACTIVE"), planId), ErrorCode.PLAN_NOT_PENDING);
	}

	@Test
	void 없거나_지운_계획을_승인하면_404_NOT_FOUND다() throws Exception {
		long planId = plan(user("COACHEE", "ACTIVE"), "PENDING", null, "2026-11-24T09:00:00+09:00");
		jdbc.update("UPDATE plans SET deleted_at = now() WHERE id = ?", planId);
		long coach = user("COACH", "ACTIVE");

		expectError(approve(coach, planId), ErrorCode.NOT_FOUND);
		expectError(approve(coach, planId + 1000), ErrorCode.NOT_FOUND);
	}

	@Test
	void 피코칭자가_승인하면_403_FORBIDDEN이고_그대로다() throws Exception {
		long me = user("COACHEE", "ACTIVE");
		long planId = plan(me, "PENDING", null, "2026-11-24T09:00:00+09:00");

		expectError(approve(me, planId), ErrorCode.FORBIDDEN);
		assertThat(jdbc.queryForObject("SELECT status FROM plans WHERE id = ?", String.class, planId))
				.isEqualTo("PENDING");
	}

	@Test
	void 토큰_없이_승인하면_401이다() throws Exception {
		expectError(mockMvc.perform(post("/api/coach/plans/1/approve")), ErrorCode.UNAUTHORIZED);
	}

	private ResultActions approve(long userId, long planId) throws Exception {
		return mockMvc.perform(post("/api/coach/plans/" + planId + "/approve")
				.header(HttpHeaders.AUTHORIZATION, "Bearer " + accessTokenProvider.issue(userId)));
	}

	private ResultActions read(long userId, String path) throws Exception {
		return mockMvc.perform(get(path)
				.header(HttpHeaders.AUTHORIZATION, "Bearer " + accessTokenProvider.issue(userId)));
	}

	/** 4주 계획. startDate가 있으면 종료일과 승인 시각(시작 전날 19시)을 채운다. */
	private long plan(long userId, String status, String startDate, String createdAt) {
		LocalDate start = startDate == null ? null : LocalDate.parse(startDate);
		OffsetDateTime at = OffsetDateTime.parse(createdAt);
		return jdbc.queryForObject("""
				INSERT INTO plans (user_id, goal, duration_weeks, status, approved_at, start_date, end_date,
				    created_at, updated_at, submitted_at)
				VALUES (?, '목표', 4, ?, ?, ?, ?, ?, ?, ?) RETURNING id""", Long.class, userId, status,
				start == null ? null : start.minusDays(1).atTime(19, 0).atOffset(at.getOffset()),
				start, start == null ? null : start.plusDays(27), at, at, at);
	}

	private ResultActions create(long userId, String json) throws Exception {
		return mockMvc.perform(post("/api/plans")
				.header(HttpHeaders.AUTHORIZATION, "Bearer " + accessTokenProvider.issue(userId))
				.contentType(MediaType.APPLICATION_JSON)
				.content(json));
	}

	private long user(String role, String status) {
		return jdbc.queryForObject("""
				INSERT INTO users (role, status, real_name, provider, provider_user_id, created_at, updated_at)
				VALUES (?, ?, CASE WHEN ? = 'NAME_REQUIRED' THEN NULL ELSE '김민지' END, 'KAKAO',
				    gen_random_uuid()::text, now(), now()) RETURNING id""",
				Long.class, role, status, status);
	}

	private void expectNoPlan() {
		assertThat(jdbc.queryForObject("SELECT count(*) FROM plans", Integer.class)).isZero();
	}

	private void expectError(ResultActions result, ErrorCode code) throws Exception {
		result.andExpect(status().is(code.getStatus().value()))
				.andExpect(jsonPath("$.code").value(code.name()))
				.andExpect(jsonPath("$.message").value(code.getMessage()))
				.andExpect(jsonPath("$.fieldErrors", hasSize(0)));
	}

}
