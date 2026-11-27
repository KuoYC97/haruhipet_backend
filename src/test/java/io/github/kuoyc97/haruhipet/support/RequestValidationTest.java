package io.github.kuoyc97.haruhipet.support;

import static io.github.kuoyc97.haruhipet.support.EntityValidation.violations;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.kuoyc97.haruhipet.appointment.AppointmentStatus;
import io.github.kuoyc97.haruhipet.core.ActiveStatus;
import io.github.kuoyc97.haruhipet.core.StatusRequest;
import io.github.kuoyc97.haruhipet.svcorder.SvcorderCheckoutRequest;
import io.github.kuoyc97.haruhipet.svcorder.SvcorderStatus;
import io.github.kuoyc97.haruhipet.svcorder.SvcorderVerRequest;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

/** 只帶 pk／status／ver 的請求：這些值由前端程式帶入，缺值代表畫面資料過期，一律回同一句提示。 */
class RequestValidationTest {

    private static final String INCOMPLETE = "資料不完整，請重新載入後再試";

    @Test
    void 狀態切換請求_pk_status_ver皆必填() {
        List<Object> empty =
                List.of(
                        new StatusRequest<ActiveStatus>(" ", null, null),
                        new StatusRequest<AppointmentStatus>(" ", null, null),
                        new StatusRequest<ActiveStatus>(" ", null, null),
                        new StatusRequest<ActiveStatus>(" ", null, null),
                        new StatusRequest<ActiveStatus>(" ", null, null),
                        new StatusRequest<ActiveStatus>(" ", null, null),
                        new StatusRequest<ActiveStatus>(" ", null, null),
                        new StatusRequest<ActiveStatus>(" ", null, null),
                        new StatusRequest<ActiveStatus>(" ", null, null),
                        new StatusRequest<ActiveStatus>(" ", null, null),
                        new StatusRequest<SvcorderStatus>(" ", null, null));
        for (Object request : empty) {
            Map<String, String> result = violations(request);
            assertEquals(
                    Map.of("pk", INCOMPLETE, "status", INCOMPLETE, "ver", INCOMPLETE),
                    result,
                    request.getClass().getSimpleName());
        }
    }

    @Test
    void 狀態切換請求_欄位齊全時無違規() {
        List<Object> full =
                List.of(
                        new StatusRequest<ActiveStatus>("p", ActiveStatus.ACTIVE, 1),
                        new StatusRequest<AppointmentStatus>("p", AppointmentStatus.CANCELLED, 1),
                        new StatusRequest<ActiveStatus>("p", ActiveStatus.ACTIVE, 1),
                        new StatusRequest<ActiveStatus>("p", ActiveStatus.ACTIVE, 1),
                        new StatusRequest<ActiveStatus>("p", ActiveStatus.ACTIVE, 1),
                        new StatusRequest<ActiveStatus>("p", ActiveStatus.ACTIVE, 1),
                        new StatusRequest<ActiveStatus>("p", ActiveStatus.ACTIVE, 1),
                        new StatusRequest<ActiveStatus>("p", ActiveStatus.ACTIVE, 1),
                        new StatusRequest<ActiveStatus>("p", ActiveStatus.ACTIVE, 1),
                        new StatusRequest<ActiveStatus>("p", ActiveStatus.ACTIVE, 1),
                        new StatusRequest<SvcorderStatus>("p", SvcorderStatus.CANCELLED, 1));
        for (Object request : full) {
            assertTrue(violations(request).isEmpty(), request.getClass().getSimpleName());
        }
    }

    @Test
    void 訂單的pk_ver請求皆必填() {
        assertEquals(
                Map.of("pk", INCOMPLETE, "ver", INCOMPLETE),
                violations(new SvcorderVerRequest(null, null)));
        Map<String, String> checkout = violations(new SvcorderCheckoutRequest(null, "CASH", null));
        assertEquals(Map.of("pk", INCOMPLETE, "ver", INCOMPLETE), checkout);
    }
}
