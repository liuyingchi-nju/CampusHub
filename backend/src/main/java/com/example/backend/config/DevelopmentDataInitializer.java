package com.example.backend.config;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Profile;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import com.example.backend.domain.Statuses.AcceptanceStatus;
import com.example.backend.domain.Statuses.ConversationStatus;
import com.example.backend.domain.Statuses.ConversationType;
import com.example.backend.domain.Statuses.DemandStatus;
import com.example.backend.domain.Statuses.MemberRole;
import com.example.backend.domain.Statuses.MemberStatus;
import com.example.backend.domain.Statuses.MessageStatus;
import com.example.backend.domain.Statuses.MessageType;
import com.example.backend.domain.Statuses.UserStatus;
import com.example.backend.entity.Acceptance;
import com.example.backend.entity.Comment;
import com.example.backend.entity.Conversation;
import com.example.backend.entity.ConversationMember;
import com.example.backend.entity.Demand;
import com.example.backend.entity.Message;
import com.example.backend.entity.User;
import com.example.backend.repository.AcceptanceRepository;
import com.example.backend.repository.CommentRepository;
import com.example.backend.repository.ConversationMemberRepository;
import com.example.backend.repository.ConversationRepository;
import com.example.backend.repository.DemandRepository;
import com.example.backend.repository.MessageRepository;
import com.example.backend.repository.UserRepository;

/**
 * 首次启动时写入一组结构完整、规模适中的演示数据。
 *
 * <p>只有在用户表为空且 {@code app.seed.enabled=true} 时执行；所有写入位于同一事务中，
 * 初始化失败不会留下半套数据。</p>
 *
 * <p>规模：300 用户 / 2400 需求 / 60 模板 × 40 轮变体。接单者选取使用独立游标，
 * 保证每个用户至少有一次接单和会话（作为发布者和/或接单者）。</p>
 */
@Component
@Profile("!test")
@ConditionalOnProperty(prefix = "app.seed", name = "enabled", havingValue = "true", matchIfMissing = true)
public class DevelopmentDataInitializer implements CommandLineRunner {

    private static final Logger log = LoggerFactory.getLogger(DevelopmentDataInitializer.class);
    private static final String DEFAULT_PASSWORD = "123456";
    private static final String DEFAULT_AVATAR = "/api/files/default-avatar.png";
    private static final String TEST_IMAGE = "/api/files/test.jpg";
    private static final int USER_COUNT = 300;
    private static final int DEMAND_COUNT = 2400;

    private final UserRepository userRepository;
    private final DemandRepository demandRepository;
    private final AcceptanceRepository acceptanceRepository;
    private final ConversationRepository conversationRepository;
    private final ConversationMemberRepository memberRepository;
    private final MessageRepository messageRepository;
    private final CommentRepository commentRepository;
    private final PasswordEncoder passwordEncoder;

    public DevelopmentDataInitializer(
            UserRepository userRepository,
            DemandRepository demandRepository,
            AcceptanceRepository acceptanceRepository,
            ConversationRepository conversationRepository,
            ConversationMemberRepository memberRepository,
            MessageRepository messageRepository,
            CommentRepository commentRepository,
            PasswordEncoder passwordEncoder) {
        this.userRepository = userRepository;
        this.demandRepository = demandRepository;
        this.acceptanceRepository = acceptanceRepository;
        this.conversationRepository = conversationRepository;
        this.memberRepository = memberRepository;
        this.messageRepository = messageRepository;
        this.commentRepository = commentRepository;
        this.passwordEncoder = passwordEncoder;
    }

    @Override
    @Transactional
    public void run(String... args) {
        if (userRepository.count() > 0) {
            log.info("已有业务数据，跳过开发数据初始化");
            return;
        }

        LocalDateTime now = LocalDateTime.now();
        List<User> users = createUsers(now);
        List<Demand> demands = createDemands(users, now);
        Map<Long, List<Integer>> receivedScores = createAcceptancesAndConversations(users, demands, now);
        updateUserRatings(users, receivedScores);

        log.info(
                "开发数据初始化完成：用户 {}，需求 {}，接单 {}，会话 {}，消息 {}，评价 {}；演示账号 {}，密码 {}",
                userRepository.count(),
                demandRepository.count(),
                acceptanceRepository.count(),
                conversationRepository.count(),
                messageRepository.count(),
                commentRepository.count(),
                users.get(0).getPhone(),
                DEFAULT_PASSWORD);
    }

    /**
     * 创建 300 名演示用户。通过 20 姓氏 × 20 名字组合，保证姓名不重复。
     */
    private List<User> createUsers(LocalDateTime now) {
        String[] surnames = {
                "王", "李", "张", "刘", "陈", "杨", "赵", "黄", "周", "吴",
                "徐", "孙", "马", "朱", "胡", "郭", "何", "高", "林", "罗"
        };
        String[] givenNames = {
                "明轩", "欣怡", "浩然", "雨桐", "俊杰", "梦琪", "思远", "佳怡", "子涵", "宇航",
                "雅静", "博文", "静怡", "嘉豪", "诗涵", "语桐", "梓萱", "一诺", "浩宇", "梓涵"
        };
        int[] creditPool = {
                96, 88, 92, 75, 83, 90, 87, 79, 94, 86,
                81, 91, 95, 85, 89, 77, 82, 93, 80, 84,
                97, 78, 76, 99, 98, 73, 72, 74, 71, 70,
                68, 65, 62, 60, 58, 55, 52, 50, 48, 45
        };

        String password = passwordEncoder.encode(DEFAULT_PASSWORD);
        List<User> users = new ArrayList<>();

        for (int index = 0; index < USER_COUNT; index++) {
            User user = new User();
            String surname = surnames[index % surnames.length];
            String given = givenNames[(index % surnames.length + index / surnames.length) % givenNames.length];
            user.setName(surname + given);
            user.setPhone("138" + String.format("%08d", index + 1));
            user.setPassword(password);
            user.setSchoolId(1L);
            user.setStudentId(String.format("SE2026%04d", index + 1));
            user.setCreditScore(creditPool[index % creditPool.length]);
            user.setAvatarUrl(DEFAULT_AVATAR);
            user.setRatingAvg(BigDecimal.ZERO.setScale(2));
            user.setStatus(UserStatus.NORMAL.code());
            user.setCreatedAt(now.minusDays(200L - (index % 150)));
            users.add(userRepository.save(user));
        }
        return users;
    }

