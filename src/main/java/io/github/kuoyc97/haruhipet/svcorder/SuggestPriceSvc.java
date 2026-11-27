package io.github.kuoyc97.haruhipet.svcorder;

import io.github.kuoyc97.haruhipet.basicsvc.BasicsvcRepository;
import io.github.kuoyc97.haruhipet.core.ActiveStatus;
import io.github.kuoyc97.haruhipet.extrasvc.ExtrasvcRepository;
import io.github.kuoyc97.haruhipet.extrasvc.quote.ExtrasvcPriceEntity;
import io.github.kuoyc97.haruhipet.homevisit.HomevisitEntity;
import io.github.kuoyc97.haruhipet.homevisit.HomevisitRepository;
import io.github.kuoyc97.haruhipet.pet.PetEntity;
import io.github.kuoyc97.haruhipet.pet.PetRepository;
import java.math.BigDecimal;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

/**
 * 建議價計算，供 /svcorder/suggestprice 與從預約開單共用；前端不自行查價。 規則見前端 repo basicsvc.md C-7、extrasvc.md
 * C-8、homevisit.md C-3：查無一律回 null，不阻擋開單。
 */
@Service
public class SuggestPriceSvc {

    private final PetRepository petRepository;
    private final BasicsvcRepository basicsvcRepository;
    private final ExtrasvcRepository extrasvcRepository;
    private final HomevisitRepository homevisitRepository;

    public SuggestPriceSvc(
            PetRepository petRepository,
            BasicsvcRepository basicsvcRepository,
            ExtrasvcRepository extrasvcRepository,
            HomevisitRepository homevisitRepository) {
        this.petRepository = petRepository;
        this.basicsvcRepository = basicsvcRepository;
        this.extrasvcRepository = extrasvcRepository;
        this.homevisitRepository = homevisitRepository;
    }

    public SuggestPrice suggest(String petUid, String itemType, String svcUid) {
        if (petUid == null || itemType == null || svcUid == null) {
            throw bad("請先選擇毛孩與服務項目");
        }
        PetEntity pet = petRepository.findById(petUid).orElseThrow(() -> bad("找不到所選毛孩"));
        return switch (itemType) {
            case "BASIC" -> new SuggestPrice(basic(pet, svcUid), null, null);
            case "EXTRA" -> {
                ExtrasvcPriceEntity tier = extraPrice(pet, svcUid);
                yield tier == null
                        ? new SuggestPrice(null, null, null)
                        : new SuggestPrice(tier.price, tier.unit, tier.unitQty);
            }
            default -> throw bad("服務類型不正確");
        };
    }

    /** 毛質相同、體重落在 weightMin～weightMax（含端點）的定價列；毛孩毛質或體重為空時查無。 */
    public BigDecimal basic(PetEntity pet, String basicsvcUid) {
        if (pet.coattypeUid == null || pet.kilogram == null) {
            return null;
        }
        BigDecimal kg = pet.kilogram;
        return basicsvcRepository
                .findById(basicsvcUid)
                .flatMap(
                        svc ->
                                svc.prices.stream()
                                        .filter(
                                                p ->
                                                        p.coattypeUid.equals(pet.coattypeUid)
                                                                && p.weightMin.compareTo(kg) <= 0
                                                                && p.weightMax.compareTo(kg) >= 0)
                                        .findFirst())
                .map(p -> p.price)
                .orElse(null);
    }

    /** 列上的體型、毛質為空視為不限；有值時須等於毛孩的值（毛孩為空即不符）。 */
    public BigDecimal extra(PetEntity pet, String extrasvcUid) {
        ExtrasvcPriceEntity tier = extraPrice(pet, extrasvcUid);
        return tier == null ? null : tier.price;
    }

    /** extra 命中的整列價目（含計價單位）；查無時為 null。 */
    public ExtrasvcPriceEntity extraPrice(PetEntity pet, String extrasvcUid) {
        return extrasvcRepository
                .findById(extrasvcUid)
                .flatMap(
                        svc ->
                                svc.prices.stream()
                                        .filter(
                                                p ->
                                                        (p.sizeUid == null
                                                                        || p.sizeUid.equals(
                                                                                pet.sizeUid))
                                                                && (p.coattypeUid == null
                                                                        || p.coattypeUid.equals(
                                                                                pet.coattypeUid)))
                                        .findFirst())
                .orElse(null);
    }

    /** 啟用列中 kmMin～kmMax（含端點）涵蓋 km 者；km 為空或超出範圍時查無。 */
    public HomevisitEntity homevisit(BigDecimal km) {
        if (km == null) {
            return null;
        }
        return homevisitRepository.findAll().stream()
                .filter(
                        h ->
                                h.status == ActiveStatus.ACTIVE
                                        && h.kmMin.compareTo(km) <= 0
                                        && h.kmMax.compareTo(km) >= 0)
                .findFirst()
                .orElse(null);
    }

    /** 毛孩品種的加費；未設品種或品種不加費時為 null。 */
    public BigDecimal varietyFee(PetEntity pet) {
        return pet.variety == null ? null : pet.variety.fee;
    }

    private ResponseStatusException bad(String message) {
        return new ResponseStatusException(HttpStatus.BAD_REQUEST, message);
    }
}
