package com.kompass.record.controller;

import java.time.LocalDate;
import java.util.List;

import jakarta.validation.Valid;

import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import com.kompass.global.security.LoginUser;
import com.kompass.record.dto.RecordResponse;
import com.kompass.record.dto.SaveRecordRequest;
import com.kompass.record.service.RecordService;

/** 하루 기록 API. 누가 부를 수 있는지는 SecurityConfig가 정한다. */
@RestController
class RecordController {

	private final RecordService recordService;

	RecordController(RecordService recordService) {
		this.recordService = recordService;
	}

	@GetMapping("/api/plans/{planId}/records")
	List<RecordResponse> list(@AuthenticationPrincipal LoginUser user, @PathVariable Long planId) {
		return recordService.list(user, planId);
	}

	@PutMapping("/api/plans/{planId}/records/{date}")
	RecordResponse save(@AuthenticationPrincipal LoginUser user, @PathVariable Long planId,
			@PathVariable @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date,
			@Valid @RequestBody SaveRecordRequest request) {
		return recordService.save(user.id(), planId, date, request);
	}

}
