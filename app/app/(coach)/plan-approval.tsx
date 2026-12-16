import { useCallback, useEffect, useRef, useState } from 'react';
import { ActivityIndicator, Alert, StyleSheet, TextInput, View } from 'react-native';

import { ApiError, RETRY_LATER_MESSAGE } from '@/api/client';
import { approvePlan, getPendingPlans, rejectPlan } from '@/api/plans';
import { AppButton } from '@/components/AppButton';
import { AppText } from '@/components/AppText';
import { Screen } from '@/components/Screen';
import { colors } from '@/theme/colors';
import { fonts } from '@/theme/fonts';
import type { PendingPlan } from '@/types/plan';

// API 명세 6장: 반려 사유 1~300자
const REASON_MAX = 300;

/** 서버는 한국 시간으로 보낸다 ("2026-11-25T21:30:00+09:00"). 글자에서 그대로 읽어 휴대폰 시간대와 상관없게 한다. */
function formatSubmittedAt(submittedAt: string): string {
  const m = /^(\d{4})-(\d{2})-(\d{2})T(\d{2}):(\d{2})/.exec(submittedAt);
  return m ? `${m[1]}년 ${Number(m[2])}월 ${Number(m[3])}일 ${m[4]}:${m[5]}` : submittedAt;
}

/** 401이면 API 클라이언트가 이미 로그인 화면으로 보냈다. 그 밖에는 보여 줄 문구를 준다. */
function messageOf(e: unknown): string | null {
  if (e instanceof ApiError) {
    return e.status === 401 ? null : e.message;
  }
  return RETRY_LATER_MESSAGE;
}

