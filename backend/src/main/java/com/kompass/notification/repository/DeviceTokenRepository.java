package com.kompass.notification.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.kompass.notification.domain.DeviceToken;

/** 알림 받을 기기를 DB에서 지운다. */
public interface DeviceTokenRepository extends JpaRepository<DeviceToken, Long> {

	@Modifying
	@Query("DELETE FROM DeviceToken d WHERE d.userId = :userId AND d.expoPushToken = :expoPushToken")
	void deleteOne(@Param("userId") Long userId, @Param("expoPushToken") String expoPushToken);

}
