package kr.pagero.calltag;


public final class MessageAutomationManager {
    /** 구버전 발송내역의 트리거 식별자. */
    public static final String TRIGGER_CONNECTED = "CALL_CONNECTED_END";
    public static final String TRIGGER_INCOMING = "CALL_INCOMING_END";
    public static final String TRIGGER_OUTGOING = "CALL_OUTGOING_END";
    public static final String TRIGGER_MISSED = "MISSED_OR_REJECTED_CALL";
    public static final String TRIGGER_DELAYED = "DELAY_AFTER_CALL";
    public static final String TRIGGER_MANUAL = "MANUAL_SEND";
    public static final String TRIGGER_CAMPAIGN = "CAMPAIGN_SEND";


    private MessageAutomationManager() {}
}