    /**
     * 创建 2400 条覆盖多种状态和分类的校园需求。
     * 60 个模板 × 40 轮变体；模板分配使用 (index + index/300) % 60，使同一用户发布的
     * 8 个需求来自不同模板（避免 index % 60 的周期性问题）。
     */
    private List<Demand> createDemands(List<User> users, LocalDateTime now) {
        List<DemandSeed> seeds = demandSeeds();
        List<Demand> demands = new ArrayList<>();

        for (int index = 0; index < DEMAND_COUNT; index++) {
            int roundIndex = index / users.size();
            DemandSeed seed = seeds.get((index + roundIndex) % seeds.size());
            int variant = index / 60;

            User publisher = users.get(index % users.size());
            LocalDateTime createdAt = now
                    .minusDays(seed.createdDaysAgo() + (index % 7))
                    .minusHours(index % 24);
            LocalDateTime deadline;
            LocalDateTime scheduledTime;
            if (seed.status() == DemandStatus.COMPLETED) {
                deadline = now.minusDays(7).minusHours(index % 4L);
                scheduledTime = now.minusDays(6).plusHours(index % 6L);
            } else if (seed.status() == DemandStatus.EXPIRED) {
                deadline = now.minusDays(1 + index % 7L);
                scheduledTime = deadline.plusDays(1).plusHours(index % 4L);
            } else {
                deadline = now.plusDays(seed.deadlineDaysFromNow() + (index % 7));
                scheduledTime = deadline.plusDays(1L + index % 3L);
            }

            Demand demand = new Demand();
            demand.setPublisher(publisher);
            demand.setTitle(variantTitle(seed.title(), variant));
            demand.setContent(seed.content());
            demand.setPicturesUrl(List.of());
            demand.setScheduledTime(scheduledTime);
            demand.setSchoolId(1L);
            demand.setCategory(seed.category());
            demand.setLocation(seed.location());
            demand.setDeadline(deadline);
            demand.setNeedPerson(seed.needPerson());
            demand.setAcceptedPerson(0);
            demand.setStatus(seed.status().code());
            demand.setCreatedAt(createdAt);
            demand.setUpdatedAt(createdAt.plusHours(2));
            demands.add(demandRepository.save(demand));
        }
        return demands;
    }

    /** variant=0 保留原标题，variant>0 追加 "（第N期）" 区分不同轮次。 */
    private String variantTitle(String baseTitle, int variant) {
        return variant == 0 ? baseTitle : baseTitle + "（第" + (variant + 1) + "期）";
    }

