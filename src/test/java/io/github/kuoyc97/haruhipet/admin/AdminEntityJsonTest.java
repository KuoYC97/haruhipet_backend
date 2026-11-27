package io.github.kuoyc97.haruhipet.admin;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

/** 密碼只進不出：請求可以帶 pwd，回應與查詢結果一律不含 pwd（連雜湊都不外洩）。 */
class AdminEntityJsonTest {

    @RestController
    static class SampleController {
        @GetMapping("/admin/sample")
        AdminEntity read() {
            AdminEntity entity = new AdminEntity();
            entity.account = "boss";
            entity.pwd = "$2a$10$storedhash";
            return entity;
        }

        /** 回傳收到的 pwd 原文，證明請求端的 pwd 有被讀進來。 */
        @PostMapping("/admin/echopwd")
        String receive(@RequestBody AdminEntity entity) {
            return entity.pwd;
        }
    }

    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.standaloneSetup(new SampleController()).build();
    }

    @Test
    void 回應不含pwd() throws Exception {
        mvc.perform(get("/admin/sample"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.account").value("boss"))
                .andExpect(jsonPath("$.pwd").doesNotExist())
                .andExpect(jsonPath("$.password").doesNotExist());
    }

    @Test
    void 請求可以帶pwd() throws Exception {
        mvc.perform(
                        post("/admin/echopwd")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("{\"account\":\"boss\",\"pwd\":\"abc123\"}"))
                .andExpect(status().isOk())
                .andExpect(content().string("abc123"));
    }
}
