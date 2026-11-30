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
 */
@Component
@Profile("!test")
@ConditionalOnProperty(prefix = "app.seed", name = "enabled", havingValue = "true", matchIfMissing = true)
public class DevelopmentDataInitializer implements CommandLineRunner {

    private static final Logger log = LoggerFactory.getLogger(DevelopmentDataInitializer.class);
    private static final String DEFAULT_PASSWORD = "123456";
    private static final String DEFAULT_AVATAR = "/api/files/default-avatar.png";
    private static final String TEST_IMAGE = "/api/files/test.jpg";

    private final UserRepository userRepository;
    private final DemandRepository demandRepository;
    private final AcceptanceRepository acceptanceRepository;
    private final ConversationRepository conversationRepository;
    private final ConversationMemberRepository memberRepository;
    private final MessageRepository messageRepository;
    private final CommentRepository commentRepository;
    private final PasswordEncoder passwordEncoder;

    /**
     * 创建开发数据初始化器。
     *
     * @param userRepository 用户仓库
     * @param demandRepository 需求仓库
     * @param acceptanceRepository 接单仓库
     * @param conversationRepository 会话仓库
     * @param memberRepository 会话成员仓库
     * @param messageRepository 消息仓库
     * @param commentRepository 评价仓库
     * @param passwordEncoder 密码编码器
     */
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

    /**
     * 数据库首次运行时创建演示用户、需求、接单、会话、消息和评价。
     *
     * @param args 启动参数
     */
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
     * 创建 12 名具有不同学校活动偏好的演示用户。
     *
     * @param now 当前时间
     * @return 已保存用户
     */
    private List<User> createUsers(LocalDateTime now) {
        String[] names = {
                "张三", "李四", "王芳", "赵雷", "陈晨", "刘阳",
                "周婷", "吴迪", "郑爽", "林欣", "郭峰", "唐雅"
        };
        int[] credits = {96, 88, 92, 75, 83, 90, 87, 79, 94, 86, 81, 91};
        String password = passwordEncoder.encode(DEFAULT_PASSWORD);
        List<User> users = new ArrayList<>();

        for (int index = 0; index < names.length; index++) {
            User user = new User();
            user.setName(names[index]);
            user.setPhone("138000000" + String.format("%02d", index + 1));
            user.setPassword(password);
            user.setSchoolId(1L);
            user.setStudentId(String.format("SE2026%04d", index + 1));
            user.setCreditScore(credits[index]);
            user.setAvatarUrl(DEFAULT_AVATAR);
            user.setRatingAvg(BigDecimal.ZERO.setScale(2));
            user.setStatus(UserStatus.NORMAL.code());
            user.setCreatedAt(now.minusDays(120L - index * 3L));
            users.add(userRepository.save(user));
        }
        return users;
    }

