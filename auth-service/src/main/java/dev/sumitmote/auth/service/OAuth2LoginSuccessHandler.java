package dev.sumitmote.auth.service;

import java.io.IOException;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;

import dev.sumitmote.auth.dto.TokenResponse;
import dev.sumitmote.auth.entity.AppUser;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.client.authentication.OAuth2AuthenticationToken;
import org.springframework.security.oauth2.core.oidc.user.OidcUser;
import org.springframework.security.web.authentication.AuthenticationSuccessHandler;
import org.springframework.stereotype.Component;

/**
 * After Google or Slack has authenticated the user, links the identity to a local account,
 * issues our own JWT pair and sends the browser to the UI with the tokens in the URL fragment.
 */
@Component
public class OAuth2LoginSuccessHandler implements AuthenticationSuccessHandler {

    private final AuthService authService;
    private final TokenService tokenService;
    private final String uiCallbackUrl;

    public OAuth2LoginSuccessHandler(AuthService authService, TokenService tokenService,
                                     @Value("${auth.ui-callback-url}") String uiCallbackUrl) {
        this.authService = authService;
        this.tokenService = tokenService;
        this.uiCallbackUrl = uiCallbackUrl;
    }

    @Override
    public void onAuthenticationSuccess(HttpServletRequest request, HttpServletResponse response,
                                        Authentication authentication) throws IOException, ServletException {
        OAuth2AuthenticationToken token = (OAuth2AuthenticationToken) authentication;
        OidcUser oidcUser = (OidcUser) token.getPrincipal();
        String provider = token.getAuthorizedClientRegistrationId();
        String email = oidcUser.getEmail();

        if (email == null || email.isBlank()) {
            response.sendError(HttpServletResponse.SC_BAD_REQUEST,
                    "The " + provider + " account did not share an email address");
            return;
        }

        AppUser user = authService.findOrCreateOAuthUser(provider, email);
        TokenResponse tokens = tokenService.issue(user);

        String fragment = "access_token=" + encode(tokens.accessToken())
                + "&refresh_token=" + encode(tokens.refreshToken())
                + "&expires_in=" + tokens.expiresIn();
        response.sendRedirect(uiCallbackUrl + "#" + fragment);
    }

    private static String encode(String value) {
        return URLEncoder.encode(value, StandardCharsets.UTF_8);
    }
}
