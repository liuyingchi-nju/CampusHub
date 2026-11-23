package com.example.backend.repository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.time.LocalDateTime;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.example.backend.entity.Acceptance;

import jakarta.persistence.LockModeType;

/**
 * 接单数据访问接口。
 */
public interface AcceptanceRepository extends JpaRepository<Acceptance, Long> {

    Optional<Acceptance> findByDemand_IdAndAcceptor_Id(Long demandId, Long acceptorId);

    boolean existsByDemand_IdAndAcceptor_Id(Long demandId, Long acceptorId);

    List<Acceptance> findAllByDemand_IdOrderByAcceptedAtAsc(Long demandId);

    List<Acceptance> findAllByDemand_IdAndStatusIn(Long demandId, Collection<Integer> statuses);

    Page<Acceptance> findAllByAcceptor_Id(Long acceptorId, Pageable pageable);

    Page<Acceptance> findAllByDemand_Publisher_Id(Long publisherId, Pageable pageable);

    long countByDemand_IdAndStatusIn(Long demandId, Collection<Integer> statuses);

    boolean existsByDemand_IdAndStatusIn(Long demandId, Collection<Integer> statuses);

    List<Acceptance> findAllByStatusAndDemand_DeadlineBefore(
            Integer status,
            LocalDateTime deadline);

    /**
     * 使用行锁读取接单记录。
     *
     * @param id 接单 ID
     * @return 被锁定的接单记录
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select a from Acceptance a where a.id = :id")
    Optional<Acceptance> findLockedById(@Param("id") Long id);
}
