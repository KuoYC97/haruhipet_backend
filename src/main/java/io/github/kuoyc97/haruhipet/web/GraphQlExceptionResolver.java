package io.github.kuoyc97.haruhipet.web;

import graphql.GraphQLError;
import graphql.GraphqlErrorBuilder;
import graphql.schema.DataFetchingEnvironment;
import java.util.LinkedHashMap;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.graphql.execution.DataFetcherExceptionResolverAdapter;
import org.springframework.graphql.execution.ErrorType;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.stereotype.Component;
import org.springframework.validation.BindException;
import org.springframework.web.server.ResponseStatusException;

/**
 * GraphQL 版的 ApiExceptionHandler：查詢中拋出的例外轉成 errors[]，HTTP 仍為 200。extensions 的 status、detail 與 REST
 * 的 Problem Details 同語意，格式見 docs/contracts/api-conventions.md §5。
 */
@Component
public class GraphQlExceptionResolver extends DataFetcherExceptionResolverAdapter {

    private static final Logger log = LoggerFactory.getLogger(GraphQlExceptionResolver.class);

    @Override
    protected GraphQLError resolveToSingleError(Throwable ex, DataFetchingEnvironment env) {
        HttpStatusCode status;
        String detail;

        if (ex instanceof ResponseStatusException rse) {
            status = rse.getStatusCode();
            detail =
                    rse.getReason() != null
                            ? rse.getReason()
                            : ApiExceptionHandler.detailFor(status);
            if (status.is5xxServerError()) {
                log.error("GraphQL 查詢錯誤 {}", status.value(), ex);
            }
        } else if (ex instanceof BindException) {
            // 參數無法轉成宣告的型別（例：日期格式錯誤）：屬請求內容有誤，與 REST 相同回 400
            status = HttpStatus.BAD_REQUEST;
            detail = ApiExceptionHandler.detailFor(status);
        } else {
            // 未預期的例外：堆疊只寫進 log，不回給前端
            log.error("GraphQL 未預期的例外", ex);
            status = HttpStatus.INTERNAL_SERVER_ERROR;
            detail = ApiExceptionHandler.detailFor(status);
        }

        Map<String, Object> extensions = new LinkedHashMap<>();
        extensions.put("status", status.value());
        extensions.put("detail", detail);
        return GraphqlErrorBuilder.newError(env)
                .errorType(errorType(status))
                .message(detail)
                .extensions(extensions)
                .build();
    }

    private static ErrorType errorType(HttpStatusCode status) {
        return switch (status.value()) {
            case 400 -> ErrorType.BAD_REQUEST;
            case 401 -> ErrorType.UNAUTHORIZED;
            case 403 -> ErrorType.FORBIDDEN;
            case 404 -> ErrorType.NOT_FOUND;
            default -> status.is4xxClientError() ? ErrorType.BAD_REQUEST : ErrorType.INTERNAL_ERROR;
        };
    }
}
