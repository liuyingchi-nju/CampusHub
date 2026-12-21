package com.example.backend.service;

import java.time.LocalDateTime;
import java.util.List;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.example.backend.domain.Statuses.AcceptanceStatus;
import com.example.backend.domain.Statuses.DemandStatus;
import com.example.backend.dto.acceptance.AcceptanceResponse;
import com.example.backend.entity.Acceptance;
import com.example.backend.entity.Demand;
import com.example.backend.entity.User;
import com.example.backend.exception.BusinessException;
import com.example.backend.repository.AcceptanceRepository;

/**
 * 接单创建、确认、取消、完成及名额一致性业务服务。
 */
@Service
public class AcceptanceService {

    private final AcceptanceRepository acceptanceRepository;
    private final DemandService demandService;
    private final UserService userService;
    private final ConversationService conversationService;

    /**
     * 创建接单服务。
     *
     * @param acceptanceRepository 接单仓库
     * @param demandService 需求服务
     * @param userService 用户服务
     * @param conversationService 会话服务
     */
    public AcceptanceService(
            AcceptanceRepository acceptanceRepository,
            DemandService demandService,
            UserService userService,
            ConversationService conversationService) {
        this.acceptanceRepository = acceptanceRepository;
        this.demandService = demandService;
        this.userService = userService;
        this.conversationService = conversationService;
    }

    /**
     * 参加互助并直接进入进行中状态，同时原子占用需求名额。
     *
     * @param currentUserId 当前参加互助的用户 ID
     * @param demandId 需求 ID
     * @return 新互助记录
     */
    @Transactional
    public AcceptanceResponse accept(Long currentUserId, Long demandId) {
        Demand demand = demandService.lockDemand(demandId);
        User acceptor = userService.requireActiveUser(currentUserId);
        if (demand.getPublisher().getId().equals(currentUserId)) {
            throw new BusinessException(HttpStatus.CONFLICT, "不能接取自己发布的需求");
        }
        if (demand.getStatus() != DemandStatus.OPEN.code()
                && demand.getStatus() != DemandStatus.IN_PROGRESS.code()) {
            throw new BusinessException(HttpStatus.CONFLICT, "这个请求当前不能继续参加");
        }
        if (isDeadlinePassed(demand)) {
            throw new BusinessException(HttpStatus.CONFLICT, "需求已超过接取截止时间");
        }
        if (demand.getAcceptedPerson() >= demand.getNeedPerson()) {
            throw new BusinessException(HttpStatus.CONFLICT, "需求名额已满");
        }
        if (acceptanceRepository.existsByDemand_IdAndAcceptor_Id(demandId, currentUserId)) {
            throw new BusinessException(HttpStatus.CONFLICT, "不能重复接取同一需求");
        }

        Acceptance acceptance = new Acceptance();
        acceptance.setDemand(demand);
        acceptance.setAcceptor(acceptor);
        LocalDateTime now = LocalDateTime.now();
        acceptance.setStatus(AcceptanceStatus.IN_PROGRESS.code());
        acceptance.setAcceptedAt(now);
        acceptance.setConfirmedAt(now);
        Acceptance saved = acceptanceRepository.saveAndFlush(acceptance);

        demand.setAcceptedPerson(demand.getAcceptedPerson() + 1);
        demandService.refreshAfterAcceptanceAdded(demand);
        conversationService.ensureForAcceptance(demand, acceptor);
        return AcceptanceResponse.from(saved);
    }

    /**
     * 需求方确认待确认接单并加入需求群聊。
     *
     * @param currentUserId 当前用户 ID
     * @param acceptanceId 接单 ID
     * @return 已确认接单
     */
    @Transactional
    public AcceptanceResponse confirm(Long currentUserId, Long acceptanceId) {
        LockedAcceptance locked = lockAcceptanceAndDemand(acceptanceId);
        Acceptance acceptance = locked.acceptance();
        requirePublisher(currentUserId, acceptance);
        if (locked.demand().getStatus() == DemandStatus.CANCELLED.code()
                || locked.demand().getStatus() == DemandStatus.EXPIRED.code()
                || locked.demand().getStatus() == DemandStatus.COMPLETED.code()) {
            throw new BusinessException(HttpStatus.CONFLICT, "需求已结束，不能确认接单");
        }
        if (acceptance.getStatus() != AcceptanceStatus.PENDING.code()) {
            throw new BusinessException(HttpStatus.CONFLICT, "只有待确认接单可以确认");
        }
        acceptance.setStatus(AcceptanceStatus.IN_PROGRESS.code());
        acceptance.setConfirmedAt(LocalDateTime.now());
        Acceptance saved = acceptanceRepository.save(acceptance);
        conversationService.ensureForAcceptance(
                acceptance.getDemand(),
                acceptance.getAcceptor());
        return AcceptanceResponse.from(saved);
    }

