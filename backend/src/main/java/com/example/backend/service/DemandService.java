package com.example.backend.service;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import com.example.backend.domain.Statuses.DemandStatus;
import com.example.backend.dto.demand.DemandRequest;
import com.example.backend.dto.demand.DemandResponse;
import com.example.backend.entity.Demand;
import com.example.backend.entity.Acceptance;
import com.example.backend.entity.User;
import com.example.backend.domain.Statuses.AcceptanceStatus;
import com.example.backend.exception.BusinessException;
import com.example.backend.repository.AcceptanceRepository;
import com.example.backend.repository.DemandRepository;

import jakarta.persistence.criteria.Predicate;

/**
 * 需求发布、查询、编辑和状态维护业务服务。
 */
@Service
public class DemandService {

    private final DemandRepository demandRepository;
    private final AcceptanceRepository acceptanceRepository;
    private final UserService userService;
    private final ConversationService conversationService;
    private final ZhipuImageService zhipuImageService;

    /**
     * 创建需求服务。
     *
     * @param demandRepository 需求仓库
     * @param acceptanceRepository 接单仓库
     * @param userService 用户服务
     * @param conversationService 会话服务
     * @param zhipuImageService AI 图片生成服务
     */
    public DemandService(
            DemandRepository demandRepository,
            AcceptanceRepository acceptanceRepository,
            UserService userService,
            ConversationService conversationService,
            ZhipuImageService zhipuImageService) {
        this.demandRepository = demandRepository;
        this.acceptanceRepository = acceptanceRepository;
        this.userService = userService;
        this.conversationService = conversationService;
        this.zhipuImageService = zhipuImageService;
    }

    /**
     * 发布需求并自动创建需求群聊。
     *
     * @param publisherId 发布者 ID
     * @param request 需求内容
     * @return 新需求
     */
    @Transactional
    public DemandResponse create(Long publisherId, DemandRequest request) {
        User publisher = userService.requireActiveUser(publisherId);
        boolean publishImmediately = request.publishImmediately() == null || request.publishImmediately();
        if (publishImmediately) {
            validateForPublish(request);
        }

        Demand demand = new Demand();
        demand.setPublisher(publisher);
        demand.setStatus(publishImmediately
                ? DemandStatus.OPEN.code()
                : DemandStatus.DRAFT.code());
        List<String> pictureUrls = new ArrayList<>(
                request.picturesUrl() == null ? List.of() : request.picturesUrl());
        if (publishImmediately && Boolean.TRUE.equals(request.generatePicture())) {
            pictureUrls.add(zhipuImageService.generate(request));
        }
        applyRequest(demand, request, pictureUrls);
        demand.setAcceptedPerson(0);
        return DemandResponse.from(demandRepository.save(demand));
    }

    /**
     * 获取未删除需求详情。
     *
     * @param demandId 需求 ID
     * @return 需求详情
     */
    @Transactional(readOnly = true)
    public DemandResponse get(Long currentUserId, Long demandId) {
        Demand demand = requireDemand(demandId);
        if (demand.getStatus() == DemandStatus.DRAFT.code()
                && !demand.getPublisher().getId().equals(currentUserId)) {
            throw new BusinessException(HttpStatus.NOT_FOUND, "需求不存在");
        }
        return DemandResponse.from(demand);
    }

