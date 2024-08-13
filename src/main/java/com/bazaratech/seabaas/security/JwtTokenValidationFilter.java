package com.bazaratech.seabaas.security;

import com.bazaratech.seabaas.client.user.DecodeDto;
import com.bazaratech.seabaas.client.user.RetrieveUserDetailsService;
import com.bazaratech.seabaas.client.user.UserProfileDto;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.apache.commons.lang.StringUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.authentication.WebAuthenticationDetailsSource;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.List;
import java.util.stream.Collectors;

@Component
public class JwtTokenValidationFilter extends OncePerRequestFilter {

    private final Logger log = LoggerFactory.getLogger(this.getClass());

    @Autowired
    private RetrieveUserDetailsService retrieveUserDetailsService;
    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain filterChain) throws ServletException, IOException {

        final String header = request.getHeader("Authorization");
        if (StringUtils.isEmpty(header) || !header.startsWith("Bearer ")) {

            log.info("JwtTokenValidationFilter | doFilterInternal | Authorization header not found: request rejected");


            filterChain.doFilter(request, response);
            return;
        }

        try {
            // Get jwt token and validate
            final String token = header.split("\\s")[1].trim();

            DecodeDto decodeDto = new DecodeDto();
            decodeDto.setToken(token);

            UserProfileDto userProfile = retrieveUserDetailsService.decodeTokenToUserDetails(decodeDto, token);

            // Create or modify the SecurityContext here
            SecurityContext context = SecurityContextHolder.createEmptyContext();

            List<SimpleGrantedAuthority> permissions = userProfile.getUser_permissions()
                    .stream().map(SimpleGrantedAuthority::new).collect(Collectors.toList());


            if(userProfile.getIs_superuser()) {
                permissions.add(new SimpleGrantedAuthority("SUPER_ADMIN"));
            }
            if (userProfile.getUsername() == null || userProfile.getUsername() == "") {
                if (userProfile.getEmail() != null) {
                    userProfile.setUsername(userProfile.getUsername());
                } else {
                    userProfile.setUsername(String.format("%s %s", userProfile.getFirstname(), userProfile.getLastname()));
                }
            }

            UsernamePasswordAuthenticationToken authenticationToken = new UsernamePasswordAuthenticationToken(
                    userProfile,
                    token,
                    permissions);

            authenticationToken.setDetails(
                    new WebAuthenticationDetailsSource().buildDetails(request)
            );

            context.setAuthentication(authenticationToken);
            SecurityContextHolder.setContext(context);

            filterChain.doFilter(request, response);

        } catch(Exception ex) {
            log.warn("JwtTokenValidationFilter | doFilterInternal | " + ex.getMessage());

            throw new BadCredentialsException("Authentication failed: ", ex);

        }
    }
}
