package com.example.backend.service;

import java.time.LocalDateTime;

import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import com.example.backend.domain.Statuses.UserStatus;
import com.example.backend.dto.auth.LoginRequest;
import com.example.backend.dto.auth.LoginResponse;
import com.example.backend.dto.auth.RegisterRequest;
import com.example.backend.dto.user.UpdateProfileRequest;
import com.example.backend.dto.user.UserResponse;
import com.example.backend.entity.User;
import com.example.backend.exception.BusinessException;
import com.example.backend.repository.UserRepository;

/**
 * 用户注册、登录、资料和账号状态业务服务。
 */
@Service
public class UserService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final TokenService tokenService;

    /**
     * 创建用户服务。
     *
     * @param userRepository 用户仓库
     * @param passwordEncoder 密码编码器
     * @param tokenService 令牌服务
     */
    public UserService(
            UserRepository userRepository,
            PasswordEncoder passwordEncoder,
            TokenService tokenService) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.tokenService = tokenService;
    }

    /**
     * 注册普通用户。
     *
     * @param request 注册请求
     * @return 新用户公开信息
     */
    @Transactional
    public UserResponse register(RegisterRequest request) {
        if (userRepository.existsByPhoneAndDeletedAtIsNull(request.phone())) {
            throw new BusinessException(HttpStatus.CONFLICT, "手机号已注册");
        }
        String studentId = normalizeOptional(request.studentId());
        if (studentId != null && userRepository.existsByStudentIdAndDeletedAtIsNull(studentId)) {
            throw new BusinessException(HttpStatus.CONFLICT, "学号已注册");
        }

        User user = new User();
        user.setName(request.name().trim());
        user.setPhone(request.phone().trim());
        user.setPassword(passwordEncoder.encode(request.password()));
        user.setSchoolId(request.schoolId());
        user.setStudentId(studentId);
        user.setStatus(UserStatus.NORMAL.code());
        return UserResponse.from(userRepository.save(user));
    }

    /**
     * 校验手机号和密码并签发访问令牌。
     *
     * @param request 登录请求
     * @return 登录结果和用户信息
     */
    @Transactional(readOnly = true)
    public LoginResponse login(LoginRequest request) {
        User user = userRepository.findByPhoneAndDeletedAtIsNull(request.phone().trim())
                .orElseThrow(() -> new BusinessException(HttpStatus.UNAUTHORIZED, "手机号或密码错误"));
        if (user.getStatus() != UserStatus.NORMAL.code()) {
            throw new BusinessException(HttpStatus.FORBIDDEN, "账号不可用");
        }
        if (!passwordEncoder.matches(request.password(), user.getPassword())) {
            throw new BusinessException(HttpStatus.UNAUTHORIZED, "手机号或密码错误");
        }
        TokenService.IssuedToken issuedToken = tokenService.issue(user.getId());
        return new LoginResponse(issuedToken.token(), issuedToken.expiresAt(), UserResponse.from(user));
    }

    /**
     * 获取可用用户。
     *
     * @param userId 用户 ID
     * @return 用户实体
     */
    @Transactional(readOnly = true)
    public User requireActiveUser(Long userId) {
        User user = userRepository.findByIdAndDeletedAtIsNull(userId)
                .orElseThrow(() -> new BusinessException(HttpStatus.NOT_FOUND, "用户不存在"));
        if (user.getStatus() != UserStatus.NORMAL.code()) {
            throw new BusinessException(HttpStatus.FORBIDDEN, "账号不可用");
        }
        return user;
    }

    /**
     * 获取用户公开信息。
     *
     * @param userId 用户 ID
     * @return 用户公开信息
     */
    @Transactional(readOnly = true)
    public UserResponse getUser(Long userId) {
        return UserResponse.from(requireActiveUser(userId));
    }

    /**
     * 修改当前用户资料。
     *
     * @param currentUserId 当前用户 ID
     * @param request 资料修改请求
     * @return 更新后的用户公开信息
     */
    @Transactional
    public UserResponse updateProfile(Long currentUserId, UpdateProfileRequest request) {
        User user = requireActiveUser(currentUserId);
        if (StringUtils.hasText(request.name())) {
            user.setName(request.name().trim());
        }
        if (request.avatarUrl() != null) {
            user.setAvatarUrl(normalizeOptional(request.avatarUrl()));
        }
        if (request.schoolId() != null) {
            user.setSchoolId(request.schoolId());
        }
        if (request.studentId() != null) {
            String studentId = normalizeOptional(request.studentId());
            if (studentId != null
                    && !studentId.equals(user.getStudentId())
                    && userRepository.existsByStudentIdAndDeletedAtIsNull(studentId)) {
                throw new BusinessException(HttpStatus.CONFLICT, "学号已注册");
            }
            user.setStudentId(studentId);
        }
        return UserResponse.from(userRepository.save(user));
    }

    /**
     * 注销当前用户账号并保留业务历史。
     *
     * @param currentUserId 当前用户 ID
     */
    @Transactional
    public void cancelAccount(Long currentUserId) {
        User user = requireActiveUser(currentUserId);
        user.setStatus(UserStatus.CANCELLED.code());
        user.setDeletedAt(LocalDateTime.now());
        userRepository.save(user);
    }

    /**
     * 将空白字符串规范化为 null。
     *
     * @param value 原始字符串
     * @return 规范化字符串
     */
    private String normalizeOptional(String value) {
        return StringUtils.hasText(value) ? value.trim() : null;
    }
}