    /**
     * 分页筛选需求。
     *
     * @param publisherId 发布者 ID
     * @param currentUserId 当前用户 ID
     * @param schoolId 学校 ID
     * @param category 分类
     * @param status 状态
     * @param keyword 标题或正文关键词
     * @param pageable 分页参数
     * @return 需求分页结果
     */
    @Transactional(readOnly = true)
    public Page<DemandResponse> search(
            Long currentUserId,
            Long publisherId,
            Long schoolId,
            String category,
            Integer status,
            String keyword,
            Pageable pageable) {
        Specification<Demand> specification = (root, query, builder) -> {
            List<Predicate> predicates = new ArrayList<>();
            predicates.add(builder.isNull(root.get("deletedAt")));
            if (publisherId != null) {
                predicates.add(builder.equal(root.get("publisher").get("id"), publisherId));
            }
            if (schoolId != null) {
                predicates.add(builder.equal(root.get("schoolId"), schoolId));
            }
            if (StringUtils.hasText(category)) {
                predicates.add(builder.equal(root.get("category"), category.trim()));
            }
            if (status != null) {
                predicates.add(builder.equal(root.get("status"), status));
            } else if (publisherId == null || !publisherId.equals(currentUserId)) {
                predicates.add(builder.notEqual(root.get("status"), DemandStatus.DRAFT.code()));
            }
            if (StringUtils.hasText(keyword)) {
                String pattern = "%" + keyword.trim().toLowerCase() + "%";
                predicates.add(builder.or(
                        builder.like(builder.lower(root.get("title")), pattern),
                        builder.like(builder.lower(root.get("content")), pattern)));
            }
            return builder.and(predicates.toArray(Predicate[]::new));
        };
        return demandRepository.findAll(specification, pageable).map(DemandResponse::from);
    }

    /**
     * 修改尚未被接单的需求。
     *
     * @param currentUserId 当前用户 ID
     * @param demandId 需求 ID
     * @param request 新需求内容
     * @return 更新后的需求
     */
    @Transactional
    public DemandResponse update(Long currentUserId, Long demandId, DemandRequest request) {
        Demand demand = requireDemand(demandId);
        requirePublisher(currentUserId, demand);
        if ((demand.getStatus() != DemandStatus.DRAFT.code()
                && demand.getStatus() != DemandStatus.OPEN.code())
                || demand.getAcceptedPerson() > 0) {
            throw new BusinessException(HttpStatus.CONFLICT, "需求已进入接单流程，不能修改");
        }
        if (demand.getStatus() != DemandStatus.DRAFT.code()) {
            validateForPublish(request);
        }
        applyRequest(demand, request);
        return DemandResponse.from(demandRepository.save(demand));
    }

    /**
     * 软删除尚未进入接单流程的需求。
     *
     * @param currentUserId 当前用户 ID
     * @param demandId 需求 ID
     */
    @Transactional
    public void delete(Long currentUserId, Long demandId) {
        Demand demand = requireDemand(demandId);
        requirePublisher(currentUserId, demand);
        if (demand.getAcceptedPerson() > 0) {
            throw new BusinessException(HttpStatus.CONFLICT, "存在接单记录，不能删除需求");
        }
        demand.setDeletedAt(LocalDateTime.now());
        demand.setStatus(DemandStatus.CANCELLED.code());
        demandRepository.save(demand);
    }

    /**
     * 将草稿需求发布为可接单状态并创建需求群聊。
     *
     * @param currentUserId 当前用户 ID
     * @param demandId 需求 ID
     * @return 已发布需求
     */
    @Transactional
    public DemandResponse publish(Long currentUserId, Long demandId) {
        Demand demand = lockDemand(demandId);
        requirePublisher(currentUserId, demand);
        if (demand.getStatus() != DemandStatus.DRAFT.code()) {
            throw new BusinessException(HttpStatus.CONFLICT, "只有草稿需求可以发布");
        }
        validateForPublish(demand);
        demand.setStatus(DemandStatus.OPEN.code());
        Demand saved = demandRepository.save(demand);
        return DemandResponse.from(saved);
    }

