package com.example.backend.service;

import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.List;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.example.backend.domain.Statuses.AcceptanceStatus;
import com.example.backend.domain.Statuses.ConversationStatus;
import com.example.backend.domain.Statuses.ConversationType;
import com.example.backend.domain.Statuses.DemandStatus;
import com.example.backend.domain.Statuses.MemberRole;
import com.example.backend.domain.Statuses.MemberStatus;
import com.example.backend.dto.conversation.ConversationMemberResponse;
import com.example.backend.dto.conversation.ConversationResponse;
import com.example.backend.entity.Acceptance;
import com.example.backend.entity.Conversation;
import com.example.backend.entity.ConversationMember;
import com.example.backend.entity.Demand;
import com.example.backend.entity.User;
import com.example.backend.exception.BusinessException;
import com.example.backend.repository.AcceptanceRepository;
import com.example.backend.repository.ConversationMemberRepository;
import com.example.backend.repository.ConversationRepository;
import com.example.backend.repository.DemandRepository;

/**
 * 需求群聊、需求内私聊和成员未读状态业务服务。
 */
@Service
public class ConversationService {

    private final ConversationRepository conversationRepository;
    private final ConversationMemberRepository memberRepository;
    private final DemandRepository demandRepository;
    private final AcceptanceRepository acceptanceRepository;
    private final UserService userService;

    /**
     * 创建会话服务。
     *
     * @param conversationRepository 会话仓库
     * @param memberRepository 会话成员仓库
     * @param demandRepository 需求仓库
     * @param acceptanceRepository 接单仓库
     * @param userService 用户服务
     */
    public ConversationService(
            ConversationRepository conversationRepository,
            ConversationMemberRepository memberRepository,
            DemandRepository demandRepository,
            AcceptanceRepository acceptanceRepository,
            UserService userService) {
        this.conversationRepository = conversationRepository;
        this.memberRepository = memberRepository;
        this.demandRepository = demandRepository;
        this.acceptanceRepository = acceptanceRepository;
        this.userService = userService;
    }

    /**
     * 在已有同学参加后，为多人需求创建或重新激活唯一的群聊。
     *
     * @param demand 需求实体
     * @return 需求群聊
     */
    private Conversation createGroupForDemand(Demand demand) {
        String key = Conversation.groupKey(demand.getId());
        return conversationRepository.findByConversationKey(key)
                .map(existing -> {
                    if (existing.getStatus() != ConversationStatus.ACTIVE.code()) {
                        existing.setStatus(ConversationStatus.ACTIVE.code());
                        existing = conversationRepository.save(existing);
                    }
                    addMemberInternal(existing, demand.getPublisher(), MemberRole.PUBLISHER);
                    return existing;
                })
                .orElseGet(() -> {
                    Conversation conversation = new Conversation();
                    conversation.setType(ConversationType.GROUP.code());
                    conversation.setDemand(demand);
                    conversation.setStatus(ConversationStatus.ACTIVE.code());
                    Conversation saved = conversationRepository.saveAndFlush(conversation);
                    addMemberInternal(saved, demand.getPublisher(), MemberRole.PUBLISHER);
                    return conversationRepository.findByConversationKey(key).orElse(saved);
                });
    }

    /**
     * 获取当前用户有权访问的需求群聊。
     *
     * @param currentUserId 当前用户 ID
     * @param demandId 需求 ID
     * @return 群聊响应
     */
    @Transactional
    public ConversationResponse getGroupForUser(Long currentUserId, Long demandId) {
        Demand demand = requireDemand(demandId);
        if (demand.getNeedPerson() != null && demand.getNeedPerson() <= 1) {
            throw new BusinessException(HttpStatus.CONFLICT, "这个请求只需要一位同学，请直接发起对话");
        }
        Conversation conversation = conversationRepository.findByConversationKey(Conversation.groupKey(demandId))
                .orElseThrow(() -> new BusinessException(HttpStatus.NOT_FOUND, "需求群聊不存在"));
        if (conversation.getStatus() == ConversationStatus.ACTIVE.code()
                && !hasActiveAcceptor(conversation.getId())) {
            throw new BusinessException(HttpStatus.CONFLICT, "还没有同学参加互助，暂时不能进入群聊");
        }
        ConversationMember member = requireActiveMember(conversation.getId(), currentUserId);
        return toResponse(conversation, member);
    }

