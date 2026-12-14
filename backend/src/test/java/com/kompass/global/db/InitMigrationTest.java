package com.kompass.global.db;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.FieldSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.JdbcTemplate;

import com.kompass.support.IntegrationTest;

/** V1으로 만든 테이블과 제약을 실제 SQL로 시험한다. */
// 시작할 때마다 한 사람의 데이터를 테이블마다 한 행씩 넣는다
@IntegrationTest
class InitMigrationTest {

	static final List<String> SOFT_DELETE_TABLES = List.of("users", "plans", "plan_tasks", "plan_rejections",
			"daily_records", "task_scores", "reviews", "cheers");

	static final List<String> HARD_DELETE_TABLES = List.of("device_tokens", "refresh_tokens");

	@Autowired
	private JdbcTemplate jdbc;

	private long user;

	private long plan;

	private long task;

	private long record;

	private long review;

	@BeforeEach
	void 한_행씩_넣는다() {
		jdbc.execute("TRUNCATE users CASCADE");
		user = insertUser("KAKAO", "1");
		plan = insertPlan(user);
		task = insertTask(plan, 1);
		insert("plan_rejections", "plan_id, reason", plan + ", 'r'");
		record = insertRecord(plan, "2026-11-25");
		insertScore(record, task, 10);
		review = insertReview();
		insertCheer();
		insertDevice("token", "IOS");
		insertRefreshToken("a".repeat(64));
	}

	@Test
	void V1이_적용되고_테이블이_10개다() {
		assertThat(jdbc.queryForObject(
				"SELECT success FROM flyway_schema_history WHERE version = '1'", Boolean.class)).isTrue();
		assertThat(jdbc.queryForList("""
				SELECT table_name FROM information_schema.tables
				WHERE table_schema = 'public' AND table_name <> 'flyway_schema_history'""", String.class))
				.hasSize(10)
				.containsAll(SOFT_DELETE_TABLES)
				.containsAll(HARD_DELETE_TABLES);
	}

	@Test
	void 기본_키는_모두_BIGINT_GENERATED_ALWAYS다() {
		assertThat(jdbc.queryForObject("""
				SELECT count(*) FROM information_schema.columns
				WHERE table_schema = 'public' AND column_name = 'id'
				AND data_type = 'bigint' AND identity_generation = 'ALWAYS'""", Integer.class)).isEqualTo(10);
	}

	@Test
	void 공통_컬럼이_삭제_방식과_맞다() {
		String sql = """
				SELECT table_name FROM information_schema.columns
				WHERE table_schema = 'public' AND column_name = ? AND data_type = 'timestamp with time zone'
				AND is_nullable = ?""";
		for (String column : List.of("created_at", "updated_at")) {
			assertThat(jdbc.queryForList(sql, String.class, column, "NO")).hasSize(10);
		}
		assertThat(jdbc.queryForList(sql, String.class, "deleted_at", "YES"))
				.containsExactlyInAnyOrderElementsOf(SOFT_DELETE_TABLES);
	}

