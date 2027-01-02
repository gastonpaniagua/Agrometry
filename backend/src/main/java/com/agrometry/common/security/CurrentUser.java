package com.agrometry.common.security;

import java.util.UUID;
import org.springframework.security.authentication.AuthenticationCredentialsNotFoundException;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.stereotype.Component;

/**
 * Única fuente del organizationId en los servicios: siempre sale del token firmado,
 * nunca de la URL ni del body.
 */
@Component
public class CurrentUser {

    public UUID id() {
        return UUID.fromString(token().getToken().getSubject());
    }

    public UUID organizationId() {
        return UUID.fromString(token().getToken().getClaimAsString(JwtClaims.ORGANIZATION_ID));
    }

    public boolean hasRole(String role) {
        return token().getAuthorities().contains(new SimpleGrantedAuthority(SecurityConfig.ROLE_PREFIX + role));
    }

    private static JwtAuthenticationToken token() {
        if (SecurityContextHolder.getContext().getAuthentication() instanceof JwtAuthenticationToken token) {
            return token;
        }
        throw new AuthenticationCredentialsNotFoundException("No hay un usuario autenticado");
    }
}