    /**
     * 需求方或接单者取消待确认/进行中的接单并释放名额。
     *
     * @param currentUserId 当前用户 ID
     * @param acceptanceId 接单 ID
     * @param reason 取消原因
     * @return 取消后的接单
     */
    @Transactional
    public AcceptanceResponse cancel(Long currentUserId, Long acceptanceId, String reason) {
        LockedAcceptance locked = lockAcceptanceAndDemand(acceptanceId);
        Acceptance acceptance = locked.acceptance();
        User currentUser = userService.requireActiveUser(currentUserId);
        if (!acceptance.getDemand().getPublisher().getId().equals(currentUserId)
                && !acceptance.getAcceptor().getId().equals(currentUserId)) {
            throw new BusinessException(HttpStatus.FORBIDDEN, "只有接单双方可以取消");
        }
        if (acceptance.getStatus() != AcceptanceStatus.PENDING.code()
                && acceptance.getStatus() != AcceptanceStatus.IN_PROGRESS.code()) {
            throw new BusinessException(HttpStatus.CONFLICT, "当前接单状态不能取消");
        }

        acceptance.setStatus(AcceptanceStatus.CANCELLED.code());
        acceptance.setCancelledBy(currentUser);
        acceptance.setCancelledAt(LocalDateTime.now());
        acceptance.setCancelReason(reason);
        Acceptance saved = acceptanceRepository.save(acceptance);

        Demand demand = locked.demand();
        demand.setAcceptedPerson(Math.max(0, demand.getAcceptedPerson() - 1));
        demandService.refreshAfterAcceptanceReleased(demand);
        conversationService.handleAcceptanceClosed(demand, acceptance.getAcceptor());
        return AcceptanceResponse.from(saved);
    }

    /**
     * 需求方确认接单完成，并在所有有效接单完成后结束需求。
     *
     * @param currentUserId 当前用户 ID
     * @param acceptanceId 接单 ID
     * @return 已完成接单
     */
    @Transactional
    public AcceptanceResponse complete(Long currentUserId, Long acceptanceId) {
        LockedAcceptance locked = lockAcceptanceAndDemand(acceptanceId);
        Acceptance acceptance = locked.acceptance();
        requirePublisher(currentUserId, acceptance);
        if (locked.demand().getStatus() == DemandStatus.CANCELLED.code()
                || locked.demand().getStatus() == DemandStatus.EXPIRED.code()) {
            throw new BusinessException(HttpStatus.CONFLICT, "需求已结束，不能完成接单");
        }
        if (acceptance.getStatus() != AcceptanceStatus.IN_PROGRESS.code()) {
            throw new BusinessException(HttpStatus.CONFLICT, "只有进行中的接单可以完成");
        }
        LocalDateTime now = LocalDateTime.now();
        if (now.isBefore(acceptance.getAcceptedAt())) {
            throw new BusinessException(HttpStatus.CONFLICT, "完成时间不能早于接单时间");
        }
        acceptance.setStatus(AcceptanceStatus.COMPLETED.code());
        acceptance.setCompletedAt(now);
        Acceptance saved = acceptanceRepository.save(acceptance);

        Demand demand = locked.demand();
        long unfinished = acceptanceRepository.countByDemand_IdAndStatusIn(
                demand.getId(),
                List.of(
                        AcceptanceStatus.PENDING.code(),
                        AcceptanceStatus.IN_PROGRESS.code()));
        boolean enoughPeople = demand.getAcceptedPerson() >= demand.getNeedPerson();
        if (enoughPeople && unfinished == 0) {
            demandService.markCompleted(demand);
            conversationService.completeDemandConversations(demand.getId());
        } else if (demand.getAcceptedPerson() > 0) {
            demandService.refreshAfterAcceptanceAdded(demand);
        }
        return AcceptanceResponse.from(saved);
    }

    /**
     * 获取需求下全部接单，仅需求发布者可见。
     *
     * @param currentUserId 当前用户 ID
     * @param demandId 需求 ID
     * @return 接单列表
     */
    @Transactional(readOnly = true)
    public List<AcceptanceResponse> listByDemand(Long currentUserId, Long demandId) {
        Demand demand = demandService.requireDemand(demandId);
        if (!demand.getPublisher().getId().equals(currentUserId)) {
            throw new BusinessException(HttpStatus.FORBIDDEN, "只有需求发布者可以查看全部接单");
        }
        return acceptanceRepository.findAllByDemand_IdOrderByAcceptedAtAsc(demandId)
                .stream()
                .map(AcceptanceResponse::from)
                .toList();
    }

    /**
     * 分页获取当前用户作为接单者的记录。
     *
     * @param currentUserId 当前用户 ID
     * @param pageable 分页参数
     * @return 接单分页结果
     */
    @Transactional(readOnly = true)
    public Page<AcceptanceResponse> listMine(Long currentUserId, Pageable pageable) {
        userService.requireActiveUser(currentUserId);
        return acceptanceRepository.findAllByAcceptor_Id(currentUserId, pageable)
                .map(AcceptanceResponse::from);
    }

