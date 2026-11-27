package io.github.kuoyc97.haruhipet.code;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import io.github.kuoyc97.haruhipet.code.quote.ItemEntity;
import io.github.kuoyc97.haruhipet.core.ActiveStatus;
import io.github.kuoyc97.haruhipet.core.StatusRequest;
import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

/**
 * 驗證 CodeSvc.save() 的「明細有真的變才強制主表版號遞增」邏輯： code_item 沒有自己的 @Version，只有偵測到明細真的跟資料庫現況不同，才呼叫
 * entityManager.lock(..., OPTIMISTIC_FORCE_INCREMENT) 強制 code.ver +1。
 */
@ExtendWith(MockitoExtension.class)
class CodeSvcTest {

    @Mock private CodeRepository repository;

    @Mock private EntityManager entityManager;

    @InjectMocks private CodeSvc codeSvc;

    private ItemEntity item(
            String pk, String codeItemId, String name, Integer seq, ActiveStatus status) {
        ItemEntity item = new ItemEntity();
        item.pk = pk;
        item.codeItemId = codeItemId;
        item.name = name;
        item.seq = seq;
        item.status = status;
        return item;
    }

    @Test
    void save_newEntity_skipsForceVersionIncrement() {
        CodeEntity entity = new CodeEntity();
        entity.codeId = "B002";
        entity.items = List.of();
        when(repository.findByCodeId("B002")).thenReturn(Optional.empty());
        when(repository.saveAndFlush(entity)).thenReturn(entity);

        codeSvc.save(entity);

        verify(entityManager, never()).lock(any(), any());
        verify(entityManager, never()).flush();
    }

    @Test
    void save_itemsUnchanged_skipsForceVersionIncrement() {
        CodeEntity existing = new CodeEntity();
        existing.pk = "code-pk";
        existing.items = List.of(item("item-pk", "M", "狗", 1, ActiveStatus.ACTIVE));

        CodeEntity entity = new CodeEntity();
        entity.pk = "code-pk";
        entity.codeId = "B002";
        entity.items = List.of(item("item-pk", "M", "狗", 1, ActiveStatus.ACTIVE));

        when(repository.findByCodeId("B002")).thenReturn(Optional.empty());
        when(repository.findById("code-pk")).thenReturn(Optional.of(existing));
        when(repository.saveAndFlush(entity)).thenReturn(entity);

        codeSvc.save(entity);

        verify(entityManager, never()).lock(any(), any());
        verify(entityManager, never()).flush();
    }

    @Test
    void save_itemAdded_forcesVersionIncrement() {
        CodeEntity existing = new CodeEntity();
        existing.pk = "code-pk";
        existing.items = List.of(item("item-pk", "M", "狗", 1, ActiveStatus.ACTIVE));

        CodeEntity entity = new CodeEntity();
        entity.pk = "code-pk";
        entity.codeId = "B002";
        entity.items =
                List.of(
                        item("item-pk", "M", "狗", 1, ActiveStatus.ACTIVE),
                        item(null, "C", "貓", 2, ActiveStatus.ACTIVE));

        when(repository.findByCodeId("B002")).thenReturn(Optional.empty());
        when(repository.findById("code-pk")).thenReturn(Optional.of(existing));
        when(repository.saveAndFlush(entity)).thenReturn(entity);

        codeSvc.save(entity);

        verify(entityManager).lock(entity, LockModeType.OPTIMISTIC_FORCE_INCREMENT);
        verify(entityManager).flush();
    }