	// docs/db-design.md 3장을 옮긴 것. 공통 컬럼은 아래에서 더한다
	@ParameterizedTest
	@CsvSource(delimiter = '|', value = {
			"users|role VARCHAR(20), status VARCHAR(20), real_name VARCHAR(20), provider VARCHAR(20), provider_user_id VARCHAR(255), name_created_at TIMESTAMPTZ, approved_at TIMESTAMPTZ, apple_refresh_token TEXT",
			"plans|user_id BIGINT, goal VARCHAR(100), duration_weeks SMALLINT, status VARCHAR(20), approved_at TIMESTAMPTZ, start_date DATE, end_date DATE, stopped_at TIMESTAMPTZ, submitted_at TIMESTAMPTZ",
			"plan_tasks|plan_id BIGINT, position SMALLINT, title VARCHAR(30)",
			"plan_rejections|plan_id BIGINT, reason VARCHAR(300)",
			"daily_records|plan_id BIGINT, record_date DATE, comment VARCHAR(300)",
			"task_scores|daily_record_id BIGINT, plan_task_id BIGINT, score SMALLINT",
			"reviews|plan_id BIGINT, content VARCHAR(2000)",
			"cheers|review_id BIGINT, content VARCHAR(2000)",
			"device_tokens|user_id BIGINT, expo_push_token VARCHAR(255), platform VARCHAR(20)",
			"refresh_tokens|user_id BIGINT, token_hash CHAR(64), expires_at TIMESTAMPTZ"
	})
	void 컬럼의_이름과_타입과_길이가_문서와_같다(String table, String columns) {
		List<String> expected = new ArrayList<>(List.of(columns.split(", ")));
		expected.addAll(List.of("id BIGINT", "created_at TIMESTAMPTZ", "updated_at TIMESTAMPTZ"));
		if (SOFT_DELETE_TABLES.contains(table)) {
			expected.add("deleted_at TIMESTAMPTZ");
		}

		assertThat(jdbc.queryForList("""
				SELECT column_name || ' ' || CASE udt_name
					WHEN 'int8' THEN 'BIGINT' WHEN 'int2' THEN 'SMALLINT' WHEN 'bpchar' THEN 'CHAR'
					ELSE upper(udt_name) END
					|| coalesce('(' || character_maximum_length || ')', '')
				FROM information_schema.columns
				WHERE table_schema = 'public' AND table_name = ?""", String.class, table))
				.containsExactlyInAnyOrderElementsOf(expected);
	}

	@Test
	void NULL을_허용하는_컬럼은_문서에_NULL로_적힌_것뿐이다() {
		assertThat(jdbc.queryForList("""
				SELECT table_name || '.' || column_name FROM information_schema.columns
				WHERE table_schema = 'public' AND is_nullable = 'YES' AND column_name <> 'deleted_at'
				AND table_name <> 'flyway_schema_history'""", String.class))
				.containsExactlyInAnyOrder("users.real_name", "users.name_created_at", "users.approved_at", "users.apple_refresh_token",
						"plans.approved_at", "plans.start_date", "plans.end_date", "plans.stopped_at",
						"daily_records.comment");
	}

	@ParameterizedTest
	@CsvSource({ "users,real_name,20", "users,provider_user_id,255", "plans,goal,100", "plan_tasks,title,30",
			"plan_rejections,reason,300", "daily_records,comment,300", "reviews,content,2000", "cheers,content,2000",
			"device_tokens,expo_push_token,255" })
	void 글자_수는_한글로_꽉_채울_수_있고_한_글자도_넘을_수_없다(String table, String column, int max) {
		String sql = "UPDATE " + table + " SET " + column + " = ?";

		assertThat(jdbc.update(sql, "가".repeat(max))).isEqualTo(1);
		assertThatThrownBy(() -> jdbc.update(sql, "가".repeat(max + 1)))
				.isInstanceOf(DataIntegrityViolationException.class);
	}

	@ParameterizedTest
	@CsvSource(delimiter = '|', value = {
			"users|role|COACH COACHEE",
			"users|status|NAME_REQUIRED PENDING ACTIVE",
			"users|provider|KAKAO GOOGLE APPLE",
			"plans|status|PENDING REJECTED APPROVED STOPPED REVIEWED COMPLETED",
			"device_tokens|platform|IOS ANDROID"
	})
	void 상태_값은_정해진_것만_들어간다(String table, String column, String allowed) {
		String sql = "UPDATE " + table + " SET " + column + " = ?";

		for (String value : allowed.split(" ")) {
			assertThat(jdbc.update(sql, value)).isEqualTo(1);
		}
		for (String value : List.of("OTHER", allowed.split(" ")[0].toLowerCase())) {
			assertThatThrownBy(() -> jdbc.update(sql, value)).isInstanceOf(DataIntegrityViolationException.class);
		}
	}

	@ParameterizedTest
	@ValueSource(ints = { 0, 10 })
	void 점수_0과_10은_된다(int score) {
		assertThat(jdbc.update("UPDATE task_scores SET score = ?", score)).isEqualTo(1);
	}

