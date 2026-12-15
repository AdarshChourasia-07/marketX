package com.marketx.common.web;

import com.marketx.common.error.ApiException;
import org.springframework.core.MethodParameter;
import org.springframework.web.bind.support.WebDataBinderFactory;
import org.springframework.web.context.request.NativeWebRequest;
import org.springframework.web.method.support.HandlerMethodArgumentResolver;
import org.springframework.web.method.support.ModelAndViewContainer;

import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Set;
import java.util.stream.Collectors;

public class CurrentUserArgumentResolver implements HandlerMethodArgumentResolver {

    @Override
    public boolean supportsParameter(MethodParameter parameter) {
        return parameter.hasParameterAnnotation(CurrentUser.class)
                && AuthUser.class.isAssignableFrom(parameter.getParameterType());
    }

    @Override
    public Object resolveArgument(MethodParameter parameter, ModelAndViewContainer mavContainer,
                                  NativeWebRequest webRequest, WebDataBinderFactory binderFactory) {
        String id = webRequest.getHeader(UserHeaders.USER_ID);
        if (id == null || id.isBlank()) {
            throw ApiException.unauthorized("UNAUTHENTICATED", "Login required");
        }
        String rolesHeader = webRequest.getHeader(UserHeaders.USER_ROLES);
        Set<String> roles = rolesHeader == null ? Set.of()
                : Arrays.stream(rolesHeader.split(",")).map(String::trim).filter(s -> !s.isEmpty())
                .collect(Collectors.toSet());
        String kyc = webRequest.getHeader(UserHeaders.KYC_STATUS);
        String name = webRequest.getHeader(UserHeaders.USER_NAME);
        if (name != null) name = URLDecoder.decode(name, StandardCharsets.UTF_8);
        try {
            return new AuthUser(Long.parseLong(id), roles, kyc, name);
        } catch (NumberFormatException e) {
            throw ApiException.unauthorized("UNAUTHENTICATED", "Invalid user identity");
        }
    }
}
