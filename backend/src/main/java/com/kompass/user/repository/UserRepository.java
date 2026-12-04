package com.kompass.user.repository;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import com.kompass.user.domain.User;

/** 사용자를 DB에서 찾는다. */
public interface UserRepository extends JpaRepository<User, Long> {

	Optional<User> findByIdAndDeletedAtIsNull(Long id);

}
