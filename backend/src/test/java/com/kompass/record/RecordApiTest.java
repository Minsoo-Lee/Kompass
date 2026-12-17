package com.kompass.record;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.List;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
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

/** 하루 기록 저장과 조회 API를 실제 토큰으로 시험한다. 오늘은 2026-11-24(한국)이다. */
@IntegrationTest
class RecordApiTest {

	private static final String TODAY = "2026-11-24";

	@MockitoBean
	private Clock clock;

	@Autowired
	private MockMvc mockMvc;

	@Autowired
	private JdbcTemplate jdbc;

	@Autowired
	private AccessTokenProvider accessTokenProvider;

	private long me;

	@BeforeEach
	void 시계를_고정한다() {
		Mockito.when(clock.getZone()).thenReturn(ZoneId.of("Asia/Seoul"));
		setNow("2026-11-24T09:30:00+09:00");
		me = user("COACHEE");
	}

	@AfterEach
	void 사용자를_지운다() {
		jdbc.update("DELETE FROM users");
	}

	@ParameterizedTest
	@ValueSource(strings = { "2026-11-24", "2026-11-23" })
	void 오늘과_어제는_저장하고_Record를_준다(String date) throws Exception {
		long planId = plan(me, "APPROVED", "2026-11-20");
		List<Long> tasks = tasks(planId, 2);

		save(me, planId, date, body(tasks, List.of(7, 10), "  오늘은\n잘 걸었다 🙂  "))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.date").value(date))
				.andExpect(jsonPath("$.scores", hasSize(2)))
				.andExpect(jsonPath("$.scores[0].taskId").value(tasks.get(0)))
				.andExpect(jsonPath("$.scores[0].score").value(7))
				.andExpect(jsonPath("$.scores[1].taskId").value(tasks.get(1)))
				.andExpect(jsonPath("$.scores[1].score").value(10))
				.andExpect(jsonPath("$.comment").value("오늘은\n잘 걸었다 🙂"))
				.andExpect(jsonPath("$.updatedAt").value("2026-11-24T09:30:00+09:00"));
		assertThat(jdbc.queryForObject("SELECT count(*) FROM task_scores", Integer.class)).isEqualTo(2);
	}

	@ParameterizedTest
	@CsvSource({ "2026-11-20,2026-11-22", "2026-11-20,2026-11-25", "2026-11-24,2026-11-23" })
	void 그저께_내일_시작일_전은_400이다(String startDate, String date) throws Exception {
		long planId = plan(me, "APPROVED", startDate);
		List<Long> tasks = tasks(planId, 1);

		expectError(save(me, planId, date, body(tasks, List.of(5), "한마디")), ErrorCode.RECORD_DATE_NOT_ALLOWED);
		expectNoRecord();
	}

	@Test
	void 종료일_다음날에는_종료일만_기록할_수_있다() throws Exception {
		// 10월 27일 시작 4주 → 종료일 11월 23일(어제)
		long planId = plan(me, "APPROVED", "2026-10-27");
		List<Long> tasks = tasks(planId, 1);

		expectError(save(me, planId, TODAY, body(tasks, List.of(5), "한마디")), ErrorCode.RECORD_DATE_NOT_ALLOWED);
		save(me, planId, "2026-11-23", body(tasks, List.of(5), "한마디")).andExpect(status().isOk());
	}

