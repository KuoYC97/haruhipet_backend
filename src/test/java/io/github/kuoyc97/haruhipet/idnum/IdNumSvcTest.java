package io.github.kuoyc97.haruhipet.idnum;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

/** 取號：鎖定該 type 的列、加 1 後存回並回傳；type 沒有種子資料時明確失敗。 */
@ExtendWith(MockitoExtension.class)
class IdNumSvcTest {

    @Mock private IdNumRepository repository;

    @InjectMocks private IdNumSvc svc;

    private IdNumEntity row(String type, int curnum) {
        IdNumEntity entity = new IdNumEntity();
        entity.type = type;
        entity.curnum = curnum;
        return entity;
    }

    @Test
    void 先加一再回傳並存回() {
        IdNumEntity entity = row("P", 7);
        when(repository.getNumEntity("P")).thenReturn(entity);

        assertEquals(8, svc.getNumAndUpdate("P"));
        assertEquals(8, entity.curnum);
        verify(repository).saveAndFlush(entity);
    }

    @Test
    void 連續取號依序遞增() {
        IdNumEntity entity = row("S", 0);
        when(repository.getNumEntity("S")).thenReturn(entity);

        assertEquals(1, svc.getNumAndUpdate("S"));
        assertEquals(2, svc.getNumAndUpdate("S"));
        assertEquals(3, svc.getNumAndUpdate("S"));
    }

    @Test
    void 編號類別沒有種子資料時明確失敗() {
        when(repository.getNumEntity("X")).thenReturn(null);

        IllegalStateException ex =
                assertThrows(IllegalStateException.class, () -> svc.getNumAndUpdate("X"));

        assertEquals("idnum 缺少編號類別 X 的種子資料", ex.getMessage());
        verify(repository, never()).saveAndFlush(any());
    }
}
