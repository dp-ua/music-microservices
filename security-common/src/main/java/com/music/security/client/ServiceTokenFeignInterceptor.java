package com.music.security.client;

import org.springframework.http.HttpHeaders;

import feign.RequestInterceptor;
import feign.RequestTemplate;

/** Adds {@code Authorization: Bearer <service token>} to every Feign call to another service. */
public class ServiceTokenFeignInterceptor implements RequestInterceptor {

    private final ServiceTokenProvider tokenProvider;

    public ServiceTokenFeignInterceptor(ServiceTokenProvider tokenProvider) {
        this.tokenProvider = tokenProvider;
    }

    @Override
    public void apply(RequestTemplate template) {
        template.header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenProvider.getToken());
    }

}
