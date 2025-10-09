package co.peerless.seabaas.enums;

public enum PostProcess {
    BATCH_POSTING,
    BATCH_STATUS_CHECK,
    SINGLE_STATUS_CHECK,
    BATCH_STATUS_SENT_FOR_POSTING,
    BATCH_SINGLE_FAILED,
    SINGLE_POSTING,
    RETRY_BATCH,
    WEB_HOOK
}