    @Test
    void save_itemRemoved_forcesVersionIncrement() {
        CodeEntity existing = new CodeEntity();
        existing.pk = "code-pk";
        existing.items =
                List.of(
                        item("item-pk-1", "M", "狗", 1, ActiveStatus.ACTIVE),
                        item("item-pk-2", "C", "貓", 2, ActiveStatus.ACTIVE));

        CodeEntity entity = new CodeEntity();
        entity.pk = "code-pk";
        entity.codeId = "B002";
        entity.items = List.of(item("item-pk-1", "M", "狗", 1, ActiveStatus.ACTIVE));

        when(repository.findByCodeId("B002")).thenReturn(Optional.empty());
        when(repository.findById("code-pk")).thenReturn(Optional.of(existing));
        when(repository.saveAndFlush(entity)).thenReturn(entity);

        codeSvc.save(entity);

        verify(entityManager).lock(entity, LockModeType.OPTIMISTIC_FORCE_INCREMENT);
        verify(entityManager).flush();
    }

    @Test
    void save_itemFieldChanged_forcesVersionIncrement() {
        CodeEntity existing = new CodeEntity();
        existing.pk = "code-pk";
        existing.items = List.of(item("item-pk", "M", "狗", 1, ActiveStatus.ACTIVE));

        CodeEntity entity = new CodeEntity();
        entity.pk = "code-pk";
        entity.codeId = "B002";
        entity.items = List.of(item("item-pk", "M", "狗", 1, ActiveStatus.INACTIVE));

        when(repository.findByCodeId("B002")).thenReturn(Optional.empty());
        when(repository.findById("code-pk")).thenReturn(Optional.of(existing));
        when(repository.saveAndFlush(entity)).thenReturn(entity);

        codeSvc.save(entity);

        verify(entityManager).lock(entity, LockModeType.OPTIMISTIC_FORCE_INCREMENT);
        verify(entityManager).flush();
    }

    @Test
    void changeStatus_unknownPk_notFound() {
        ResponseStatusException ex =
                assertThrows(
                        ResponseStatusException.class,
                        () ->
                                codeSvc.changeStatus(
                                        new StatusRequest<ActiveStatus>(
                                                "nope", ActiveStatus.INACTIVE, 1)));
        assertEquals(HttpStatus.NOT_FOUND, ex.getStatusCode());
        assertEquals("找不到此筆資料", ex.getReason());
    }

    private CodeEntity code(String pk, String codeId, ActiveStatus status, ItemEntity... items) {
        CodeEntity entity = new CodeEntity();
        entity.pk = pk;
        entity.codeId = codeId;
        entity.name = codeId;
        entity.status = status;
        entity.items = new java.util.ArrayList<>(List.of(items));
        return entity;
    }

    private void assertBadRequest(CodeEntity entity, String reason) {
        ResponseStatusException ex =
                assertThrows(ResponseStatusException.class, () -> codeSvc.save(entity));
        assertEquals(HttpStatus.BAD_REQUEST, ex.getStatusCode());
        assertEquals(reason, ex.getReason());
        verify(repository, never()).saveAndFlush(any());
    }

    @Test
    void save_類別代碼與其他類別重複() {
        when(repository.findByCodeId("D001"))
                .thenReturn(Optional.of(code("other", "D001", ActiveStatus.ACTIVE)));
        assertBadRequest(code(null, "D001", ActiveStatus.ACTIVE), "類別代碼重複");
    }

    @Test
    void save_同一類別內明細代碼重複() {
        when(repository.findByCodeId("D001")).thenReturn(Optional.empty());
        assertBadRequest(
                code(
                        null,
                        "D001",
                        ActiveStatus.ACTIVE,
                        item(null, "A", "甲", 0, ActiveStatus.ACTIVE),
                        item(null, "A", "乙", 0, ActiveStatus.ACTIVE)),
                "同一類別內代碼重複");
    }

    @Test
    void save_編輯不存在的類別回404_不是409() {
        when(repository.findByCodeId("D001")).thenReturn(Optional.empty());
        when(repository.findById("ghost")).thenReturn(Optional.empty());

        ResponseStatusException ex =
                assertThrows(
                        ResponseStatusException.class,
                        () -> codeSvc.save(code("ghost", "D001", ActiveStatus.ACTIVE)));

        assertEquals(HttpStatus.NOT_FOUND, ex.getStatusCode());
        verify(repository, never()).saveAndFlush(any());
    }
}