    /**
     * 创建不同状态、分类和人数规模的校园需求。
     *
     * @param users 演示用户
     * @param now 当前时间
     * @return 已保存需求
     */
    private List<Demand> createDemands(List<User> users, LocalDateTime now) {
        List<DemandSeed> seeds = demandSeeds();
        List<Demand> demands = new ArrayList<>();

        for (int index = 0; index < seeds.size(); index++) {
            DemandSeed seed = seeds.get(index);
            User publisher = users.get(index % users.size());
            LocalDateTime createdAt = now.minusDays(seed.createdDaysAgo()).minusHours(index % 8);
            LocalDateTime deadline = seed.status() == DemandStatus.EXPIRED
                    ? now.minusDays(1 + index % 3L)
                    : now.plusDays(seed.deadlineDaysFromNow());

            Demand demand = new Demand();
            demand.setPublisher(publisher);
            demand.setTitle(seed.title());
            demand.setContent(seed.content());
            demand.setPicturesUrl(List.of());
            demand.setScheduledTime(now.plusDays(seed.deadlineDaysFromNow() + 1L));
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

    /**
     * 根据需求状态创建接单、群聊、私聊、消息和已完成接单的评价。
     *
     * @param users 演示用户
     * @param demands 演示需求
     * @param now 当前时间
     * @return 用户 ID 到其收到评分列表的映射
     */
    private Map<Long, List<Integer>> createAcceptancesAndConversations(
            List<User> users,
            List<Demand> demands,
            LocalDateTime now) {
        Map<Long, List<Integer>> receivedScores = new HashMap<>();

        for (int index = 0; index < demands.size(); index++) {
            Demand demand = demands.get(index);
            User publisher = demand.getPublisher();
            if (demand.getStatus() == DemandStatus.DRAFT.code()) {
                continue;
            }

            Conversation group = createConversation(
                    demand,
                    ConversationType.GROUP,
                    null,
                    null,
                    conversationStatusFor(demand),
                    now.minusDays(Math.max(0, 20 - index)).plusHours(1));
            List<ConversationMember> groupMembers = new ArrayList<>();
            groupMembers.add(addMember(group, publisher, MemberRole.PUBLISHER, group.getCreatedAt()));

            User primaryAcceptor = users.get((index + 1) % users.size());
            User secondaryAcceptor = users.get((index + 5) % users.size());
            if (primaryAcceptor.getId().equals(publisher.getId())) {
                primaryAcceptor = users.get((index + 2) % users.size());
            }
            if (secondaryAcceptor.getId().equals(publisher.getId())
                    || secondaryAcceptor.getId().equals(primaryAcceptor.getId())) {
                secondaryAcceptor = users.get((index + 6) % users.size());
            }

            if (demand.getStatus() == DemandStatus.OPEN.code()) {
                if (demand.getNeedPerson() > 1) {
                    Acceptance pending = createAcceptance(
                            demand, primaryAcceptor, AcceptanceStatus.PENDING, now.minusDays(1));
                    demand.setAcceptedPerson(1);
                    demandRepository.save(demand);

                    Conversation privateConversation = createConversation(
                            demand,
                            ConversationType.PRIVATE,
                            publisher,
                            primaryAcceptor,
                            ConversationStatus.ACTIVE,
                            now.minusHours(12));
                    List<ConversationMember> privateMembers = List.of(
                            addMember(
                                    privateConversation,
                                    publisher,
                                    MemberRole.PUBLISHER,
                                    privateConversation.getCreatedAt()),
                            addMember(
                                    privateConversation,
                                    primaryAcceptor,
                                    MemberRole.ACCEPTOR,
                                    privateConversation.getCreatedAt()));
                    seedMessages(
                            privateConversation,
                            privateMembers,
                            List.of(
                                    "你好，我看到你接了这个需求，想先确认一下你方便的时间。",
                                    "我今晚和明天下午都有空，具体地点可以按你方便的安排。",
                                    "好的，那我先查看一下截止时间，确认后再回复你。"),
                            now.minusHours(10));
                }
                continue;
            }

            if (demand.getStatus() == DemandStatus.IN_PROGRESS.code()) {
                List<User> acceptors = new ArrayList<>();
                acceptors.add(primaryAcceptor);
                if (demand.getNeedPerson() > 1) {
                    acceptors.add(secondaryAcceptor);
                }
                for (User acceptor : acceptors) {
                    createAcceptance(
                            demand,
                            acceptor,
                            AcceptanceStatus.IN_PROGRESS,
                            now.minusDays(2));
                    groupMembers.add(addMember(
                            group,
                            acceptor,
                            MemberRole.ACCEPTOR,
                            now.minusDays(1)));
                }
                demand.setAcceptedPerson(acceptors.size());
                demandRepository.save(demand);

                Conversation privateConversation = createConversation(
                        demand,
                        ConversationType.PRIVATE,
                        publisher,
                        primaryAcceptor,
                        ConversationStatus.ACTIVE,
                        now.minusDays(1));
                List<ConversationMember> privateMembers = List.of(
                        addMember(
                                privateConversation,
                                publisher,
                                MemberRole.PUBLISHER,
                                privateConversation.getCreatedAt()),
                        addMember(
                                privateConversation,
                                primaryAcceptor,
                                MemberRole.ACCEPTOR,
                                privateConversation.getCreatedAt()));
                seedMessages(
                        privateConversation,
                        privateMembers,
                        List.of(
                                "我已经确认接单了，想再核对一下交付格式和时间。",
                                "没有问题，内容要求我已经整理成清单，等会儿发到群里。",
                                "收到，我今晚先完成第一版，明天再根据反馈调整。",
                                "辛苦了，完成后直接在群里告诉我即可。"),
                        now.minusHours(18));
                seedMessages(
                        group,
                        groupMembers,
                        List.of(
                                "大家好，这个需求已经进入进行中阶段，重要信息我会集中发在群里。",
                                "我已经看过需求说明，当前安排没有问题。",
                                "如果需要补充材料，请在今晚九点前告诉我。"),
                        now.minusHours(8));
                continue;
            }

            if (demand.getStatus() == DemandStatus.COMPLETED.code()) {
                Acceptance completed = createAcceptance(
                        demand,
                        primaryAcceptor,
                        AcceptanceStatus.COMPLETED,
                        now.minusDays(8));
                groupMembers.add(addMember(
                        group,
                        primaryAcceptor,
                        MemberRole.ACCEPTOR,
                        now.minusDays(7)));
                demand.setAcceptedPerson(1);
                demandRepository.save(demand);
                createCompletedComment(demand, completed, now.minusDays(3), receivedScores);

                seedMessages(
                        group,
                        groupMembers,
                        List.of(
                                "本次互助已经完成，感谢大家配合。",
                                "所有内容都已确认，后续如果有资料需要补充可以继续在这里沟通。",
                                "收到，感谢认真完成，我会在需求方评价里如实反馈。"),
                        now.minusDays(3));
                Conversation privateConversation = createConversation(
                        demand,
                        ConversationType.PRIVATE,
                        publisher,
                        primaryAcceptor,
                        ConversationStatus.COMPLETED,
                        now.minusDays(8));
                List<ConversationMember> privateMembers = List.of(
                        addMember(
                                privateConversation,
                                publisher,
                                MemberRole.PUBLISHER,
                                privateConversation.getCreatedAt()),
                        addMember(
                                privateConversation,
                                primaryAcceptor,
                                MemberRole.ACCEPTOR,
                                privateConversation.getCreatedAt()));
                seedMessages(
                        privateConversation,
                        privateMembers,
                        List.of(
                                "最终文件我已经检查完毕，格式和内容都符合要求。",
                                "好的，如果有遗漏请直接告诉我，我再补充。",
                                "没有遗漏，已经提交完成，谢谢你的配合。"),
                        now.minusDays(4));
                continue;
            }

            if (demand.getStatus() == DemandStatus.CANCELLED.code()) {
                Acceptance cancelled = createAcceptance(
                        demand,
                        primaryAcceptor,
                        AcceptanceStatus.CANCELLED,
                        now.minusDays(4));
                cancelled.setCancelledBy(publisher);
                cancelled.setCancelledAt(now.minusDays(3));
                cancelled.setCancelReason("活动安排调整，需求发布者取消了本次任务");
                acceptanceRepository.save(cancelled);
                seedMessages(
                        group,
                        groupMembers,
                        List.of(
                                "由于活动时间发生调整，本次需求暂时取消。",
                                "收到，后续如果重新发布我会再关注。"),
                        now.minusDays(2));
            }
        }
        return receivedScores;
    }

    /**
     * 创建并保存一条需求对应会话。
     *
     * @param demand 需求
     * @param type 会话类型
     * @param lowUser 私聊较小用户
     * @param highUser 私聊较大用户
     * @param status 会话状态
     * @param createdAt 创建时间
     * @return 已保存会话
     */
    private Conversation createConversation(
            Demand demand,
            ConversationType type,
            User lowUser,
            User highUser,
            ConversationStatus status,
            LocalDateTime createdAt) {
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

    /**
     * 添加会话成员。
     *
     * @param conversation 会话
     * @param user 用户
     * @param role 成员角色
     * @param joinedAt 加入时间
     * @return 已保存成员
     */
    private ConversationMember addMember(
            Conversation conversation,
            User user,
            MemberRole role,
            LocalDateTime joinedAt) {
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

    /**
     * 创建指定状态的接单记录。
     *
     * @param demand 需求
     * @param acceptor 接单者
     * @param status 接单状态
     * @param acceptedAt 接单时间
     * @return 已保存接单
     */
    private Acceptance createAcceptance(
            Demand demand,
            User acceptor,
            AcceptanceStatus status,
            LocalDateTime acceptedAt) {
        Acceptance acceptance = new Acceptance();
        acceptance.setDemand(demand);
        acceptance.setAcceptor(acceptor);
        acceptance.setStatus(status.code());
        acceptance.setAcceptedAt(acceptedAt);
        acceptance.setCreatedAt(acceptedAt);
        acceptance.setUpdatedAt(acceptedAt);

        if (status == AcceptanceStatus.IN_PROGRESS || status == AcceptanceStatus.COMPLETED) {
            acceptance.setConfirmedAt(acceptedAt.plusHours(2));
        }
        if (status == AcceptanceStatus.COMPLETED) {
            acceptance.setCompletedAt(acceptedAt.plusDays(3));
            acceptance.setUpdatedAt(acceptedAt.plusDays(3));
        }
        return acceptanceRepository.save(acceptance);
    }

    /**
     * 为已完成接单创建需求方单向评价。
     *
     * @param demand 需求
     * @param acceptance 已完成接单
     * @param createdAt 评价时间
     * @param receivedScores 用户评分汇总
     */
    private void createCompletedComment(
            Demand demand,
            Acceptance acceptance,
            LocalDateTime createdAt,
            Map<Long, List<Integer>> receivedScores) {
        String content;
        int score;
        if (acceptance.getAcceptor().getId() % 2 == 0) {
            score = 5;
            content = "沟通及时，完成质量很高，交付内容比预期更完整。整个过程都能主动同步进度，遇到问题时也给出了清晰的解决方案。";
        } else {
            score = 4;
            content = "整体完成得很认真，主要任务都按时交付了。沟通态度很好，后续如果有类似需求会优先考虑再次合作。";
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

    /**
     * 为一组会话成员生成若干条按时间排列的消息，并更新最后消息与未读数。
     *
     * @param conversation 会话
     * @param members 活跃成员
     * @param contents 消息文本
     * @param startAt 第一条消息时间
     */
    private void seedMessages(
            Conversation conversation,
            List<ConversationMember> members,
            List<String> contents,
            LocalDateTime startAt) {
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

    /**
     * 根据已完成评价计算演示用户评分，使页面首次打开即有可见数据。
     *
     * @param users 演示用户
     * @param receivedScores 用户评分汇总
     */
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
     * 根据需求状态确定演示会话状态。
     *
     * @param demand 需求
     * @return 会话状态
     */
    private ConversationStatus conversationStatusFor(Demand demand) {
        return switch (demand.getStatus()) {
            case 3 -> ConversationStatus.COMPLETED;
            case 4, 5 -> ConversationStatus.ARCHIVED;
            default -> ConversationStatus.ACTIVE;
        };
    }

    /**
     * 构建 24 条覆盖多种状态和分类的需求模板。
     *
     * @return 需求模板
     */
    private List<DemandSeed> demandSeeds() {
        return List.of(
                new DemandSeed(
                        "帮忙取两件快递并送到南区宿舍",
                        """
                        有两件快递分别放在东门菜鸟驿站和校内邮政点，其中一件是鞋盒，体积不大；
                        另一件是较重的书籍包裹，希望接单的同学能带一个小推车。
                        我下午有课，六点以后在南区三号宿舍楼下取件即可，送达前请电话或私聊联系。
                        """,
                        "生活服务", "南区宿舍", 1, DemandStatus.OPEN, 1, 6),
                new DemandSeed(
                        "大件行李箱搬运到校外公寓",
                        """
                        毕业搬寝时需要把一只 28 寸行李箱和两个收纳箱搬到学校北门外的公寓。
                        路程大约十分钟，没有电梯，需要搬到二楼。物品已经打包好，希望找一位力气较大的同学协助，
                        时间可以安排在周六上午，具体费用和碰面地点可以私聊确认。
                        """,
                        "生活服务", "北区宿舍", 1, DemandStatus.OPEN, 2, 9),
                new DemandSeed(
                        "图书馆早间占座与资料看管",
                        """
                        希望有同学明天早上八点前帮忙在图书馆三楼靠窗区域占两个位置，
                        并在九点前帮忙看一下电脑和书包，我参加完开学会议后就会过去。
                        如果座位区域有变化，请及时通过平台私聊告知，不要随意移动桌面上的资料。
                        """,
                        "生活服务", "图书馆", 1, DemandStatus.OPEN, 2, 5),
                new DemandSeed(
                        "期末高数答疑：重点复习多元函数",
                        """
                        我正在准备期末高数，对多元函数微分、条件极值和二重积分的解题步骤还不太熟练。
                        希望找一位高数基础扎实的同学安排一次两小时左右的面对面答疑，
                        最好能结合往年题讲解思路，而不是只给答案。时间可以约在周三晚或周末下午。
                        """,
                        "教育培训", "教学楼A座", 1, DemandStatus.OPEN, 3, 8),
                new DemandSeed(
                        "Java 课程设计功能排查",
                        """
                        课程设计使用 Spring Boot 和 Vue，目前主要问题是登录后的接口请求偶尔返回 401，
                        以及分页组件在筛选条件变化后页码没有重置。代码可以提前提供，希望你能帮助定位问题、
                        解释原因并给出修改建议，不需要代写整套项目。线上或线下沟通都可以。
                        """,
                        "专业技术", "学生活动中心", 1, DemandStatus.OPEN, 4, 7),
                new DemandSeed(
                        "英语口语角两人搭档练习",
                        """
                        想找两位同学一起进行每周两次的英语口语练习，主题可以围绕校园生活、科技新闻和求职面试。
                        每次大约四十五分钟，大家轮流准备话题并做简短反馈，重点是提升表达流畅度。
                        欢迎不同年级的同学参加，时间和地点可以在群聊里一起商量。
                        """,
                        "教育培训", "第一食堂", 2, DemandStatus.OPEN, 5, 10),
                new DemandSeed(
                        "二手显示器搬运与基础检测",
                        """
                        从学长宿舍购买了一台 27 寸显示器，需要帮忙从西区搬到东区，并简单检查屏幕有无坏点。
                        显示器不算特别重但尺寸较大，原包装还在，希望接单同学能协助稳妥搬运。
                        如果手头有 Type-C 或 HDMI 线，也可以顺便测试接口是否正常。
                        """,
                        "二手交易", "西区宿舍", 1, DemandStatus.OPEN, 6, 6),
                new DemandSeed(
                        "校园秋季活动跟拍一小时",
                        """
                        学院将在中心广场举办小型社团招新活动，需要一位同学帮忙拍摄现场照片。
                        主要拍摄舞台区、摊位互动和团队合影，活动结束后当天挑选并交付约三十张原片。
                        手机或相机均可，希望画面明亮、人物自然，具体参考风格可以提前沟通。
                        """,
                        "设计创意", "中心广场", 1, DemandStatus.OPEN, 4, 12),
                new DemandSeed(
                        "周末羽毛球三人组队",
                        """
                        计划周六下午在体育馆打两小时羽毛球，目前已有两人，还需要三位水平不限的同学一起组队。
                        场地和羽毛球由发起人准备，参与者自带球拍即可。主要以休闲运动为主，
                        如果人数足够可以打双打轮换，结束后也可以在群里约定下次时间。
                        """,
                        "活动组队", "体育馆", 3, DemandStatus.OPEN, 3, 5),
                new DemandSeed(
                        "晚上帮忙从食堂带一份清淡晚餐",
                        """
                        今天在实验室赶项目，预计会错过晚饭时间，希望有人从第二食堂顺路带一份粥和青菜类餐食。
                        请尽量选择少油、不放辣的窗口，到达实验楼一层后私聊联系，我把具体门牌号发给你。
                        餐费当场转账，辛苦可以额外表示感谢。
                        """,
                        "生活服务", "第二食堂", 1, DemandStatus.OPEN, 0, 2),
                new DemandSeed(
                        "打印并装订三十份课程讲义",
                        """
                        已准备好 PDF 文件，共三十份，每份约二十页，需要双面打印并使用长尾夹装订。
                        希望在明天上午十点前完成，交给教学楼 B 座三楼值班室即可。
                        打印前请先发一页样张确认排版，黑白打印即可，文件会通过私聊发送。
                        """,
                        "专业技术", "教学楼B座", 1, DemandStatus.IN_PROGRESS, 5, 4),
                new DemandSeed(
                        "社团仓库整理与物资搬运",
                        """
                        学生活动中心仓库需要整理迎新物资，包括纸箱分类、背景板搬运和桌椅重新摆放。
                        工作量预计两小时，需要两位同学协作，现场会提供手套和饮用水。
                        整理完成后请按区域拍照登记，方便后续社团查领物资。
                        """,
                        "活动组队", "学生活动中心", 2, DemandStatus.IN_PROGRESS, 6, 7),
                new DemandSeed(
                        "迎新晚会主视觉海报设计",
                        """
                        迎新晚会需要一张主视觉海报，尺寸为 1080×1440，风格希望青春、明亮，
                        同时保留学院名称、时间地点和报名二维码区域。已有基础文案和校徽素材，
                        需要提供可编辑源文件，并配合完成两轮修改。初稿希望三天内看到。
                        """,
                        "设计创意", "线上协作", 1, DemandStatus.IN_PROGRESS, 7, 9),
                new DemandSeed(
                        "课程问卷开放题数据标注",
                        """
                        我们收集了约六百条课程反馈，需要两位同学按照给定标签规范完成主题分类和情绪倾向标注。
                        数据已经脱敏，任务前会进行一次简短说明，重复项和不确定项需要单独标记。
                        希望在本周内完成，质量和一致性比速度更重要，会提供抽样复核。
                        """,
                        "数据标注", "线上协作", 2, DemandStatus.IN_PROGRESS, 8, 8),
                new DemandSeed(
                        "周末校园毕业照跟拍",
                        """
                        几位同学准备在周末拍摄毕业纪念照，希望找一位熟悉校园路线和光线的人跟拍两小时。
                        计划拍摄图书馆、林荫道和老校门前三个地点，需要协助设计简单动作和取景。
                        交付约五十张精修照片，原片可以一并提供，风格偏自然。
                        """,
                        "设计创意", "老校门", 1, DemandStatus.COMPLETED, 18, 0),
                new DemandSeed(
                        "毕业季宿舍物品搬运",
                        """
                        毕业离校时有两箱书籍、一台小冰箱和若干生活用品需要搬到校门外的货车上。
                        宿舍在四楼且没有电梯，希望接单同学提前半小时到场，协助打包检查和搬运。
                        任务完成后会现场确认物品是否齐全，并结算约定费用。
                        """,
                        "生活服务", "北区宿舍", 1, DemandStatus.COMPLETED, 24, 0),
                new DemandSeed(
                        "英语四级阅读专项辅导",
                        """
                        距离英语四级考试还有一个月，阅读理解做题速度较慢，错误集中在长篇匹配和细节推断。
                        希望安排三次线上辅导，每次一小时，讲解定位技巧、同义替换和时间分配。
                        可以提供最近三套真题和错题记录，希望每次课后有少量练习。
                        """,
                        "教育培训", "线上协作", 1, DemandStatus.COMPLETED, 21, 0),
                new DemandSeed(
                        "实验室设备借用流程说明整理",
                        """
                        实验室新成员不太清楚示波器和信号发生器的借用流程，想整理一份一页纸操作说明。
                        需要包括预约方式、登记信息、归还检查和常见注意事项，语言尽量简洁清晰。
                        目前还是草稿，等管理员确认设备名称后再发布。
                        """,
                        "专业技术", "实验楼", 1, DemandStatus.DRAFT, 1, 14),
                new DemandSeed(
                        "新生校园导航短视频脚本",
                        """
                        想制作一条三分钟的新生校园导航视频，路线从校门到图书馆、食堂和宿舍区。
                        当前还在整理旁白与分镜，希望后续找一位熟悉剪辑和字幕排版的同学协助。
                        视频风格要轻松自然，避免使用过多网络热梗，等脚本定稿后再发布需求。
                        """,
                        "设计创意", "线上协作", 1, DemandStatus.DRAFT, 2, 16),
                new DemandSeed(
                        "考研经验分享会筹备",
                        """
                        计划邀请不同专业的学长学姐做一次考研经验分享，需要两位同学协助整理问题清单、
                        联系嘉宾和准备线上会议流程。活动规模约一百人，目前主题和嘉宾还在确认中，
                        等场地审批完成后再正式发布招募信息。
                        """,
                        "活动组队", "学生活动中心", 2, DemandStatus.DRAFT, 0, 20),
                new DemandSeed(
                        "临时取消的讲座场地布置",
                        """
                        原计划协助布置一场学院讲座，需要摆放一百把椅子、测试投影并张贴入口指引。
                        因主讲人行程变化，活动已经取消，发布者已同步通知原接单同学并取消接单。
                        该需求保留用于展示取消记录和取消原因。
                        """,
                        "活动组队", "报告厅", 2, DemandStatus.CANCELLED, 12, 0),
                new DemandSeed(
                        "旧教材回收分类整理",
                        """
                        原计划将社团收集的旧教材按学院、课程和品相分类，并登记可重复使用的书目。
                        由于期末时间安排冲突，在截止前没有同学完成确认，需求已经过期。
                        """,
                        "其他", "图书馆", 1, DemandStatus.EXPIRED, 30, 0),
                new DemandSeed(
                        "假期宠物临时照看",
                        """
                        原计划在短假期期间请同学上门照顾猫咪，包括添粮、换水和简单清理猫砂。
                        因主人最终改为寄养，需求没有继续接单并已过期。
                        """,
                        "生活服务", "教师公寓", 1, DemandStatus.EXPIRED, 26, 0),
                new DemandSeed(
                        "小组成果展示排版优化",
                        """
                        小组项目报告内容已经完成，但展示文稿的层级、图表配色和页面留白还需要统一。
                        希望找两位同学分别检查内容逻辑和视觉排版，能在本周四前给出修改建议。
                        目前报名人数较多，需求仍有名额，可在详情页查看当前进度。
                        """,
                        "设计创意", "线上协作", 2, DemandStatus.OPEN, 2, 9));
    }

    /**
     * 需求演示数据模板。
     *
     * @param title 标题
     * @param content 正文
     * @param category 分类
     * @param location 地点
     * @param needPerson 需求人数
     * @param status 状态
     * @param createdDaysAgo 创建于几天前
     * @param deadlineDaysFromNow 截止时间距今几天
     */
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
