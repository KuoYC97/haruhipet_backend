package io.github.kuoyc97.haruhipet.web;

import static org.junit.jupiter.api.Assertions.assertEquals;

import jakarta.servlet.RequestDispatcher;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.mock.web.MockHttpServletRequest;

/** MVC 之外的錯誤（Filter 拋出等）經 /error 輸出，格式須與 ApiExceptionHandler 相同。 */
class ProblemDetailErrorControllerTest {

    private final ProblemDetailErrorController controller = new ProblemDetailErrorController();

    private ResponseEntity<ProblemDetail> error(Integer status) {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/error");
        request.setAttribute(RequestDispatcher.ERROR_STATUS_CODE, status);
        request.setAttribute(RequestDispatcher.ERROR_REQUEST_URI, "/pet/list");
        request.setAttribute(
                RequestDispatcher.ERROR_EXCEPTION, new IllegalStateException("internal"));
        return controller.error(request);
    }

    @Test
    void Filter拋出例外回500ProblemDetails且不外洩例外訊息() {
        ResponseEntity<ProblemDetail> response = error(500);
        assertEquals(500, response.getStatusCode().value());
        assertEquals(MediaType.APPLICATION_PROBLEM_JSON, response.getHeaders().getContentType());
        assertEquals("伺服器發生錯誤，請聯絡系統管理員", response.getBody().getDetail());
        assertEquals("/pet/list", response.getBody().getInstance().toString());
    }

    @Test
    void 其他status沿用相同中文文案() {
        assertEquals("找不到資料或服務位置", error(404).getBody().getDetail());
        assertEquals("請求內容有誤，請確認輸入資料", error(400).getBody().getDetail());
    }

    @Test
    void 無status時視為500() {
        ResponseEntity<ProblemDetail> response = error(null);
        assertEquals(500, response.getStatusCode().value());
    }
}
