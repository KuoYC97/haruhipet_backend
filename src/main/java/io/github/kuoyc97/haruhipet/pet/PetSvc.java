package io.github.kuoyc97.haruhipet.pet;

import io.github.kuoyc97.haruhipet.core.ActiveStatus;
import io.github.kuoyc97.haruhipet.core.BaseEntity;
import io.github.kuoyc97.haruhipet.core.StatusRequest;
import io.github.kuoyc97.haruhipet.idnum.IdNumSvc;
import io.github.kuoyc97.haruhipet.member.MemberEntity;
import io.github.kuoyc97.haruhipet.member.MemberRepository;
import io.github.kuoyc97.haruhipet.member.MemberSvc;
import io.github.kuoyc97.haruhipet.species.SpeciesRepository;
import io.github.kuoyc97.haruhipet.species.SpeciesSvc;
import jakarta.persistence.EntityManager;
import org.springframework.http.HttpStatus;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

/** 毛孩存檔規則見前端 repo docs/specs/pet/pet.dbml 的 Table Note：違反一律 400，訊息給使用者看。 */
@Service
public class PetSvc {

    private final PetRepository repository;
    private final IdNumSvc idNumSvc;
    private final SpeciesSvc speciesSvc;
    private final SpeciesRepository speciesRepository;
    private final MemberRepository memberRepository;
    private final MemberSvc memberSvc;
    private final EntityManager entityManager;

    public PetSvc(
            PetRepository repository,
            IdNumSvc idNumSvc,
            SpeciesSvc speciesSvc,
            SpeciesRepository speciesRepository,
            MemberRepository memberRepository,
            MemberSvc memberSvc,
            EntityManager entityManager) {
        this.repository = repository;
        this.idNumSvc = idNumSvc;
        this.speciesSvc = speciesSvc;
        this.speciesRepository = speciesRepository;
        this.memberRepository = memberRepository;
        this.memberSvc = memberSvc;
        this.entityManager = entityManager;
    }

    public PetEntity createEntity() {
        PetEntity entity = new PetEntity();
        entity.sex = "M";
        entity.isWafer = "N";
        entity.isAlone = "N";
        entity.isNeutered = "N";
        entity.status = ActiveStatus.ACTIVE;
        return entity;
    }

    /** 載入單筆；查無資料回 404。 */
    public PetEntity get(String pk) {
        return repository.findById(pk).orElseThrow(() -> notFound("找不到此筆毛孩資料"));
    }

    @Transactional
    public PetEntity save(PetEntity entity) {
        PetEntity existing =
                entity.pk == null
                        ? null
                        : repository.findById(entity.pk).orElseThrow(() -> notFound("找不到此筆毛孩資料"));

        if (entity.member != null) {
            entity.memberUid = entity.member.pk;
        }
        if (entity.microchipNo != null && entity.microchipNo.isBlank()) {
            entity.microchipNo = null;
        }

        validate(entity, existing);
        speciesSvc.requireSameSpecies(
                entity.speciesUid, entity.sizeUid, entity.varietyUid, entity.coattypeUid);

        if (existing == null) {
            entity.petId = "P" + String.format("%05d", idNumSvc.getNumAndUpdate("P"));
        } else {
            entity.petId = existing.petId;
        }

        BaseEntity.keepStoredTimestamps(entity, existing);
        return repository.saveAndFlush(entity);
    }

    /** 快速建檔（pet.md E 區）：同一交易內建立會員與毛孩；手機已有會員時不建會員， 毛孩建在該會員名下並忽略所填姓名，回傳的 existingMember 為 true。 */
    @Transactional
    public PetEntity quickCreate(PetQuickCreateRequest request) {
        MemberEntity member =
                memberRepository
                        .findFirstByMobilePhoneOrderByMemberIdAsc(request.mobilePhone())
                        .orElse(null);
        boolean existingMember = member != null;
        if (!existingMember) {
            if (request.memberName() == null || request.memberName().isBlank()) {
                throw bad("飼主姓名為必填");
            }
            member = memberSvc.createEntity();
            member.name = request.memberName();
            member.mobilePhone = request.mobilePhone();
            member = memberSvc.save(member);
        }

        PetEntity pet = createEntity();
        pet.name = request.petName();
        pet.speciesUid = request.speciesUid();
        if (request.sex() != null) {
            pet.sex = request.sex();
        }
        pet.memberUid = member.pk;

        PetEntity saved = save(pet);
        entityManager.refresh(saved);
        saved.existingMember = existingMember;
        return saved;
    }

    @Transactional
    public PetEntity changeStatus(StatusRequest<ActiveStatus> request) {
        PetEntity entity =
                repository.findById(request.pk()).orElseThrow(() -> notFound("找不到此筆毛孩資料"));
        if (!entity.getVer().equals(request.ver())) {
            throw new ObjectOptimisticLockingFailureException(PetEntity.class, request.pk());
        }
        entity.status = request.status();
        return repository.saveAndFlush(entity);
    }

    /** 單欄位格式（必填、長度、範圍、Y/N）由 PetEntity 的驗證註解負責，這裡只檢查業務規則。 */
    private void validate(PetEntity entity, PetEntity existing) {
        // memberUid 由 save() 從開窗選取的 member 帶入，請求當下可能為空，故不用驗證註解
        if (entity.memberUid == null || entity.memberUid.isBlank()) {
            throw bad("飼主為必填");
        }
        if (!memberRepository.existsById(entity.memberUid)) {
            throw bad("找不到所選飼主");
        }
        if (entity.speciesUid != null && !speciesRepository.existsById(entity.speciesUid)) {
            throw bad("找不到所選物種");
        }
        if (existing != null && !existing.speciesUid.equals(entity.speciesUid)) {
            throw bad("物種建立後不可修改");
        }
        if ("N".equals(entity.isWafer) && entity.microchipNo != null) {
            throw bad("未植入晶片不可填寫晶片號碼");
        }
        repository
                .findByMemberUidAndName(entity.memberUid, entity.name)
                .ifPresent(
                        other -> {
                            if (!other.pk.equals(entity.pk)) {
                                throw bad("此飼主名下已有同名毛孩「" + other.name + "」（" + other.petId + "）");
                            }
                        });
    }

    private ResponseStatusException bad(String message) {
        return new ResponseStatusException(HttpStatus.BAD_REQUEST, message);
    }

    /** 要操作的那筆資料（request 的 pk）不存在；request 中參照的資料不存在用 bad()。 */
    private ResponseStatusException notFound(String message) {
        return new ResponseStatusException(HttpStatus.NOT_FOUND, message);
    }
}