    /**
     * 根据需求状态创建接单、群聊、私聊、消息和已完成接单的评价。
     * 接单者选取改用独立游标，保证 1160 次接单均匀覆盖 300 个用户。
     */
    private Map<Long, List<Integer>> createAcceptancesAndConversations(
            List<User> users,
            List<Demand> demands,
            LocalDateTime now) {
        Map<Long, List<Integer>> receivedScores = new HashMap<>();
        int[] acceptorCursor = {0};

        for (int index = 0; index < demands.size(); index++) {
            Demand demand = demands.get(index);
            User publisher = demand.getPublisher();
            if (demand.getStatus() == DemandStatus.DRAFT.code()) {
                continue;
            }

            boolean multiPerson = demand.getNeedPerson() > 1;
            Conversation group = null;
            List<ConversationMember> groupMembers = new ArrayList<>();

            if (demand.getStatus() == DemandStatus.OPEN.code()) {
                // 新规则下，可参加请求必须保持无人参加，也不能提前创建任何对话。
                continue;
            }

            if (demand.getStatus() == DemandStatus.IN_PROGRESS.code()) {
                User primaryAcceptor = nextAcceptor(users, acceptorCursor, publisher);
                List<User> acceptors = new ArrayList<>();
                acceptors.add(primaryAcceptor);
                if (multiPerson) {
                    User secondaryAcceptor = nextAcceptor(users, acceptorCursor, publisher, primaryAcceptor);
                    acceptors.add(secondaryAcceptor);
                    group = createConversation(
                            demand, ConversationType.GROUP, null, null,
                            ConversationStatus.ACTIVE,
                            now.minusDays(2));
                    groupMembers.add(addMember(group, publisher, MemberRole.PUBLISHER, group.getCreatedAt()));
                }
                for (User acceptor : acceptors) {
                    createAcceptance(demand, acceptor, AcceptanceStatus.IN_PROGRESS, now.minusDays(2));
                    if (group != null) {
                        groupMembers.add(addMember(group, acceptor, MemberRole.ACCEPTOR, now.minusDays(1)));
                    }
                }
                demand.setAcceptedPerson(acceptors.size());
                demand.setUpdatedAt(now.minusHours(8));
                demandRepository.save(demand);

                if (!multiPerson) {
                    Conversation privateConversation = createConversation(
                            demand, ConversationType.PRIVATE, publisher, primaryAcceptor,
                            ConversationStatus.ACTIVE, now.minusDays(1));
                    List<ConversationMember> privateMembers = List.of(
                            addMember(privateConversation, publisher, MemberRole.PUBLISHER,
                                    privateConversation.getCreatedAt()),
                            addMember(privateConversation, primaryAcceptor, MemberRole.ACCEPTOR,
                                    privateConversation.getCreatedAt()));
                    seedMessages(privateConversation, privateMembers, List.of(
                            "我已经确认参加互助了，想再核对一下交付格式和时间。",
                            "没有问题，我把具体要求整理成清单发给你。",
                            "收到，我今晚先完成第一版，明天再根据反馈调整。",
                            "辛苦了，完成后直接在这里告诉我就好。"), now.minusHours(18));
                }
                if (group != null) {
                    seedMessages(group, groupMembers, List.of(
                            "大家好，这次互助已经进入进行中阶段，重要信息我会集中发在群里。",
                            "我已经看过请求说明，当前安排没有问题。",
                            "如果需要补充材料，请在今晚九点前告诉我。"), now.minusHours(8));
                }
                continue;
            }

            if (demand.getStatus() == DemandStatus.COMPLETED.code()) {
                User primaryAcceptor = nextAcceptor(users, acceptorCursor, publisher);
                List<User> completedAcceptors = new ArrayList<>();
                completedAcceptors.add(primaryAcceptor);
                int requiredPeople = Math.max(1, demand.getNeedPerson());
                while (completedAcceptors.size() < requiredPeople) {
                    completedAcceptors.add(nextAcceptor(
                            users,
                            acceptorCursor,
                            completedAcceptors.toArray(User[]::new)));
                }
                if (multiPerson) {
                    group = createConversation(
                            demand, ConversationType.GROUP, null, null,
                            ConversationStatus.COMPLETED,
                            now.minusDays(8));
                    groupMembers.add(addMember(group, publisher, MemberRole.PUBLISHER, group.getCreatedAt()));
                }
                List<Acceptance> completedRecords = new ArrayList<>();
                for (User acceptor : completedAcceptors) {
                    Acceptance completed = createAcceptance(
                            demand, acceptor, AcceptanceStatus.COMPLETED, now.minusDays(8));
                    completedRecords.add(completed);
                    if (group != null) {
                        groupMembers.add(addMember(group, acceptor, MemberRole.ACCEPTOR, now.minusDays(7)));
                    }
                }
                demand.setAcceptedPerson(completedAcceptors.size());
                demand.setUpdatedAt(now.minusDays(5));
                demandRepository.save(demand);
                for (Acceptance completed : completedRecords) {
                    createCompletedComment(demand, completed, now.minusDays(3), receivedScores);
                }

                if (group != null) {
                    seedMessages(group, groupMembers, List.of(
                        "本次互助已经完成，感谢大家配合。",
                            "所有内容都已确认，后续如果有资料需要补充可以继续在这里沟通。",
                            "收到，感谢认真完成，我会在请求方评价里如实反馈。"), now.minusDays(6));
                }
                if (!multiPerson) {
                    Conversation privateConversation = createConversation(
                            demand, ConversationType.PRIVATE, publisher, primaryAcceptor,
                            ConversationStatus.COMPLETED, now.minusDays(8));
                    List<ConversationMember> privateMembers = List.of(
                            addMember(privateConversation, publisher, MemberRole.PUBLISHER,
                                    privateConversation.getCreatedAt()),
                            addMember(privateConversation, primaryAcceptor, MemberRole.ACCEPTOR,
                                    privateConversation.getCreatedAt()));
                    seedMessages(privateConversation, privateMembers, List.of(
                            "最终文件我已经检查完毕，格式和内容都符合要求。",
                            "好的，如果有遗漏请直接告诉我，我再补充。",
                            "没有遗漏，已经提交完成，谢谢你的配合。"), now.minusDays(7));
                }
                continue;
            }

            if (demand.getStatus() == DemandStatus.CANCELLED.code()) {
                User primaryAcceptor = nextAcceptor(users, acceptorCursor, publisher);
                Acceptance cancelled = createAcceptance(
                        demand, primaryAcceptor, AcceptanceStatus.CANCELLED, now.minusDays(4));
                cancelled.setCancelledBy(publisher);
                cancelled.setCancelledAt(now.minusDays(3));
                cancelled.setCancelReason("活动安排调整，需求发布者取消了本次任务");
                acceptanceRepository.save(cancelled);
                demand.setUpdatedAt(now.minusDays(3));
                demandRepository.save(demand);
                Conversation historyConversation;
                List<ConversationMember> historyMembers;
                if (multiPerson) {
                    historyConversation = createConversation(
                            demand, ConversationType.GROUP, null, null,
                            ConversationStatus.ARCHIVED,
                            now.minusDays(4));
                    historyMembers = List.of(
                            addMember(historyConversation, publisher, MemberRole.PUBLISHER,
                                    historyConversation.getCreatedAt()),
                            addMember(historyConversation, primaryAcceptor, MemberRole.ACCEPTOR,
                                    historyConversation.getCreatedAt()));
                } else {
                    historyConversation = createConversation(
                            demand, ConversationType.PRIVATE, publisher, primaryAcceptor,
                            ConversationStatus.ARCHIVED,
                            now.minusDays(4));
                    historyMembers = List.of(
                            addMember(historyConversation, publisher, MemberRole.PUBLISHER,
                                    historyConversation.getCreatedAt()),
                            addMember(historyConversation, primaryAcceptor, MemberRole.ACCEPTOR,
                                    historyConversation.getCreatedAt()));
                }
                seedMessages(historyConversation, historyMembers, List.of(
                        "由于活动时间发生调整，本次请求暂时取消。",
                        "收到，后续如果重新发布我会再关注。"), now.minusDays(4).plusHours(2));
                if (multiPerson) {
                    ConversationMember leftMember = historyMembers.get(1);
                    leftMember.setStatus(MemberStatus.LEFT.code());
                    leftMember.setUnreadCount(0);
                    memberRepository.save(leftMember);
                }
            }
        }
        return receivedScores;
    }

    /**
     * 使用独立游标选取接单者，排除指定用户（发布者、已选接单者），
     * 保证 1160 次接单均匀覆盖 300 个用户。
     */
    private User nextAcceptor(List<User> users, int[] cursor, User... excluded) {
        for (int attempt = 0; attempt < users.size(); attempt++) {
            User candidate = users.get(cursor[0] % users.size());
            cursor[0]++;
            boolean blocked = false;
            for (User ex : excluded) {
                if (ex != null && candidate.getId().equals(ex.getId())) {
                    blocked = true;
                    break;
                }
            }
            if (!blocked) {
                return candidate;
            }
        }
        throw new IllegalStateException("无法找到合适的接单者");
    }

