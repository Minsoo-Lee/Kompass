import { router, useFocusEffect } from 'expo-router';
import { type ReactNode, useCallback, useRef, useState } from 'react';
import { ActivityIndicator, Alert, AppState, RefreshControl, StyleSheet, View } from 'react-native';

import { ApiError, RETRY_LATER_MESSAGE } from '@/api/client';
import { getCurrentPlan, stopPlan } from '@/api/plans';
import { getRecords } from '@/api/records';
import { AppButton } from '@/components/AppButton';
import { AppText } from '@/components/AppText';
import { Screen } from '@/components/Screen';
import { addDays, koreaToday } from '@/koreaDate';
import { colors } from '@/theme/colors';
import type { CurrentPlanResponse, Plan } from '@/types/plan';

/** 401이면 API 클라이언트가 이미 로그인 화면으로 보냈다. 그 밖에는 보여 줄 문구를 준다. */
function messageOf(e: unknown): string | null {
  if (e instanceof ApiError) {
    return e.status === 401 ? null : e.message;
  }
  return RETRY_LATER_MESSAGE;
}

/** "2026-11-26"을 "11월 26일"로. 글자에서 그대로 읽어 휴대폰 시간대와 상관없게 한다. */
function formatDate(date: string | null): string {
  const m = date === null ? null : /^\d{4}-(\d{2})-(\d{2})/.exec(date);
  return m ? `${Number(m[1])}월 ${Number(m[2])}일` : '';
}

/** 어제 기록 버튼을 보일 계획인지. 진행 중이면 둘째 날부터, 복기 대기면 종료일 다음날만 (F15). */
function showsYesterday(plan: Plan | null): plan is Plan {
  if (plan?.phase === 'IN_PROGRESS') {
    return plan.dayNumber !== null && plan.dayNumber > 1;
  }
  return plan?.phase === 'REVIEW_PENDING' && addDays(koreaToday(), -1) === plan.endDate;
}

/** 피코칭자 홈. 계획 단계(phase)에 맞는 카드 하나를 보여 준다 (API 명세 5장 홈 카드 표). */
export default function HomeScreen() {
  const [current, setCurrent] = useState<CurrentPlanResponse | null>(null);
  // 어제 기록이 있는지. 어제 버튼을 보이지 않을 때는 null
  const [yesterdayRecorded, setYesterdayRecorded] = useState<boolean | null>(null);
  const [busy, setBusy] = useState(false);
  // 화면이 다시 그려지기 전에 두 번 눌러도 한 번만 보낸다
  const busyRef = useRef(false);
  const [error, setError] = useState<string | null>(null);
  const [refreshing, setRefreshing] = useState(false);
  // 읽기가 겹치면 늦게 온 옛 응답이 새 응답을 덮지 않게, 가장 최근 요청의 결과만 반영한다
  const loadSeq = useRef(0);

  const load = useCallback(async () => {
    const seq = ++loadSeq.current;
    try {
      const next = await getCurrentPlan();
      let recorded: boolean | null = null;
      if (showsYesterday(next.plan)) {
        const yesterday = addDays(koreaToday(), -1);
        recorded = (await getRecords(next.plan.id)).some((r) => r.date === yesterday);
      }
      if (seq === loadSeq.current) {
        setCurrent(next);
        setYesterdayRecorded(recorded);
      }
    } catch (e) {
      if (seq === loadSeq.current) {
        setError(messageOf(e));
      }
    }
  }, []);

  // 계획 작성, 고치기 화면에서 돌아올 때도 새로 읽는다
  useFocusEffect(
    useCallback(() => {
      setError(null);
      void load();
      // 앱을 내려 둔 사이 코치가 승인하거나 반려했을 수 있어, 앱이 다시 앞으로 오면 새로 읽는다
      let prev = AppState.currentState;
      const sub = AppState.addEventListener('change', (next) => {
        if (next === 'active' && prev !== 'active') {
          setError(null);
          void load();
        }
        prev = next;
      });
      return () => sub.remove();
    }, [load]),
  );

  const stop = async (plan: Plan) => {
    if (busyRef.current) {
      return;
    }
    busyRef.current = true;
    setBusy(true);
    setError(null);
    try {
      await stopPlan(plan.id);
    } catch (e) {
      if (e instanceof ApiError && (e.code === 'PLAN_NOT_STOPPABLE' || e.code === 'NOT_FOUND')) {
        // 그 사이 단계가 바뀌었다. 안내하고 지금 상태를 다시 읽는다
        Alert.alert(e.message);
      } else {
        setError(messageOf(e));
      }
    } finally {
      await load();
      busyRef.current = false;
      setBusy(false);
    }
  };

  const confirmStop = (plan: Plan) => {
    Alert.alert('계획을 중단할까요?', '지금까지의 기록은 남고, 복기 없이 끝나요. 되돌릴 수 없어요.', [
      { text: '취소', style: 'cancel' },
      { text: '중단', style: 'destructive', onPress: () => void stop(plan) },
    ]);
  };

  const retry = () => {
    setError(null);
    void load();
  };

  // 당겨서 새로고침. load가 에러를 직접 잡으므로 끝나면 늘 표시를 멈춘다
  const refresh = async () => {
    setRefreshing(true);
    setError(null);
    await load();
    setRefreshing(false);
  };

  return (
    <Screen
      refreshControl={
        <RefreshControl
          refreshing={refreshing}
          onRefresh={() => void refresh()}
          colors={[colors.navy]}
          tintColor={colors.navy}
        />
      }
    >
      <View style={styles.body}>
        <AppText variant="title" accessibilityRole="header">
          홈
        </AppText>
        {error !== null && (
          <AppText accessibilityLiveRegion="polite" style={styles.error}>
            {error}
          </AppText>
        )}
        {current === null ? (
          error === null ? (
            // 당기는 중에는 위쪽 새로고침 표시만 보인다
            !refreshing && <ActivityIndicator color={colors.navy} size="large" accessibilityLabel="불러오는 중" />
          ) : (
            <AppButton label="다시 시도" onPress={retry} />
          )
        ) : (
          <PlanCard current={current} yesterdayRecorded={yesterdayRecorded} busy={busy} onStop={confirmStop} />
        )}
        <AppButton label="설정" onPress={() => router.push('/settings')} />
      </View>
    </Screen>
  );
}

