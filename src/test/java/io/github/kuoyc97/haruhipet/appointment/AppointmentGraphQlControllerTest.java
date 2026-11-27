package io.github.kuoyc97.haruhipet.appointment;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import io.github.kuoyc97.haruhipet.appointment.quote.AppointmentItemQry;
import io.github.kuoyc97.haruhipet.appointment.quote.BasicsvcDependEntity;
import io.github.kuoyc97.haruhipet.core.graphql.ListArgs;
import io.github.kuoyc97.haruhipet.core.graphql.ListPage;
import io.github.kuoyc97.haruhipet.core.graphql.ListQuerySvc;
import io.github.kuoyc97.haruhipet.core.graphql.ListSort;
import io.github.kuoyc97.haruhipet.core.graphql.SortDirection;
import io.github.kuoyc97.haruhipet.pet.PetQry;
import io.github.kuoyc97.haruhipet.web.GraphQlExceptionResolver;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.graphql.test.autoconfigure.GraphQlTest;
import org.springframework.context.annotation.Import;
import org.springframework.graphql.test.tester.GraphQlTester;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

/** 預約 GraphQL 查詢：列表交給共用引擎；毛孩、服務項目對整批預約各查一次。SQL 次數見 AppointmentGraphQlQueryTests。 */
@GraphQlTest(AppointmentGraphQlController.class)
@Import(GraphQlExceptionResolver.class)
class AppointmentGraphQlControllerTest {

    @Autowired private GraphQlTester tester;

    @MockitoBean private ListQuerySvc listQuery;
    @MockitoBean private AppointmentQryRepository repository;

    private static AppointmentQry appt(String pk, String petUid, String time) {
        AppointmentQry a = new AppointmentQry();
        a.pk = pk;
        a.appointmentId = "A-" + pk;
        a.petUid = petUid;
        a.apptDate = LocalDate.of(2026, 11, 13);
        a.apptTime = LocalTime.parse(time);
        a.svcPlace = "S";
        a.status = AppointmentStatus.BOOKED;
        return a;
    }

    @Test
    void 某日預約_毛孩與服務項目各查一次() {
        when(repository.findByApptDateOrderByApptTimeAsc(LocalDate.of(2026, 11, 13)))
                .thenReturn(List.of(appt("a1", "p1", "10:00"), appt("a2", "p1", "13:30")));
        PetQry pet = new PetQry();
        pet.pk = "p1";
        pet.name = "小白";
        when(repository.findPets(anyCollection())).thenReturn(List.of(pet));
        AppointmentItemQry item = new AppointmentItemQry();
        item.pk = "i1";
        item.appointmentUid = "a1";
        item.svcType = "BASIC";
        BasicsvcDependEntity svc = new BasicsvcDependEntity();
        svc.pk = "b1";
        svc.name = "洗澡";
        item.basicsvc = svc;
        when(repository.findItems(anyCollection())).thenReturn(List.of(item));

        tester.document(
                        "{ appointmentsOfDay(apptDate: \"2026-11-13\") { pk apptTime pet { name }"
                                + " items { svcType basicsvc { name } } } }")
                .execute()
                .path("appointmentsOfDay[*].apptTime")
                .entityList(String.class)
                .containsExactly("10:00", "13:30")
                .path("appointmentsOfDay[*].pet.name")
                .entityList(String.class)
                .containsExactly("小白", "小白")
                .path("appointmentsOfDay[0].items[0].basicsvc.name")
                .entity(String.class)
                .isEqualTo("洗澡")
                .path("appointmentsOfDay[1].items")
                .entityList(Object.class)
                .hasSize(0);

        verify(repository, times(1)).findPets(anyCollection());
        verify(repository, times(1)).findItems(anyCollection());
    }

    @Test
    void 列表參數交給共用引擎_預設依日期再依時間排序() {
        when(listQuery.query(eq(AppointmentQry.class), any(), any(), any()))
                .thenReturn(new ListPage<>(List.of(), 0));

        tester.document(
                        "{ appointments(filters: [{ field: \"apptDate\", op: EQ, value:"
                                + " \"2026-11-13\" }], page: 0, size: 100) { total } }")
                .executeAndVerify();

        ArgumentCaptor<ListArgs> args = ArgumentCaptor.forClass(ListArgs.class);
        verify(listQuery)
                .query(
                        eq(AppointmentQry.class),
                        args.capture(),
                        eq(new ListSort("apptDate", SortDirection.DESC)),
                        eq(new ListSort("apptTime", SortDirection.ASC)));
        assertThat(args.getValue().filters()).hasSize(1);
    }

    @Test
    void 參數格式錯誤回400_不當成伺服器錯誤() {
        tester.document("{ appointmentsOfDay(apptDate: \"2026-13-45\") { pk } }")
                .execute()
                .errors()
                .satisfy(
                        errors -> {
                            assertThat(errors).hasSize(1);
                            assertThat(errors.get(0).getExtensions())
                                    .containsEntry("status", 400)
                                    .containsEntry("detail", "請求內容有誤，請確認輸入資料");
                        });
    }
}
