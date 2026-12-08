package com.buildingcare.security;

import com.buildingcare.entity.User;
import com.buildingcare.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class CustomUserDetailsService implements UserDetailsService {

    private final UserRepository userRepository;

    @Override
    public UserDetails loadUserByUsername(String identifier) throws UsernameNotFoundException {
        String trimmed = identifier == null ? "" : identifier.trim();
        User user = userRepository.findByUsernameWithRoles(trimmed)
                .or(() -> userRepository.findByEmailWithRoles(trimmed))
                .orElseThrow(() -> new UsernameNotFoundException("Không tìm thấy tài khoản: " + trimmed));
        return new CustomUserDetails(user);
    }
}