	@ParameterizedTest
	@ValueSource(ints = { -1, 11 })
	void 점수가_0보다_작거나_10보다_크면_거절한다(int score) {
		assertThatThrownBy(() -> jdbc.update("UPDATE task_scores SET score = ?", score))
				.isInstanceOf(DataIntegrityViolationException.class);
	}

	@Test
	void 사용자를_지우면_그_사람의_데이터만_모두_지워진다() {
		long other = insertUser("KAKAO", "2");
		long otherPlan = insert("plans", "user_id, goal, duration_weeks, status, submitted_at", other + ", 'g', 4, 'PENDING', now()");

		jdbc.update("DELETE FROM users WHERE id = ?", user);

		assertThat(jdbc.queryForList("SELECT id FROM users", Long.class)).containsExactly(other);
		assertThat(jdbc.queryForList("SELECT id FROM plans", Long.class)).containsExactly(otherPlan);
		for (String table : List.of("plan_tasks", "plan_rejections", "daily_records", "task_scores", "reviews",
				"cheers", "device_tokens", "refresh_tokens")) {
			assertThat(count(table)).as(table).isZero();
		}
	}

	@Test
	void 외래_키_10개가_모두_CASCADE다() {
		assertThat(jdbc.queryForList("SELECT delete_rule FROM information_schema.referential_constraints",
				String.class)).hasSize(10).containsOnly("CASCADE");
	}

	@Test
	void 없는_부모를_가리킬_수_없다() {
		assertThatThrownBy(() -> jdbc.update("UPDATE plans SET user_id = -1"))
				.isInstanceOf(DataIntegrityViolationException.class);
	}

	static final List<String> PARTIAL_UNIQUE_TABLES = List.of("users", "plan_tasks", "daily_records", "task_scores",
			"reviews", "cheers");

	@ParameterizedTest
	@FieldSource("PARTIAL_UNIQUE_TABLES")
	void 살아_있으면_같은_값을_거절하고_지운_뒤에는_허용한다(String table) {
		assertThatThrownBy(() -> insertSame(table)).isInstanceOf(DuplicateKeyException.class);

		jdbc.update("UPDATE " + table + " SET deleted_at = now()");
		assertThatCode(() -> insertSame(table)).doesNotThrowAnyException();

		// 새로 넣은 행이 살아 있으므로 다시 거절한다
		assertThatThrownBy(() -> insertSame(table)).isInstanceOf(DuplicateKeyException.class);
		assertThat(count(table)).isEqualTo(2);
	}

	@Test
	void 소셜_서비스가_다르면_같은_식별값을_쓸_수_있다() {
		assertThatCode(() -> insertUser("GOOGLE", "1")).doesNotThrowAnyException();
	}

	@Test
	void 같은_서비스라도_식별값이_다르면_된다() {
		assertThatCode(() -> insertUser("KAKAO", "2")).doesNotThrowAnyException();
	}

	@Test
	void 같은_계획의_다른_자리와_다른_날짜는_된다() {
		assertThatCode(() -> {
			insertTask(plan, 2);
			insertTask(plan, 3);
			insertRecord(plan, "2026-11-26");
		}).doesNotThrowAnyException();
	}

	@Test
	void 다른_계획이면_같은_자리와_날짜도_되고_복기와_응원글도_따로_쓴다() {
		long other = insertPlan(user);

		assertThatCode(() -> {
			insertTask(other, 1);
			insertRecord(other, "2026-11-25");
			long otherReview = insert("reviews", "plan_id, content", other + ", 'c'");
			insert("cheers", "review_id, content", otherReview + ", 'c'");
		}).doesNotThrowAnyException();
	}

	@Test
	void 같은_기록의_다른_할_일과_다른_기록의_같은_할_일은_점수를_넣을_수_있다() {
		long otherTask = insertTask(plan, 2);
		long otherRecord = insertRecord(plan, "2026-11-26");

		assertThatCode(() -> {
			insertScore(record, otherTask, 5);
			insertScore(otherRecord, task, 5);
		}).doesNotThrowAnyException();
	}

