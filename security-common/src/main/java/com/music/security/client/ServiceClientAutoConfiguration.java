package com.music.security.client;

import java.time.Clock;

import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.web.client.RestClient;

import feign.RequestInterceptor;

/**
 * Service-to-service calls: when {@code security.service-client.client-id} is set, every Feign call carries the token
 * of the service account of that client.
 */
@AutoConfiguration
@ConditionalOnClass({RequestInterceptor.class, RestClient.class})
@ConditionalOnProperty(prefix = "security.service-client", name = "client-id")
@EnableConfigurationProperties(ServiceClientProperties.class)
public class ServiceClientAutoConfiguration {

    @Bean
    ServiceTokenProvider serviceTokenProvider(ServiceClientProperties properties) {
        return new ServiceTokenProvider(RestClient.create(), properties, Clock.systemUTC());
    }

    @Bean
    ServiceTokenFeignInterceptor serviceTokenFeignInterceptor(ServiceTokenProvider tokenProvider) {
        return new ServiceTokenFeignInterceptor(tokenProvider);
    }

}
