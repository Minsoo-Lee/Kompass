package com.kompass.user.domain;

import java.time.OffsetDateTime;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import com.kompass.global.entity.SoftDeleteEntity;

/** 코치와 피코칭자. */
@Entity
@Table(name = "users")
public class User extends SoftDeleteEntity {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false, length = 20)
	private UserRole role;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false, length = 20)
	private UserStatus status;

	@Column(name = "real_name", length = 20)
	private String realName;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false, length = 20)
	private SocialProvider provider;

	@Column(name = "provider_user_id", nullable = false)
	private String providerUserId;

	@Column(name = "name_created_at")
	private OffsetDateTime nameCreatedAt;

	@Column(name = "approved_at")
	private OffsetDateTime approvedAt;

	@Column(name = "apple_refresh_token", columnDefinition = "text")
	private String appleRefreshToken;

	protected User() {
	}

	public Long getId() {
		return id;
	}

	public UserRole getRole() {
		return role;
	}

	public UserStatus getStatus() {
		return status;
	}

	public String getRealName() {
		return realName;
	}

	public SocialProvider getProvider() {
		return provider;
	}

	public OffsetDateTime getNameCreatedAt() {
		return nameCreatedAt;
	}

}
