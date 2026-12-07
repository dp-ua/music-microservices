package com.music.storage.controller;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;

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
import com.music.storage.advice.ErrorResponseFactory;
import com.music.storage.controller.common.exception.ControllerAdvice;
import com.music.storage.controller.dto.StorageCreatedDto;
import com.music.storage.controller.dto.StoragesDeletedDto;
import com.music.storage.service.StorageService;

/** Access to the Storage API by role: GET for ADMIN and USER, POST and DELETE for ADMIN only. */
@WebMvcTest(StorageController.class)
class StorageControllerSecurityTest {

    @SpringBootConfiguration
    @Import({StorageController.class, ControllerAdvice.class, ErrorResponseFactory.class,
            ResourceServerSecurityConfig.class})
    static class WebLayerConfiguration {

    }

    private static final String BODY = "{\"storageType\":\"STAGING\",\"bucket\":\"b\",\"path\":\"/p\"}";

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private StorageService storageService;

    @MockitoBean
    private JwtDecoder jwtDecoder;

    @Test
    @DisplayName("USER: GET /storages is allowed")
    void userCanGet() throws Exception {
        org.mockito.Mockito.when(storageService.getAllStorages()).thenReturn(List.of());
        mockMvc.perform(get("/storages").with(jwt().authorities(new SimpleGrantedAuthority("ROLE_USER"))))
                .andExpect(status().isOk());
    }

    @Test
    @DisplayName("USER: POST and DELETE /storages give 403")
    void userCannotModify() throws Exception {
        var user = jwt().authorities(new SimpleGrantedAuthority("ROLE_USER"));
        mockMvc.perform(post("/storages").with(user).contentType(MediaType.APPLICATION_JSON).content(BODY))
                .andExpect(status().isForbidden());
        mockMvc.perform(delete("/storages").param("id", "1").with(user)).andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("ADMIN: POST and DELETE /storages are allowed")
    void adminCanModify() throws Exception {
        org.mockito.Mockito.when(storageService.createStorage(org.mockito.ArgumentMatchers.any()))
                .thenReturn(new StorageCreatedDto(1L));
        org.mockito.Mockito.when(storageService.deleteStorages("1")).thenReturn(new StoragesDeletedDto(List.of(1L)));
        var admin = jwt().authorities(new SimpleGrantedAuthority("ROLE_ADMIN"));
        mockMvc.perform(post("/storages").with(admin).contentType(MediaType.APPLICATION_JSON).content(BODY))
                .andExpect(status().isOk());
        mockMvc.perform(delete("/storages").param("id", "1").with(admin)).andExpect(status().isOk());
    }

    @Test
    @DisplayName("No token: 401 for every method")
    void noTokenIs401() throws Exception {
        mockMvc.perform(get("/storages")).andExpect(status().isUnauthorized());
        mockMvc.perform(post("/storages").contentType(MediaType.APPLICATION_JSON).content(BODY))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(delete("/storages").param("id", "1")).andExpect(status().isUnauthorized());
    }

}
