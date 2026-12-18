package ir.pgu.sync.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SyncStatusDto {
    private SyncState lmsStatus;
    private String lmsMessage;
    private LocalDateTime lastLmsSync;

    private SyncState erpStatus;
    private String erpMessage;
    private LocalDateTime lastErpSync;

    public enum SyncState {
        IDLE,
        IN_PROGRESS,
        SUCCESS,
        FAILED
    }
}