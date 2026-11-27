package io.github.kuoyc97.haruhipet.svcorder;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.when;

import io.github.kuoyc97.haruhipet.basicsvc.BasicsvcEntity;
import io.github.kuoyc97.haruhipet.basicsvc.BasicsvcRepository;
import io.github.kuoyc97.haruhipet.basicsvc.quote.BasicsvcPriceEntity;
import io.github.kuoyc97.haruhipet.core.ActiveStatus;
import io.github.kuoyc97.haruhipet.extrasvc.ExtrasvcEntity;
import io.github.kuoyc97.haruhipet.extrasvc.ExtrasvcRepository;
import io.github.kuoyc97.haruhipet.extrasvc.quote.ExtrasvcPriceEntity;
import io.github.kuoyc97.haruhipet.homevisit.HomevisitEntity;
import io.github.kuoyc97.haruhipet.homevisit.HomevisitRepository;
import io.github.kuoyc97.haruhipet.pet.PetEntity;
import io.github.kuoyc97.haruhipet.pet.PetRepository;
import io.github.kuoyc97.haruhipet.pet.quote.VarietyDependEntity;
import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.web.server.ResponseStatusException;

/** 驗證建議價規則（basicsvc.md C-7、extrasvc.md C-8、homevisit.md C-3）：區間含端點、空白維度視為不限、查無回 null。 */
@ExtendWith(MockitoExtension.class)
class SuggestPriceSvcTest {

    @Mock private PetRepository petRepository;

    @Mock private BasicsvcRepository basicsvcRepository;

    @Mock private ExtrasvcRepository extrasvcRepository;

    @Mock private HomevisitRepository homevisitRepository;

    @InjectMocks private SuggestPriceSvc svc;

    private PetEntity pet;

    @BeforeEach
    void setUp() {
        pet = new PetEntity();
        pet.pk = "pet-1";
        pet.coattypeUid = "coat-short";
        pet.sizeUid = "size-s";
        pet.kilogram = new BigDecimal("5.0");
        lenient().when(petRepository.findById("pet-1")).thenReturn(Optional.of(pet));

        BasicsvcEntity bath = new BasicsvcEntity();
        bath.prices =
                List.of(
                        basicPrice("coat-short", "0", "5.0", "500"),
                        basicPrice("coat-short", "5.1", "10.0", "700"),
                        basicPrice("coat-long", "0", "10.0", "900"));
        lenient().when(basicsvcRepository.findById("bath")).thenReturn(Optional.of(bath));

        ExtrasvcEntity trim = new ExtrasvcEntity();
        trim.prices = List.of(extraPrice("size-s", null, "500"), extraPrice("size-l", null, "800"));
        lenient().when(extrasvcRepository.findById("trim")).thenReturn(Optional.of(trim));

        ExtrasvcEntity spa = new ExtrasvcEntity();
        spa.prices = List.of(extraPrice(null, null, "250"));
        lenient().when(extrasvcRepository.findById("spa")).thenReturn(Optional.of(spa));
    }

    private BasicsvcPriceEntity basicPrice(String coat, String min, String max, String price) {
        BasicsvcPriceEntity p = new BasicsvcPriceEntity();
        p.coattypeUid = coat;
        p.weightMin = new BigDecimal(min);
        p.weightMax = new BigDecimal(max);
        p.price = new BigDecimal(price);
        return p;
    }

    private ExtrasvcPriceEntity extraPrice(String size, String coat, String price) {
        ExtrasvcPriceEntity p = new ExtrasvcPriceEntity();
        p.sizeUid = size;
        p.coattypeUid = coat;
        p.price = new BigDecimal(price);
        return p;
    }

    private HomevisitEntity rate(String min, String max, String fee, ActiveStatus status) {
        HomevisitEntity h = new HomevisitEntity();
        h.pk = "hv-" + min;
        h.kmMin = new BigDecimal(min);
        h.kmMax = new BigDecimal(max);
        h.fee = new BigDecimal(fee);
        h.status = status;
        return h;
    }

