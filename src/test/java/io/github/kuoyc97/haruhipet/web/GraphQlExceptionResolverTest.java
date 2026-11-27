package io.github.kuoyc97.haruhipet.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;

import io.github.kuoyc97.haruhipet.core.graphql.ListQuerySvc;
import io.github.kuoyc97.haruhipet.pet.PetGraphQlController;
import io.github.kuoyc97.haruhipet.pet.PetQry;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.graphql.test.autoconfigure.GraphQlTest;
import org.springframework.context.annotation.Import;
import org.springframework.graphql.ResponseError;
import org.springframework.graphql.execution.ErrorType;
import org.springframework.graphql.test.tester.GraphQlTester;
import org.springframework.http.HttpStatus;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.web.server.ResponseStatusException;

/**
 * GraphQL 錯誤格式是前後端契約（docs/contracts/api-conventions.md §5）：errors[].extensions 的 status、detail 與
 * REST 的 Problem Details 同語意，detail 為可直接顯示給使用者的中文。
 */
@GraphQlTest(PetGraphQlController.class)
@Import(GraphQlExceptionResolver.class)
class GraphQlExceptionResolverTest {

    @Autowired private GraphQlTester tester;

    @MockitoBean private ListQuerySvc listQuery;

    private static final String PETS = "{ pets(page: 0, size: 20) { total } }";

    private ResponseError onlyErrorOf(String document) {
        List<ResponseError> captured = new java.util.ArrayList<>();
        tester.document(document).execute().errors().satisfy(captured::addAll);
        assertThat(captured).hasSize(1);
        return captured.get(0);
    }

    @Test
    void 帶reason的ResponseStatusException_detail為Svc的中文訊息() {
        when(listQuery.query(eq(PetQry.class), any(), any()))
                .thenThrow(new ResponseStatusException(HttpStatus.BAD_REQUEST, "找不到所選飼主"));

        ResponseError error = onlyErrorOf(PETS);

        assertThat(error.getErrorType()).isEqualTo(ErrorType.BAD_REQUEST);
        assertThat(error.getMessage()).isEqualTo("找不到所選飼主");
        assertThat(error.getExtensions())
                .containsEntry("status", 400)
                .containsEntry("detail", "找不到所選飼主");
    }

    @Test
    void 不帶reason的ResponseStatusException_detail為依status的泛用文案() {
        when(listQuery.query(eq(PetQry.class), any(), any()))
                .thenThrow(new ResponseStatusException(HttpStatus.NOT_FOUND));

        ResponseError error = onlyErrorOf(PETS);

        assertThat(error.getErrorType()).isEqualTo(ErrorType.NOT_FOUND);
        assertThat(error.getExtensions())
                .containsEntry("status", 404)
                .containsEntry("detail", "找不到資料或服務位置");
    }

    @Test
    void 未預期的例外回500泛用文案_不外洩例外訊息() {
        when(listQuery.query(eq(PetQry.class), any(), any()))
                .thenThrow(new IllegalStateException("relation \"pet\" does not exist"));

        ResponseError error = onlyErrorOf(PETS);

        assertThat(error.getErrorType()).isEqualTo(ErrorType.INTERNAL_ERROR);
        assertThat(error.getMessage()).isEqualTo("伺服器發生錯誤，請聯絡系統管理員");
        assertThat(error.getExtensions())
                .containsEntry("status", 500)
                .containsEntry("detail", "伺服器發生錯誤，請聯絡系統管理員");
        assertThat(error.toString()).doesNotContain("does not exist");
    }
}
