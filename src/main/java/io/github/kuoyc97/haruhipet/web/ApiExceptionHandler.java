package io.github.kuoyc97.haruhipet.web;

import jakarta.validation.ConstraintViolationException;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

/**
 * 全域例外轉換，錯誤回應一律為 Problem Details（RFC 9457），格式見 docs/contracts/api-conventions.md §2。 繼承
 * ResponseEntityExceptionHandler：各 Svc 拋出的 ResponseStatusException 由父類別轉成 Problem Details，其 reason
 * 即 detail。
 */
@RestControllerAdvice
public class ApiExceptionHandler extends ResponseEntityExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(ApiExceptionHandler.class);

    private static final String BAD_REQUEST_DETAIL = "請求內容有誤，請確認輸入資料";
    private static final String SERVER_ERROR_DETAIL = "伺服器發生錯誤，請聯絡系統管理員";

    /**
     * detail 一律是可直接顯示給使用者的中文（前端照原文顯示）。父類別處理的 Spring 內建例外 （JSON 格式錯誤、缺查詢參數、路徑不存在、Method 不符等）detail
     * 是英文技術訊息，依 status 換成中文， 原訊息寫進 log。 例外：帶 reason 的 ResponseStatusException（Svc 寫的中文）與 @Valid
     * 驗證失敗（註解的中文 message）維持原訊息。
     */
    @Override
    protected ResponseEntity<Object> handleExceptionInternal(
            Exception ex,
            Object body,
            HttpHeaders headers,
            HttpStatusCode statusCode,
            WebRequest request) {
        ResponseEntity<Object> response =
                super.handleExceptionInternal(ex, body, headers, statusCode, request);
        boolean keepDetail =
                (ex instanceof ResponseStatusException rse && rse.getReason() != null)
                        || ex instanceof MethodArgumentNotValidException;
        if (!keepDetail
                && response != null
                && response.getBody() instanceof ProblemDetail problem) {
            log.warn("請求錯誤 {}: {}", statusCode.value(), ex.getMessage());
            problem.setDetail(detailFor(statusCode));
        }
        return response;
    }

    /** 依 status 的中文泛用文案；ProblemDetailErrorController 共用。 */
    static String detailFor(HttpStatusCode status) {
        return switch (status.value()) {
            case 401 -> "登入已逾期，請重新登入";
            case 403 -> "沒有操作權限";
            case 404 -> "找不到資料或服務位置";
            case 409 -> "這筆資料已被其他人修改，請重新載入後再試";
            default -> status.is5xxServerError() ? SERVER_ERROR_DETAIL : BAD_REQUEST_DETAIL;
        };
    }

    /**
     * 欄位驗證失敗（@Valid）：detail 放第一個錯誤訊息，errors 逐欄列出，供前端標在對應欄位。 field 為 Entity 欄位名，與前端 formControlName
     * 相同；子表為 emrs[0].name 形式，detail 前綴指出第幾筆。
     */
    @Override
    protected ResponseEntity<Object> handleMethodArgumentNotValid(
            MethodArgumentNotValidException ex,
            HttpHeaders headers,
            HttpStatusCode status,
            WebRequest request) {
        List<Map<String, String>> errors =
                ex.getBindingResult().getFieldErrors().stream()
                        .map(e -> fieldError(e.getField(), e.getDefaultMessage()))
                        .toList();
        return handleExceptionInternal(
                ex, validationProblem(errors), headers, HttpStatus.BAD_REQUEST, request);
    }

    /**
     * Entity 驗證註解在寫入 DB 前由 Hibernate 再檢查一次；未經 @Valid 的存檔路徑（Svc 內部存檔）違規時 拋出此例外，回應格式與 @Valid 失敗相同。
     */
    @ExceptionHandler(ConstraintViolationException.class)
    public ProblemDetail handleConstraintViolation(ConstraintViolationException ex) {
        log.warn("Entity 驗證失敗: {}", ex.getMessage());
        List<Map<String, String>> errors =
                ex.getConstraintViolations().stream()
                        .map(v -> fieldError(v.getPropertyPath().toString(), v.getMessage()))
                        .toList();
        return validationProblem(errors);
    }

    private static Map<String, String> fieldError(String field, String message) {
        return Map.of("field", field, "message", String.valueOf(message));
    }

    /** 子表欄位路徑（如 items[1].seq）：detail 前綴「第 2 筆：」指出是哪一筆。 */
    private static final Pattern ROW_INDEX = Pattern.compile("\\[(\\d+)]");

    private static ProblemDetail validationProblem(List<Map<String, String>> errors) {
        String detail = errors.isEmpty() ? BAD_REQUEST_DETAIL : withRowNumber(errors.get(0));
        ProblemDetail body = ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, detail);
        body.setProperty("errors", errors);
        return body;
    }

    private static String withRowNumber(Map<String, String> error) {
        Matcher m = ROW_INDEX.matcher(error.get("field"));
        if (!m.find()) {
            return error.get("message");
        }
        return "第 " + (Integer.parseInt(m.group(1)) + 1) + " 筆：" + error.get("message");
    }

    /**
     * 樂觀鎖衝突：送來的 ver 版號與 DB 不符，代表這筆資料在使用者編輯期間已被他人存檔。 這是樂觀鎖正常運作的結果，不是系統故障，因此回 409 而非預設的 500—— 500
     * 會讓前端顯示「伺服器發生錯誤，請聯絡系統管理員」，並讓正常的業務衝突 混進錯誤監控。
     */
    @ExceptionHandler(OptimisticLockingFailureException.class)
    public ProblemDetail handleOptimisticLockingFailure(OptimisticLockingFailureException ex) {
        log.warn("樂觀鎖衝突，資料已被他人修改: {}", ex.getMessage());
        return ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT, "這筆資料已被其他人修改，請重新載入後再試");
    }

    /**
     * DB 約束違反（not null、長度、unique、check、外鍵）：多半是送來的資料不合規則，回 400 而非 500。
     * 這是最後一道防線：要給使用者具體原因，欄位格式用驗證註解、業務規則在 Svc 先檢查。 detail 用泛用文案：DB 例外訊息含表名、約束名，不可外洩給使用者。
     */
    @ExceptionHandler(DataIntegrityViolationException.class)
    public ProblemDetail handleDataIntegrityViolation(DataIntegrityViolationException ex) {
        log.warn("DB 約束違反: {}", ex.getMostSpecificCause().getMessage());
        return ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, BAD_REQUEST_DETAIL);
    }

    /** 未預期的例外（程式錯誤）：回 500 泛用文案，堆疊只寫進 log，不回給前端。 其餘例外由上方較具體的處理器優先接手。 */
    @ExceptionHandler(Exception.class)
    public ProblemDetail handleUnexpected(Exception ex) {
        log.error("未預期的例外", ex);
        return ProblemDetail.forStatusAndDetail(
                HttpStatus.INTERNAL_SERVER_ERROR, SERVER_ERROR_DETAIL);
    }
}