	@Test
	void 같은_날짜는_덮어쓴다() throws Exception {
		long planId = plan(me, "APPROVED", "2026-11-20");
		List<Long> tasks = tasks(planId, 2);
		save(me, planId, TODAY, body(tasks, List.of(1, 2), "처음")).andExpect(status().isOk());

		setNow("2026-11-24T22:00:00+09:00");
		save(me, planId, TODAY, body(tasks.reversed(), List.of(9, 8), "고침"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.scores[0].score").value(8))
				.andExpect(jsonPath("$.scores[1].score").value(9))
				.andExpect(jsonPath("$.comment").value("고침"))
				.andExpect(jsonPath("$.updatedAt").value("2026-11-24T22:00:00+09:00"));
		assertThat(jdbc.queryForObject("SELECT count(*) FROM daily_records", Integer.class)).isOne();
		assertThat(jdbc.queryForList("SELECT score FROM task_scores ORDER BY plan_task_id", Integer.class))
				.containsExactly(8, 9);
	}

	@Test
	void 할_일_점수가_빠지면_SCORES_INCOMPLETE다() throws Exception {
		long planId = plan(me, "APPROVED", "2026-11-20");
		List<Long> tasks = tasks(planId, 2);

		expectError(save(me, planId, TODAY, body(tasks.subList(0, 1), List.of(5), "한마디")),
				ErrorCode.SCORES_INCOMPLETE);
		expectError(save(me, planId, TODAY, "{\"scores\":[],\"comment\":\"한마디\"}"), ErrorCode.SCORES_INCOMPLETE);
		expectNoRecord();
	}

	@Test
	void 다른_계획의_할_일이나_같은_할_일_두_번은_VALIDATION_ERROR다() throws Exception {
		long planId = plan(me, "APPROVED", "2026-11-20");
		List<Long> tasks = tasks(planId, 2);
		long otherTask = tasks(plan(user("COACHEE"), "APPROVED", "2026-11-20"), 1).getFirst();

		expectError(save(me, planId, TODAY, body(List.of(tasks.get(0), tasks.get(1), otherTask), List.of(1, 2, 3),
				"한마디")), ErrorCode.VALIDATION_ERROR);
		expectError(save(me, planId, TODAY, body(List.of(tasks.get(0), tasks.get(0)), List.of(1, 2), "한마디")),
				ErrorCode.VALIDATION_ERROR);
		expectNoRecord();
	}

	@ParameterizedTest
	@ValueSource(strings = { "-1", "11", "null" })
	void 점수는_0에서_10이다(String score) throws Exception {
		long planId = plan(me, "APPROVED", "2026-11-20");
		long task = tasks(planId, 1).getFirst();

		save(me, planId, TODAY, "{\"scores\":[{\"taskId\":" + task + ",\"score\":" + score + "}],\"comment\":\"한마디\"}")
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
				.andExpect(jsonPath("$.fieldErrors[0].field").value("scores[0].score"))
				.andExpect(jsonPath("$.fieldErrors[0].reason").value("0~10점으로 매겨 주세요"));
		expectNoRecord();
	}

	@Test
	void 점수_0과_10은_된다() throws Exception {
		long planId = plan(me, "APPROVED", "2026-11-20");
		save(me, planId, TODAY, body(tasks(planId, 2), List.of(0, 10), "한마디")).andExpect(status().isOk());
	}

	@ParameterizedTest
	@ValueSource(strings = { "", ",\"comment\":null", ",\"comment\":\"\"", ",\"comment\":\" \\n \"" })
	void 하루_한마디가_없거나_비면_400이다(String comment) throws Exception {
		long planId = plan(me, "APPROVED", "2026-11-20");
		long task = tasks(planId, 1).getFirst();

		expectCommentError(save(me, planId, TODAY, "{\"scores\":[{\"taskId\":" + task + ",\"score\":5}]" + comment + "}"),
				"하루 한마디를 1~300자로 적어 주세요");
	}

	@Test
	void 하루_한마디는_300자까지다() throws Exception {
		long planId = plan(me, "APPROVED", "2026-11-20");
		List<Long> tasks = tasks(planId, 1);

		expectCommentError(save(me, planId, TODAY, body(tasks, List.of(5), "가".repeat(301))),
				"하루 한마디를 1~300자로 적어 주세요");
		save(me, planId, TODAY, body(tasks, List.of(5), "가".repeat(300))).andExpect(status().isOk());
	}

	@Test
	void 하루_한마디에_보이지_않는_글자는_400이다() throws Exception {
		long planId = plan(me, "APPROVED", "2026-11-20");

		expectCommentError(save(me, planId, TODAY, body(tasks(planId, 1), List.of(5), "한\u200B마디")),
				"보이지 않는 글자는 쓸 수 없어요");
	}

	@ParameterizedTest
	@ValueSource(strings = { "PENDING", "REJECTED", "STOPPED", "REVIEWED", "COMPLETED" })
	void 승인된_계획이_아니면_PLAN_NOT_RECORDABLE이다(String status) throws Exception {
		long planId = plan(me, status, status.equals("PENDING") || status.equals("REJECTED") ? null : "2026-11-20");
		List<Long> tasks = tasks(planId, 1);

		expectError(save(me, planId, TODAY, body(tasks, List.of(5), "한마디")), ErrorCode.PLAN_NOT_RECORDABLE);
		expectNoRecord();
	}

	@Test
	void 남의_계획이나_지운_계획이나_없는_계획은_404다() throws Exception {
		long others = plan(user("COACHEE"), "APPROVED", "2026-11-20");
		List<Long> otherTasks = tasks(others, 1);
		long deleted = plan(me, "APPROVED", "2026-11-20");
		List<Long> deletedTasks = tasks(deleted, 1);
		jdbc.update("UPDATE plans SET deleted_at = now() WHERE id = ?", deleted);

		expectError(save(me, others, TODAY, body(otherTasks, List.of(5), "한마디")), ErrorCode.NOT_FOUND);
		expectError(save(me, deleted, TODAY, body(deletedTasks, List.of(5), "한마디")), ErrorCode.NOT_FOUND);
		expectError(save(me, others + deleted + 1000, TODAY, body(otherTasks, List.of(5), "한마디")),
				ErrorCode.NOT_FOUND);
		expectNoRecord();
	}

	@Test
	void 코치는_403이다() throws Exception {
		long planId = plan(me, "APPROVED", "2026-11-20");
		List<Long> tasks = tasks(planId, 1);

		expectError(save(user("COACH"), planId, TODAY, body(tasks, List.of(5), "한마디")), ErrorCode.FORBIDDEN);
		expectNoRecord();
	}

	@Test
	void 날짜_모양이_틀리면_400이다() throws Exception {
		long planId = plan(me, "APPROVED", "2026-11-20");
		save(me, planId, "2026-13-01", body(tasks(planId, 1), List.of(5), "한마디"))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));
	}