    private Conversation createConversation(
            Demand demand, ConversationType type, User lowUser, User highUser,
            ConversationStatus status, LocalDateTime createdAt) {
        Conversation conversation = new Conversation();
        conversation.setDemand(demand);
        conversation.setType(type.code());
        if (type == ConversationType.PRIVATE) {
            User lower = lowUser.getId() < highUser.getId() ? lowUser : highUser;
            User higher = lowUser.getId() < highUser.getId() ? highUser : lowUser;
            conversation.setPrivateUserLow(lower);
            conversation.setPrivateUserHigh(higher);
        }
        conversation.setStatus(status.code());
        conversation.setCreatedAt(createdAt);
        conversation.setUpdatedAt(createdAt);
        return conversationRepository.saveAndFlush(conversation);
    }

    private ConversationMember addMember(
            Conversation conversation, User user, MemberRole role, LocalDateTime joinedAt) {
        ConversationMember member = new ConversationMember();
        member.setConversation(conversation);
        member.setUser(user);
        member.setRole(role.code());
        member.setUnreadCount(0);
        member.setStatus(MemberStatus.ACTIVE.code());
        member.setJoinedAt(joinedAt);
        member.setUpdatedAt(joinedAt);
        return memberRepository.save(member);
    }

    private Acceptance createAcceptance(
            Demand demand, User acceptor, AcceptanceStatus status, LocalDateTime acceptedAt) {
        Acceptance acceptance = new Acceptance();
        acceptance.setDemand(demand);
        acceptance.setAcceptor(acceptor);
        acceptance.setStatus(status.code());
        acceptance.setAcceptedAt(acceptedAt);
        acceptance.setCreatedAt(acceptedAt);
        acceptance.setUpdatedAt(acceptedAt);

        if (status == AcceptanceStatus.IN_PROGRESS || status == AcceptanceStatus.COMPLETED) {
            acceptance.setConfirmedAt(acceptedAt);
        }
        if (status == AcceptanceStatus.COMPLETED) {
            acceptance.setCompletedAt(acceptedAt.plusDays(3));
            acceptance.setUpdatedAt(acceptedAt.plusDays(3));
        }
        return acceptanceRepository.save(acceptance);
    }

    private void createCompletedComment(
            Demand demand, Acceptance acceptance, LocalDateTime createdAt,
            Map<Long, List<Integer>> receivedScores) {
        String content;
        int score;
        if (acceptance.getAcceptor().getId() % 2 == 0) {
            score = 5;
            content = "沟通及时，完成质量很高，交付内容比预期更完整。整个过程都能主动同步进度，遇到问题时也给出了清晰的解决方案。";
        } else {
            score = 4;
            content = "整体完成得很认真，主要任务都按时交付了。沟通态度很好，后续如果有类似请求会优先考虑再次合作。";
        }

        Comment comment = new Comment();
        comment.setAcceptance(acceptance);
        comment.setPublisher(demand.getPublisher());
        comment.setAcceptor(acceptance.getAcceptor());
        comment.setScore(score);
        comment.setContent(content);
        comment.setPicturesUrl(List.of());
        comment.setCreatedAt(createdAt);
        comment.setUpdatedAt(createdAt);
        commentRepository.save(comment);
        receivedScores
                .computeIfAbsent(acceptance.getAcceptor().getId(), ignored -> new ArrayList<>())
                .add(score);
    }

    private void seedMessages(
            Conversation conversation, List<ConversationMember> members,
            List<String> contents, LocalDateTime startAt) {
        if (members.size() < 2) {
            return;
        }
        Message lastMessage = null;
        for (int index = 0; index < contents.size(); index++) {
            ConversationMember sender = members.get(index % members.size());
            Message message = new Message();
            message.setConversation(conversation);
            message.setSender(sender.getUser());
            message.setType(MessageType.TEXT.code());
            message.setContent(contents.get(index));
            message.setStatus(MessageStatus.NORMAL.code());
            message.setCreatedAt(startAt.plusMinutes(index * 17L));
            message.setUpdatedAt(message.getCreatedAt());
            lastMessage = messageRepository.save(message);

            for (ConversationMember member : members) {
                if (!member.getUser().getId().equals(sender.getUser().getId())) {
                    member.setUnreadCount(member.getUnreadCount() + 1);
                    memberRepository.save(member);
                }
            }
        }
        conversation.setLastMessage(lastMessage);
        conversation.setLastMessageAt(lastMessage.getCreatedAt());
        conversation.setUpdatedAt(lastMessage.getCreatedAt());
        conversationRepository.save(conversation);
    }

    private void updateUserRatings(List<User> users, Map<Long, List<Integer>> receivedScores) {
        for (User user : users) {
            List<Integer> scores = receivedScores.getOrDefault(user.getId(), List.of());
            BigDecimal average = scores.isEmpty()
                    ? BigDecimal.ZERO.setScale(2)
                    : BigDecimal.valueOf(
                                    scores.stream().mapToInt(Integer::intValue).average().orElse(0))
                            .setScale(2, RoundingMode.HALF_UP);
            user.setRatingAvg(average);
            userRepository.save(user);
        }
    }