    @Test
    void basic_matchesCoatAndWeightInclusive() {
        assertEquals(new BigDecimal("500"), svc.basic(pet, "bath"));

        pet.kilogram = new BigDecimal("5.1");
        assertEquals(new BigDecimal("700"), svc.basic(pet, "bath"));
    }

    @Test
    void basic_missingWeightOrOutOfRange_null() {
        pet.kilogram = new BigDecimal("12.0");
        assertNull(svc.basic(pet, "bath"));

        pet.kilogram = null;
        assertNull(svc.basic(pet, "bath"));

        pet.kilogram = new BigDecimal("5.0");
        pet.coattypeUid = null;
        assertNull(svc.basic(pet, "bath"));
    }

    @Test
    void extra_matchesSize_blankDimensionMeansAny() {
        assertEquals(new BigDecimal("500"), svc.extra(pet, "trim"));
        assertEquals(new BigDecimal("250"), svc.extra(pet, "spa"));
    }

    @Test
    void extra_petWithoutSize_null() {
        pet.sizeUid = null;
        assertNull(svc.extra(pet, "trim"));
    }

    @Test
    void homevisit_activeRateCoveringKm() {
        when(homevisitRepository.findAll())
                .thenReturn(
                        List.of(
                                rate("0", "1.0", "40", ActiveStatus.INACTIVE),
                                rate("0", "1.0", "45", ActiveStatus.ACTIVE),
                                rate("1.1", "2.0", "80", ActiveStatus.ACTIVE)));

        assertEquals(new BigDecimal("45"), svc.homevisit(new BigDecimal("1.0")).fee);
        assertEquals(new BigDecimal("80"), svc.homevisit(new BigDecimal("1.1")).fee);
        assertNull(svc.homevisit(new BigDecimal("10.5")));
        assertNull(svc.homevisit(null));
    }

    @Test
    void varietyFee_fromPetVariety() {
        assertNull(svc.varietyFee(pet));

        pet.variety = new VarietyDependEntity();
        pet.variety.fee = new BigDecimal("200");
        assertEquals(new BigDecimal("200"), svc.varietyFee(pet));
    }

    @Test
    void suggest_dispatchesByItemType() {
        assertEquals(new BigDecimal("500"), svc.suggest("pet-1", "BASIC", "bath").price());
        assertEquals(new BigDecimal("250"), svc.suggest("pet-1", "EXTRA", "spa").price());
        assertThrows(ResponseStatusException.class, () -> svc.suggest("pet-1", "ADHOC", "x"));
    }

    @Test
    void suggest_basicOrNotFound_unitIsNull() {
        SuggestPrice basic = svc.suggest("pet-1", "BASIC", "bath");
        assertNull(basic.unit());
        assertNull(basic.unitQty());

        SuggestPrice fixed = svc.suggest("pet-1", "EXTRA", "spa");
        assertNull(fixed.unit());
        assertNull(fixed.unitQty());

        pet.sizeUid = null;
        SuggestPrice notFound = svc.suggest("pet-1", "EXTRA", "trim");
        assertNull(notFound.price());
        assertNull(notFound.unit());
        assertNull(notFound.unitQty());
    }

    @Test
    void suggest_extraWithUnit_returnsMatchedTierUnit() {
        ExtrasvcPriceEntity tier = extraPrice("size-s", null, "100");
        tier.unit = "MINUTE";
        tier.unitQty = new BigDecimal("10");
        ExtrasvcEntity groom = new ExtrasvcEntity();
        groom.prices = List.of(extraPrice("size-l", null, "150"), tier);
        when(extrasvcRepository.findById("groom")).thenReturn(Optional.of(groom));

        SuggestPrice result = svc.suggest("pet-1", "EXTRA", "groom");

        assertEquals(new BigDecimal("100"), result.price());
        assertEquals("MINUTE", result.unit());
        assertEquals(new BigDecimal("10"), result.unitQty());
    }
}
