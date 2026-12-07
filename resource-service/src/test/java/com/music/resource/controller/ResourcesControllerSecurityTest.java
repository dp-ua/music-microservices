package com.music.resource.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.SpringBootConfiguration;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

import com.music.resource.advice.BaseExceptionHandler;
import com.music.resource.advice.ErrorResponseFactory;
import com.music.resource.controller.common.exception.ControllerAdvice;
import com.music.resource.model.ResourceFile;
import com.music.resource.service.ResourcesService;
import com.music.security.ResourceServerSecurityConfig;

/** Access to the Resources API by role: GET for ADMIN and USER, POST (upload) and DELETE for ADMIN only. */
@WebMvcTest(ResourcesController.class)
class ResourcesControllerSecurityTest {

    @SpringBootConfiguration
    @Import({ResourcesController.class, ControllerAdvice.class, BaseExceptionHandler.class,
            ErrorResponseFactory.class, ResourceServerSecurityConfig.class})
    static class WebLayerConfiguration {

    }

    private static final RequestPostProcessor ADMIN = jwt().authorities(new SimpleGrantedAuthority("ROLE_ADMIN"));
    private static final RequestPostProcessor USER = jwt().authorities(new SimpleGrantedAuthority("ROLE_USER"));

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private ResourcesService resourcesService;

    @MockitoBean
    private JwtDecoder jwtDecoder;

    @BeforeEach
    void stubService() {
        when(resourcesService.getResource(1L)).thenReturn(ResourceFile.builder().data(new byte[] {1}).size(1L).build());
    }

    @Test
    @DisplayName("USER: GET /resources/{id} passes the security")
    void userCanGet() throws Exception {
        assertPassesSecurity(get("/resources/1").with(USER));
    }

    @Test
    @DisplayName("USER: POST (upload) and DELETE /resources give 403")
    void userCannotModify() throws Exception {
        mockMvc.perform(upload().with(USER)).andExpect(status().isForbidden());
        mockMvc.perform(delete("/resources").param("id", "1").with(USER)).andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("ADMIN: GET, POST (upload) and DELETE /resources pass the security")
    void adminCanDoEverything() throws Exception {
        assertPassesSecurity(get("/resources/1").with(ADMIN));
        assertPassesSecurity(upload().with(ADMIN));
        assertPassesSecurity(delete("/resources").param("id", "1").with(ADMIN));
    }

    @Test
    @DisplayName("No token: 401 for every method")
    void noTokenIs401() throws Exception {
        mockMvc.perform(get("/resources/1")).andExpect(status().isUnauthorized());
        mockMvc.perform(upload()).andExpect(status().isUnauthorized());
        mockMvc.perform(delete("/resources").param("id", "1")).andExpect(status().isUnauthorized());
    }

    private static MockHttpServletRequestBuilder upload() {
        return post("/resources").contentType("audio/mpeg").content(new byte[] {1, 2, 3});
    }

    /** The service is a mock, so the answer may be anything except 401 and 403. */
    private void assertPassesSecurity(MockHttpServletRequestBuilder request) throws Exception {
        int httpStatus = mockMvc.perform(request).andReturn().getResponse().getStatus();
        assertThat(httpStatus).isNotIn(401, 403);
    }

}