    /**
     * 需求发布者取消需求，同时取消所有待确认和进行中的接单。
     *
     * @param currentUserId 当前用户 ID
     * @param demandId 需求 ID
     * @param reason 取消原因
     * @return 已取消需求
     */
    @Transactional
    public DemandResponse cancel(Long currentUserId, Long demandId, String reason) {
        Demand demand = lockDemand(demandId);
        requirePublisher(currentUserId, demand);
        if (demand.getStatus() == DemandStatus.COMPLETED.code()
                || demand.getStatus() == DemandStatus.CANCELLED.code()
                || demand.getStatus() == DemandStatus.EXPIRED.code()) {
            throw new BusinessException(HttpStatus.CONFLICT, "当前需求状态不能取消");
        }

        User publisher = demand.getPublisher();
        LocalDateTime now = LocalDateTime.now();
        List<Acceptance> cancellable = acceptanceRepository.findAllByDemand_IdAndStatusIn(
                demandId,
                List.of(
                        AcceptanceStatus.PENDING.code(),
                        AcceptanceStatus.IN_PROGRESS.code()));
        for (Acceptance acceptance : cancellable) {
            acceptance.setStatus(AcceptanceStatus.CANCELLED.code());
            acceptance.setCancelledBy(publisher);
            acceptance.setCancelledAt(now);
            acceptance.setCancelReason(reason);
            acceptanceRepository.save(acceptance);
            conversationService.leaveGroup(demandId, acceptance.getAcceptor().getId());
        }
        demand.setAcceptedPerson(Math.max(0, demand.getAcceptedPerson() - cancellable.size()));
        demand.setStatus(DemandStatus.CANCELLED.code());
        Demand saved = demandRepository.save(demand);
        conversationService.archiveDemandConversations(demandId);
        return DemandResponse.from(saved);
    }

    /**
     * 获取未删除需求实体。
     *
     * @param demandId 需求 ID
     * @return 需求实体
     */
    @Transactional(readOnly = true)
    public Demand requireDemand(Long demandId) {
        return demandRepository.findByIdAndDeletedAtIsNull(demandId)
                .orElseThrow(() -> new BusinessException(HttpStatus.NOT_FOUND, "需求不存在"));
    }

    /**
     * 使用行锁读取需求，供接单并发控制使用。
     *
     * @param demandId 需求 ID
     * @return 被锁定的需求
     */
    @Transactional
    public Demand lockDemand(Long demandId) {
        return demandRepository.findLockedById(demandId)
                .orElseThrow(() -> new BusinessException(HttpStatus.NOT_FOUND, "需求不存在"));
    }

    /**
     * 新增接单后重新计算需求状态。
     *
     * @param demand 需求实体
     */
    @Transactional
    public void refreshAfterAcceptanceAdded(Demand demand) {
        if (demand.getAcceptedPerson() > 0) {
            demand.setStatus(DemandStatus.IN_PROGRESS.code());
        } else if (!isDeadlinePassed(demand)) {
            demand.setStatus(DemandStatus.OPEN.code());
        }
        demandRepository.save(demand);
    }

    /**
     * 取消或过期接单后释放名额并恢复需求状态。
     *
     * @param demand 需求实体
     */
    @Transactional
    public void refreshAfterAcceptanceReleased(Demand demand) {
        if (demand.getStatus() == DemandStatus.COMPLETED.code()
                || demand.getStatus() == DemandStatus.CANCELLED.code()
                || demand.getStatus() == DemandStatus.EXPIRED.code()) {
            return;
        }
        if (demand.getAcceptedPerson() <= 0) {
            demand.setStatus(isDeadlinePassed(demand)
                    ? DemandStatus.EXPIRED.code()
                    : DemandStatus.OPEN.code());
        } else {
            demand.setStatus(DemandStatus.IN_PROGRESS.code());
        }
        demandRepository.save(demand);
    }

    /**
     * 将所有有效接单完成后标记需求完成。
     *
     * @param demand 需求实体
     */
    @Transactional
    public void markCompleted(Demand demand) {
        demand.setStatus(DemandStatus.COMPLETED.code());
        demandRepository.save(demand);
    }

    /**
     * 将截止时间已过且完全没有接单的需求标记为过期。
     */
    @Transactional
    public void expirePastDeadlineDemands() {
        LocalDateTime now = LocalDateTime.now();
        demandRepository.findAllByStatusInAndDeadlineBeforeAndDeletedAtIsNull(
                        List.of(DemandStatus.OPEN.code()),
                        now)
                .forEach(demand -> {
                    demand.setStatus(demand.getAcceptedPerson() > 0
                            ? DemandStatus.IN_PROGRESS.code()
                            : DemandStatus.EXPIRED.code());
                    demandRepository.save(demand);
                });
    }

