package com.kompass.plan;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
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

/** 계획 작성, 조회, 승인, 반려, 재제출, 중단 API를 실제 토큰으로 시험한다. */
@IntegrationTest
class PlanApiTest {

	private static final String VALID = """
			{"goal":"매일 30분 걸어서 체력을 기른다","durationWeeks":4,"tasks":["30분 걷기","물 2L 마시기"]}""";

	private static final String REASON = """
			{"reason":"할 일을 더 구체적으로"}""";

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
			"목표 없음|{\"durationWeeks\":4,\"tasks\":[\"걷기\"]}|goal|목표를 적어 주세요",
			"목표 공백뿐|{\"goal\":\"  \\u3000 \",\"durationWeeks\":4,\"tasks\":[\"걷기\"]}|goal|목표를 적어 주세요",
			"기간 없음|{\"goal\":\"목표\",\"tasks\":[\"걷기\"]}|durationWeeks|4주, 12주, 20주 중에서 골라 주세요",
			"기간 8주|{\"goal\":\"목표\",\"durationWeeks\":8,\"tasks\":[\"걷기\"]}|durationWeeks|4주, 12주, 20주 중에서 골라 주세요",
			"할 일 없음|{\"goal\":\"목표\",\"durationWeeks\":4}|tasks|할 일을 1~3개 적어 주세요",
			"할 일 0개|{\"goal\":\"목표\",\"durationWeeks\":4,\"tasks\":[]}|tasks|할 일을 1~3개 적어 주세요",
			"할 일 4개|{\"goal\":\"목표\",\"durationWeeks\":4,\"tasks\":[\"a\",\"b\",\"c\",\"d\"]}|tasks|할 일을 1~3개 적어 주세요",
			"둘째 할 일 31자|{\"goal\":\"목표\",\"durationWeeks\":4,\"tasks\":[\"걷기\",\"" + "가가가가가가가가가가가가가가가가가가가가가가가가가가가가가가가" + "\"]}|tasks[1]|할 일은 30자까지 쓸 수 있어요",
			"첫 할 일 공백뿐|{\"goal\":\"목표\",\"durationWeeks\":4,\"tasks\":[\" \",\"걷기\"]}|tasks[0]|할 일을 적어 주세요",
			"셋째 할 일 null|{\"goal\":\"목표\",\"durationWeeks\":4,\"tasks\":[\"a\",\"b\",null]}|tasks[2]|할 일을 적어 주세요" })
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
				.andExpect(jsonPath("$.fieldErrors[0].reason").value("목표는 100자까지 쓸 수 있어요"))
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
				.andExpect(jsonPath("$.fieldErrors[0].reason").value("목표는 100자까지 쓸 수 있어요"));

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
				.andExpect(jsonPath("$.todayRecorded").value(false))
				.andExpect(jsonPath("$.yesterdayRecorded").value(false));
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

	@Test
	void 코치가_반려하면_사유가_맨_앞에_붙은_반려_계획을_준다() throws Exception {
		long planId = plan(user("COACHEE", "ACTIVE"), "PENDING", null, "2026-11-23T09:00:00+09:00");
		rejection(planId, "예전 사유", "2026-11-23T10:00:00+09:00");

		reject(user("COACH", "ACTIVE"), planId, "{\"reason\":\"  할 일을 더 구체적으로 적어 주세요 \"}")
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.id").value(planId))
				.andExpect(jsonPath("$.phase").value("REJECTED"))
				.andExpect(jsonPath("$.rejections", hasSize(2)))
				.andExpect(jsonPath("$.rejections[0].reason").value("할 일을 더 구체적으로 적어 주세요"))
				.andExpect(jsonPath("$.rejections[0].createdAt").value("2026-11-24T09:30:00+09:00"))
				.andExpect(jsonPath("$.rejections[1].reason").value("예전 사유"));
		assertThat(jdbc.queryForObject("SELECT status FROM plans WHERE id = ?", String.class, planId))
				.isEqualTo("REJECTED");
	}

	@ParameterizedTest(name = "{0}")
	@CsvSource(delimiter = '|', value = {
			"사유 없음|{}",
			"사유 null|{\"reason\":null}",
			"빈 사유|{\"reason\":\"\"}",
			"공백뿐|{\"reason\":\" \\u3000 \"}" })
	void 반려_사유가_비면_400이고_그대로다(String name, String json) throws Exception {
		expectRejectReasonError(json, "반려 사유를 적어 주세요");
	}

	@Test
	void 반려_사유_301자는_400이고_앞뒤_공백을_지워_300자면_통과한다() throws Exception {
		expectRejectReasonError("{\"reason\":\"" + "가".repeat(301) + "\"}", "반려 사유는 300자까지 쓸 수 있어요");

		long planId = plan(user("COACHEE", "ACTIVE"), "PENDING", null, "2026-11-23T09:00:00+09:00");
		reject(user("COACH", "ACTIVE"), planId, "{\"reason\":\"  " + "가".repeat(300) + "  \"}")
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.rejections[0].reason").value("가".repeat(300)));
	}

	@Test
	void 반려_사유는_가운데_줄바꿈과_이모지를_쓸_수_있고_앞뒤_줄바꿈은_지운다() throws Exception {
		long coach = user("COACH", "ACTIVE");
		String runner = "\uD83C\uDFC3\u200D\u2642\uFE0F";
		long planId = plan(user("COACHEE", "ACTIVE"), "PENDING", null, "2026-11-23T09:00:00+09:00");

		reject(coach, planId, "{\"reason\":\"\\n첫 줄\\n\\n둘째 줄 " + runner + "\\n\"}")
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.rejections[0].reason").value("첫 줄\n\n둘째 줄 " + runner));
	}

	@ParameterizedTest(name = "{0}")
	@CsvSource(delimiter = '|', value = {
			"가운데 CR|{\"reason\":\"첫 줄\\r\\n둘째 줄\"}",
			"가운데 탭|{\"reason\":\"첫\\t줄\"}",
			"폭 없는 공백|{\"reason\":\"사\\u200B유\"}",
			"한글 채움 글자뿐|{\"reason\":\"\\u3164\"}",
			"맨 앞 ZWJ|{\"reason\":\"\\u200D사유\"}" })
	void 반려_사유에_보이지_않는_글자가_있으면_400이고_그대로다(String name, String json) throws Exception {
		long planId = plan(user("COACHEE", "ACTIVE"), "PENDING", null, "2026-11-23T09:00:00+09:00");

		reject(user("COACH", "ACTIVE"), planId, json)
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
				.andExpect(jsonPath("$.fieldErrors", hasSize(1)))
				.andExpect(jsonPath("$.fieldErrors[0].field").value("reason"))
				.andExpect(jsonPath("$.fieldErrors[0].reason").value("보이지 않는 글자는 쓸 수 없어요"));
		assertThat(jdbc.queryForObject("SELECT status FROM plans WHERE id = ?", String.class, planId))
				.isEqualTo("PENDING");
	}

	@ParameterizedTest
	@CsvSource({ "APPROVED,2026-11-25", "REJECTED," })
	void 승인_대기가_아닌_계획을_반려하면_409_PLAN_NOT_PENDING이다(String status, String startDate) throws Exception {
		long planId = plan(user("COACHEE", "ACTIVE"), status, startDate, "2026-11-20T09:00:00+09:00");

		expectError(reject(user("COACH", "ACTIVE"), planId, REASON), ErrorCode.PLAN_NOT_PENDING);
		assertThat(jdbc.queryForObject("SELECT count(*) FROM plan_rejections", Integer.class)).isZero();
	}

	@Test
	void 없거나_지운_계획을_반려하면_404_NOT_FOUND다() throws Exception {
		long planId = plan(user("COACHEE", "ACTIVE"), "PENDING", null, "2026-11-24T09:00:00+09:00");
		jdbc.update("UPDATE plans SET deleted_at = now() WHERE id = ?", planId);
		long coach = user("COACH", "ACTIVE");

		expectError(reject(coach, planId, REASON), ErrorCode.NOT_FOUND);
		expectError(reject(coach, planId + 1000, REASON), ErrorCode.NOT_FOUND);
	}

	@Test
	void 피코칭자가_반려하면_403_FORBIDDEN이고_그대로다() throws Exception {
		long me = user("COACHEE", "ACTIVE");
		long planId = plan(me, "PENDING", null, "2026-11-24T09:00:00+09:00");

		expectError(reject(me, planId, REASON), ErrorCode.FORBIDDEN);
		assertThat(jdbc.queryForObject("SELECT status FROM plans WHERE id = ?", String.class, planId))
				.isEqualTo("PENDING");
	}

	@Test
	void 반려된_계획을_고쳐_내면_승인_대기로_돌아가고_할_일이_바뀐다() throws Exception {
		long me = user("COACHEE", "ACTIVE");
		long coach = user("COACH", "ACTIVE");
		long planId = createdPlanId(me, VALID);
		reject(coach, planId, REASON).andExpect(status().isOk());
		Mockito.when(clock.instant()).thenReturn(Instant.parse("2026-11-25T01:00:00Z"));

		resubmit(me, planId, """
				{"goal":" 매일 1시간 걷기 ","durationWeeks":12,"tasks":["1시간 걷기"," 물 2L ","스트레칭"]}""")
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.id").value(planId))
				.andExpect(jsonPath("$.phase").value("PENDING"))
				.andExpect(jsonPath("$.goal").value("매일 1시간 걷기"))
				.andExpect(jsonPath("$.durationWeeks").value(12))
				.andExpect(jsonPath("$.totalDays").value(84))
				.andExpect(jsonPath("$.tasks[*].title", contains("1시간 걷기", "물 2L", "스트레칭")))
				.andExpect(jsonPath("$.tasks[*].position", contains(1, 2, 3)))
				.andExpect(jsonPath("$.rejections", hasSize(1)))
				.andExpect(jsonPath("$.rejections[0].reason").value("할 일을 더 구체적으로"));
		// 예전 할 일 두 개는 지운 표시만 남는다
		assertThat(jdbc.queryForList("SELECT title FROM plan_tasks WHERE plan_id = ? AND deleted_at IS NOT NULL",
				String.class, planId)).containsExactlyInAnyOrder("30분 걷기", "물 2L 마시기");
		assertThat(jdbc.queryForObject("SELECT submitted_at FROM plans WHERE id = ?", OffsetDateTime.class, planId))
				.isEqualTo(OffsetDateTime.parse("2026-11-25T10:00:00+09:00"));
		read(coach, "/api/coach/plans/pending")
				.andExpect(jsonPath("$", hasSize(1)))
				.andExpect(jsonPath("$[0].planId").value(planId))
				.andExpect(jsonPath("$[0].goal").value("매일 1시간 걷기"))
				.andExpect(jsonPath("$[0].tasks", hasSize(3)))
				.andExpect(jsonPath("$[0].submittedAt").value("2026-11-25T10:00:00+09:00"))
				.andExpect(jsonPath("$[0].resubmitted").value(true));
	}

	@Test
	void 할_일_세_개를_세_개로_바꿔도_자리가_겹치지_않는다() throws Exception {
		long me = user("COACHEE", "ACTIVE");
		String three = """
				{"goal":"목표","durationWeeks":4,"tasks":["a","b","c"]}""";
		long planId = createdPlanId(me, three);
		reject(user("COACH", "ACTIVE"), planId, REASON).andExpect(status().isOk());

		resubmit(me, planId, three.replace("\"a\"", "\"d\""))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.tasks[*].title", contains("d", "b", "c")));
		assertThat(jdbc.queryForObject("SELECT count(*) FROM plan_tasks WHERE plan_id = ?", Integer.class, planId))
				.isEqualTo(6);
	}

	@Test
	void 반려_재제출_반려면_반려_이력_두_개가_최근_것부터_나온다() throws Exception {
		long me = user("COACHEE", "ACTIVE");
		long coach = user("COACH", "ACTIVE");
		long planId = createdPlanId(me, VALID);
		reject(coach, planId, "{\"reason\":\"첫 반려\"}").andExpect(status().isOk());
		Mockito.when(clock.instant()).thenReturn(Instant.parse("2026-11-25T00:30:00Z"));
		resubmit(me, planId, VALID).andExpect(status().isOk());
		Mockito.when(clock.instant()).thenReturn(Instant.parse("2026-11-26T00:30:00Z"));

		reject(coach, planId, "{\"reason\":\"두 번째 반려\"}")
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.rejections[*].reason", contains("두 번째 반려", "첫 반려")));
	}

	@Test
	void 잘못된_재제출은_400이고_그대로다() throws Exception {
		long me = user("COACHEE", "ACTIVE");
		long planId = plan(me, "REJECTED", null, "2026-11-23T09:00:00+09:00");

		resubmit(me, planId, """
				{"goal":"목표","durationWeeks":4,"tasks":["a","b","c","d"]}""")
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
				.andExpect(jsonPath("$.fieldErrors[0].field").value("tasks"))
				.andExpect(jsonPath("$.fieldErrors[0].reason").value("할 일을 1~3개 적어 주세요"));
		assertThat(jdbc.queryForObject("SELECT status FROM plans WHERE id = ?", String.class, planId))
				.isEqualTo("REJECTED");
	}

	@Test
	void 남의_계획이나_없거나_지운_계획을_고쳐_내면_404_NOT_FOUND다() throws Exception {
		long me = user("COACHEE", "ACTIVE");
		long others = plan(user("COACHEE", "ACTIVE"), "REJECTED", null, "2026-11-23T09:00:00+09:00");
		long deleted = plan(me, "REJECTED", null, "2026-11-22T09:00:00+09:00");
		jdbc.update("UPDATE plans SET deleted_at = now() WHERE id = ?", deleted);

		expectError(resubmit(me, others, VALID), ErrorCode.NOT_FOUND);
		expectError(resubmit(me, deleted, VALID), ErrorCode.NOT_FOUND);
		expectError(resubmit(me, others + 1000, VALID), ErrorCode.NOT_FOUND);
		assertThat(jdbc.queryForObject("SELECT goal FROM plans WHERE id = ?", String.class, others)).isEqualTo("목표");
	}

	@ParameterizedTest
	@CsvSource({ "PENDING,", "APPROVED,2026-11-25" })
	void 반려되지_않은_계획을_고쳐_내면_409_PLAN_NOT_REJECTED다(String status, String startDate) throws Exception {
		long me = user("COACHEE", "ACTIVE");
		long planId = plan(me, status, startDate, "2026-11-20T09:00:00+09:00");

		expectError(resubmit(me, planId, VALID), ErrorCode.PLAN_NOT_REJECTED);
		assertThat(jdbc.queryForObject("SELECT goal FROM plans WHERE id = ?", String.class, planId)).isEqualTo("목표");
	}

	@Test
	void 코치가_고쳐_내면_403_FORBIDDEN이다() throws Exception {
		long planId = plan(user("COACHEE", "ACTIVE"), "REJECTED", null, "2026-11-23T09:00:00+09:00");

		expectError(resubmit(user("COACH", "ACTIVE"), planId, VALID), ErrorCode.FORBIDDEN);
	}

	// 지금은 11월 24일. 4주 계획이 11월 24일에 시작하면 오늘이 첫날이다
	@Test
	void 진행_중인_계획을_중단하면_STOPPED와_중단_시각을_준다() throws Exception {
		long me = user("COACHEE", "ACTIVE");
		long planId = plan(me, "APPROVED", "2026-11-24", "2026-11-20T09:00:00+09:00");

		stop(me, planId)
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.id").value(planId))
				.andExpect(jsonPath("$.phase").value("STOPPED"))
				.andExpect(jsonPath("$.dayNumber").isEmpty())
				.andExpect(jsonPath("$.stoppedAt").value("2026-11-24T09:30:00+09:00"));
		assertThat(jdbc.queryForObject("SELECT status FROM plans WHERE id = ?", String.class, planId))
				.isEqualTo("STOPPED");
	}

	@Test
	void 종료일_당일도_중단할_수_있다() throws Exception {
		long me = user("COACHEE", "ACTIVE");
		long planId = plan(me, "APPROVED", "2026-10-28", "2026-10-20T09:00:00+09:00");

		stop(me, planId).andExpect(status().isOk()).andExpect(jsonPath("$.phase").value("STOPPED"));
	}

	@Test
	void 중단한_뒤에는_새_계획을_쓸_수_있다() throws Exception {
		long me = user("COACHEE", "ACTIVE");
		long planId = plan(me, "APPROVED", "2026-11-20", "2026-11-10T09:00:00+09:00");
		stop(me, planId).andExpect(status().isOk());

		create(me, VALID).andExpect(status().isCreated());
	}

	// 내일 시작(승인됨), 종료 다음 날(복기 대기), 승인 대기, 반려
	@ParameterizedTest
	@CsvSource({ "APPROVED,2026-11-25", "APPROVED,2026-10-27", "PENDING,", "REJECTED," })
	void 진행_중이_아닌_계획을_중단하면_409_PLAN_NOT_STOPPABLE이다(String status, String startDate) throws Exception {
		long me = user("COACHEE", "ACTIVE");
		long planId = plan(me, status, startDate, "2026-10-20T09:00:00+09:00");

		expectError(stop(me, planId), ErrorCode.PLAN_NOT_STOPPABLE);
		assertThat(jdbc.queryForObject("SELECT status FROM plans WHERE id = ?", String.class, planId))
				.isEqualTo(status);
	}

	@Test
	void 남의_계획이나_없거나_지운_계획을_중단하면_404_NOT_FOUND다() throws Exception {
		long me = user("COACHEE", "ACTIVE");
		long others = plan(user("COACHEE", "ACTIVE"), "APPROVED", "2026-11-20", "2026-11-10T09:00:00+09:00");
		long deleted = plan(me, "APPROVED", "2026-11-20", "2026-11-10T09:00:00+09:00");
		jdbc.update("UPDATE plans SET deleted_at = now() WHERE id = ?", deleted);

		expectError(stop(me, others), ErrorCode.NOT_FOUND);
		expectError(stop(me, deleted), ErrorCode.NOT_FOUND);
		expectError(stop(me, others + 1000), ErrorCode.NOT_FOUND);
		assertThat(jdbc.queryForObject("SELECT status FROM plans WHERE id = ?", String.class, others))
				.isEqualTo("APPROVED");
	}

	@Test
	void 코치가_중단하면_403_FORBIDDEN이고_그대로다() throws Exception {
		long planId = plan(user("COACHEE", "ACTIVE"), "APPROVED", "2026-11-20", "2026-11-10T09:00:00+09:00");

		expectError(stop(user("COACH", "ACTIVE"), planId), ErrorCode.FORBIDDEN);
		assertThat(jdbc.queryForObject("SELECT status FROM plans WHERE id = ?", String.class, planId))
				.isEqualTo("APPROVED");
	}

	private ResultActions stop(long userId, long planId) throws Exception {
		return mockMvc.perform(post("/api/plans/" + planId + "/stop")
				.header(HttpHeaders.AUTHORIZATION, "Bearer " + accessTokenProvider.issue(userId)));
	}

	private void expectRejectReasonError(String json, String reason) throws Exception {
		long planId = plan(user("COACHEE", "ACTIVE"), "PENDING", null, "2026-11-23T09:00:00+09:00");

		reject(user("COACH", "ACTIVE"), planId, json)
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
				.andExpect(jsonPath("$.fieldErrors", hasSize(1)))
				.andExpect(jsonPath("$.fieldErrors[0].field").value("reason"))
				.andExpect(jsonPath("$.fieldErrors[0].reason").value(reason));
		assertThat(jdbc.queryForObject("SELECT status FROM plans WHERE id = ?", String.class, planId))
				.isEqualTo("PENDING");
	}

	private long createdPlanId(long userId, String json) throws Exception {
		create(userId, json).andExpect(status().isCreated());
		return jdbc.queryForObject("SELECT id FROM plans WHERE user_id = ?", Long.class, userId);
	}

	private ResultActions reject(long userId, long planId, String json) throws Exception {
		return mockMvc.perform(post("/api/coach/plans/" + planId + "/reject")
				.header(HttpHeaders.AUTHORIZATION, "Bearer " + accessTokenProvider.issue(userId))
				.contentType(MediaType.APPLICATION_JSON)
				.content(json));
	}

	private ResultActions resubmit(long userId, long planId, String json) throws Exception {
		return mockMvc.perform(put("/api/plans/" + planId)
				.header(HttpHeaders.AUTHORIZATION, "Bearer " + accessTokenProvider.issue(userId))
				.contentType(MediaType.APPLICATION_JSON)
				.content(json));
	}

	private long rejection(long planId, String reason, String createdAt) {
		OffsetDateTime at = OffsetDateTime.parse(createdAt);
		return jdbc.queryForObject("""
				INSERT INTO plan_rejections (plan_id, reason, created_at, updated_at)
				VALUES (?, ?, ?, ?) RETURNING id""", Long.class, planId, reason, at, at);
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
