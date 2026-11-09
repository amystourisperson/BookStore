package com.bookish.bookish.service;

import com.bookish.bookish.dto.request.LoginRequest;
import com.bookish.bookish.dto.response.LoginResponse;
import com.bookish.bookish.entity.User;
import com.bookish.bookish.exception.AppException;
import com.bookish.bookish.exception.ErrorCode;
import com.bookish.bookish.repository.UserRepository;
import com.bookish.bookish.security.JwtUtil;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import com.bookish.bookish.dto.request.RegisterRequest;
import com.bookish.bookish.dto.response.CustomerResponse;
import com.bookish.bookish.entity.Role;
import com.bookish.bookish.mapper.UserMapper;

import java.time.LocalDateTime;

@Service
public class AuthService {

    private final UserRepository userRepository;
    private final JwtUtil jwtUtil;
    private final PasswordEncoder passwordEncoder;
    private final EmailService emailService;

    public AuthService(UserRepository userRepository,
                       JwtUtil jwtUtil,
                       PasswordEncoder passwordEncoder,
                       EmailService emailService) {
        this.userRepository = userRepository;
        this.jwtUtil = jwtUtil;
        this.passwordEncoder = passwordEncoder;
        this.emailService = emailService;
    }

    // Helper: sinh mã 6 chữ số ngẫu nhiên
    private String generateVerificationCode() {
        int code = new java.security.SecureRandom().nextInt(900000) + 100000;
        return String.valueOf(code); // "123456"
    }

    // =========================================================
    //  LOGIN
    // =========================================================
    public LoginResponse login(LoginRequest request) {
        User user = userRepository
                .findByUsername(request.getUsername())
                .orElseThrow(() -> new AppException(ErrorCode.INVALID_LOGIN));

        if (!passwordEncoder.matches(request.getPassword(), user.getPassword())) {
            throw new AppException(ErrorCode.INVALID_LOGIN);
        }

        String token = jwtUtil.generateToken(user.getUsername(), user.getRole(), user.getId());
        return new LoginResponse(token, user.getRole(), user.getId(), user.getUsername(), user.getAvatarUrl());
    }

    // =========================================================
    //  REGISTER
    // =========================================================
    public CustomerResponse register(RegisterRequest request) {
        if (userRepository.existsByUsername(request.getUsername())) {
            throw new AppException(ErrorCode.USERNAME_EXISTED);
        }
        if (userRepository.existsByEmail(request.getEmail())) {
            throw new AppException(ErrorCode.EMAIL_EXISTED);
        }

        User user = new User();
        user.setUsername(request.getUsername());
        user.setEmail(request.getEmail());
        user.setPassword(passwordEncoder.encode(request.getPassword()));
        user.setRole(Role.USER);
        userRepository.save(user);

        return UserMapper.toCustomerResponse(user);
    }

//  FORGOT PASSWORD — sinh mã 6 số gửi mail

    public void forgotPassword(String email) {
        User user = userRepository.findByEmail(email)
                .orElseThrow(() -> new AppException(ErrorCode.USER_NOT_FOUND));

        // Yêu cầu user phải verify email rồi mới được reset
        if (!Boolean.TRUE.equals(user.getEmailVerified())) {
            throw new AppException(ErrorCode.EMAIL_NOT_VERIFIED);
        }

        String code = generateVerificationCode();
        user.setVerificationCode(code);
        // Mã reset password chỉ sống 15 phút
        user.setVerificationCodeExpiry(LocalDateTime.now().plusMinutes(15));
        userRepository.save(user);

        emailService.sendResetPasswordCode(user.getEmail(), user.getUsername(), code);
    }


//  RESET PASSWORD — verify mã + update mật khẩu mới

    public void resetPassword(String email, String code, String newPassword) {
        User user = userRepository.findByEmail(email)
                .orElseThrow(() -> new AppException(ErrorCode.USER_NOT_FOUND));

        if (!Boolean.TRUE.equals(user.getEmailVerified())
                || user.getVerificationCode() == null
                || !user.getVerificationCode().equals(code)) {
            throw new AppException(ErrorCode.INVALID_RESET_CODE);
        }

        if (user.getVerificationCodeExpiry() == null
                || user.getVerificationCodeExpiry().isBefore(LocalDateTime.now())) {
            throw new AppException(ErrorCode.INVALID_RESET_CODE);
        }

        // Update password (BCrypt) + xoá mã
        user.setPassword(passwordEncoder.encode(newPassword));
        user.setVerificationCode(null);
        user.setVerificationCodeExpiry(null);
        userRepository.save(user);
    }


}