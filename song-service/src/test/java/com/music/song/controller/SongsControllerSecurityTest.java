package com.music.song.controller;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.SpringBootConfiguration;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import com.music.security.ResourceServerSecurityConfig;
import com.music.song.advice.BaseExceptionHandler;
import com.music.song.advice.ErrorResponseFactory;
import com.music.song.controller.common.exception.ControllerAdvice;
import com.music.song.service.SongsService;

/** Access to the Songs API by role: GET for ADMIN and USER, POST and DELETE for ADMIN only. */
@WebMvcTest(SongsController.class)
class SongsControllerSecurityTest {

    @SpringBootConfiguration
    @Import({SongsController.class, ControllerAdvice.class, BaseExceptionHandler.class, ErrorResponseFactory.class,
            ResourceServerSecurityConfig.class})
    static class WebLayerConfiguration {

    }

    private static final String BODY =
            "{\"id\":1,\"name\":\"n\",\"artist\":\"a\",\"album\":\"al\",\"duration\":\"03:20\",\"year\":\"2020\"}";

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private SongsService songsService;

    @MockitoBean
    private JwtDecoder jwtDecoder;

    @Test
    @DisplayName("USER: GET /songs/{id} passes the security (the service is a mock, so not 401/403)")
    void userCanGet() throws Exception {
        mockMvc.perform(get("/songs/1").with(jwt().authorities(new SimpleGrantedAuthority("ROLE_USER"))))
                .andExpect(status().is2xxSuccessful());
    }

    @Test
    @DisplayName("USER: POST and DELETE /songs give 403")
    void userCannotModify() throws Exception {
        var user = jwt().authorities(new SimpleGrantedAuthority("ROLE_USER"));
        mockMvc.perform(post("/songs").with(user).contentType(MediaType.APPLICATION_JSON).content(BODY))
                .andExpect(status().isForbidden());
        mockMvc.perform(delete("/songs").param("id", "1").with(user)).andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("ADMIN: POST and DELETE /songs pass the security")
    void adminCanModify() throws Exception {
        var admin = jwt().authorities(new SimpleGrantedAuthority("ROLE_ADMIN"));
        mockMvc.perform(post("/songs").with(admin).contentType(MediaType.APPLICATION_JSON).content(BODY))
                .andExpect(status().is2xxSuccessful());
        mockMvc.perform(delete("/songs").param("id", "1").with(admin)).andExpect(status().is2xxSuccessful());
    }

    @Test
    @DisplayName("No token: 401 for every method")
    void noTokenIs401() throws Exception {
        mockMvc.perform(get("/songs/1")).andExpect(status().isUnauthorized());
        mockMvc.perform(post("/songs").contentType(MediaType.APPLICATION_JSON).content(BODY))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(delete("/songs").param("id", "1")).andExpect(status().isUnauthorized());
    }

}
