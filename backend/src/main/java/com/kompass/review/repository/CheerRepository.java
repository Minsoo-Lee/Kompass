package com.kompass.review.repository;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import com.kompass.review.domain.Cheer;

/** 응원글을 DB에서 찾고 넣는다. */
public interface CheerRepository extends JpaRepository<Cheer, Long> {

	Optional<Cheer> findByReviewIdAndDeletedAtIsNull(Long reviewId);

}
