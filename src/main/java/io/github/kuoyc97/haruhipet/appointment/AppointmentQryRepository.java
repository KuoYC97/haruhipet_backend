package io.github.kuoyc97.haruhipet.appointment;

import io.github.kuoyc97.haruhipet.appointment.quote.AppointmentItemQry;
import io.github.kuoyc97.haruhipet.pet.PetQry;
import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/** GraphQL 預約列表的唯讀查詢；毛孩與服務項目依整批預約一次取回，避免逐筆查詢。 */
public interface AppointmentQryRepository extends JpaRepository<AppointmentQry, String> {

    List<AppointmentQry> findByApptDateOrderByApptTimeAsc(LocalDate apptDate);

    @Query(
            "select i from AppointmentItemQry i left join fetch i.basicsvc left join fetch i.extrasvc"
                    + " where i.appointmentUid in :appointmentUids order by i.createTime")
    List<AppointmentItemQry> findItems(
            @Param("appointmentUids") Collection<String> appointmentUids);

    @Query(
            "select p from PetQry p left join fetch p.member left join fetch p.species"
                    + " left join fetch p.variety where p.pk in :petUids")
    List<PetQry> findPets(@Param("petUids") Collection<String> petUids);
}
