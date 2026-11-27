package io.github.kuoyc97.haruhipet.svcorder;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import io.github.kuoyc97.haruhipet.core.graphql.ListPage;
import io.github.kuoyc97.haruhipet.core.graphql.ListQuerySvc;
import io.github.kuoyc97.haruhipet.core.graphql.ListSort;
import io.github.kuoyc97.haruhipet.core.graphql.SortDirection;
import io.github.kuoyc97.haruhipet.pet.PetQry;
import io.github.kuoyc97.haruhipet.svcorder.quote.AppointmentDependEntity;
import io.github.kuoyc97.haruhipet.web.GraphQlExceptionResolver;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.graphql.test.autoconfigure.GraphQlTest;
import org.springframework.context.annotation.Import;
import org.springframework.graphql.test.tester.GraphQlTester;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

/** 服務訂單 GraphQL 查詢：回傳欄位對應 schema、預設依服務日期由新到舊。篩選與排序的實際行為見 SvcorderGraphQlQueryTests。 */
@GraphQlTest(SvcorderGraphQlController.class)
@Import(GraphQlExceptionResolver.class)
class SvcorderGraphQlControllerTest {

    @Autowired private GraphQlTester tester;

    @MockitoBean private ListQuerySvc listQuery;

    @Test
    void svcorders回傳訂單欄位與關聯_預設依服務日期由新到舊() {
        SvcorderQry order = new SvcorderQry();
        order.pk = "o1";
        order.svcorderId = "S00001";
        order.orderDate = LocalDate.of(2026, 11, 13);
        order.status = SvcorderStatus.OPEN;
        order.notifyTime = LocalDateTime.of(2026, 11, 13, 15, 30);
        order.totalAmount = new BigDecimal("1200");
        order.isNew = "Y";
        order.payMethod = "CASH";
        AppointmentDependEntity appointment = new AppointmentDependEntity();
        appointment.pk = "a1";
        appointment.appointmentId = "A00001";
        order.appointment = appointment;
        PetQry pet = new PetQry();
        pet.pk = "p1";
        pet.name = "小白";
        order.pet = pet;
        when(listQuery.query(eq(SvcorderQry.class), any(), any()))
                .thenReturn(new ListPage<>(List.of(order), 1));

        tester.document(
                        """
                        { svcorders(page: 0, size: 20) { total items {
                            svcorderId orderDate status notifyTime totalAmount isNew payMethod
                            appointment { appointmentId } pet { name } member { name } } } }
                        """)
                .execute()
                .path("svcorders.total")
                .entity(Integer.class)
                .isEqualTo(1)
                .path("svcorders.items[0].orderDate")
                .entity(String.class)
                .isEqualTo("2026-11-13")
                .path("svcorders.items[0].status")
                .entity(String.class)
                .isEqualTo("OPEN")
                .path("svcorders.items[0].notifyTime")
                .entity(String.class)
                .isEqualTo("2026-11-13T15:30")
                .path("svcorders.items[0].isNew")
                .entity(String.class)
                .isEqualTo("Y")
                .path("svcorders.items[0].payMethod")
                .entity(String.class)
                .isEqualTo("CASH")
                .path("svcorders.items[0].appointment.appointmentId")
                .entity(String.class)
                .isEqualTo("A00001")
                .path("svcorders.items[0].pet.name")
                .entity(String.class)
                .isEqualTo("小白")
                .path("svcorders.items[0].member")
                .valueIsNull();

        verify(listQuery)
                .query(
                        eq(SvcorderQry.class),
                        any(),
                        eq(new ListSort("orderDate", SortDirection.DESC)));
    }
}