type PlanCardProps = {
  current: CurrentPlanResponse;
  yesterdayRecorded: boolean | null;
  busy: boolean;
  onStop: (plan: Plan) => void;
};

function PlanCard({ current: { plan, todayRecorded }, yesterdayRecorded, busy, onStop }: PlanCardProps) {
  if (plan === null || plan.phase === 'STOPPED') {
    return (
      <Card title="아직 계획이 없어요">
        <AppText>목표와 매일 할 일, 기간을 정해 코치에게 승인을 받아요.</AppText>
        <AppButton label="계획 쓰기" onPress={() => router.push('/plan-edit')} />
      </Card>
    );
  }

  switch (plan.phase) {
    case 'PENDING':
      return (
        <Card title="승인을 기다리고 있어요">
          <Goal plan={plan} />
          <AppText>코치가 계획을 보고 승인하면 다음 날부터 시작해요.</AppText>
        </Card>
      );
    case 'REJECTED':
      return (
        <Card title="계획을 고쳐 주세요">
          <Goal plan={plan} />
          {plan.rejections.length > 0 && (
            <View style={styles.reason}>
              <AppText style={styles.label}>코치의 말</AppText>
              <AppText>{plan.rejections[0].reason}</AppText>
            </View>
          )}
          <AppButton
            label="고쳐서 다시 제출하기"
            onPress={() => router.push({ pathname: '/plan-edit', params: { planId: String(plan.id) } })}
          />
        </Card>
      );
    case 'APPROVED':
      return (
        <Card title="내일 시작해요">
          <Goal plan={plan} />
          <AppText>시작일: {formatDate(plan.startDate)}</AppText>
        </Card>
      );
    case 'IN_PROGRESS':
      return (
        <Card title={todayRecorded ? '오늘 기록을 마쳤어요' : '오늘 기록을 남겨 주세요'}>
          <Goal plan={plan} />
          <AppText>
            {plan.totalDays}일 중 {plan.dayNumber}일째
          </AppText>
          <AppText>기록한 날 {plan.recordedDays}일</AppText>
          <AppButton
            label={todayRecorded ? '오늘 기록 수정하기' : '오늘 기록하기'}
            onPress={() => router.push({ pathname: '/today-record', params: { day: 'today' } })}
          />
          <YesterdayButton recorded={yesterdayRecorded} />
          <AppButton label="내 기록 보기" onPress={() => router.push('/my-records')} />
          <AppButton label="계획 중단" disabled={busy} onPress={() => onStop(plan)} />
        </Card>
      );
    case 'REVIEW_PENDING':
      return (
        <Card title="기간이 끝났어요">
          <Goal plan={plan} />
          <AppText>지난 기간을 돌아보며 복기를 써 주세요.</AppText>
          <AppButton label="복기 쓰기" onPress={() => router.push('/review-write')} />
          <YesterdayButton recorded={yesterdayRecorded} />
          <AppButton label="내 기록 보기" onPress={() => router.push('/my-records')} />
        </Card>
      );
    case 'CHEER_PENDING':
      return (
        <Card title="코치의 응원을 기다리고 있어요">
          <Goal plan={plan} />
          <AppText>복기를 잘 받았어요. 코치가 곧 응원글을 남겨요.</AppText>
          <AppButton label="내 기록 보기" onPress={() => router.push('/my-records')} />
        </Card>
      );
    case 'COMPLETED':
      return (
        <Card title="응원글이 도착했어요">
          <Goal plan={plan} />
          {plan.cheer !== null && <AppText>{plan.cheer.content}</AppText>}
          <AppButton label="새 계획 쓰기" onPress={() => router.push('/plan-edit')} />
        </Card>
      );
  }
}

/** recorded가 null이면 어제 버튼을 보이지 않는다. */
function YesterdayButton({ recorded }: { recorded: boolean | null }) {
  if (recorded === null) {
    return null;
  }
  return (
    <AppButton
      label={recorded ? '어제 기록 수정하기' : '어제 기록하기'}
      onPress={() => router.push({ pathname: '/today-record', params: { day: 'yesterday' } })}
    />
  );
}

function Card({ title, children }: { title: string; children: ReactNode }) {
  return (
    <View style={styles.card}>
      <AppText style={styles.cardTitle} accessibilityRole="header">
        {title}
      </AppText>
      {children}
    </View>
  );
}

function Goal({ plan }: { plan: Plan }) {
  return (
    <View>
      <AppText style={styles.label}>목표</AppText>
      <AppText>{plan.goal}</AppText>
    </View>
  );
}

const styles = StyleSheet.create({
  body: { gap: 16 },
  error: { color: colors.orange },
  card: { borderWidth: 1, borderColor: colors.navy, borderRadius: 12, padding: 16, gap: 12 },
  cardTitle: { fontWeight: '700', fontSize: 18 },
  label: { fontWeight: '700', color: colors.darkGreen },
  reason: { borderLeftWidth: 3, borderLeftColor: colors.orange, paddingLeft: 12, gap: 4 },
});
