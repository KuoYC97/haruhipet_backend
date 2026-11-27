package io.github.kuoyc97.haruhipet.member;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import io.github.kuoyc97.haruhipet.core.ActiveStatus;
import io.github.kuoyc97.haruhipet.idnum.IdNumSvc;
import io.github.kuoyc97.haruhipet.member.quote.MemberEmrEntity;
import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

/** 會員存檔：新增自動編號；編輯沿用原編號、查無資料回 404、緊急聯絡人有變動時強制主表版號遞增。 */
class MemberSvcTest {

    private final MemberRepository repository = mock(MemberRepository.class);
    private final IdNumSvc idNumSvc = mock(IdNumSvc.class);
    private final EntityManager entityManager = mock(EntityManager.class);
    private final MemberSvc svc = new MemberSvc(repository, idNumSvc, entityManager);

    @BeforeEach
    void echoSaved() {
        when(repository.saveAndFlush(any(MemberEntity.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));
    }

    private static MemberEmrEntity emr(String pk, String name, String mobile) {
        MemberEmrEntity e = new MemberEmrEntity();
        e.pk = pk;
        e.name = name;
        e.mobilePhone = mobile;
        return e;
    }

    private static MemberEntity member(String pk, String memberId, MemberEmrEntity... emrs) {
        MemberEntity m = new MemberEntity();
        m.pk = pk;
        m.memberId = memberId;
        m.name = "陳怡君";
        m.mobilePhone = "0912345678";
        m.status = ActiveStatus.ACTIVE;
        m.emrs = new ArrayList<>(List.of(emrs));
        return m;
    }

    private void stored(MemberEntity m) {
        when(repository.findById(m.pk)).thenReturn(Optional.of(m));
    }

    @Test
    void get_existingPk_returnsEntity() {
        MemberEntity e = new MemberEntity();
        when(repository.findById("m1")).thenReturn(Optional.of(e));
        assertSame(e, svc.get("m1"));
    }

    @Test
    void get_unknownPk_notFound() {
        when(repository.findById("nope")).thenReturn(Optional.empty());
        ResponseStatusException ex =
                assertThrows(ResponseStatusException.class, () -> svc.get("nope"));
        assertEquals(HttpStatus.NOT_FOUND, ex.getStatusCode());
    }

    @Test
    void save_新增時自動編號() {
        when(idNumSvc.getNumAndUpdate("M")).thenReturn(14);

        MemberEntity saved = svc.save(member(null, null));

        assertEquals("M00014", saved.memberId);
        verify(entityManager, never()).lock(any(), any());
    }

    @Test
    void save_編輯時沿用原本的會員編號_不接受前端改寫() {
        stored(member("m1", "M00010"));

        MemberEntity saved = svc.save(member("m1", "X99999"));

        assertEquals("M00010", saved.memberId);
        verify(idNumSvc, never()).getNumAndUpdate(any());
    }

    @Test
    void save_編輯不存在的會員回404() {
        when(repository.findById("ghost")).thenReturn(Optional.empty());

        ResponseStatusException ex =
                assertThrows(ResponseStatusException.class, () -> svc.save(member("ghost", "M1")));

        assertEquals(HttpStatus.NOT_FOUND, ex.getStatusCode());
        verify(repository, never()).saveAndFlush(any());
    }

    @Test
    void save_緊急聯絡人沒變動時不強制遞增版號() {
        stored(member("m1", "M00010", emr("e1", "陳大明", "0911222333")));

        svc.save(member("m1", "M00010", emr("e1", "陳大明", "0911222333")));

        verify(entityManager, never()).lock(any(), any());
    }

    @Test
    void save_新增緊急聯絡人時強制遞增版號() {
        stored(member("m1", "M00010"));

        MemberEntity saved = svc.save(member("m1", "M00010", emr(null, "陳大明", "0911222333")));

        verify(entityManager).lock(saved, LockModeType.OPTIMISTIC_FORCE_INCREMENT);
    }

    @Test
    void save_修改緊急聯絡人時強制遞增版號() {
        stored(member("m1", "M00010", emr("e1", "陳大明", "0911222333")));

        MemberEntity saved = svc.save(member("m1", "M00010", emr("e1", "陳大明", "0900000000")));

        verify(entityManager).lock(saved, LockModeType.OPTIMISTIC_FORCE_INCREMENT);
    }

    @Test
    void save_移除緊急聯絡人時強制遞增版號() {
        stored(member("m1", "M00010", emr("e1", "陳大明", "0911222333")));

        MemberEntity saved = svc.save(member("m1", "M00010"));

        verify(entityManager).lock(saved, LockModeType.OPTIMISTIC_FORCE_INCREMENT);
    }
}
