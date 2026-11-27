package io.github.kuoyc97.haruhipet.web;

import java.util.List;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.context.SecurityContextHolderStrategy;

/**
 * 目前請求的登入者。資料只存在 Spring Security 的 SecurityContext（principal 為 AdminInfoDto）， 不另存一份；請求結束時由 Security
 * 清除。
 */
public final class AdminInfo {

    private AdminInfo() {}

    private static SecurityContextHolderStrategy strategy() {
        return SecurityContextHolder.getContextHolderStrategy();
    }

    /** 寫入登入者，Security 的授權規則與業務程式讀到的是同一份。 */
    public static void set(AdminInfoDto info) {
        SecurityContext context = strategy().createEmptyContext();
        context.setAuthentication(
                UsernamePasswordAuthenticationToken.authenticated(info, null, List.of()));
        strategy().setContext(context);
    }

    /** 目前登入者；未登入回 null。 */
    public static AdminInfoDto get() {
        Authentication authentication = strategy().getContext().getAuthentication();
        return authentication != null && authentication.getPrincipal() instanceof AdminInfoDto dto
                ? dto
                : null;
    }

    public static void remove() {
        strategy().clearContext();
    }
}