    /**
     * 创建或获取需求内两个用户的私聊。
     *
     * @param currentUserId 当前用户 ID
     * @param demandId 需求 ID
     * @param otherUserId 另一位用户 ID
     * @return 私聊会话
     */
    @Transactional
    public ConversationResponse createOrGetPrivate(
            Long currentUserId,
            Long demandId,
            Long otherUserId) {
        if (currentUserId.equals(otherUserId)) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, "不能与自己创建私聊");
        }
        Demand demand = requireDemand(demandId);
        if (demand.getNeedPerson() == null || demand.getNeedPerson() > 1) {
            throw new BusinessException(HttpStatus.CONFLICT, "多人请求只能使用群聊沟通");
        }
        User currentUser = userService.requireActiveUser(currentUserId);
        User otherUser = userService.requireActiveUser(otherUserId);
        Long lowId = Math.min(currentUserId, otherUserId);
        Long highId = Math.max(currentUserId, otherUserId);
        String key = Conversation.privateKey(demandId, lowId, highId);
        Conversation existing = conversationRepository.findByConversationKey(key).orElse(null);
        Conversation conversation;
        if (existing != null) {
            conversation = existing;
        } else {
            if (demand.getStatus() == DemandStatus.COMPLETED.code()
                    || demand.getStatus() == DemandStatus.CANCELLED.code()
                    || demand.getStatus() == DemandStatus.EXPIRED.code()) {
                throw new BusinessException(HttpStatus.CONFLICT, "需求已结束，不能新建私聊");
            }
            validatePrivateParticipants(demand, currentUserId, otherUserId);
            conversation = createPrivateConversation(demand, currentUser, otherUser, lowId, highId, key);
        }
        ConversationMember member = requireActiveMember(conversation.getId(), currentUserId);
        return toResponse(conversation, member);
    }

    /**
     * 分页获取当前用户参与的会话。
     *
     * @param currentUserId 当前用户 ID
     * @param pageable 分页参数
     * @return 会话分页结果
     */
    @Transactional(readOnly = true)
    public Page<ConversationResponse> listForUser(Long currentUserId, Pageable pageable) {
        userService.requireActiveUser(currentUserId);
        Page<ConversationMember> page = memberRepository.findUserConversations(
                currentUserId,
                MemberStatus.ACTIVE.code(),
                pageable);
        List<ConversationResponse> content = page.getContent().stream()
                .filter(member -> shouldExposeConversation(member.getConversation()))
                .map(member -> toResponse(member.getConversation(), member))
                .toList();
        return new PageImpl<>(content, pageable, page.getTotalElements());
    }

    /**
     * 获取当前用户有权访问的会话详情。
     *
     * @param currentUserId 当前用户 ID
     * @param conversationId 会话 ID
     * @return 会话详情
     */
    @Transactional(readOnly = true)
    public ConversationResponse getForUser(Long currentUserId, Long conversationId) {
        Conversation conversation = requireConversation(conversationId);
        if (conversation.getType() == ConversationType.PRIVATE.code()
                && (conversation.getDemand().getNeedPerson() == null
                        || conversation.getDemand().getNeedPerson() > 1)) {
            throw new BusinessException(HttpStatus.CONFLICT, "多人请求只能使用群聊沟通");
        }
        ConversationMember member = requireActiveMember(conversationId, currentUserId);
        return toResponse(conversation, member);
    }

    /**
     * 将会话中指定用户的未读消息数清零。
     *
     * @param currentUserId 当前用户 ID
     * @param conversationId 会话 ID
     * @return 更新后的成员响应
     */
    @Transactional
    public ConversationMemberResponse markRead(Long currentUserId, Long conversationId) {
        ConversationMember member = memberRepository.findLockedMember(conversationId, currentUserId)
                .orElseThrow(() -> new BusinessException(HttpStatus.FORBIDDEN, "无权访问此会话"));
        if (member.getStatus() != MemberStatus.ACTIVE.code()) {
            throw new BusinessException(HttpStatus.FORBIDDEN, "已退出该会话");
        }
        member.setUnreadCount(0);
        return ConversationMemberResponse.from(memberRepository.save(member));
    }

    /**
     * 归档会话。群聊仅需求发布者可归档，私聊任一参与方可归档。
     *
     * @param currentUserId 当前用户 ID
     * @param conversationId 会话 ID
     * @return 归档后的会话
     */
    @Transactional
    public ConversationResponse archive(Long currentUserId, Long conversationId) {
        Conversation conversation = conversationRepository.findLockedById(conversationId)
                .orElseThrow(() -> new BusinessException(HttpStatus.NOT_FOUND, "会话不存在"));
        ConversationMember member = requireActiveMember(conversationId, currentUserId);
        if (conversation.getType() == ConversationType.GROUP.code()
                && !conversation.getDemand().getPublisher().getId().equals(currentUserId)) {
            throw new BusinessException(HttpStatus.FORBIDDEN, "只有需求发布者可以归档需求群聊");
        }
        conversation.setStatus(ConversationStatus.ARCHIVED.code());
        return toResponse(conversationRepository.save(conversation), member);
    }

    /**
     * 同学参加互助后按所需人数创建对应对话：
     * 只需 1 人时创建一对一对话，需要多人时创建群聊。
     *
     * @param demand 需求实体
     * @param acceptor 参加互助的同学
     * @return 对应的对话
     */
    @Transactional
    public Conversation ensureForAcceptance(Demand demand, User acceptor) {
        if (demand.getNeedPerson() != null && demand.getNeedPerson() <= 1) {
            return ensurePrivateForAcceptance(demand, acceptor);
        }
        Conversation group = createGroupForDemand(demand);
        addMemberInternal(group, acceptor, MemberRole.ACCEPTOR);
        return group;
    }

    /**
     * 接单取消后将接单者标记为已退出群聊。
     *
     * @param demandId 需求 ID
     * @param acceptorId 接单者 ID
     */
    @Transactional
    public void leaveGroup(Long demandId, Long acceptorId) {
        conversationRepository.findByConversationKey(Conversation.groupKey(demandId))
                .flatMap(conversation -> memberRepository.findByConversation_IdAndUser_Id(
                        conversation.getId(),
                        acceptorId))
                .ifPresent(member -> {
                    member.setStatus(MemberStatus.LEFT.code());
                    member.setUnreadCount(0);
                    memberRepository.save(member);
                });
    }

    /**
     * 单个互助关系取消或过期后关闭对应对话。
     * 多人互助中只移出该同学；若已无人参加，则同时结束整个请求下的对话。
     *
     * @param demand 需求实体
     * @param acceptor 退出互助的同学
     */
    @Transactional
    public void handleAcceptanceClosed(Demand demand, User acceptor) {
        Long demandId = demand.getId();
        leaveGroup(demandId, acceptor.getId());
        conversationRepository.findAllByDemand_Id(demandId).stream()
                .filter(conversation -> conversation.getType() == ConversationType.PRIVATE.code())
                .filter(conversation -> conversation.getStatus() == ConversationStatus.ACTIVE.code())
                .filter(conversation -> isPrivateParticipant(conversation, acceptor.getId()))
                .forEach(conversation -> {
                    conversation.setStatus(ConversationStatus.COMPLETED.code());
                    conversationRepository.save(conversation);
                });
        if ((demand.getAcceptedPerson() == null || demand.getAcceptedPerson() <= 0)
                && demand.getStatus() != DemandStatus.COMPLETED.code()
                && demand.getStatus() != DemandStatus.CANCELLED.code()) {
            completeDemandConversations(demandId);
        }
    }

    /**
     * 需求完成后将该需求下的进行中会话标记为已完成。
     *
     * @param demandId 需求 ID
     */
    @Transactional
    public void completeDemandConversations(Long demandId) {
        requireDemand(demandId);
        conversationRepository.findAllByDemand_Id(demandId).forEach(conversation -> {
            if (conversation.getStatus() == ConversationStatus.ACTIVE.code()) {
                    conversation.setStatus(ConversationStatus.COMPLETED.code());
                    conversationRepository.save(conversation);
            }
        });
    }

    /**
     * 归档需求下的群聊和私聊。
     *
     * @param demandId 需求 ID
     */
    @Transactional
    public void archiveDemandConversations(Long demandId) {
        conversationRepository.findAllByDemand_Id(demandId).forEach(conversation -> {
            conversation.setStatus(ConversationStatus.ARCHIVED.code());
            conversationRepository.save(conversation);
        });
    }

    /**
     * 获取会话实体。
     *
     * @param conversationId 会话 ID
     * @return 会话实体
     */
    @Transactional(readOnly = true)
    public Conversation requireConversation(Long conversationId) {
        return conversationRepository.findById(conversationId)
                .orElseThrow(() -> new BusinessException(HttpStatus.NOT_FOUND, "会话不存在"));
    }

    /**
     * 校验当前用户是活跃会话成员。
     *
     * @param conversationId 会话 ID
     * @param userId 用户 ID
     * @return 活跃成员
     */
    @Transactional(readOnly = true)
    public ConversationMember requireActiveMember(Long conversationId, Long userId) {
        ConversationMember member = memberRepository.findByConversation_IdAndUser_Id(conversationId, userId)
                .orElseThrow(() -> new BusinessException(HttpStatus.FORBIDDEN, "无权访问此会话"));
        if (member.getStatus() != MemberStatus.ACTIVE.code()) {
            throw new BusinessException(HttpStatus.FORBIDDEN, "已退出该会话");
        }
        return member;
    }

    /**
     * 构造会话响应。
     *
     * @param conversation 会话实体
     * @param currentMember 当前用户成员记录
     * @return 会话响应
     */
    public ConversationResponse toResponse(Conversation conversation, ConversationMember currentMember) {
        List<ConversationMemberResponse> members = memberRepository
                .findAllByConversation_IdAndStatus(
                        conversation.getId(),
                        MemberStatus.ACTIVE.code())
                .stream()
                .sorted(Comparator.comparing(member -> member.getUser().getId()))
                .map(member -> ConversationMemberResponse.from(
                        member,
                        member.getUser().getId().equals(currentMember.getUser().getId())))
                .toList();
        return ConversationResponse.from(conversation, currentMember.getUnreadCount(), members);
    }

    /**
     * 在成员不存在时加入，已退出时重新激活。
     *
     * @param conversation 会话
     * @param user 用户
     * @param role 成员角色
     */
    private void addMemberInternal(Conversation conversation, User user, MemberRole role) {
        ConversationMember member = memberRepository
                .findByConversation_IdAndUser_Id(conversation.getId(), user.getId())
                .orElseGet(() -> {
                    ConversationMember created = new ConversationMember();
                    created.setConversation(conversation);
                    created.setUser(user);
                    created.setJoinedAt(LocalDateTime.now());
                    return created;
                });
        member.setRole(role.code());
        member.setStatus(MemberStatus.ACTIVE.code());
        memberRepository.save(member);
    }

    /**
     * 为单人请求创建或重新激活发起人与参加同学之间的直接对话。
     */
    private Conversation ensurePrivateForAcceptance(Demand demand, User acceptor) {
        User publisher = demand.getPublisher();
        Long lowId = Math.min(publisher.getId(), acceptor.getId());
        Long highId = Math.max(publisher.getId(), acceptor.getId());
        String key = Conversation.privateKey(demand.getId(), lowId, highId);
        Conversation existing = conversationRepository.findByConversationKey(key).orElse(null);
        if (existing == null) {
            return createPrivateConversation(demand, publisher, acceptor, lowId, highId, key);
        }
        if (existing.getStatus() != ConversationStatus.ACTIVE.code()) {
            existing.setStatus(ConversationStatus.ACTIVE.code());
            existing = conversationRepository.save(existing);
        }
        addMemberInternal(existing, publisher, MemberRole.PUBLISHER);
        addMemberInternal(existing, acceptor, MemberRole.ACCEPTOR);
        return existing;
    }

    /**
     * 判断用户是否为直接对话的参与方。
     */
    private boolean isPrivateParticipant(Conversation conversation, Long userId) {
        return conversation.getPrivateUserLow() != null
                && conversation.getPrivateUserHigh() != null
                && (conversation.getPrivateUserLow().getId().equals(userId)
                        || conversation.getPrivateUserHigh().getId().equals(userId));
    }

    /**
     * 创建私聊及固定两名成员。
     *
     * @param demand 需求
     * @param currentUser 当前用户
     * @param otherUser 另一位用户
     * @param lowId 较小用户 ID
     * @param highId 较大用户 ID
     * @param key 会话键
     * @return 私聊会话
     */
    private Conversation createPrivateConversation(
            Demand demand,
            User currentUser,
            User otherUser,
            Long lowId,
            Long highId,
            String key) {
        User lowUser = currentUser.getId().equals(lowId) ? currentUser : otherUser;
        User highUser = currentUser.getId().equals(highId) ? currentUser : otherUser;
        Conversation conversation = new Conversation();
        conversation.setType(ConversationType.PRIVATE.code());
        conversation.setDemand(demand);
        conversation.setPrivateUserLow(lowUser);
        conversation.setPrivateUserHigh(highUser);
        conversation.setStatus(ConversationStatus.ACTIVE.code());
        Conversation saved = conversationRepository.saveAndFlush(conversation);

        MemberRole lowRole = lowUser.getId().equals(demand.getPublisher().getId())
                ? MemberRole.PUBLISHER
                : MemberRole.ACCEPTOR;
        MemberRole highRole = highUser.getId().equals(demand.getPublisher().getId())
                ? MemberRole.PUBLISHER
                : MemberRole.ACCEPTOR;
        addMemberInternal(saved, lowUser, lowRole);
        addMemberInternal(saved, highUser, highRole);
        return conversationRepository.findByConversationKey(key).orElse(saved);
    }

    /**
     * 校验私聊双方包含需求发布者，且另一位是有效接单者。
     *
     * @param demand 需求
     * @param firstUserId 第一位用户 ID
     * @param secondUserId 第二位用户 ID
     */
    private void validatePrivateParticipants(Demand demand, Long firstUserId, Long secondUserId) {
        Long publisherId = demand.getPublisher().getId();
        Long acceptorId;
        if (publisherId.equals(firstUserId)) {
            acceptorId = secondUserId;
        } else if (publisherId.equals(secondUserId)) {
            acceptorId = firstUserId;
        } else {
            throw new BusinessException(HttpStatus.FORBIDDEN, "私聊双方必须包含需求发布者");
        }
        Acceptance acceptance = acceptanceRepository.findByDemand_IdAndAcceptor_Id(demand.getId(), acceptorId)
                .orElseThrow(() -> new BusinessException(HttpStatus.FORBIDDEN, "对方不是该需求的接单者"));
        if (acceptance.getStatus() == AcceptanceStatus.CANCELLED.code()
                || acceptance.getStatus() == AcceptanceStatus.EXPIRED.code()) {
            throw new BusinessException(HttpStatus.CONFLICT, "该接单关系已经结束");
        }
    }

    /**
     * 判断多人请求的群聊中是否存在有效参加者。
     */
    private boolean hasActiveAcceptor(Long conversationId) {
        return memberRepository.findAllByConversation_IdAndStatus(
                        conversationId,
                        MemberStatus.ACTIVE.code())
                .stream()
                .anyMatch(member -> member.getRole() == MemberRole.ACCEPTOR.code());
    }

    /**
     * 隐藏历史遗留的无效群聊：单人请求不显示群聊，无人参加的进行中群聊不显示。
     */
    private boolean shouldExposeConversation(Conversation conversation) {
        Demand demand = conversation.getDemand();
        if (conversation.getType() == ConversationType.PRIVATE.code()) {
            return demand.getNeedPerson() != null && demand.getNeedPerson() <= 1;
        }
        if (demand.getNeedPerson() != null && demand.getNeedPerson() <= 1) {
            return false;
        }
        if (conversation.getStatus() == ConversationStatus.ACTIVE.code()) {
            return hasActiveAcceptor(conversation.getId());
        }
        return true;
    }

    /**
     * 读取未删除需求。
     *
     * @param demandId 需求 ID
     * @return 需求实体
     */
    private Demand requireDemand(Long demandId) {
        return demandRepository.findByIdAndDeletedAtIsNull(demandId)
                .orElseThrow(() -> new BusinessException(HttpStatus.NOT_FOUND, "需求不存在"));
    }
}
