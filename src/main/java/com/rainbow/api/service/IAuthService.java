package com.rainbow.api.service;

import com.rainbow.api.dto.AuthLoginRequestDTO;
import com.rainbow.api.dto.AuthRegisterRequestDTO;
import com.rainbow.api.dto.AuthResponseDTO;
import com.rainbow.api.dto.UserProfileResponseDTO;

public interface IAuthService {
    AuthResponseDTO login(AuthLoginRequestDTO request);
    AuthResponseDTO register(AuthRegisterRequestDTO request);
    UserProfileResponseDTO getCurrentUserProfile();
    boolean verifyCurrentUserPassword(String rawPassword);
}
