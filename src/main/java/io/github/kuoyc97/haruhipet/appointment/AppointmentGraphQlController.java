package io.github.kuoyc97.haruhipet.appointment;

import io.github.kuoyc97.haruhipet.appointment.quote.AppointmentItemQry;
import io.github.kuoyc97.haruhipet.core.graphql.ListArgs;
import io.github.kuoyc97.haruhipet.core.graphql.ListPage;
import io.github.kuoyc97.haruhipet.core.graphql.ListQuerySvc;
import io.github.kuoyc97.haruhipet.core.graphql.ListSort;
import io.github.kuoyc97.haruhipet.core.graphql.SortDirection;
import io.github.kuoyc97.haruhipet.pet.PetQry;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.graphql.data.method.annotation.Argument;
import org.springframework.graphql.data.method.annotation.Arguments;
import org.springframework.graphql.data.method.annotation.BatchMapping;
import org.springframework.graphql.data.method.annotation.QueryMapping;
import org.springframework.stereotype.Controller;

/**
 * 預約的 GraphQL 查詢，schema 見 resources/graphql/appointment.graphqls；可篩選、排序的欄位見 AppointmentBase 的標註。
 * 毛孩（含飼主、物種、品種）與服務項目以 @BatchMapping 對整批預約各一次查詢。
 */
@Controller
public class AppointmentGraphQlController {

    private static final ListSort DEFAULT_SORT = new ListSort("apptDate", SortDirection.DESC);

    private static final ListSort THEN_BY_TIME = new ListSort("apptTime", SortDirection.ASC);

    private final ListQuerySvc listQuery;
    private final AppointmentQryRepository repository;

    public AppointmentGraphQlController(
            ListQuerySvc listQuery, AppointmentQryRepository repository) {
        this.listQuery = listQuery;
        this.repository = repository;
    }

    @QueryMapping
    public ListPage<AppointmentQry> appointments(@Arguments ListArgs args) {
        return listQuery.query(AppointmentQry.class, args, DEFAULT_SORT, THEN_BY_TIME);
    }

    /** 某日全部預約（不分頁），依預約時間排序。 */
    @QueryMapping
    public List<AppointmentQry> appointmentsOfDay(@Argument LocalDate apptDate) {
        return repository.findByApptDateOrderByApptTimeAsc(apptDate);
    }

    @BatchMapping(typeName = "Appointment")
    public Map<AppointmentQry, PetQry> pet(List<AppointmentQry> appointments) {
        Map<String, PetQry> pets =
                repository
                        .findPets(appointments.stream().map(a -> a.petUid).distinct().toList())
                        .stream()
                        .collect(Collectors.toMap(p -> p.pk, Function.identity()));
        Map<AppointmentQry, PetQry> result = new LinkedHashMap<>();
        for (AppointmentQry a : appointments) {
            PetQry pet = pets.get(a.petUid);
            if (pet != null) {
                result.put(a, pet);
            }
        }
        return result;
    }

    @BatchMapping(typeName = "Appointment")
    public Map<AppointmentQry, List<AppointmentItemQry>> items(List<AppointmentQry> appointments) {
        Map<String, List<AppointmentItemQry>> byAppointment =
                repository.findItems(appointments.stream().map(a -> a.pk).toList()).stream()
                        .collect(Collectors.groupingBy(i -> i.appointmentUid));
        Map<AppointmentQry, List<AppointmentItemQry>> result = new LinkedHashMap<>();
        for (AppointmentQry a : appointments) {
            result.put(a, byAppointment.getOrDefault(a.pk, List.of()));
        }
        return result;
    }
}
