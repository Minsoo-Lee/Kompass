package com.kompass.plan.dto;

import java.util.List;

import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import com.kompass.global.util.Texts;

/** 계획 작성 요청. 목표와 할 일은 앞뒤 공백을 지운 값을 검사하고 저장한다. */
// 할 일 한 칸이 틀리면 칸 이름은 0부터 센 번호를 붙여 tasks[1]처럼 나간다
public record CreatePlanRequest(
		@NotEmpty(message = CreatePlanRequest.GOAL_EMPTY_REASON)
		@Size(max = 100, message = CreatePlanRequest.GOAL_TOO_LONG_REASON)
		@Pattern(regexp = Texts.VISIBLE_OR_EMOJI, message = Texts.INVISIBLE_REASON) String goal,
		@NotNull(message = DurationWeeks.REASON) @DurationWeeks Integer durationWeeks,
		@NotNull(message = CreatePlanRequest.TASKS_REASON)
		@Size(min = 1, max = 3, message = CreatePlanRequest.TASKS_REASON)
		List<@NotEmpty(message = CreatePlanRequest.TASK_EMPTY_REASON)
		@Size(max = 30, message = CreatePlanRequest.TASK_TOO_LONG_REASON)
		@Pattern(regexp = Texts.VISIBLE_OR_EMOJI, message = Texts.INVISIBLE_REASON) String> tasks) {

	static final String GOAL_EMPTY_REASON = "목표를 적어 주세요";

	static final String GOAL_TOO_LONG_REASON = "목표는 100자까지 쓸 수 있어요";

	static final String TASKS_REASON = "할 일을 1~3개 적어 주세요";

	static final String TASK_EMPTY_REASON = "할 일을 적어 주세요";

	static final String TASK_TOO_LONG_REASON = "할 일은 30자까지 쓸 수 있어요";

	public CreatePlanRequest {
		goal = Texts.trim(goal);
		// 빈 칸(null)은 그대로 두어 검증에서 걸리게 한다
		tasks = tasks == null ? null : tasks.stream().map(Texts::trim).toList();
	}

}
