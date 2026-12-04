package com.paicore.sms.smpp;

/**
 * Result of a single SMPP submission.
 * Exactly one of (smppMessageId) or (errorMessage) is expected to be non-null
 * depending on success
 */
public record SmppResult(
        boolean success,
        String smppMessageId,
        Integer commandStatus,
        String errorMessage
) {
    public static SmppResult success(String smppMessageId, int commandStatus) {
        return new SmppResult(true, smppMessageId, commandStatus, null);
    }

    public static SmppResult failure(Integer commandStatus, String errorMessage) {
        return new SmppResult(false, null, commandStatus, errorMessage);
    }
}