	@Test
	void 기록하면_recordedDays와_todayRecorded와_yesterdayRecorded가_바뀐다() throws Exception {
		long planId = plan(me, "APPROVED", "2026-11-20");
		List<Long> tasks = tasks(planId, 1);
		read(me, "/api/plans/current")
				.andExpect(jsonPath("$.todayRecorded").value(false))
				.andExpect(jsonPath("$.yesterdayRecorded").value(false))
				.andExpect(jsonPath("$.plan.recordedDays").value(0));

		save(me, planId, "2026-11-23", body(tasks, List.of(5), "어제")).andExpect(status().isOk());
		read(me, "/api/plans/current")
				.andExpect(jsonPath("$.todayRecorded").value(false))
				.andExpect(jsonPath("$.yesterdayRecorded").value(true))
				.andExpect(jsonPath("$.plan.recordedDays").value(1));

		save(me, planId, TODAY, body(tasks, List.of(5), "오늘")).andExpect(status().isOk());
		save(me, planId, TODAY, body(tasks, List.of(6), "오늘 고침")).andExpect(status().isOk());
		read(me, "/api/plans/current")
				.andExpect(jsonPath("$.todayRecorded").value(true))
				.andExpect(jsonPath("$.plan.recordedDays").value(2));
		read(me, "/api/plans/" + planId).andExpect(jsonPath("$.recordedDays").value(2));
	}

