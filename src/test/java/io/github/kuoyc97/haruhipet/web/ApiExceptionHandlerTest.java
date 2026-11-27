package io.github.kuoyc97.haruhipet.web;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.annotation.JsonCreator;
import jakarta.validation.ConstraintViolationException;
import jakarta.validation.Valid;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

/** 錯誤回應格式是前後端契約（docs/contracts/api-conventions.md §2）： 一律 Problem Details，detail 為可直接顯示給使用者的中文。 */
class ApiExceptionHandlerTest {

    private static final MediaType PROBLEM_JSON = MediaType.APPLICATION_PROBLEM_JSON;

    static class SampleEntity {
        @Pattern(regexp = "^$|^.{10}$", message = "身分證字數不正確")
        public String identityNo;

        public Integer ver;
        public List<@Valid SampleItem> items = new ArrayList<>();
    }

    /** 列舉值寫法與各模組的 XxxStatus 相同：@JsonCreator 收到不合法的值拋 IllegalArgumentException。 */
    enum SampleStatus {
        ACTIVE,
        INACTIVE;

        @JsonCreator
        static SampleStatus from(String value) {
            return switch (value) {
                case "ACTIVE" -> ACTIVE;
                case "INACTIVE" -> INACTIVE;
                default -> throw new IllegalArgumentException("狀態只允許 ACTIVE 或 INACTIVE");
            };
        }
    }

    record SampleStatusRequest(@NotNull SampleStatus status) {}

    static class SampleItem {
        @NotBlank(message = "選項名稱為必填")
        public String name;
    }

    @RestController
    static class SampleController {
        @PostMapping("/save")
        String save(@RequestBody @Valid SampleEntity entity) {
            return "ok";
        }

        @PostMapping("/status")
        String status(@RequestBody @Valid SampleStatusRequest request) {
            return "ok";
        }

        @PostMapping("/duplicate")
        String duplicate() {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "類別代碼重複");
        }

        @PostMapping("/notfound")
        String notFound() {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        }

        @GetMapping("/list")
        String list(@RequestParam String apptDate) {
            return "ok";
        }

        @PostMapping("/conflict")
        String conflict() {
            throw new ObjectOptimisticLockingFailureException(SampleEntity.class, "pk");
        }

        @PostMapping("/constraint")
        String constraint() {
            throw new DataIntegrityViolationException(
                    "duplicate key value violates unique constraint \"code_codeid_key\"");
        }

        @PostMapping("/persist")
        String persist() {
            Validator validator = Validation.buildDefaultValidatorFactory().getValidator();
            SampleEntity entity = new SampleEntity();
            entity.identityNo = "123";
            throw new ConstraintViolationException(validator.validate(entity));
        }

        @PostMapping("/bug")
        String bug() {
            throw new IllegalStateException("internal");
        }
    }

    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        mvc =
                MockMvcBuilders.standaloneSetup(new SampleController())
                        .setControllerAdvice(new ApiExceptionHandler())
                        .build();
    }

    private ResultActions postJson(String path, String json) throws Exception {
        return mvc.perform(post(path).contentType(MediaType.APPLICATION_JSON).content(json));
    }

    @Test
    void 驗證失敗回400且detail為註解訊息並附逐欄errors() throws Exception {
        postJson("/save", "{\"identityNo\":\"123\"}")
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(PROBLEM_JSON))
                .andExpect(jsonPath("$.detail").value("身分證字數不正確"))
                .andExpect(jsonPath("$.errors[0].field").value("identityNo"))
                .andExpect(jsonPath("$.errors[0].message").value("身分證字數不正確"));
    }

    @Test
    void 子表欄位驗證失敗時detail指出第幾筆_errors保留原訊息() throws Exception {
        postJson("/save", "{\"items\":[{\"name\":\"短\"},{\"name\":\" \"}]}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("第 2 筆：選項名稱為必填"))
                .andExpect(jsonPath("$.errors[0].field").value("items[1].name"))
                .andExpect(jsonPath("$.errors[0].message").value("選項名稱為必填"));
    }

    @Test
    void 寫入DB前的Entity驗證失敗回400且格式與Valid相同() throws Exception {
        mvc.perform(post("/persist"))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(PROBLEM_JSON))
                .andExpect(jsonPath("$.detail").value("身分證字數不正確"))
                .andExpect(jsonPath("$.errors[0].field").value("identityNo"))
                .andExpect(jsonPath("$.errors[0].message").value("身分證字數不正確"));
    }

    @Test
    void Svc帶reason的ResponseStatusException維持原訊息() throws Exception {
        mvc.perform(post("/duplicate"))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(PROBLEM_JSON))
                .andExpect(jsonPath("$.detail").value("類別代碼重複"))
                .andExpect(jsonPath("$.errors").doesNotExist());
    }

    @Test
    void Svc未帶reason的ResponseStatusException補上中文泛用文案() throws Exception {
        mvc.perform(post("/notfound"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.detail").value("找不到資料或服務位置"));
    }

    @Test
    void JSON格式錯誤回400中文泛用文案() throws Exception {
        postJson("/save", "{bad json")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("請求內容有誤，請確認輸入資料"));
    }

    @Test
    void 非法狀態值回400中文泛用文案() throws Exception {
        postJson("/status", "{\"status\":\"BAD\"}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("請求內容有誤，請確認輸入資料"));
    }

    @Test
    void 欄位型別錯誤回400中文泛用文案() throws Exception {
        postJson("/save", "{\"ver\":\"abc\"}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("請求內容有誤，請確認輸入資料"));
    }

    @Test
    void 缺查詢參數回400中文泛用文案() throws Exception {
        mvc.perform(get("/list"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("請求內容有誤，請確認輸入資料"));
    }

    @Test
    void Method不符回405中文泛用文案() throws Exception {
        mvc.perform(post("/list"))
                .andExpect(status().isMethodNotAllowed())
                .andExpect(jsonPath("$.detail").value("請求內容有誤，請確認輸入資料"));
    }

    @Test
    void ContentType不符回415中文泛用文案() throws Exception {
        mvc.perform(post("/save").contentType(MediaType.TEXT_PLAIN).content("x"))
                .andExpect(status().isUnsupportedMediaType())
                .andExpect(jsonPath("$.detail").value("請求內容有誤，請確認輸入資料"));
    }

    @Test
    void 樂觀鎖衝突回409() throws Exception {
        mvc.perform(post("/conflict"))
                .andExpect(status().isConflict())
                .andExpect(content().contentTypeCompatibleWith(PROBLEM_JSON))
                .andExpect(jsonPath("$.detail").value("這筆資料已被其他人修改，請重新載入後再試"));
    }

    @Test
    void DB約束違反回400且不外洩DB訊息() throws Exception {
        mvc.perform(post("/constraint"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("請求內容有誤，請確認輸入資料"));
    }

    @Test
    void 未預期例外回500且不外洩例外訊息() throws Exception {
        mvc.perform(post("/bug"))
                .andExpect(status().isInternalServerError())
                .andExpect(content().contentTypeCompatibleWith(PROBLEM_JSON))
                .andExpect(jsonPath("$.detail").value("伺服器發生錯誤，請聯絡系統管理員"));
    }
}