/** 코치가 승인을 기다리는 계획을 승인하거나 사유를 적어 반려한다 (F8, F9). */
export default function PlanApprovalScreen() {
  const [plans, setPlans] = useState<PendingPlan[] | null>(null);
  const [busy, setBusy] = useState(false);
  // 화면이 다시 그려지기 전에 두 번 눌러도 한 번만 보낸다
  const busyRef = useRef(false);
  const [error, setError] = useState<string | null>(null);
  // 반려 사유 칸은 한 번에 한 카드에만 펼친다
  const [rejectingId, setRejectingId] = useState<number | null>(null);
  const [reason, setReason] = useState('');
  const [reasonError, setReasonError] = useState<string | null>(null);

  const load = useCallback(async () => {
    try {
      setPlans(await getPendingPlans());
    } catch (e) {
      setError(messageOf(e));
    }
  }, []);

  useEffect(() => {
    void load();
  }, [load]);

  const closeReject = () => {
    setRejectingId(null);
    setReason('');
    setReasonError(null);
  };

  const handle = async (planId: number, action: () => Promise<unknown>) => {
    if (busyRef.current) {
      return;
    }
    busyRef.current = true;
    setBusy(true);
    setError(null);
    setReasonError(null);
    try {
      await action();
      setPlans((list) => list?.filter((p) => p.planId !== planId) ?? null);
      if (rejectingId === planId) {
        closeReject();
      }
    } catch (e) {
      setError(messageOf(e));
      if (e instanceof ApiError) {
        setReasonError(e.fieldErrors.find((f) => f.field === 'reason')?.reason ?? null);
        // 이미 처리됐거나 없어진 계획이다. 지금 목록을 다시 읽는다
        if (e.code === 'PLAN_NOT_PENDING' || e.code === 'NOT_FOUND') {
          closeReject();
          await load();
        }
      }
    } finally {
      busyRef.current = false;
      setBusy(false);
    }
  };

  const openReject = (planId: number) => {
    closeReject();
    setRejectingId(planId);
  };

  const retry = () => {
    setError(null);
    void load();
  };

  return (
    <Screen header>
      <View style={styles.body}>
        <AppText variant="title" accessibilityRole="header">
          계획 승인
        </AppText>
        {error !== null && (
          <AppText accessibilityLiveRegion="polite" style={styles.error}>
            {error}
          </AppText>
        )}
        {plans === null ? (
          error === null ? (
            <ActivityIndicator color={colors.navy} size="large" accessibilityLabel="불러오는 중" />
          ) : (
            <AppButton label="다시 시도" onPress={retry} />
          )
        ) : plans.length === 0 ? (
          <AppText>승인을 기다리는 계획이 없어요.</AppText>
        ) : (
          plans.map((plan) => (
            <View key={plan.planId} style={styles.card}>
              <AppText style={styles.name}>{plan.realName}</AppText>
              {plan.resubmitted && <AppText style={styles.badge}>고쳐서 다시 제출한 계획</AppText>}
              <AppText>{formatSubmittedAt(plan.submittedAt)} 제출</AppText>
              <AppText style={styles.label}>목표</AppText>
              <AppText>{plan.goal}</AppText>
              <AppText style={styles.label}>매일 할 일</AppText>
              {plan.tasks.map((task) => (
                <AppText key={task.id}>
                  {task.position}. {task.title}
                </AppText>
              ))}
              <AppText style={styles.label}>기간 {plan.durationWeeks}주</AppText>

              {rejectingId === plan.planId ? (
                <View style={styles.field}>
                  <AppText style={styles.label}>반려 사유</AppText>
                  <TextInput
                    value={reason}
                    onChangeText={setReason}
                    maxLength={REASON_MAX}
                    multiline
                    accessibilityLabel="반려 사유"
                    editable={!busy}
                    style={styles.input}
                  />
                  <AppText style={styles.hint}>
                    {reason.length}/{REASON_MAX}자
                  </AppText>
                  {reasonError !== null && (
                    <AppText accessibilityLiveRegion="polite" style={styles.error}>
                      {reasonError}
                    </AppText>
                  )}
                  <View style={styles.buttons}>
                    <View style={styles.button}>
                      <AppButton label="취소" disabled={busy} onPress={closeReject} />
                    </View>
                    <View style={styles.button}>
                      <AppButton
                        label="반려 보내기"
                        disabled={busy || reason.trim() === ''}
                        onPress={() =>
                          Alert.alert('계획을 반려할까요?', '적은 사유가 피코칭자에게 전해져요.', [
                            { text: '취소', style: 'cancel' },
                            {
                              text: '반려',
                              style: 'destructive',
                              onPress: () => void handle(plan.planId, () => rejectPlan(plan.planId, reason.trim())),
                            },
                          ])
                        }
                      />
                    </View>
                  </View>
                </View>
              ) : (
                <View style={styles.buttons}>
                  <View style={styles.button}>
                    <AppButton
                      label="승인"
                      disabled={busy}
                      onPress={() =>
                        Alert.alert('계획을 승인할까요?', '내일부터 기간이 시작돼요.', [
                          { text: '취소', style: 'cancel' },
                          { text: '승인', onPress: () => void handle(plan.planId, () => approvePlan(plan.planId)) },
                        ])
                      }
                    />
                  </View>
                  <View style={styles.button}>
                    <AppButton label="반려" disabled={busy} onPress={() => openReject(plan.planId)} />
                  </View>
                </View>
              )}
            </View>
          ))
        )}
      </View>
    </Screen>
  );
}

const styles = StyleSheet.create({
  body: { gap: 16 },
  error: { color: colors.orange },
  card: { borderWidth: 1, borderColor: colors.navy, borderRadius: 12, padding: 16, gap: 8 },
  name: { fontWeight: '700', fontSize: 18 },
  badge: { color: colors.orange, fontWeight: '700' },
  label: { fontWeight: '700' },
  field: { gap: 8 },
  hint: { fontSize: 14, alignSelf: 'flex-end' },
  input: {
    borderWidth: 1,
    borderColor: colors.navy,
    borderRadius: 12,
    paddingHorizontal: 14,
    paddingVertical: 12,
    minHeight: 96,
    fontSize: 16,
    fontFamily: fonts.regular,
    color: colors.navy,
    textAlignVertical: 'top',
  },
  buttons: { flexDirection: 'row', gap: 12 },
  button: { flex: 1 },
});
