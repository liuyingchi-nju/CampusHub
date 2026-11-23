package com.example.backend.repository;

import java.util.Optional;
import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.example.backend.entity.Demand;

import jakarta.persistence.LockModeType;

/**
 * 需求数据访问接口。
 */
public interface DemandRepository extends JpaRepository<Demand, Long>, JpaSpecificationExecutor<Demand> {

    Optional<Demand> findByIdAndDeletedAtIsNull(Long id);

    Page<Demand> findAllByDeletedAtIsNull(Pageable pageable);

    List<Demand> findAllByStatusInAndDeadlineBeforeAndDeletedAtIsNull(
            Collection<Integer> statuses,
            LocalDateTime deadline);

    /**
     * 使用行锁读取需求，用于并发名额控制。
     *
     * @param id 需求 ID
     * @return 被锁定的需求
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select d from Demand d where d.id = :id and d.deletedAt is null")
    Optional<Demand> findLockedById(@Param("id") Long id);
}