	@ParameterizedTest
	@CsvSource({ "2026-11-25,APPROVED", "2026-10-20,REVIEW_PENDING" })
	void 진행_중이_아니면_오늘_기록이_있어도_todayRecorded는_false다(String startDate, String phase) throws Exception {
		long planId = plan(me, "APPROVED", startDate);
		// 저장 API로는 기간 밖 날짜를 넣을 수 없으니 DB에 바로 넣는다
		record(planId, TODAY);

		read(me, "/api/plans/current")
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.plan.phase").value(phase))
				.andExpect(jsonPath("$.todayRecorded").value(false));
	}

	@Test
	void 지운_기록이_있는_날짜에_다시_저장하면_새_기록만_나온다() throws Exception {
		long planId = plan(me, "APPROVED", "2026-11-20");
		List<Long> tasks = tasks(planId, 2);
		save(me, planId, TODAY, body(tasks, List.of(1, 2), "지울 것")).andExpect(status().isOk());
		// v1에는 지우는 API가 없어 DB로 지운다
		jdbc.update("UPDATE daily_records SET deleted_at = now()");
		jdbc.update("UPDATE task_scores SET deleted_at = now()");

		save(me, planId, TODAY, body(tasks, List.of(7, 8), "새 기록"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.comment").value("새 기록"));

		read(me, "/api/plans/" + planId + "/records")
				.andExpect(jsonPath("$", hasSize(1)))
				.andExpect(jsonPath("$[0].scores", hasSize(2)))
				.andExpect(jsonPath("$[0].scores[0].score").value(7))
				.andExpect(jsonPath("$[0].scores[1].score").value(8))
				.andExpect(jsonPath("$[0].comment").value("새 기록"));
		assertThat(jdbc.queryForObject("SELECT count(*) FROM daily_records", Integer.class)).isEqualTo(2);
		assertThat(jdbc.queryForObject("SELECT count(*) FROM daily_records WHERE deleted_at IS NULL", Integer.class))
				.isEqualTo(1);
	}

	@Test
	void 지운_점수는_기록_조회에서_빠진다() throws Exception {
		long planId = plan(me, "APPROVED", "2026-11-20");
		List<Long> tasks = tasks(planId, 2);
		save(me, planId, TODAY, body(tasks, List.of(3, 4), "한마디")).andExpect(status().isOk());
		jdbc.update("UPDATE task_scores SET deleted_at = now() WHERE plan_task_id = ?", tasks.get(0));

		read(me, "/api/plans/" + planId + "/records")
				.andExpect(jsonPath("$", hasSize(1)))
				.andExpect(jsonPath("$[0].scores", hasSize(1)))
				.andExpect(jsonPath("$[0].scores[0].taskId").value(tasks.get(1)))
				.andExpect(jsonPath("$[0].scores[0].score").value(4));
	}

	@Test
	void 지난_계획_목록의_recordedDays는_계획마다_센다() throws Exception {
		long first = plan(me, "COMPLETED", "2026-09-01");
		long second = plan(me, "STOPPED", "2026-10-01");
		long third = plan(me, "COMPLETED", "2026-10-20");
		record(first, "2026-09-01");
		record(first, "2026-09-02");
		record(second, "2026-10-01");
		jdbc.update("UPDATE daily_records SET deleted_at = now() WHERE plan_id = ? AND record_date = '2026-09-02'", first);

		read(me, "/api/plans")
				.andExpect(status().isOk())
				.andExpect(jsonPath("$[?(@.id == " + first + ")].recordedDays").value(1))
				.andExpect(jsonPath("$[?(@.id == " + second + ")].recordedDays").value(1))
				.andExpect(jsonPath("$[?(@.id == " + third + ")].recordedDays").value(0));
	}

	@Test
	void 기록을_날짜순으로_주고_점수는_할_일_순서다() throws Exception {
		long planId = plan(me, "APPROVED", "2026-11-20");
		// id 순서와 position 순서를 다르게 만든다
		long second = task(planId, 2);
		long first = task(planId, 1);
		save(me, planId, TODAY, body(List.of(second, first), List.of(9, 1), "오늘")).andExpect(status().isOk());
		setNow("2026-11-24T10:00:00+09:00");
		save(me, planId, "2026-11-23", body(List.of(first, second), List.of(3, 4), "어제")).andExpect(status().isOk());
		long deleted = record(planId, "2026-11-21");
		jdbc.update("UPDATE daily_records SET deleted_at = now() WHERE id = ?", deleted);
		record(plan(me, "COMPLETED", "2026-09-01"), "2026-09-01");

		read(me, "/api/plans/" + planId + "/records")
				.andExpect(status().isOk())
				.andExpect(jsonPath("$", hasSize(2)))
				.andExpect(jsonPath("$[0].date").value("2026-11-23"))
				.andExpect(jsonPath("$[0].scores", hasSize(2)))
				.andExpect(jsonPath("$[0].scores[0].taskId").value(first))
				.andExpect(jsonPath("$[0].scores[0].score").value(3))
				.andExpect(jsonPath("$[0].scores[1].taskId").value(second))
				.andExpect(jsonPath("$[0].scores[1].score").value(4))
				.andExpect(jsonPath("$[0].comment").value("어제"))
				.andExpect(jsonPath("$[0].updatedAt").value("2026-11-24T10:00:00+09:00"))
				.andExpect(jsonPath("$[1].date").value(TODAY))
				.andExpect(jsonPath("$[1].scores[0].taskId").value(first))
				.andExpect(jsonPath("$[1].scores[0].score").value(1))
				.andExpect(jsonPath("$[1].scores[1].taskId").value(second))
				.andExpect(jsonPath("$[1].scores[1].score").value(9))
				.andExpect(jsonPath("$[1].comment").value("오늘"))
				.andExpect(jsonPath("$[1].updatedAt").value("2026-11-24T09:30:00+09:00"));
	}

	@Test
	void 기록이_없는_계획은_빈_배열이다() throws Exception {
		long planId = plan(me, "PENDING", null);
		tasks(planId, 1);

		read(me, "/api/plans/" + planId + "/records")
				.andExpect(status().isOk())
				.andExpect(jsonPath("$", hasSize(0)));
	}

	@Test
	void 코치는_피코칭자의_기록을_볼_수_있다() throws Exception {
		long planId = plan(me, "APPROVED", "2026-11-20");
		List<Long> tasks = tasks(planId, 1);
		save(me, planId, TODAY, body(tasks, List.of(6), "한마디")).andExpect(status().isOk());

		read(user("COACH"), "/api/plans/" + planId + "/records")
				.andExpect(status().isOk())
				.andExpect(jsonPath("$", hasSize(1)))
				.andExpect(jsonPath("$[0].scores[0].score").value(6))
				.andExpect(jsonPath("$[0].comment").value("한마디"));
	}

	@Test
	void 남의_계획이나_지운_계획이나_없는_계획의_기록은_404다() throws Exception {
		long others = plan(user("COACHEE"), "APPROVED", "2026-11-20");
		record(others, "2026-11-23");
		long deleted = plan(me, "APPROVED", "2026-11-20");
		record(deleted, "2026-11-23");
		jdbc.update("UPDATE plans SET deleted_at = now() WHERE id = ?", deleted);

		expectError(read(me, "/api/plans/" + others + "/records"), ErrorCode.NOT_FOUND);
		expectError(read(me, "/api/plans/" + deleted + "/records"), ErrorCode.NOT_FOUND);
		expectError(read(user("COACH"), "/api/plans/" + deleted + "/records"), ErrorCode.NOT_FOUND);
		expectError(read(me, "/api/plans/" + (others + deleted + 1000) + "/records"), ErrorCode.NOT_FOUND);
	}

	private ResultActions save(long userId, long planId, String date, String json) throws Exception {
		return mockMvc.perform(put("/api/plans/" + planId + "/records/" + date)
				.header(HttpHeaders.AUTHORIZATION, "Bearer " + accessTokenProvider.issue(userId))
				.contentType(MediaType.APPLICATION_JSON)
				.content(json));
	}

	private ResultActions read(long userId, String path) throws Exception {
		return mockMvc.perform(get(path)
				.header(HttpHeaders.AUTHORIZATION, "Bearer " + accessTokenProvider.issue(userId)));
	}

	private static String body(List<Long> taskIds, List<Integer> scores, String comment) {
		StringBuilder json = new StringBuilder("{\"scores\":[");
		for (int i = 0; i < taskIds.size(); i++) {
			json.append(i == 0 ? "" : ",").append("{\"taskId\":").append(taskIds.get(i))
					.append(",\"score\":").append(scores.get(i)).append('}');
		}
		return json.append("],\"comment\":\"").append(comment.replace("\n", "\\n")).append("\"}").toString();
	}

	private void setNow(String now) {
		Mockito.when(clock.instant()).thenReturn(Instant.from(OffsetDateTime.parse(now)));
	}

	/** 4주 계획. startDate가 있으면 종료일을 채운다. */
	private long plan(long userId, String status, String startDate) {
		LocalDate start = startDate == null ? null : LocalDate.parse(startDate);
		return jdbc.queryForObject("""
				INSERT INTO plans (user_id, goal, duration_weeks, status, approved_at, start_date, end_date,
				    created_at, updated_at, submitted_at)
				VALUES (?, '목표', 4, ?, ?, ?, ?, now(), now(), now()) RETURNING id""", Long.class, userId, status,
				start == null ? null : OffsetDateTime.parse(start.minusDays(1) + "T19:00:00+09:00"), start,
				start == null ? null : start.plusDays(27));
	}

	private List<Long> tasks(long planId, int count) {
		return java.util.stream.IntStream.rangeClosed(1, count)
				.mapToObj(position -> jdbc.queryForObject("""
						INSERT INTO plan_tasks (plan_id, position, title, created_at, updated_at)
						VALUES (?, ?, '할 일', now(), now()) RETURNING id""", Long.class, planId, position))
				.toList();
	}

	private long record(long planId, String date) {
		return jdbc.queryForObject("""
				INSERT INTO daily_records (plan_id, record_date, comment, created_at, updated_at)
				VALUES (?, ?, '한마디', now(), now()) RETURNING id""", Long.class, planId, LocalDate.parse(date));
	}

	private long task(long planId, int position) {
		return jdbc.queryForObject("""
				INSERT INTO plan_tasks (plan_id, position, title, created_at, updated_at)
				VALUES (?, ?, '할 일', now(), now()) RETURNING id""", Long.class, planId, position);
	}

	private long user(String role) {
		return jdbc.queryForObject("""
				INSERT INTO users (role, status, real_name, provider, provider_user_id, created_at, updated_at)
				VALUES (?, 'ACTIVE', '김민지', 'KAKAO', gen_random_uuid()::text, now(), now()) RETURNING id""",
				Long.class, role);
	}

	private void expectNoRecord() {
		assertThat(jdbc.queryForObject("SELECT count(*) FROM daily_records", Integer.class)).isZero();
	}

	private void expectCommentError(ResultActions result, String reason) throws Exception {
		result.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
				.andExpect(jsonPath("$.fieldErrors", hasSize(1)))
				.andExpect(jsonPath("$.fieldErrors[0].field").value("comment"))
				.andExpect(jsonPath("$.fieldErrors[0].reason").value(reason));
		expectNoRecord();
	}

	private void expectError(ResultActions result, ErrorCode code) throws Exception {
		result.andExpect(status().is(code.getStatus().value()))
				.andExpect(jsonPath("$.code").value(code.name()))
				.andExpect(jsonPath("$.message").value(code.getMessage()))
				.andExpect(jsonPath("$.fieldErrors", hasSize(0)));
	}

}
