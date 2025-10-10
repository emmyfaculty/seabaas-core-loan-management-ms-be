package co.peerless.seabaas.enums;

public enum BatchPostStatus {
    NOT_PROCESSED,   //default entry
    BATCH_FAILED_OR_SUCCESS,
    BATCH_SUCCESS,
    SUCCESS, //Success batch process
    BATCH_FAILED,  // failed batch
    BATCH_SINGLE_FAILED,
    SINGLE_FAILED,//failed single.
    FAILED,
    UNKNOWN,
    NULL_RESPONSE,
    NOT_POSTED,
    NOT_POSTED_AND_NOT_SURE,
    TEST
}
