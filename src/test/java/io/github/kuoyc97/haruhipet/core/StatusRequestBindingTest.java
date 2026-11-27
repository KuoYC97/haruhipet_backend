package io.github.kuoyc97.haruhipet.core;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import io.github.kuoyc97.haruhipet.pet.PetController;
import io.github.kuoyc97.haruhipet.pet.PetEntity;
import io.github.kuoyc97.haruhipet.pet.PetSvc;
import io.github.kuoyc97.haruhipet.web.ApiExceptionHandler;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

/** POST /{module}/status 的 JSON 轉成 StatusRequest&lt;模組狀態列舉&gt;，以 pet 為代表驗證泛型轉換與錯誤回應。 */
class StatusRequestBindingTest {

    private PetSvc svc;
    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        svc = mock(PetSvc.class);
        mvc =
                MockMvcBuilders.standaloneSetup(new PetController(svc))
                        .setControllerAdvice(new ApiExceptionHandler())
                        .build();
    }

    private org.springframework.test.web.servlet.ResultActions postStatus(String body)
            throws Exception {
        return mvc.perform(
                post("/pet/status").contentType(MediaType.APPLICATION_JSON).content(body));
    }

    @Test
    @SuppressWarnings("unchecked")
    void status字串轉成模組的狀態列舉() throws Exception {
        when(svc.changeStatus(any())).thenReturn(new PetEntity());

        postStatus("{\"pk\":\"p1\",\"status\":\"INACTIVE\",\"ver\":3}").andExpect(status().isOk());

        ArgumentCaptor<StatusRequest<ActiveStatus>> captor =
                ArgumentCaptor.forClass(StatusRequest.class);
        verify(svc).changeStatus(captor.capture());
        assertThat(captor.getValue().pk()).isEqualTo("p1");
        assertThat(captor.getValue().status()).isSameAs(ActiveStatus.INACTIVE);
        assertThat(captor.getValue().ver()).isEqualTo(3);
    }

    @Test
    void 缺欄位回400並逐欄列出() throws Exception {
        postStatus("{\"pk\":\" \"}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("資料不完整，請重新載入後再試"))
                .andExpect(jsonPath("$.errors.length()").value(3));
        verify(svc, never()).changeStatus(any());
    }

    @Test
    void 不合法的狀態值回400() throws Exception {
        postStatus("{\"pk\":\"p1\",\"status\":\"DELETED\",\"ver\":3}")
                .andExpect(status().isBadRequest());
        verify(svc, never()).changeStatus(any());
    }
}