    /**
     * 分页获取当前用户发布需求收到的全部接单。
     *
     * @param currentUserId 当前需求方用户 ID
     * @param pageable 分页参数
     * @return 接单分页结果
     */
    @Transactional(readOnly = true)
    public Page<AcceptanceResponse> listPublished(Long currentUserId, Pageable pageable) {
        userService.requireActiveUser(currentUserId);
        return acceptanceRepository.findAllByDemand_Publisher_Id(currentUserId, pageable)
                .map(AcceptanceResponse::from);
    }

    /**
     * 获取接单双方有权查看的接单详情。
     *
     * @param currentUserId 当前用户 ID
     * @param acceptanceId 接单 ID
     * @return 接单详情
     */
    @Transactional(readOnly = true)
    public AcceptanceResponse getForParticipant(Long currentUserId, Long acceptanceId) {
        Acceptance acceptance = acceptanceRepository.findById(acceptanceId)
                .orElseThrow(() -> new BusinessException(HttpStatus.NOT_FOUND, "接单记录不存在"));
        boolean publisher = acceptance.getDemand().getPublisher().getId().equals(currentUserId);
        boolean acceptor = acceptance.getAcceptor().getId().equals(currentUserId);
        if (!publisher && !acceptor) {
            throw new BusinessException(HttpStatus.FORBIDDEN, "无权查看此接单记录");
        }
        return AcceptanceResponse.from(acceptance);
    }

    /**
     * 将所有超过需求接取截止时间的待确认接单标记为过期并释放名额。
     */
    @Transactional
    public void expirePendingAcceptances() {
        LocalDateTime now = LocalDateTime.now();
        acceptanceRepository.findAllByStatusAndDemand_DeadlineBefore(
                        AcceptanceStatus.PENDING.code(),
                        now)
                .forEach(candidate -> {
                    Demand demand = demandService.lockDemand(candidate.getDemand().getId());
                    Acceptance acceptance = acceptanceRepository.findLockedById(candidate.getId())
                            .orElse(null);
                    if (acceptance == null || acceptance.getStatus() != AcceptanceStatus.PENDING.code()) {
                        return;
                    }
                    acceptance.setStatus(AcceptanceStatus.EXPIRED.code());
                    acceptanceRepository.save(acceptance);
                    demand.setAcceptedPerson(Math.max(0, demand.getAcceptedPerson() - 1));
                    demandService.refreshAfterAcceptanceReleased(demand);
                    conversationService.handleAcceptanceClosed(demand, acceptance.getAcceptor());
                });
    }

    /**
     * 读取并锁定接单记录。
     *
     * @param acceptanceId 接单 ID
     * @return 接单实体
     */
    @Transactional
    public Acceptance requireLockedAcceptance(Long acceptanceId) {
        return acceptanceRepository.findLockedById(acceptanceId)
                .orElseThrow(() -> new BusinessException(HttpStatus.NOT_FOUND, "接单记录不存在"));
    }

    /**
     * 按“需求后接单”的固定顺序获取悲观锁，避免并发状态流转死锁。
     *
     * @param acceptanceId 接单 ID
     * @return 已锁定的需求和接单
     */
    private LockedAcceptance lockAcceptanceAndDemand(Long acceptanceId) {
        Acceptance snapshot = acceptanceRepository.findById(acceptanceId)
                .orElseThrow(() -> new BusinessException(HttpStatus.NOT_FOUND, "接单记录不存在"));
        Demand demand = demandService.lockDemand(snapshot.getDemand().getId());
        Acceptance acceptance = acceptanceRepository.findLockedById(acceptanceId)
                .orElseThrow(() -> new BusinessException(HttpStatus.NOT_FOUND, "接单记录不存在"));
        if (!acceptance.getDemand().getId().equals(demand.getId())) {
            throw new BusinessException(HttpStatus.CONFLICT, "接单关联需求不一致");
        }
        return new LockedAcceptance(demand, acceptance);
    }

    /**
     * 判断当前用户是否为需求发布者。
     *
     * @param currentUserId 当前用户 ID
     * @param acceptance 接单记录
     */
    private void requirePublisher(Long currentUserId, Acceptance acceptance) {
        if (!acceptance.getDemand().getPublisher().getId().equals(currentUserId)) {
            throw new BusinessException(HttpStatus.FORBIDDEN, "只有需求发布者可以执行此操作");
        }
    }

    /**
     * 判断需求接取截止时间是否已经经过。
     *
     * @param demand 需求实体
     * @return 是否已过期
     */
    private boolean isDeadlinePassed(Demand demand) {
        return demand.getDeadline() != null && !demand.getDeadline().isAfter(LocalDateTime.now());
    }

    /**
     * 同一事务内已锁定的需求和接单。
     *
     * @param demand 需求
     * @param acceptance 接单
     */
    private record LockedAcceptance(Demand demand, Acceptance acceptance) {
    }
}