    /**
     * 60 条需求模板（保持上一版 60 条不变）。
     */
    private List<DemandSeed> demandSeeds() {
        return List.of(
                // ==================== OPEN 28 ====================
                new DemandSeed("帮忙取两件快递并送到南区宿舍",
                        "有两件快递分别放在东门菜鸟驿站和校内邮政点，其中一件是鞋盒，体积不大；另一件是较重的书籍包裹，希望接单的同学能带一个小推车。我下午有课，六点以后在南区三号宿舍楼下取件即可，送达前请电话或私聊联系。",
                        "生活服务", "南区宿舍", 1, DemandStatus.OPEN, 1, 6),
                new DemandSeed("大件行李箱搬运到校外公寓",
                        "毕业搬寝时需要把一只 28 寸行李箱和两个收纳箱搬到学校北门外的公寓。路程大约十分钟，没有电梯，需要搬到二楼。物品已经打包好，希望找一位力气较大的同学协助，时间可以安排在周六上午，具体费用和碰面地点可以私聊确认。",
                        "生活服务", "北区宿舍", 1, DemandStatus.OPEN, 2, 9),
                new DemandSeed("图书馆早间占座与资料看管",
                        "希望有同学明天早上八点前帮忙在图书馆三楼靠窗区域占两个位置，并在九点前帮忙看一下电脑和书包，我参加完开学会议后就会过去。如果座位区域有变化，请及时通过平台私聊告知，不要随意移动桌面上的资料。",
                        "生活服务", "图书馆", 1, DemandStatus.OPEN, 2, 5),
                new DemandSeed("期末高数答疑：重点复习多元函数",
                        "我正在准备期末高数，对多元函数微分、条件极值和二重积分的解题步骤还不太熟练。希望找一位高数基础扎实的同学安排一次两小时左右的面对面答疑，最好能结合往年题讲解思路，而不是只给答案。时间可以约在周三晚或周末下午。",
                        "教育培训", "教学楼A座", 1, DemandStatus.OPEN, 3, 8),
                new DemandSeed("Java 课程设计功能排查",
                        "课程设计使用 Spring Boot 和 Vue，目前主要问题是登录后的接口请求偶尔返回 401，以及分页组件在筛选条件变化后页码没有重置。代码可以提前提供，希望你能帮助定位问题、解释原因并给出修改建议，不需要代写整套项目。线上或线下沟通都可以。",
                        "专业技术", "学生活动中心", 1, DemandStatus.OPEN, 4, 7),
                new DemandSeed("英语口语角两人搭档练习",
                        "想找两位同学一起进行每周两次的英语口语练习，主题可以围绕校园生活、科技新闻和求职面试。每次大约四十五分钟，大家轮流准备话题并做简短反馈，重点是提升表达流畅度。欢迎不同年级的同学参加，时间和地点可以在群聊里一起商量。",
                        "教育培训", "第一食堂", 2, DemandStatus.OPEN, 5, 10),
                new DemandSeed("二手显示器搬运与基础检测",
                        "从学长宿舍购买了一台 27 寸显示器，需要帮忙从西区搬到东区，并简单检查屏幕有无坏点。显示器不算特别重但尺寸较大，原包装还在，希望接单同学能协助稳妥搬运。如果手头有 Type-C 或 HDMI 线，也可以顺便测试接口是否正常。",
                        "二手交易", "西区宿舍", 1, DemandStatus.OPEN, 6, 6),
                new DemandSeed("校园秋季活动跟拍一小时",
                        "学院将在中心广场举办小型社团招新活动，需要一位同学帮忙拍摄现场照片。主要拍摄舞台区、摊位互动和团队合影，活动结束后当天挑选并交付约三十张原片。手机或相机均可，希望画面明亮、人物自然，具体参考风格可以提前沟通。",
                        "设计创意", "中心广场", 1, DemandStatus.OPEN, 4, 12),
                new DemandSeed("周末羽毛球三人组队",
                        "计划周六下午在体育馆打两小时羽毛球，目前已有两人，还需要三位水平不限的同学一起组队。场地和羽毛球由发起人准备，参与者自带球拍即可。主要以休闲运动为主，如果人数足够可以打双打轮换，结束后也可以在群里约定下次时间。",
                        "活动组队", "体育馆", 3, DemandStatus.OPEN, 3, 5),
                new DemandSeed("晚上帮忙从食堂带一份清淡晚餐",
                        "今天在实验室赶项目，预计会错过晚饭时间，希望有人从第二食堂顺路带一份粥和青菜类餐食。请尽量选择少油、不放辣的窗口，到达实验楼一层后私聊联系，我把具体门牌号发给你。餐费当场转账，辛苦可以额外表示感谢。",
                        "生活服务", "第二食堂", 1, DemandStatus.OPEN, 0, 2),
                new DemandSeed("小组成果展示排版优化",
                        "小组项目报告内容已经完成，但展示文稿的层级、图表配色和页面留白还需要统一。希望找两位同学分别检查内容逻辑和视觉排版，能在本周四前给出修改建议。目前报名人数较多，需求仍有名额，可在详情页查看当前进度。",
                        "设计创意", "线上协作", 2, DemandStatus.OPEN, 2, 9),
                new DemandSeed("帮忙到菜鸟驿站取快递并送到东区宿舍",
                        "有两件快递刚到东门菜鸟驿站，一件是小件日用品，另一件是较重的外卖保温箱。希望接单同学下午五点前帮忙取回并送到东区二号宿舍楼下。取件码会通过平台私聊发送，送达后电话联系即可。",
                        "生活服务", "东区宿舍", 1, DemandStatus.OPEN, 1, 4),
                new DemandSeed("学习资料彩色打印装订",
                        "需要将一份约六十页的复习笔记彩色打印并胶装三份，文件为 PDF 格式。希望明天中午前完成，可以送到图书馆一楼服务台。打印前会先发一页样张确认颜色和清晰度。",
                        "专业技术", "图书馆", 1, DemandStatus.OPEN, 2, 6),
                new DemandSeed("宿舍窗帘拆洗与晾晒",
                        "南区五号宿舍三楼两间房间的窗帘需要拆下来清洗并晾晒，共四幅。窗帘为棉麻材质，机洗即可，晾干后再帮忙挂回去。工具和洗衣液现场提供，时间可约在周三或周四下午。",
                        "生活服务", "南区宿舍", 1, DemandStatus.OPEN, 3, 7),
                new DemandSeed("笔记本电脑系统重装与驱动安装",
                        "一台使用三年的联想笔记本需要重装 Windows 系统并安装常用驱动和办公软件。重要数据已提前备份，只需要协助完成系统安装和基础优化。希望周五晚上或周六上午处理，地址在西区四号宿舍。",
                        "专业技术", "西区宿舍", 1, DemandStatus.OPEN, 4, 5),
                new DemandSeed("英语作文批改与润色",
                        "写了一篇约五百词的英语议论文，希望有英语专业或写作较好的同学帮忙批改语法、句式多样性和逻辑衔接问题，并给出修改建议。可以线上批注或语音讲解，时间本周内均可。",
                        "教育培训", "线上协作", 1, DemandStatus.OPEN, 5, 8),
                new DemandSeed("校园建筑摄影外拍活动",
                        "想拍摄一组校园老建筑和四季光影的主题照片，需要一位有摄影经验的同学同行指导取景。主要地点包括图书馆、老校门和林荫道，预计两小时。拍摄设备自备，手机或相机均可。",
                        "设计创意", "老校门", 1, DemandStatus.OPEN, 2, 10),
                new DemandSeed("周末登山徒步组队",
                        "计划周日早上七点从校门出发，前往附近森林公园进行半日徒步，目前已有三人。还需要三位同学一起加入，路线难度中等，往返约四小时。需要自备饮水和轻便装备，具体集合点会在群聊通知。",
                        "活动组队", "校门口", 3, DemandStatus.OPEN, 4, 9),
                new DemandSeed("桌面整理与文具归类",
                        "书桌和书架上堆放了大量资料和文具，需要一位细心的同学帮忙分类整理，按使用频率重新摆放，并清理过期纸张。预计需要两小时，地点在北区一号宿舍。",
                        "生活服务", "北区宿舍", 1, DemandStatus.OPEN, 3, 5),
                new DemandSeed("校园植物识别与标注",
                        "需要一位对植物学有基础的同学在校园内识别约二十种常见树木和花卉，并拍照记录名称和科属信息。可以作为课程作业素材，时间约两小时，地点在校园主干道。",
                        "教育培训", "校园主干道", 1, DemandStatus.OPEN, 6, 12),
                new DemandSeed("抖音校园短视频拍摄",
                        "想拍摄一条一分钟左右的校园生活短视频，内容包括食堂、图书馆和操场三个场景。需要一位会拍会剪的同学协助完成拍摄和基础剪辑。设备自备，风格轻松自然，成片三天内交付。",
                        "设计创意", "校园内", 1, DemandStatus.OPEN, 4, 8),
                new DemandSeed("篮球半场四缺一",
                        "周六下午三点在灯光篮球场打半场，目前已有三人，还差一位球友。水平不限，以休闲运动为主，会打挡拆和传球即可。自带球鞋和水，具体场地号会在群聊通知。",
                        "活动组队", "灯光篮球场", 4, DemandStatus.OPEN, 2, 6),
                new DemandSeed("图书馆还书代办",
                        "有两本书明天到期，但本人明天不在学校，希望有同学帮忙到图书馆一楼归还。书和借书卡会提前放在宿管阿姨处，归还后拍照确认即可。时间明天上午或下午均可。",
                        "生活服务", "图书馆", 1, DemandStatus.OPEN, 0, 3),
                new DemandSeed("菜鸟驿站代取小件快递",
                        "有一件小件快递在菜鸟驿站滞留两天，希望有人顺路帮忙代取并放到东区快递柜。取件码会私聊发送，快递为普通日用品，重量很轻。时间今天下午或明天上午均可。",
                        "生活服务", "东门菜鸟驿站", 1, DemandStatus.OPEN, 1, 5),
                new DemandSeed("实验室仪器使用数据记录",
                        "需要一位细心的同学在实验楼协助记录三组仪器运行数据，每半小时记录一次，共持续约三小时。数据记录表格会提前准备好，不需要专业背景，只需认真核对数字。",
                        "专业技术", "实验楼", 1, DemandStatus.OPEN, 5, 7),
                new DemandSeed("手绘社团招新海报",
                        "社团招新需要一张 A2 尺寸的手绘海报，风格活泼、色彩鲜明。需要体现社团名称、活动时间和报名方式，已有的文案素材会提供。希望三天内完成初稿，可线下沟通配色方案。",
                        "设计创意", "学生活动中心", 1, DemandStatus.OPEN, 3, 10),
                new DemandSeed("二手教材出售信息整理",
                        "有一批大二教材需要出售，包括高等数学、线性代数和 C 语言程序设计。希望有同学帮忙拍照、整理书况信息并发布到二手交易平台。书在寝室，可随时上门查看。",
                        "二手交易", "南区宿舍", 1, DemandStatus.OPEN, 2, 8),
                new DemandSeed("宿舍网络故障排查",
                        "宿舍 Wi-Fi 最近频繁掉线，重启路由器后问题依旧。希望有懂网络基础的同学帮忙排查是路由器问题还是网口问题。设备已经准备好，只需要带一台笔记本电脑测试。",
                        "专业技术", "北区宿舍", 1, DemandStatus.OPEN, 3, 4),

                // ==================== IN_PROGRESS 10 ====================
                new DemandSeed("打印并装订三十份课程讲义",
                        "已准备好 PDF 文件，共三十份，每份约二十页，需要双面打印并使用长尾夹装订。希望在明天上午十点前完成，交给教学楼 B 座三楼值班室即可。打印前请先发一页样张确认排版，黑白打印即可，文件会通过私聊发送。",
                        "专业技术", "教学楼B座", 1, DemandStatus.IN_PROGRESS, 5, 4),
                new DemandSeed("社团仓库整理与物资搬运",
                        "学生活动中心仓库需要整理迎新物资，包括纸箱分类、背景板搬运和桌椅重新摆放。工作量预计两小时，需要两位同学协作，现场会提供手套和饮用水。整理完成后请按区域拍照登记，方便后续社团查领物资。",
                        "活动组队", "学生活动中心", 2, DemandStatus.IN_PROGRESS, 6, 7),
                new DemandSeed("迎新晚会主视觉海报设计",
                        "迎新晚会需要一张主视觉海报，尺寸为 1080×1440，风格希望青春、明亮，同时保留学院名称、时间地点和报名二维码区域。已有基础文案和校徽素材，需要提供可编辑源文件，并配合完成两轮修改。初稿希望三天内看到。",
                        "设计创意", "线上协作", 1, DemandStatus.IN_PROGRESS, 7, 9),
                new DemandSeed("课程问卷开放题数据标注",
                        "我们收集了约六百条课程反馈，需要两位同学按照给定标签规范完成主题分类和情绪倾向标注。数据已经脱敏，任务前会进行一次简短说明，重复项和不确定项需要单独标记。希望在本周内完成，质量和一致性比速度更重要，会提供抽样复核。",
                        "数据标注", "线上协作", 2, DemandStatus.IN_PROGRESS, 8, 8),
                new DemandSeed("社团招新传单设计",
                        "社团招新需要设计一份双面 A5 传单，风格青春活泼，需包含社团介绍、活动时间和报名二维码。已有文案和社团 LOGO 素材。需要提供可编辑源文件，并配合完成两轮修改。",
                        "设计创意", "学生活动中心", 1, DemandStatus.IN_PROGRESS, 5, 6),
                new DemandSeed("课程视频剪辑与字幕制作",
                        "一段约十五分钟的课程讲解视频需要剪辑，包括去除停顿、添加章节字幕和片头片尾。素材已经拍摄完成，提供原始视频文件和字幕文本。希望使用 Premiere 或剪映完成，成片三天内交付。",
                        "设计创意", "线上协作", 1, DemandStatus.IN_PROGRESS, 6, 8),
                new DemandSeed("图书馆书籍整理与上架",
                        "图书馆三楼社科区有一批新到图书需要分类上架，约两百册。需要两位同学按照分类号排序并上架，同时核对遗漏。现场会提供分类指南和书车，预计需要三小时。",
                        "生活服务", "图书馆", 2, DemandStatus.IN_PROGRESS, 7, 7),
                new DemandSeed("小程序界面优化与样式调整",
                        "社团小程序首页布局需要调整，包括卡片间距、字体大小和按钮颜色。已有设计稿，需要按照设计稿修改 wxss 样式文件。不需要后端改动，只需要前端样式优化，代码会通过 Git 仓库提供。",
                        "专业技术", "线上协作", 1, DemandStatus.IN_PROGRESS, 4, 9),
                new DemandSeed("学术讲座 PPT 制作",
                        "一场关于人工智能伦理的学术讲座需要制作约三十页 PPT。已有大纲和参考文献，需要设计简洁大方的版式，配合图表呈现关键数据。要求使用学校模板配色，初稿一周内交付。",
                        "专业技术", "线上协作", 1, DemandStatus.IN_PROGRESS, 3, 5),
                new DemandSeed("校园学习习惯问卷调查",
                        "正在开展一项关于大学生学习习惯的问卷调查，需要两位同学协助在食堂和图书馆门口发放问卷并回收，预计发放两百份。问卷已经打印好，回收后按编号整理即可。时间可安排在午间和傍晚。",
                        "数据标注", "第一食堂", 2, DemandStatus.IN_PROGRESS, 2, 6),

                // ==================== COMPLETED 8 ====================
                new DemandSeed("周末校园毕业照跟拍",
                        "几位同学准备在周末拍摄毕业纪念照，希望找一位熟悉校园路线和光线的人跟拍两小时。计划拍摄图书馆、林荫道和老校门前三个地点，需要协助设计简单动作和取景。交付约五十张精修照片，原片可以一并提供，风格偏自然。",
                        "设计创意", "老校门", 1, DemandStatus.COMPLETED, 18, 0),
                new DemandSeed("毕业季宿舍物品搬运",
                        "毕业离校时有两箱书籍、一台小冰箱和若干生活用品需要搬到校门外的货车上。宿舍在四楼且没有电梯，希望接单同学提前半小时到场，协助打包检查和搬运。任务完成后会现场确认物品是否齐全，并结算约定费用。",
                        "生活服务", "北区宿舍", 1, DemandStatus.COMPLETED, 24, 0),
                new DemandSeed("英语四级阅读专项辅导",
                        "距离英语四级考试还有一个月，阅读理解做题速度较慢，错误集中在长篇匹配和细节推断。希望安排三次线上辅导，每次一小时，讲解定位技巧、同义替换和时间分配。可以提供最近三套真题和错题记录，希望每次课后有少量练习。",
                        "教育培训", "线上协作", 1, DemandStatus.COMPLETED, 21, 0),
                new DemandSeed("网页前端页面开发",
                        "社团网站需要开发一个活动展示页面，包括导航栏、卡片列表和详情弹窗。设计稿和接口文档已准备好，技术栈为 Vue3 + Element Plus。希望一周内完成，代码需提交到 Git 仓库。",
                        "专业技术", "线上协作", 1, DemandStatus.COMPLETED, 20, 0),
                new DemandSeed("摄影后期修图与调色",
                        "一组约三十张的校园风光照片需要后期处理，包括曝光调整、色彩校正和裁剪。希望风格统一、色调清新自然，可以线上沟通具体参考风格。交付 Lightroom 预设文件和导出图片。",
                        "设计创意", "线上协作", 1, DemandStatus.COMPLETED, 16, 0),
                new DemandSeed("英语口语陪练与发音纠正",
                        "希望找一位口语较好的同学进行两次线上陪练，每次四十分钟，重点纠正元音发音和连读技巧，话题围绕日常交流和求职面试。可以录音回听并给出改进建议。",
                        "教育培训", "线上协作", 1, DemandStatus.COMPLETED, 22, 0),
                new DemandSeed("论文格式排版与参考文献整理",
                        "一篇约六千字的课程论文需要按照学校模板排版，包括目录生成、页眉页脚、图表编号和参考文献引用格式。已有 Word 初稿，希望一天内完成格式调整。",
                        "专业技术", "线上协作", 1, DemandStatus.COMPLETED, 18, 0),
                new DemandSeed("社团活动摄影与照片整理",
                        "社团文化节活动需要一位同学现场拍摄约两小时，包括舞台节目和摊位互动。活动结束后当天整理并交付约四十张精选照片。希望画面明亮、构图自然，手机或相机均可。",
                        "设计创意", "中心广场", 1, DemandStatus.COMPLETED, 14, 0),

                // ==================== DRAFT 8 ====================
                new DemandSeed("实验室设备借用流程说明整理",
                        "实验室新成员不太清楚示波器和信号发生器的借用流程，想整理一份一页纸操作说明。需要包括预约方式、登记信息、归还检查和常见注意事项，语言尽量简洁清晰。目前还是草稿，等管理员确认设备名称后再发布。",
                        "专业技术", "实验楼", 1, DemandStatus.DRAFT, 1, 14),
                new DemandSeed("新生校园导航短视频脚本",
                        "想制作一条三分钟的新生校园导航视频，路线从校门到图书馆、食堂和宿舍区。当前还在整理旁白与分镜，希望后续找一位熟悉剪辑和字幕排版的同学协助。视频风格要轻松自然，避免使用过多网络热梗，等脚本定稿后再发布需求。",
                        "设计创意", "线上协作", 1, DemandStatus.DRAFT, 2, 16),
                new DemandSeed("考研经验分享会筹备",
                        "计划邀请不同专业的学长学姐做一次考研经验分享，需要两位同学协助整理问题清单、联系嘉宾和准备线上会议流程。活动规模约一百人，目前主题和嘉宾还在确认中，等场地审批完成后再正式发布招募信息。",
                        "活动组队", "学生活动中心", 2, DemandStatus.DRAFT, 0, 20),
                new DemandSeed("暑期社会实践报告排版",
                        "暑期社会实践报告内容已经完成，但格式还不够规范，需要按照学校要求调整目录、页眉和字体间距。目前还在等指导老师确认最终模板，确认后再正式发布。",
                        "专业技术", "线上协作", 1, DemandStatus.DRAFT, 1, 20),
                new DemandSeed("社团换届方案与流程梳理",
                        "社团即将换届，需要整理一份换届流程方案，包括候选人报名、投票环节和交接清单。目前还在修改初稿，等指导老师审阅后再发布。",
                        "活动组队", "学生活动中心", 1, DemandStatus.DRAFT, 2, 18),
                new DemandSeed("学术论文投稿前格式审查",
                        "一篇学术论文准备投稿期刊，需要按照期刊模板检查摘要格式、参考文献引用和图表标题规范。期刊具体要求还在确认中。",
                        "专业技术", "线上协作", 1, DemandStatus.DRAFT, 3, 15),
                new DemandSeed("大学生创业计划书撰写",
                        "团队正在准备创业比赛，需要两位同学协助撰写市场分析和财务预算部分。目前还在收集行业数据和竞品信息，等框架确定后再正式发布需求。",
                        "专业技术", "线上协作", 2, DemandStatus.DRAFT, 0, 25),
                new DemandSeed("个人简历优化与润色",
                        "准备申请实习，需要一位有经验的同学帮忙优化简历的结构和措辞。目前还在整理项目经历，等内容完善后再发布需求。",
                        "教育培训", "线上协作", 1, DemandStatus.DRAFT, 1, 12),

                // ==================== CANCELLED 2 ====================
                new DemandSeed("临时取消的讲座场地布置",
                        "原计划协助布置一场学院讲座，需要摆放一百把椅子、测试投影并张贴入口指引。因主讲人行程变化，活动已经取消，发布者已同步通知原接单同学并取消接单。该需求保留用于展示取消记录和取消原因。",
                        "活动组队", "报告厅", 2, DemandStatus.CANCELLED, 12, 0),
                new DemandSeed("取消的社团聚餐筹备",
                        "原计划组织社团成员在学校附近餐厅聚餐，需要一位同学协助预定包间和统计人数。因期末时间冲突，活动取消，已通知原接单同学。该记录保留用于展示取消状态。",
                        "活动组队", "第一食堂", 2, DemandStatus.CANCELLED, 10, 0),

                // ==================== EXPIRED 4 ====================
                new DemandSeed("旧教材回收分类整理",
                        "原计划将社团收集的旧教材按学院、课程和品相分类，并登记可重复使用的书目。由于期末时间安排冲突，在截止前没有同学完成确认，需求已经过期。",
                        "其他", "图书馆", 1, DemandStatus.EXPIRED, 30, 0),
                new DemandSeed("假期宠物临时照看",
                        "原计划在短假期期间请同学上门照顾猫咪，包括添粮、换水和简单清理猫砂。因主人最终改为寄养，需求没有继续接单并已过期。",
                        "生活服务", "教师公寓", 1, DemandStatus.EXPIRED, 26, 0),
                new DemandSeed("过期摄影招募",
                        "原计划招募一位同学为社团活动拍摄一组宣传照片，因活动日期推迟且未及时重新发布，需求已过期。",
                        "设计创意", "中心广场", 1, DemandStatus.EXPIRED, 28, 0),
                new DemandSeed("过期学习小组招募",
                        "原计划组建一个五人学习小组共同准备期末考试，因报名人数不足且截止日期已过，需求自动过期。",
                        "教育培训", "图书馆", 1, DemandStatus.EXPIRED, 25, 0));
    }

    private record DemandSeed(
            String title,
            String content,
            String category,
            String location,
            int needPerson,
            DemandStatus status,
            int createdDaysAgo,
            int deadlineDaysFromNow) {
    }
}