	@Test
	void 한_사람이_계획과_기기와_로그인을_여러_개_가질_수_있고_반려도_여러_번_된다() {
		assertThatCode(() -> {
			insertPlan(user);
			insertDevice("token2", "IOS");
			insertRefreshToken("b".repeat(64));
			insert("plan_rejections", "plan_id, reason", plan + ", 'r'");
		}).doesNotThrowAnyException();
	}

	@Test
	void 토큰은_겹칠_수_없고_행을_지우면_다시_쓸_수_있다() {
		assertThatThrownBy(() -> insertDevice("token", "ANDROID")).isInstanceOf(DuplicateKeyException.class);
		assertThatThrownBy(() -> insertRefreshToken("a".repeat(64))).isInstanceOf(DuplicateKeyException.class);

		jdbc.update("DELETE FROM device_tokens");
		jdbc.update("DELETE FROM refresh_tokens");

		assertThatCode(() -> insertDevice("token", "ANDROID")).doesNotThrowAnyException();
		assertThatCode(() -> insertRefreshToken("a".repeat(64))).doesNotThrowAnyException();
	}

	@Test
	void 다른_사용자도_같은_토큰을_넣을_수_없다() {
		long other = insertUser("KAKAO", "2");

		assertThatThrownBy(() -> insert("device_tokens", "user_id, expo_push_token, platform",
				other + ", 'token', 'IOS'")).isInstanceOf(DuplicateKeyException.class);
		assertThatThrownBy(() -> insert("refresh_tokens", "user_id, token_hash, expires_at",
				other + ", '" + "a".repeat(64) + "', now()")).isInstanceOf(DuplicateKeyException.class);
	}

	private void insertSame(String table) {
		switch (table) {
			case "users" -> insertUser("KAKAO", "1");
			case "plan_tasks" -> insertTask(plan, 1);
			case "daily_records" -> insertRecord(plan, "2026-11-25");
			case "task_scores" -> insertScore(record, task, 5);
			case "reviews" -> insertReview();
			case "cheers" -> insertCheer();
			default -> throw new IllegalArgumentException(table);
		}
	}

	private long insertUser(String provider, String providerUserId) {
		return insert("users", "role, status, provider, provider_user_id",
				"'COACHEE', 'NAME_REQUIRED', '" + provider + "', '" + providerUserId + "'");
	}

	private long insertPlan(long userId) {
		return insert("plans", "user_id, goal, duration_weeks, status, submitted_at", userId + ", 'g', 4, 'APPROVED', now()");
	}

	private long insertTask(long planId, int position) {
		return insert("plan_tasks", "plan_id, position, title", planId + ", " + position + ", 't'");
	}

	private long insertRecord(long planId, String date) {
		return insert("daily_records", "plan_id, record_date", planId + ", '" + date + "'");
	}

	private void insertScore(long recordId, long taskId, int score) {
		insert("task_scores", "daily_record_id, plan_task_id, score", recordId + ", " + taskId + ", " + score);
	}

	private long insertReview() {
		return insert("reviews", "plan_id, content", plan + ", 'c'");
	}

	private void insertCheer() {
		insert("cheers", "review_id, content", review + ", 'c'");
	}

	private void insertDevice(String token, String platform) {
		insert("device_tokens", "user_id, expo_push_token, platform",
				user + ", '" + token + "', '" + platform + "'");
	}

	private void insertRefreshToken(String hash) {
		insert("refresh_tokens", "user_id, token_hash, expires_at", user + ", '" + hash + "', now()");
	}

	private long insert(String table, String columns, String values) {
		return jdbc.queryForObject("INSERT INTO " + table + " (" + columns + ", created_at, updated_at) VALUES ("
				+ values + ", now(), now()) RETURNING id", Long.class);
	}

	private int count(String table) {
		return jdbc.queryForObject("SELECT count(*) FROM " + table, Integer.class);
	}

}