    /**
     * 将请求字段写入需求实体。
     *
     * @param demand 需求实体
     * @param request 请求内容
     */
    private void applyRequest(Demand demand, DemandRequest request) {
        applyRequest(
                demand,
                request,
                request.picturesUrl() == null ? List.of() : request.picturesUrl());
    }

    /**
     * 将请求字段和最终图片列表写入需求实体。
     *
     * @param demand 需求实体
     * @param request 请求内容
     * @param picturesUrl 最终图片地址列表
     */
    private void applyRequest(Demand demand, DemandRequest request, List<String> picturesUrl) {
        demand.setTitle(request.title() == null ? "" : request.title().trim());
        demand.setContent(request.content() == null ? "" : request.content().trim());
        demand.setPicturesUrl(List.copyOf(picturesUrl));
        demand.setScheduledTime(request.scheduledTime());
        demand.setSchoolId(request.schoolId() == null ? 0L : request.schoolId());
        demand.setCategory(request.category() == null ? "" : request.category().trim());
        demand.setLocation(request.location() == null ? null : request.location().trim());
        demand.setDeadline(request.deadline());
        demand.setNeedPerson(request.needPerson() == null ? 1 : request.needPerson());
    }

    /**
     * 校验发布者身份。
     *
     * @param currentUserId 当前用户 ID
     * @param demand 需求实体
     */
    private void requirePublisher(Long currentUserId, Demand demand) {
        if (!demand.getPublisher().getId().equals(currentUserId)) {
            throw new BusinessException(HttpStatus.FORBIDDEN, "只有需求发布者可以执行此操作");
        }
    }

    /**
     * 校验截止时间。
     *
     * @param deadline 截止时间
     */
    private void validateDeadline(LocalDateTime deadline) {
        if (deadline != null && !deadline.isAfter(LocalDateTime.now())) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, "接取截止时间必须晚于当前时间");
        }
    }

    /**
     * 校验请求是否具备立即发布所需的完整信息。
     *
     * @param request 请求内容
     */
    private void validateForPublish(DemandRequest request) {
        if (!StringUtils.hasText(request.title())) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, "请填写请求标题");
        }
        if (request.title().trim().length() > 120) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, "请求标题不能超过 120 个字符");
        }
        if (!StringUtils.hasText(request.content())) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, "请填写请求说明");
        }
        if (!StringUtils.hasText(request.category())) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, "请选择请求类型");
        }
        if (request.category().trim().length() > 32) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, "请求类型不能超过 32 个字符");
        }
        if (request.schoolId() == null) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, "请选择校区");
        }
        if (request.needPerson() == null || request.needPerson() < 1) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, "请输入有效的需要人数");
        }
        validateDeadline(request.deadline());
    }

    /**
     * 校验草稿是否具备发布所需的完整信息。
     *
     * @param demand 草稿实体
     */
    private void validateForPublish(Demand demand) {
        if (!StringUtils.hasText(demand.getTitle())) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, "请填写请求标题");
        }
        if (!StringUtils.hasText(demand.getContent())) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, "请填写请求说明");
        }
        if (!StringUtils.hasText(demand.getCategory())) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, "请选择请求类型");
        }
        if (demand.getSchoolId() == null || demand.getSchoolId() <= 0) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, "请选择校区");
        }
        if (demand.getNeedPerson() == null || demand.getNeedPerson() < 1) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, "请输入有效的需要人数");
        }
        if (demand.getDeadline() != null && !demand.getDeadline().isAfter(LocalDateTime.now())) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, "请先更新已过期的接取截止时间");
        }
    }

    /**
     * 判断需求接取截止时间是否已经经过。
     *
     * @param demand 需求实体
     * @return 是否已过截止时间
     */
    private boolean isDeadlinePassed(Demand demand) {
        return demand.getDeadline() != null && !demand.getDeadline().isAfter(LocalDateTime.now());
    }
}
