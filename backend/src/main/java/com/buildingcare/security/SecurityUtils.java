package com.buildingcare.security;

import com.buildingcare.entity.enums.RoleCode;
import com.buildingcare.exception.ForbiddenException;
import com.buildingcare.exception.UnauthorizedException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;

public final class SecurityUtils {
    private SecurityUtils() {}

    public static CustomUserDetails getCurrentUser() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || !(auth.getPrincipal() instanceof CustomUserDetails userDetails)) {
            throw new UnauthorizedException("Vui lòng đăng nhập để tiếp tục");
        }
        return userDetails;
    }

    public static Long getCurrentUserId() {
        return getCurrentUser().getId();
    }

    public static String getCurrentUsernameOrSystem() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth != null && auth.getPrincipal() instanceof CustomUserDetails userDetails) {
            return userDetails.getUsername();
        }
        return "SYSTEM";
    }

    public static boolean hasRole(RoleCode roleCode) {
        return getCurrentUser().getRoles().contains(roleCode);
    }

    public static boolean hasAnyRole(RoleCode... roles) {
        CustomUserDetails user = getCurrentUser();
        for (RoleCode role : roles) {
            if (user.getRoles().contains(role)) {
                return true;
            }
        }
        return false;
    }

    public static void requireAnyRole(RoleCode... roles) {
        if (!hasAnyRole(roles)) {
            throw new ForbiddenException("Bạn không có quyền truy cập chức năng này");
        }
    }
}
