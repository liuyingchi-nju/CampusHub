package com.example.backend.repository;

import java.util.Optional;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

import com.example.backend.entity.Comment;

/**
 * 评价数据访问接口。
 */
public interface CommentRepository extends JpaRepository<Comment, Long> {

    Optional<Comment> findByAcceptance_Id(Long acceptanceId);

    Page<Comment> findAllByAcceptor_IdOrderByCreatedAtDesc(Long acceptorId, Pageable pageable);

    /**
     * 根据已完成接单的有效评价重算所有用户平均分。
     *
     * @return 更新用户数量
     */
    @Modifying
    @Query(value = """
            UPDATE `user` u
            LEFT JOIN (
                SELECT c.acceptor_id, AVG(c.score) AS rating_avg
                FROM comment c
                JOIN acceptance a ON a.id = c.acceptance_id
                WHERE a.status = 2
                GROUP BY c.acceptor_id
            ) r ON r.acceptor_id = u.id
            SET u.rating_avg = COALESCE(r.rating_avg, 0.00)
            """, nativeQuery = true)
    int refreshAllUserRatings();
}
