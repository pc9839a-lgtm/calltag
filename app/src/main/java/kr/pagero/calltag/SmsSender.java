package kr.pagero.calltag;

import android.content.Context;
import android.telephony.SmsManager;


public final class SmsSender {
    private SmsSender() {}

    public static long queueAndSend(Context context, long customerId, long callLogId,
                                    String phone, String body, String triggerType,
                                    int subscriptionId) {
        return queueAndSend(context, customerId, callLogId, 0L, "", "",
                phone, body, triggerType, subscriptionId, false);
    }

    public static long queueAndSend(Context context, long customerId, long callLogId,
                                    long scheduleId, String campaignId, String templateId,
                                    String phone, String body, String triggerType,
                                    int subscriptionId, boolean forceSend) {
        MessageLogStore store = new MessageLogStore(context);
        try {
            long id = store.createJobAdvanced(customerId, callLogId, scheduleId,
                    campaignId, templateId, phone, body, triggerType,
                    MessageLogStore.STATUS_READY, System.currentTimeMillis(),
                    subscriptionId, forceSend);
            if (store.isSendable(id)) sendExisting(context, id);
            return id;
        } finally {
            store.close();
        }
    }

    public static void sendExisting(Context context, long messageId) {
        MessageLogStore store = new MessageLogStore(context);
        try {
            MessageRecord record = store.find(messageId);
            if (record == null || !MessageLogStore.STATUS_READY.equals(record.status)) return;
            if (!MessageAutomationStore.allowsQueuedMessage(context, record)) {
                failWithoutTransport(context, store, messageId,
                        MessageLogStore.STATUS_SKIPPED,
                        MessageAutomationStore.isCallTriggeredMessage(record)
                                ? "통화 기반 자동문자는 종료되었습니다."
                                : "문의 문자 알림 설정이 꺼져 있습니다.");
                return;
            }


            MessageExclusionStore.Decision exclusion = MessageExclusionStore.evaluate(
                    context, record.customerId, record.phone, record.triggerType);
            if (exclusion.blocked) {
                failWithoutTransport(context, store, messageId,
                        MessageLogStore.STATUS_SKIPPED, exclusion.reason);
                return;
            }

            if (!FeatureEntitlementStore.hasMessageAccess(context)) {
                failWithoutTransport(context, store, messageId,
                        MessageLogStore.STATUS_FAILED, "문자자동화 구독 권한이 없습니다.");
                return;
            }
            MmsComposer.postComposeNotification(context, messageId);
            CampaignRuntimeManager.onSendResult(context, messageId, false, Integer.MIN_VALUE);
        } catch (RuntimeException error) {
            String message = error.getMessage();
            store.markFailed(messageId,
                    message == null || message.trim().isEmpty()
                            ? "문자 발송 요청에 실패했습니다." : message);
            CampaignRuntimeManager.onSendResult(context, messageId, false,
                    SmsManager.RESULT_ERROR_GENERIC_FAILURE);
        } finally {
            store.close();
        }
    }

    private static void failWithoutTransport(Context context, MessageLogStore store,
                                             long messageId, String status, String reason) {
        if (MessageLogStore.STATUS_SKIPPED.equals(status)) {
            store.markSkipped(messageId, reason);
        } else {
            store.markFailed(messageId, reason);
        }
        CampaignRuntimeManager.onSendResult(context, messageId, false, Integer.MIN_VALUE);
    }
}
