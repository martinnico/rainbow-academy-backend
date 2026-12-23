package com.rainbow.api.service;

import com.rainbow.api.dto.AuthLoginRequestDTO;
import com.rainbow.api.dto.AuthRegisterRequestDTO;
import com.rainbow.api.dto.AuthResponseDTO;
import com.rainbow.api.dto.UserProfileResponseDTO;
import com.rainbow.api.entity.Role;
import com.rainbow.api.entity.UserSec;
import com.rainbow.api.exception.ResourceNotFoundException;
import com.rainbow.api.repository.IRoleRepository;
import com.rainbow.api.repository.IUserRepository;
import com.rainbow.api.utils.JwtUtils;
import jakarta.validation.Valid;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.HashSet;
import java.util.Set;

@Service
@Transactional(readOnly = true)
public class AuthService implements IAuthService {

    private final IUserRepository userRepository;
    private final IRoleRepository roleRepository;
    private final JwtUtils jwtUtils;
    private final PasswordEncoder passwordEncoder;
    private final IEmailService emailService;
    private final UserDetailsServiceImp userDetailsService;

    public AuthService(
            IUserRepository userRepository,
            IRoleRepository roleRepository,
            JwtUtils jwtUtils,
            PasswordEncoder passwordEncoder,
            IEmailService emailService,
            UserDetailsServiceImp userDetailsService
    ) {
        this.userRepository = userRepository;
        this.roleRepository = roleRepository;
        this.jwtUtils = jwtUtils;
        this.passwordEncoder = passwordEncoder;
        this.emailService = emailService;
        this.userDetailsService = userDetailsService;
    }

    @Override
    @Transactional
    public AuthResponseDTO login(@Valid AuthLoginRequestDTO request) {
        Authentication authentication = userDetailsService.authenticate(request.username(), request.password());
        UserSec user = userRepository.findByUsername(request.username())
                .orElseThrow(() -> new ResourceNotFoundException("Usuario no encontrado con email: " + request.username()));

        user.setLastLoginAt(LocalDateTime.now());
        userRepository.save(user);

        SecurityContextHolder.getContext().setAuthentication(authentication);
        String accessToken = jwtUtils.createToken(authentication);
        return new AuthResponseDTO(request.username(), "Login exitoso", accessToken, true);
    }

    @Override
    @Transactional
    public AuthResponseDTO register(@Valid AuthRegisterRequestDTO request) {
        String username = request.username();
        if (userRepository.findByUsername(username).isPresent()) {
            throw new IllegalArgumentException("El email ya está registrado");
        }

        String cleanedDni = request.dni().replaceAll("[^0-9]", "");
        if (cleanedDni.length() < 7 || cleanedDni.length() > 15) {
            throw new IllegalArgumentException("El DNI debe tener entre 7 y 15 dígitos");
        }

        Role studentRole = roleRepository.findByRole("STUDENT")
                .orElseThrow(() -> new ResourceNotFoundException("Role STUDENT no encontrado"));

        UserSec newUser = UserSec.builder()
                .username(username)
                .fullName(request.fullName())
                .dni(cleanedDni)
                .lastLoginAt(LocalDateTime.now())
                .emailVerified(true)
                .password(passwordEncoder.encode(request.password()))
                .graduated(false)
                .enabled(true)
                .accountNonExpired(true)
                .accountNonLocked(true)
                .credentialsNonExpired(true)
                .rolesList(new HashSet<>(Set.of(studentRole)))
                .build();

        UserSec savedUser = userRepository.save(newUser);
        emailService.sendWelcomeConfirmationEmail(savedUser);

        Authentication authentication = new org.springframework.security.authentication.UsernamePasswordAuthenticationToken(
                username,
                newUser.getPassword(),
                userDetailsService.getAuthorities(newUser)
        );

        SecurityContextHolder.getContext().setAuthentication(authentication);
        String accessToken = jwtUtils.createToken(authentication);
        return new AuthResponseDTO(username, "Registro exitoso", accessToken, true);
    }

    @Override
    public UserProfileResponseDTO getCurrentUserProfile() {
        String username = SecurityContextHolder.getContext().getAuthentication().getName();
        UserSec user = userRepository.findByUsername(username)
                .orElseThrow(() -> new ResourceNotFoundException("Usuario no encontrado"));

        Set<String> roles = user.getRolesList().stream()
                .map(Role::getRole)
                .collect(java.util.stream.Collectors.toSet());

        return new UserProfileResponseDTO(
                user.getId(),
                user.getUsername(),
                user.getUsername(),
                user.getFullName(),
                user.getDni(),
                user.isGraduated(),
                user.isEmailVerified(),
                user.getLastLoginAt(),
                roles
        );
    }

    @Override
    public boolean verifyCurrentUserPassword(String rawPassword) {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || authentication.getName() == null) {
            return false;
        }

        UserSec user = userRepository.findByUsername(authentication.getName())
                .orElseThrow(() -> new ResourceNotFoundException("Usuario no encontrado"));
        return passwordEncoder.matches(rawPassword, user.getPassword());
    }
}
